package io.meztking.winpocket;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.nio.*;
import java.nio.file.*;
import java.net.*;
import java.security.*;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;

final class Provision {
    static final Provision DEBIAN=new Provision("Debian 13","debian13","https://cloud.debian.org/images/cloud/trixie/latest/","debian-13-generic-amd64.qcow2","SHA-512");
    static final Provision UBUNTU=new Provision("Ubuntu 24.04 LTS","ubuntu24","https://cloud-images.ubuntu.com/noble/current/","noble-server-cloudimg-amd64.img","SHA-256");
    static Provision byId(String s){return DEBIAN.id.equals(s)?DEBIAN:UBUNTU.id.equals(s)?UBUNTU:null;}
    final String name,id,url,image,hash;
    Provision(String n,String i,String u,String f,String h){name=n;id=i;url=u;image=f;hash=h;}
    interface Progress{void report(String s)throws IOException;}
    static void require(boolean valid,String message)throws IOException{if(!valid)throw new IOException(message);}
    HttpsURLConnection open(String path)throws IOException{
        URL target=new URL(url+path);
        for(int i=0;i<5;i++){
            HttpsURLConnection c=(HttpsURLConnection)target.openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(20000);c.setReadTimeout(45000);
            c.setRequestProperty("Accept-Encoding","identity");c.setRequestProperty("User-Agent","WinPocket/0.10");
            int code=c.getResponseCode();
            if(code==200)return c;
            String location=c.getHeaderField("Location");c.disconnect();
            require(code>=300&&code<400&&location!=null,"Download failed • HTTP "+code);
            target=new URL(target,location);
            require("https".equals(target.getProtocol())&&target.getHost().equals(new URL(url).getHost()),"Unexpected download host");
        }
        throw new IOException("Too many redirects");
    }
    String checksum(String text)throws IOException{
        for(String row:text.split("\\r?\\n")){
            String[] parts=row.trim().split("\\s+",2);
            if(parts.length==2&&parts[1].replaceFirst("^\\*?(\\./)?","").equals(image)&&parts[0].matches(hash.equals("SHA-512")?"[a-fA-F0-9]{128}":"[a-fA-F0-9]{64}"))return parts[0];
        }
        throw new IOException("Official image checksum missing. Try again later.");
    }
    void download(File file,Progress progress)throws Exception{
        progress.report("Checking official "+name+" image");
        HttpsURLConnection c=open(hash.replace("-","")+"SUMS");
        String expected;
        try(InputStream in=c.getInputStream()){
            ByteArrayOutputStream text=new ByteArrayOutputStream();byte[] part=new byte[8192];int n;
            while((n=in.read(part))!=-1){require(text.size()<1048576,"Manifest too large");text.write(part,0,n);}
            expected=checksum(text.toString("UTF-8"));
        }finally{c.disconnect();}
        c=open(image);
        try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(file)){
            copy(in,out,expected,c.getContentLengthLong(),progress);
            out.getFD().sync();
        }finally{c.disconnect();}
    }
    void copy(InputStream in,OutputStream out,String expected,long length,Progress progress)throws Exception{
        MessageDigest md=MessageDigest.getInstance(hash);
        byte[] part=new byte[262144];int n;long bytes=0,last=-1;
        while((n=in.read(part))!=-1){
            bytes+=n;require(bytes<=3*Engine.G,"Image exceeds download limit");
            md.update(part,0,n);out.write(part,0,n);
            if(bytes/(4<<20)!=last){
                last=bytes/(4<<20);progress.report("Downloading "+name+" • "+(bytes>>20)+(length>0?" / "+(length>>20):"")+" MiB");
            }
        }
        StringBuilder actual=new StringBuilder();for(byte b:md.digest())actual.append(String.format(Locale.ROOT,"%02x",b&255));
        require((length<0||bytes==length)&&actual.toString().equalsIgnoreCase(expected),"Incomplete or changed image. Retry download.");
    }
    static String password(){
        SecureRandom random=new SecureRandom();StringBuilder s=new StringBuilder();
        String alphabet="abcdefghjkmnpqrstuvwxyz23456789";
        for(int i=0;i<16;i++)s.append(alphabet.charAt(random.nextInt(alphabet.length())));
        return s.toString();
    }
    static final String SCRIPT=
        "#!/bin/bash\nset -eu\nexport DEBIAN_FRONTEND=noninteractive\n"+
        "exec > >(tee -a /var/log/winpocket.log /dev/tty1) 2>&1\n"+
        "echo 'WinPocket - Installing Xfce. Keep connected to the internet.'\n"+
        "apt-get -o Acquire::Retries=4 -o DPkg::Lock::Timeout=300 update\n"+
        "apt-get -o Acquire::Retries=4 -o DPkg::Lock::Timeout=300 -y --no-install-recommends install xorg xfce4 lightdm lightdm-gtk-greeter xfce4-terminal dbus-x11 fonts-dejavu-core sudo\n"+
        "mkdir -p /etc/lightdm/lightdm.conf.d\n"+
        "printf '[Seat:*]\\ngreeter-session=lightdm-gtk-greeter\\nuser-session=xfce\\n' > /etc/lightdm/lightdm.conf.d/90-winpocket.conf\n"+
        "systemctl enable lightdm.service\nsystemctl set-default graphical.target\n"+
        "systemctl start lightdm.service\ntouch /var/lib/winpocket-ready\necho 'Desktop installed. Login as pocket.'\n";
    static final String SERVICE="[Unit]\nDescription=WinPocket desktop installation\nAfter=network-online.target cloud-final.service\nWants=network-online.target\nConditionPathExists=!/var/lib/winpocket-ready\n[Service]\nType=oneshot\nExecStart=/usr/local/sbin/winpocket-setup\nTimeoutStartSec=0\nRestart=on-failure\nRestartSec=90\n[Install]\nWantedBy=multi-user.target\n";
    static final String DESKTOP=
        "#!/bin/bash\n"+
        "set -eu\n"+
        "export DEBIAN_FRONTEND=noninteractive\n"+
        "exec > >(tee -a /var/log/winpocket.log /dev/tty1) 2>&1\n"+
        "trap 'echo \"WinPocket \u2022 Desktop setup incomplete. Keep Wi-Fi connected. Retrying automatically.\"' ERR\n"+
        "id pocket >/dev/null\n"+
        "if ! test -f /usr/share/xsessions/xfce.desktop || ! test -x /usr/sbin/lightdm || ! test -x /usr/bin/Xorg || ! test -x /usr/bin/lightdm-gtk-greeter || ! test -x /usr/bin/xfce4-terminal; then\n"+
        "    echo \"WinPocket \u2022 Checking Ubuntu network. No login needed.\"\n"+
        "    /usr/local/sbin/winpocket-network\n"+
        "    echo \"WinPocket \u2022 Installing Xfce. Leave this screen open.\"\n"+
        "    apt=(apt-get -o Acquire::ForceIPv4=true -o Acquire::Retries=3 -o Acquire::http::Timeout=30 -o DPkg::Lock::Timeout=300)\n"+
        "    \"${apt[@]}\" -o APT::Update::Error-Mode=any update\n"+
        "    dpkg --configure -a\n"+
        "    \"${apt[@]}\" -y --no-install-recommends install xorg xfce4 lightdm lightdm-gtk-greeter xfce4-terminal dbus-x11 fonts-dejavu-core sudo\n"+
        "fi\n"+
        "mkdir -p /etc/lightdm/lightdm.conf.d\n"+
        "cat >/etc/lightdm/lightdm.conf.d/90-winpocket.conf <<'SEAT'\n"+
        "[Seat:*]\n"+
        "greeter-session=lightdm-gtk-greeter\n"+
        "user-session=xfce\n"+
        "autologin-user=pocket\n"+
        "autologin-user-timeout=0\n"+
        "autologin-session=xfce\n"+
        "SEAT\n"+
        "printf '%s\\n' /usr/sbin/lightdm >/etc/X11/default-display-manager\n"+
        "systemctl enable lightdm.service\n"+
        "systemctl set-default graphical.target\n"+
        "echo \"WinPocket \u2022 Opening your Xfce desktop.\"\n"+
        "systemctl restart lightdm.service\n"+
        "sleep 5\n"+
        "systemctl is-active --quiet lightdm.service\n"+
        "touch /var/lib/winpocket-desktop-v2\n";
    static final String NETWORK=
        "#!/bin/bash\n"+
        "set -eu\n"+
        "online(){\n"+
        "    timeout 12 getent ahostsv4 archive.ubuntu.com >/dev/null &&\n"+
        "    timeout 12 getent ahostsv4 security.ubuntu.com >/dev/null\n"+
        "}\n"+
        "online && exit 0\n"+
        "iface=$(ip -4 route show default | awk 'NR==1 {print $5}')\n"+
        "if [ -z \"$iface\" ]; then\n"+
        "    echo \"WinPocket \u2022 Waiting for a network route.\"\n"+
        "    networkctl reconfigure enp0s3 || true\n"+
        "    exit 1\n"+
        "fi\n"+
        "systemctl start systemd-resolved.service\n"+
        "for dns in 10.0.2.3 1.1.1.1; do\n"+
        "    resolvectl dns \"$iface\" \"$dns\"\n"+
        "    resolvectl domain \"$iface\" '~.'\n"+
        "    resolvectl flush-caches\n"+
        "    if online; then\n"+
        "        echo \"WinPocket \u2022 Ubuntu servers resolved using $dns.\"\n"+
        "        exit 0\n"+
        "    fi\n"+
        "done\n"+
        "resolvectl revert \"$iface\" || true\n"+
        "echo \"WinPocket \u2022 Cannot reach Ubuntu servers. Check the phone network or switch Wi-Fi.\"\n"+
        "exit 1\n";
    static final String DESKTOP_UNIT=
        "[Unit]\n"+
        "Description=WinPocket automatic Xfce setup\n"+
        "After=network-online.target cloud-final.service winpocket-network.service\n"+
        "Wants=network-online.target winpocket-network.service\n"+
        "ConditionPathExists=!/var/lib/winpocket-desktop-v2\n"+
        "[Service]\n"+
        "Type=oneshot\n"+
        "ExecStart=/usr/local/sbin/winpocket-setup\n"+
        "TimeoutStartSec=0\n"+
        "Restart=on-failure\n"+
        "RestartSec=60\n"+
        "[Install]\n"+
        "WantedBy=multi-user.target\n";
    static final String NETWORK_UNIT=
        "[Unit]\n"+
        "Description=WinPocket Ubuntu DNS check\n"+
        "After=network-online.target\n"+
        "Wants=network-online.target\n"+
        "[Service]\n"+
        "Type=oneshot\n"+
        "ExecStart=/usr/local/sbin/winpocket-network\n"+
        "TimeoutStartSec=120\n"+
        "RemainAfterExit=yes\n"+
        "[Install]\n"+
        "WantedBy=multi-user.target\n";
    static String encoded(String s){return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));}
    static String config(String pass){
        if(!pass.matches("[A-Za-z0-9_-]{16}"))throw new IllegalArgumentException();
        return "#cloud-config\nusers:\n  - name: pocket\n    shell: /bin/bash\n    groups: [sudo]\n    lock_passwd: false\n    sudo: 'ALL=(ALL) ALL'\n"+
            "chpasswd:\n  expire: false\n  users:\n    - name: pocket\n      password: '"+pass+"'\n      type: text\nssh_pwauth: false\ndisable_root: true\n"+
            "growpart:\n  mode: auto\n  devices: ['/']\nresize_rootfs: true\n"+
            "write_files:\n  - path: /usr/local/sbin/winpocket-setup\n    permissions: '0755'\n    encoding: b64\n    content: "+encoded(SCRIPT)+"\n"+
            "  - path: /etc/systemd/system/winpocket.service\n    permissions: '0644'\n    encoding: b64\n    content: "+encoded(SERVICE)+"\n"+
            "runcmd:\n  - [systemctl, daemon-reload]\n  - [systemctl, enable, winpocket.service]\n  - [systemctl, start, --no-block, winpocket.service]\n";
    }
    static String cloudFile(String path,String mode,String text){
        return "  - path: "+path+"\n    permissions: '"+mode+"'\n    encoding: b64\n    content: "+encoded(text)+"\n";
    }
    static String ubuntuConfig(String pass){
        String head;
        if(pass==null){
            head="#cloud-config\nusers: []\nssh_deletekeys: false\nssh_pwauth: false\n";
        }else{
            String initial=config(pass);
            head=initial.substring(0,initial.indexOf("write_files:"));
        }
        return head+"write_files:\n"+
            cloudFile("/usr/local/sbin/winpocket-network","0755",NETWORK)+
            cloudFile("/usr/local/sbin/winpocket-setup","0755",DESKTOP)+
            cloudFile("/etc/systemd/system/winpocket-network.service","0644",NETWORK_UNIT)+
            cloudFile("/etc/systemd/system/winpocket.service","0644",DESKTOP_UNIT)+
            "runcmd:\n  - [rm, -f, /var/lib/winpocket-desktop-v2]\n  - [systemctl, daemon-reload]\n"+
            "  - [systemctl, enable, winpocket-network.service, winpocket.service]\n"+
            "  - [systemctl, restart, --no-block, winpocket.service]\n";
    }
    static void repair(File dir)throws IOException{
        Path seed=new File(dir,"seed.img").toPath();
        require(Files.isRegularFile(seed)&&Files.size(seed)==1474560&&new File(dir,"login.txt").isFile(),"Select a WinPocket Ubuntu installation first.");
        Path tmp=new File(dir,"seed.tmp").toPath();
        Files.write(tmp,volume(ubuntuConfig(null)));
        Files.move(tmp,seed,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
    // FAT12 NoCloud volume. Both file names fit one VFAT entry.
    static byte[] seed(String pass){return volume(config(pass));}
    static byte[] volume(String config){
        byte[] disk=new byte[1474560];ByteBuffer b=ByteBuffer.wrap(disk).order(ByteOrder.LITTLE_ENDIAN);
        b.put((byte)0xeb).put((byte)60).put((byte)144).put("MSDOS5.0".getBytes(StandardCharsets.US_ASCII));
        b.putShort((short)512).put((byte)1).putShort((short)1).put((byte)2).putShort((short)224).putShort((short)2880).put((byte)240).putShort((short)9).putShort((short)18).putShort((short)2);
        b.position(38);b.put((byte)41).putInt(0x57504c58).put("CIDATA     FAT12   ".getBytes(StandardCharsets.US_ASCII));
        b.putShort(510,(short)0xaa55);
        b.position(19*512);b.put("CIDATA     ".getBytes(StandardCharsets.US_ASCII)).put((byte)8);
        int[] fat=new int[128];fat[0]=4080;fat[1]=4095;int cluster=2;
        String[] data={"instance-id: wp-"+UUID.randomUUID()+"\nlocal-hostname: winpocket\n",config};
        for(int j=0;j<2;j++){
            byte[] bytes=data[j].getBytes(StandardCharsets.UTF_8);
            String name=j==0?"meta-data":"user-data";byte[] alias=(j==0?"META-D~1   ":"USER-D~1   ").getBytes(StandardCharsets.US_ASCII);
            int sum=0;for(byte x:alias)sum=(((sum&1)<<7)+(sum>>1)+x)&255;
            int pos=19*512+32+64*j;b.put(pos,(byte)65);b.put(pos+11,(byte)15);b.put(pos+13,(byte)sum);
            int i=0;for(int off:new int[]{1,3,5,7,9,14,16,18,20,22,24,28,30}){
                b.putChar(pos+off,i<name.length()?name.charAt(i):i==name.length()?0:(char)65535);i++;
            }
            b.position(pos+32);b.put(alias).put((byte)32);b.putShort(pos+58,(short)cluster);b.putInt(pos+60,bytes.length);
            b.position((31+cluster)*512);b.put(bytes);
            int end=cluster+(bytes.length+511)/512;while(cluster<end){fat[cluster]=cluster+1==end?4095:cluster+1;cluster++;}
        }
        for(int i=0;i<fat.length;i+=2)for(int start:new int[]{512,5120}){
            int p=start+3*i/2,v=fat[i]|fat[i+1]<<12;b.put(p,(byte)v);b.put(p+1,(byte)(v>>8));b.put(p+2,(byte)(v>>16));
        }
        return disk;
    }
    static List<String> converter(){
        return Arrays.asList("-machine","none","-nodefaults","-display","none","-S",
            "-blockdev","driver=file,node-name=sourcefile,filename=image.qcow2,read-only=on",
            "-blockdev","driver=qcow2,file=sourcefile,node-name=src,read-only=on",
            "-blockdev","driver=file,node-name=targetfile,filename=system.raw,discard=unmap",
            "-blockdev","driver=raw,file=targetfile,node-name=dst,discard=unmap,detect-zeroes=unmap",
            "-qmp","stdio");
    }
    static void convert(Process p,Progress progress)throws Exception{
        try{
            OutputStream cmd=p.getOutputStream();
            DvdBoot.command(cmd,"{\"execute\":\"qmp_capabilities\"}");
            DvdBoot.command(cmd,"{\"execute\":\"blockdev-backup\",\"arguments\":{\"job-id\":\"copy\",\"device\":\"src\",\"target\":\"dst\",\"sync\":\"full\"}}");
            BufferedReader reader=new BufferedReader(new InputStreamReader(p.getInputStream()));
            long deadline=System.nanoTime()+TimeUnit.MINUTES.toNanos(30);
            boolean complete=false;
            while(p.isAlive()&&System.nanoTime()<deadline){
                progress.report("Preparing virtual disk • keep WinPocket open");
                if(!reader.ready()){Thread.sleep(350);continue;}
                String line=reader.readLine();if(line==null)break;
                if(line.contains("\"error\"")||line.contains("BLOCK_JOB_ERROR"))throw new IOException("Image conversion failed • "+line.substring(0,Math.min(180,line.length())));
                if(line.contains("BLOCK_JOB_COMPLETED")){complete=true;break;}
            }
            require(complete,"Image conversion did not complete");
            DvdBoot.command(cmd,"{\"execute\":\"quit\"}");
            require(p.waitFor(30,TimeUnit.SECONDS)&&p.exitValue()==0,"Disk flush failed");
        }finally{if(p.isAlive()){p.destroyForcibly();p.waitFor();}}
    }
    static long inspect(File image)throws IOException{
        try(RandomAccessFile r=new RandomAccessFile(image,"r")){
            require(r.readInt()==0x514649fb,"Expected QCOW2 disk");int v=r.readInt();
            require((v==2||v==3)&&r.readLong()==0&&r.readInt()==0,"Requires a standalone cloud image");
            r.readInt();long len=r.readLong();
            require(len>=512L*1024*1024&&len<=16*Engine.G&&len%512==0&&r.readInt()==0,"Unexpected image size or encryption");
            if(v==3){r.seek(72);require((r.readLong()&4)==0,"External data file unsupported");}
            return len;
        }
    }
    void install(Engine vm,int gib,Progress progress)throws Exception{
        File stage=vm.file("provisioning"),live=vm.file("machine");
        require(vm.distro==this&&!live.exists(),"This system already has a disk");
        require(Engine.validDisk(gib*Engine.G,false)&&vm.base.getUsableSpace()>=(gib+6)*Engine.G,"Free "+(gib+6)+" GiB or select a smaller disk");
        Archive.clear(stage);require(stage.mkdir(),"Cannot create staging folder");
        try{
            File source=new File(stage,"image.qcow2"),raw=new File(stage,"system.raw");
            download(source,progress);
            long length=inspect(source);
            try(RandomAccessFile r=new RandomAccessFile(raw,"rw")){r.setLength(length);}
            convert(vm.start(stage,"libpc.so",converter()),progress);
            Files.delete(source.toPath());
            require(Engine.hasLayout(raw),"Missing boot partition table");
            try(RandomAccessFile r=new RandomAccessFile(raw,"rw")){r.setLength(gib*Engine.G);r.getFD().sync();}
            String passwd=password();
            Files.write(new File(stage,"seed.img").toPath(),this==UBUNTU?volume(ubuntuConfig(passwd)):seed(passwd));
            Files.write(new File(stage,"login.txt").toPath(),passwd.getBytes(StandardCharsets.US_ASCII));
            progress.report("Starting "+name+" • desktop installation continues inside Linux");
            require(!live.exists()&&stage.renameTo(live),"Cannot activate new disk");
        }finally{Archive.clear(stage);}
    }
}
