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
    final File base,nativeDir;
    final AtomicBoolean busy=new AtomicBoolean();
    volatile Process pc;
    volatile DvdBoot dvd=new DvdBoot("",0);
    volatile String password;
    volatile int port;
    volatile boolean test;
    volatile String status="Ready";
    Engine(File root,File nativeDir){base=root;this.nativeDir=nativeDir;}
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
        Map<String,String> env=pb.environment();env.remove("LD_PRELOAD");env.put("LD_LIBRARY_PATH",file("lib").getAbsolutePath());
        env.put("HOME",dir.getPath());env.put("TMPDIR",dir.getPath());env.put("XDG_CACHE_HOME",dir.getPath());
        env.put("XDG_CONFIG_HOME",dir.getPath());
        env.put("LC_ALL","C");
        try{return pb.start();}catch(IOException e){log(binary+" launch error "+e);throw e;}
    }
    static void validate(File iso)throws IOException{
        if(iso.length()<3*G||iso.length()>12*G)throw new IOException("Select the complete Windows 11 x64 ISO (3–12 GiB).");
        try(RandomAccessFile r=new RandomAccessFile(iso,"r")){
            for(int i=16;i<64;i++){
                byte[] tag=new byte[5];r.seek(i*2048+1);r.readFully(tag);
                if(Arrays.asList("CD001","NSR02","NSR03").contains(new String(tag,"US-ASCII")))return;
            }
        }
        throw new IOException("No ISO or UDF volume detected.");
    }
    void boot(String mode,Runnable ready)throws Exception{
        test=mode.equals("test");
        boolean install=mode.equals("install");
        if(install)validate(file("windows.iso"));
        File dir=file(test?"test":"machine");dir.mkdirs();
        File disk=new File(dir,"system.raw"),vars=new File(dir,"vars.fd"),tpm=new File(dir,"tpm");
        if(!disk.exists()){
            if(!install&&!test)throw new IOException("Import the ISO and install Windows first.");
            if(!test&&base.getUsableSpace()<90*G)throw new IOException("Free 90 GiB after importing the ISO.");
            if(vars.exists()||tpm.exists())throw new IOException("Missing disk. Restore your backup.");
            try(RandomAccessFile f=new RandomAccessFile(disk,"rw")){f.setLength((test?1:80)*G);}
        }
        if(disk.length()!=(test?1:80)*G)throw new IOException("Unexpected virtual disk size.");
        if(vars.exists()!=tpm.isDirectory())throw new IOException("Missing firmware or TPM state. Restore your backup.");
        if(!vars.exists()){
            Files.copy(file("rom/OVMF_VARS_4M.ms.fd").toPath(),vars.toPath());
            if(!tpm.mkdir())throw new IOException("Cannot initialize TPM folder");
        }
        Files.deleteIfExists(file("engine.log").toPath());
        log("WinPocket 0.4.0 / "+mode+" / "+System.getProperty("os.arch")+" / Bionic");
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
                "-accel","tcg,thread=multi","-cpu","max","-smp","2,cores=2","-m","4096",
                "-global","driver=cfi.pflash01,property=secure,value=on",
                "-drive","if=pflash,unit=0,format=raw,readonly=on,file="+file("rom/OVMF_CODE_4M.ms.fd"),
                "-drive","if=pflash,unit=1,format=raw,file=vars.fd",
                "-chardev","socket,id=tp,path="+socket.getAbsolutePath(),"-tpmdev","emulator,id=tpm0,chardev=tp",
                "-device","tpm-tis,tpmdev=tpm0","-drive","file=system.raw,format=raw,index=0,media=disk",
                "-device","qemu-xhci","-device","usb-tablet","-vga","std","-nic","user,model=e1000e",
                "-display","none","-object","secret,id=localpass,file=secret",
                "-vnc","127.0.0.1:"+(port-5900)+",password-secret=localpass","-monitor","stdio","-serial","none"));
            if(install)Collections.addAll(args,"-drive","file="+file("windows.iso")+",media=cdrom,readonly=on,format=raw,index=2","-boot","once=d,menu=on");
            guest=start(dir,"libpc.so",args);pc=guest;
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
            dvd=new DvdBoot(mode,DvdBoot.now());
            if(install)log("DVD auto-boot armed for first firmware splash");
            status=test?"Firmware test • 90 seconds":"Running";
            ready.run();
            if(test&&!guest.waitFor(90,TimeUnit.SECONDS)){power();if(!guest.waitFor(5,TimeUnit.SECONDS))guest.destroy();}
            int exit=guest.waitFor();
            log("QEMU exit "+reason(exit));
            if(exit!=0)throw new IOException("PC exited with code "+reason(exit));
            status=test?"Test ended. A TianoCore or PXE screen means firmware started.":"PC stopped";
        }finally{
            dvd.cancel();
            if(guest!=null&&guest.isAlive())guest.destroy();
            if(chip!=null&&chip.isAlive())chip.destroy();
            pc=null;pass.delete();socket.delete();
        }
    }
    void power()throws IOException{
        dvd.cancel();
        Process p=pc;if(p==null)return;
        p.getOutputStream().write((test?"quit\n":"system_powerdown\n").getBytes("US-ASCII"));
        p.getOutputStream().flush();
    }
}
