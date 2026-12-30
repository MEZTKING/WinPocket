package io.meztking.winpocket;
import java.io.*;
import java.util.*;
import java.nio.*;
import java.nio.file.*;
class MobileTest{
    static void ok(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        for(int[] resolution:new int[][]{{2400,1080,1280,800},{1080,2400,1024,768},{705,1536,1920,1080}}){
            for(int axis=0;axis<2;axis++){
                int view=resolution[axis],guest=resolution[axis+2];
                ok(Touch.scale(0,view,guest)==0&&Touch.scale(view/2f,view,guest)==guest/2f);
                ok(Touch.scale(view-0.1f,view,guest)<guest&&Touch.scale(view-0.1f,view,guest)>=guest-1);
            }
        }
        System.out.println("Portrait and landscape stretched pointer mapping passed");
        ok(Touch.key("F12")==0xffc9&&Touch.key("Esc")==0xff1b&&Touch.key("F1")==0xffbe);
        ok(Arrays.equals(Touch.chord(6,Touch.key("Del")),new int[]{0xffe3,0xffe9,0xffff}));
        ok(Touch.clamp(-2,20)==0&&Touch.clamp(90,20)==19);
        File root=Files.createTempDirectory("wp-storage").toFile();
        try{
            File f=new File(root,"system.raw");
            long last=80*Engine.G/512-1;
            byte[] m=new byte[512],h=new byte[512],t=new byte[16384];
            m[510]=85;m[511]=(byte)170;m[450]=(byte)238;
            Storage.buf(m).putInt(454,1).putInt(458,(int)last);
            Storage.buf(t).putLong(0,123).putLong(32,2048).putLong(40,70*Engine.G/512);
            Storage.buf(h).putLong(0,0x5452415020494645L).putInt(8,65536).putInt(12,92).putLong(40,34)
                .putInt(80,128).putInt(84,128).putInt(88,Storage.crc(t,t.length));
            try(RandomAccessFile r=new RandomAccessFile(f,"rw")){
                r.setLength(80*Engine.G);Storage.patch(h,last,true);r.write(m);r.write(h);r.write(t);
                Storage.patch(h,last,false);r.seek((last-32)*512);r.write(t);r.write(h);
                r.seek(67*Engine.G);r.writeLong(12345);
            }
            try{Storage.rebuild(f,64,x->{});throw new AssertionError();}catch(IOException e){ok(e.getMessage().contains("Partition"));}
            try{Storage.rebuild(f,80,x->{throw new IOException("cancelled");});throw new AssertionError();}catch(IOException expected){}
            ok(f.length()==80*Engine.G);
            for(int size:new int[]{72,88,88}){
                Storage.rebuild(f,size,x->{});
                ok(f.length()==size*Engine.G);
                try(RandomAccessFile r=new RandomAccessFile(f,"r")){
                    long end=f.length()/512-1;Storage.header(r,1,end,end,2);Storage.header(r,end,1,end,end-32);
                    ok(Arrays.equals(t,Storage.read(r,end-32,16384)));r.seek(67*Engine.G);ok(r.readLong()==12345);
                }
                System.out.println("Verified "+size+" GiB, GPT and payload");
            }
            try(RandomAccessFile r=new RandomAccessFile(f,"rw")){r.seek(512);r.write(0);}
            try{Storage.rebuild(f,96,x->{});throw new AssertionError();}catch(IOException expected){}
            ok(f.length()==88*Engine.G);
            System.out.println("Invalid GPT and unsafe shrink rejected, key mappings and pointer bounds passed");
        }finally{Archive.clear(root);}
    }
}
