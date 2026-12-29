package io.meztking.winpocket;
import java.io.*;
import java.nio.file.*;
final class EngineTest {
    public static void main(String[] args)throws Exception{
        int w=1280,h=800;
        int[] p=new int[w*h];
        DvdBoot b=new DvdBoot("install",0);
        if(b.frame(w,h,p,1))throw new AssertionError("Blank screen");
        for(int y=372;y<428;y++)for(int x=544;x<736;x++)p[y*w+x]=x<700?0xffffffff:0xffff6000;
        for(String mode:new String[]{"test","start"})
            if(new DvdBoot(mode,0).frame(w,h,p,1))throw new AssertionError("Wrong launch mode");
        if(!b.frame(w,h,p,45000))throw new AssertionError("Delayed splash");
        int[] taps={0};
        for(long t=45000;t<=66000;t+=500)b.step(t,()->taps[0]++);
        if(taps[0]!=40||b.frame(w,h,p,67000))throw new AssertionError("Repeated on reboot");
        DvdBoot manual=new DvdBoot("install",0);
        manual.frame(w,h,p,1);manual.cancel();
        if(manual.step(2,()->{throw new AssertionError();})||manual.frame(w,h,p,3))throw new AssertionError("Manual override");
        if(new DvdBoot("install",0).frame(w,h,p,120001))throw new AssertionError("Late trigger");
        System.out.println("DVD mode, splash, deadline, cancellation and one-shot tests passed.");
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
        Files.walk(root.toPath()).sorted(java.util.Comparator.reverseOrder()).forEach(path->path.toFile().delete());
        System.out.println("Library mapping, media validation and missing disk checks passed.");
    }
}
