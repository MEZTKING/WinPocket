package io.meztking.winpocket;
import java.io.*;
import java.nio.file.*;
final class EngineTest {
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("wp-tests").toFile();
        Engine e=new Engine(root,new File(args[0]));
        Files.copy(Paths.get("assets/map.txt"),e.file("map.txt").toPath());
        e.link();e.link();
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
        Files.walk(root.toPath()).sorted(java.util.Comparator.reverseOrder()).forEach(p->p.toFile().delete());
        System.out.println("Library mapping, media validation and missing disk checks passed.");
    }
}
