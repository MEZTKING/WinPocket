package io.meztking.winpocket;
import java.io.*;
import java.nio.file.*;
final class EngineTest {
    public static void main(String[] args)throws Exception{
        if(DesktopInput.key(29)!=97||DesktopInput.key(54)!=122||DesktopInput.key(113)!=0xffe3||DesktopInput.key(61)!=0xff09||DesktopInput.key(66)!=0xff0d||DesktopInput.key(4)!=0||DesktopInput.key(142)!=0xffc9)throw new AssertionError("Keyboard mapping");
        if(DesktopInput.buttons(1)!=1||DesktopInput.buttons(2)!=4||DesktopInput.buttons(4)!=2||DesktopInput.buttons(7)!=7||DesktopInput.scroll(-1)!=-1||DesktopInput.scroll(0.1f)!=1||DesktopInput.scroll(42)!=8)throw new AssertionError("Mouse");
        System.out.println("Desktop keyboard and mouse mapping passed.");
        long g=Engine.G;
        if(Engine.newDiskGiB(119*g,100*g)!=64||Engine.newDiskGiB(119*g,70*g)!=64||
           Engine.newDiskGiB(119*g,70*g-1)!=0||Engine.newDiskGiB(225*g,89*g)!=64||
           Engine.newDiskGiB(225*g,90*g)!=80)throw new AssertionError("Storage profile");
        if(!Engine.validDisk(64*g,false)||!Engine.validDisk(80*g,false)||Engine.validDisk(64*g-1,false)||
           !Engine.validDisk(g,true)||Engine.validDisk(64*g,true))throw new AssertionError("Disk protection");
        System.out.println("Compact storage, free space and existing disk checks passed.");
        int[] taps={0};
        DvdBoot.Tap tap=()->taps[0]++;
        for(String mode:new String[]{"start","test","manual"})
            if(new DvdBoot(mode,0).step(4000,tap))throw new AssertionError(mode);
        DvdBoot b=new DvdBoot("install",0);
        b.step(4000,tap);b.step(4200,tap);b.step(40000,tap);
        if(taps[0]!=2||b.step(120000,tap))throw new AssertionError("Delayed DVD");
        DvdBoot manual=new DvdBoot("install",0);
        manual.cancel();
        if(manual.step(4000,tap))throw new AssertionError("User override");
        int[] screen=new int[1280*800];
        java.util.Arrays.fill(screen,0xff0000ff);
        DvdBoot setup=new DvdBoot("install",0);
        setup.frame(1280,800,screen,4000);
        if(setup.step(5000,tap))throw new AssertionError("Setup keys");
        System.out.println("Delayed DVD, manual override and setup UI checks passed.");
        File root=Files.createTempDirectory("wp-tests").toFile();
        Engine e=new Engine(root,new File(args[0]));
        Files.copy(Paths.get("assets/map.txt"),e.file("map.txt").toPath());
        e.link();e.link();
        if(!Engine.reason(159).contains("system call"))throw new AssertionError("Missing signal details");
        Process failed=new ProcessBuilder("sh","-c","exit 127").start();failed.waitFor();
        if(!e.failure(failed,"TPM runtime").getMessage().contains("127")||e.file("engine.log").length()==0)throw new AssertionError("Silent exit");
        for(String line:Files.readAllLines(e.file("map.txt").toPath()))
            if(!e.file("lib/"+line.split(" ")[0]).isFile())throw new AssertionError(line);
        File f=e.file("windows.iso");
        try(RandomAccessFile r=new RandomAccessFile(f,"rw")){
            for(long length:new long[]{1,4*Engine.G,13*Engine.G}){
                r.setLength(length);
                try{Engine.validate(f);throw new AssertionError("Invalid media accepted");}
                catch(IOException expected){}
            }
            r.setLength(4*Engine.G);r.seek(32769);r.writeBytes("CD001");Engine.validate(f);
        }
        try{e.boot("start",()->{});throw new AssertionError("Started empty VM");}
        catch(IOException expected){if(!expected.getMessage().contains("Import"))throw expected;}
        if(e.file("machine/system.raw").exists())throw new AssertionError("Created disk on start");
        if(!e.nextMode().equals("install"))throw new AssertionError("ISO retry");
        e.file("machine").mkdirs();
        try(RandomAccessFile r=new RandomAccessFile(e.file("machine/system.raw"),"rw")){
            r.setLength(80*Engine.G);
            if(!e.nextMode().equals("install"))throw new AssertionError("Blank disk");
            r.seek(512);r.writeBytes("EFI PART");
            if(!e.nextMode().equals("start"))throw new AssertionError("Existing disk");
        }
        Files.walk(root.toPath()).sorted(java.util.Comparator.reverseOrder()).forEach(path->path.toFile().delete());
        System.out.println("Library mapping, media validation and missing disk checks passed.");
    }
}
