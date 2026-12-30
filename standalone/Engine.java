package io.meztking.winpocket;
import java.io.*;
import java.util.*;
import java.net.*;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

final class Engine {
    static final long G=1L<<30;
    static final long MIN_FREE=70*G;
    static int newDiskGiB(long total,long available){
        if(available<MIN_FREE)return 0;
        return total<=128*G||available<90*G?64:80;
    }
    static boolean validDisk(long bytes,boolean test){
        return test?bytes==G:bytes>=16*G&&bytes<=256*G&&bytes%(8*G)==0;
    }
    static String shortage(long available){
        long mib=(MIN_FREE-available+1048575)/1048576;
        return "Free another "+mib+" MiB for setup. Keep 70 GiB free after the ISO copy.";
    }
    final File base,nativeDir;
    final AtomicBoolean busy=new AtomicBoolean();
    volatile Process pc;
    volatile DvdBoot dvd=new DvdBoot("",0);
    volatile String password;
    volatile int port;
    volatile boolean test;
    volatile String status="Ready";
    final boolean linux;
    final Provision distro;
    final String os,media;
    Engine(File root,File nativeDir){this(root,nativeDir,false);}
    Engine(File root,File nativeDir,boolean linux){this(root,nativeDir,linux,null);}
    Engine(File root,File nativeDir,boolean linux,Provision distro){
        this.distro=distro;
        this.linux=linux;this.nativeDir=nativeDir;os=distro!=null?distro.name:linux?"Linux":"Windows";
        base=distro!=null?new File(root,"guest-"+distro.id):linux?new File(root,"linux"):root;
        media=linux?"linux.iso":"windows.iso";
    }
    int defaultSize(long free){
        return linux?(free>=30*G?24:free>=22*G?16:0):newDiskGiB(base.getTotalSpace(),free);
    }
    long minFree(){return linux?22*G:MIN_FREE;}
    String needSpace(long free){return linux?"Keep 22 GiB free after ISO import for installation, or use live mode.":shortage(free);}
    boolean answerUsb(String mode,boolean exists){return !linux&&mode.equals("install")&&!exists;}
    DvdBoot helper(String mode){return new DvdBoot(linux?"manual":mode,DvdBoot.now());}
    void validateMedia(File f)throws IOException{validate(f,linux);}
    boolean live(){Process p=pc;return p!=null&&p.isAlive();}
    File file(String name){return new File(base,name);}
    void link()throws Exception{
        file("lib").mkdirs();
        for(String line:Files.readAllLines(file("map.txt").toPath())){
            String[] map=line.split(" ");
            Path target=new File(nativeDir,map[1]).toPath();
            if(!Files.isRegularFile(target))throw new IOException("Missing native library "+map[1]);
            Path dest=file("lib/"+map[0]).toPath();
            Files.deleteIfExists(dest);Files.createSymbolicLink(dest,target);
        }
    }
    void log(String message)throws IOException{
        try(FileOutputStream out=new FileOutputStream(file("engine.log"),true)){
            out.write((message+"\n").getBytes("UTF-8"));
        }
    }
    static String reason(int code){
        switch(code){
            case 159:return "159 (possible unsupported system call)";
            case 139:return "139 (possible memory fault)";
            case 132:return "132 (possible unsupported instruction)";
            case 137:return "137 (process killed)";
            case 126:case 127:return code+" (check runtime loading)";
            default:return Integer.toString(code);
        }
    }
    IOException failure(Process proc,String step)throws IOException{
        String detail=step+(proc.isAlive()?" timed out":" exited with "+reason(proc.exitValue()));
        log(detail);
        return new IOException(detail);
    }
    void probe(File dir,String binary,String stage)throws Exception{
        log(stage+" check");
        Process p=start(dir,binary,Arrays.asList("--version"));
        try{
            if(!p.waitFor(20,TimeUnit.SECONDS)||p.exitValue()!=0)throw failure(p,stage);
        }finally{if(p.isAlive())p.destroy();}
    }
    Process start(File dir,String binary,List<String> args)throws Exception{
        // The packaged Android PIE declares /system/bin/linker64 as its interpreter.
        List<String> cmd=new ArrayList<>();
        cmd.add(new File(nativeDir,binary).getAbsolutePath());
        cmd.addAll(args);
        ProcessBuilder pb=new ProcessBuilder(cmd).directory(dir).redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.appendTo(file("engine.log")));
        if(args.contains("-qmp"))pb.redirectOutput(ProcessBuilder.Redirect.PIPE);
        Map<String,String> env=pb.environment();env.remove("LD_PRELOAD");env.put("LD_LIBRARY_PATH",file("lib").getAbsolutePath());
        env.put("HOME",dir.getPath());env.put("TMPDIR",dir.getPath());env.put("XDG_CACHE_HOME",dir.getPath());
        env.put("XDG_CONFIG_HOME",dir.getPath());
        env.put("LC_ALL","C");
        try{return pb.start();}catch(IOException e){log(binary+" launch error "+e);throw e;}
    }
    static void validate(File iso)throws IOException{validate(iso,false);}
    static void validate(File iso,boolean linux)throws IOException{
        if(linux){
            if(iso.length()<1048576||iso.length()>12*G)throw new IOException("Choose a UEFI x86-64 Linux ISO (1 MiB to 12 GiB).");
        }else
        if(iso.length()<3*G||iso.length()>12*G)throw new IOException("Select the complete Windows 11 x64 ISO (3–12 GiB).");
        try(RandomAccessFile r=new RandomAccessFile(iso,"r")){
            for(int i=16;i<64;i++){
                byte[] tag=new byte[5];r.seek(i*2048+1);r.readFully(tag);
                if(Arrays.asList("CD001","NSR02","NSR03").contains(new String(tag,"US-ASCII")))return;
            }
        }
        throw new IOException("No ISO or UDF volume detected.");
    }
    static boolean hasLayout(File disk){
        if(!disk.exists())return false;
        try(RandomAccessFile r=new RandomAccessFile(disk,"r")){
            byte[] data=new byte[4096];r.readFully(data);
            for(byte b:data)if(b!=0)return true;
            return false;
        }catch(IOException e){return true;}
    }
    String nextMode(){
        if(hasLayout(file("machine/system.raw")))return "start";
        return file(media).isFile()?"install":"choose";
    }
    void monitor(Process guest,DvdBoot boot){
        new Thread(()->{
            try(BufferedReader r=new BufferedReader(new InputStreamReader(guest.getInputStream(),"UTF-8"))){
                String line;
                while((line=r.readLine())!=null){
                    if(line.contains("\"RESET\"")&&line.contains("\"event\"")){
                        boot.cancel();log("Guest reset. Automatic input stopped.");
                    }else if(line.contains("\"QMP\"")){
                        DvdBoot.command(guest.getOutputStream(),"{\"execute\":\"qmp_capabilities\"}");
                        log("QEMU monitor connected");
                        if(boot.active())new Thread(()->{
                            try{
                                boot.run(guest.getOutputStream());
                                log("DVD helper stopped after "+boot.count+" key requests");
                            }catch(Exception e){boot.cancel();}
                        },"dvd-boot").start();
                    }else if(!line.contains("\"return\""))log(line.substring(0,Math.min(280,line.length())));
                }
            }catch(IOException ignored){boot.cancel();}
        },"qmp-reader").start();
    }
    volatile Resolver.Provider resolver=()->"";
    volatile int requestedGiB;
    volatile AutoProfile profile=new AutoProfile(2,4096,"Compatibility","Default");
    void boot(String mode,Runnable ready)throws Exception{
        test=mode.equals("test");
        boolean liveISO=linux&&mode.equals("live");
        boolean install=liveISO||mode.equals("install")||mode.equals("manual");
        if(install)validateMedia(file(media));
        File dir=file(test?"test":liveISO?"live":"machine");dir.mkdirs();
        File disk=new File(dir,"system.raw"),vars=new File(dir,"vars.fd"),tpm=new File(dir,"tpm");
        if(mode.equals("repair")){
            if(distro!=Provision.UBUNTU||!hasLayout(disk))throw new IOException("Ubuntu disk required");
            Provision.repair(dir);
        }
        boolean fresh=answerUsb(mode,disk.exists());
        if(!liveISO&&!disk.exists()){
            if(!install&&!test)throw new IOException("Import the ISO and install the OS first.");
            long available=base.getUsableSpace();
            int size=test?1:requestedGiB>0?requestedGiB:defaultSize(available);
            if(!test&&size>0&&(!validDisk(size*G,false)||available<(size+6)*G))throw new IOException("New disk needs "+(size+6)+" GiB free after ISO import. Choose a smaller disk.");
            if(size==0)throw new IOException(needSpace(available));
            if(vars.exists()||tpm.exists())throw new IOException("Missing disk. Restore your backup.");
            try(RandomAccessFile f=new RandomAccessFile(disk,"rw")){f.setLength(size*G);}
        }
        if(!liveISO&&(!validDisk(disk.length(),test)||(!linux&&!test&&disk.length()<64*G)))throw new IOException("Unexpected virtual disk size.");
        if(vars.exists()!=tpm.isDirectory())throw new IOException("Missing firmware or TPM state. Restore your backup.");
        if(!vars.exists()){
            Files.copy(file(linux?"rom/OVMF_VARS_4M.fd":"rom/OVMF_VARS_4M.ms.fd").toPath(),vars.toPath());
            if(!tpm.mkdir())throw new IOException("Cannot initialize TPM folder");
        }
        Files.deleteIfExists(file("engine.log").toPath());
        log("WinPocket 0.12.0 / "+os+" / "+mode+" / "+System.getProperty("os.arch")+" / Bionic");
        AutoProfile allocation=profile;
        log("Host "+allocation.host);
        log("Guest "+allocation.summary());
        log("Disk "+disk.length()/G+" GiB, free "+base.getUsableSpace()/G+" GiB");
        probe(dir,"libpc.so","QEMU runtime");
        probe(dir,"libtpm.so","TPM runtime");
        File socket=new File(dir,"tp.sock"),pass=new File(dir,"secret");
        Files.deleteIfExists(socket.toPath());
        byte[] random=new byte[6];new SecureRandom().nextBytes(random);
        password=Base64.getEncoder().encodeToString(random);
        Files.write(pass.toPath(),password.getBytes("US-ASCII"));
        try(ServerSocket s=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){port=s.getLocalPort();}
        Process chip=null,guest=null;
        try{
            status="Starting virtual TPM";
            log("Opening app-private TPM socket (Android sandbox)");
            chip=start(dir,"libtpm.so",Arrays.asList("socket","--seccomp","action=none","--tpm2","--tpmstate","dir="+tpm.getAbsolutePath(),"--ctrl","type=unixio,path="+socket.getAbsolutePath()));
            for(int i=0;i<300&&!socket.exists()&&chip.isAlive();i++)Thread.sleep(50);
            if(socket.exists())Thread.sleep(300);
            if(!socket.exists()||!chip.isAlive())throw failure(chip,"TPM service");
            log("Socket created. Starting QEMU");
            status="Starting local PC";
            List<String> args=new ArrayList<>(Arrays.asList("-L",file("rom").getPath(),"-machine","q35,smm=on",
                "-accel","tcg,thread=multi","-cpu","max","-smp",allocation.smp(),"-m",Integer.toString(allocation.ram),
                "-global","driver=cfi.pflash01,property=secure,value=on",
                "-drive","if=pflash,unit=0,format=raw,readonly=on,file="+file("rom/OVMF_CODE_4M.ms.fd"),
                "-drive","if=pflash,unit=1,format=raw,file=vars.fd",
                "-chardev","socket,id=tp,path="+socket.getAbsolutePath(),"-tpmdev","emulator,id=tpm0,chardev=tp",
                "-device","tpm-tis,tpmdev=tpm0",
                "-device","qemu-xhci","-device","usb-tablet","-vga","std","-netdev","user,id=lan","-device","e1000e,netdev=lan,romfile=","-device","usb-kbd",
                "-display","none","-object","secret,id=localpass,file=secret",
                "-vnc","127.0.0.1:"+(port-5900)+",password-secret=localpass","-qmp","stdio","-serial","none"));
            if(!liveISO)Collections.addAll(args,"-drive","file=system.raw,format=raw,index=0,media=disk,discard=unmap,detect-zeroes=unmap");
            if(distro!=null&&!test&&!liveISO&&!install&&new File(dir,"seed.img").isFile()){
                Collections.addAll(args,"-drive","if=none,id=seed,format=raw,readonly=on,file=seed.img","-device","usb-storage,drive=seed,removable=on");
                log("NoCloud setup volume attached");
            }
            if(install)Collections.addAll(args,"-drive","file="+file(media)+",media=cdrom,readonly=on,format=raw,index=2","-boot","once=d,menu=off");
            if(fresh){
                Collections.addAll(args,"-drive","if=none,id=answer,format=raw,readonly=on,file="+file("setup.img"),
                    "-device","usb-storage,drive=answer,removable=on");
                log("New disk • Windows Setup answer USB attached");
            }
            dvd=helper(mode);
            String dns=resolver.current();
            Resolver.write(dir,dns);
            log(dns.isEmpty()?"No IPv4 DNS • open Guest DNS":"Guest DNS configured");
            guest=start(dir,"libpc.so",args);pc=guest;
            monitor(guest,dvd);
            boolean listening=false;
            for(int i=0;i<300&&guest.isAlive();i++){
                try(Socket probe=new Socket()){
                    probe.connect(new InetSocketAddress("127.0.0.1",port),200);
                    listening=true;break;
                }catch(IOException ignored){Thread.sleep(100);}
            }
            if(!chip.isAlive())throw failure(chip,"TPM connection");
            if(!listening||!guest.isAlive())throw failure(guest,"QEMU display");
            log("Local display listening");
            if(dvd.active())log("Timed DVD keyboard enabled until manual input, setup screen, reset or deadline");
            status=test?"Firmware test • 90 seconds":"Running";
            ready.run();
            if(test&&!guest.waitFor(90,TimeUnit.SECONDS)){power();if(!guest.waitFor(5,TimeUnit.SECONDS))guest.destroy();}
            while(!guest.waitFor(8,TimeUnit.SECONDS)){
                try{Resolver.write(dir,resolver.current());}catch(IOException ignored){}
            }
            int exit=guest.exitValue();
            log("QEMU exit "+reason(exit));
            if(exit!=0)throw new IOException("PC exited with code "+reason(exit));
            status=test?"Test ended. A TianoCore or PXE screen means firmware started.":"PC stopped";
        }finally{
            dvd.cancel();
            if(guest!=null&&guest.isAlive()){guest.destroyForcibly();guest.waitFor();}
            if(chip!=null&&chip.isAlive()){chip.destroy();if(!chip.waitFor(5,TimeUnit.SECONDS)){chip.destroyForcibly();chip.waitFor();}}
            pc=null;pass.delete();socket.delete();
        }
    }
    void power()throws IOException{
        dvd.cancel();
        Process p=pc;if(p==null)return;
        DvdBoot.command(p.getOutputStream(),"{\"execute\":\""+(test?"quit":"system_powerdown")+"\"}");
    }
}
