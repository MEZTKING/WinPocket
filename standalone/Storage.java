package io.meztking.winpocket;
import java.io.*;
import java.util.*;
import java.util.zip.CRC32;
import java.nio.*;
import java.nio.file.*;

final class Storage {
    static ByteBuffer buf(byte[] x){return ByteBuffer.wrap(x).order(ByteOrder.LITTLE_ENDIAN);}
    static int crc(byte[] x,int length){CRC32 c=new CRC32();c.update(x,0,length);return (int)c.getValue();}
    static byte[] read(RandomAccessFile r,long lba,int n)throws IOException{
        byte[] x=new byte[n];r.seek(lba*512);r.readFully(x);return x;
    }
    static void require(boolean valid)throws IOException{
        if(!valid)throw new IOException("Resize needs a standard, healthy Windows GPT disk. Original unchanged.");
    }
    static byte[] header(RandomAccessFile r,long here,long other,long end,long entries)throws IOException{
        byte[] x=read(r,here,512);ByteBuffer b=buf(x);
        int check=b.getInt(16);b.putInt(16,0);
        require(b.getLong(0)==0x5452415020494645L&&b.getInt(8)==65536&&b.getInt(12)==92&&check==crc(x,92)
            &&b.getLong(24)==here&&b.getLong(32)==other&&b.getLong(40)==34&&b.getLong(48)==end-33
            &&b.getLong(72)==entries&&b.getInt(80)==128&&b.getInt(84)==128);
        return x;
    }
    static void patch(byte[] x,long end,boolean primary){
        ByteBuffer b=buf(x);b.putLong(24,primary?1:end);b.putLong(32,primary?end:1);
        b.putLong(48,end-33);b.putLong(72,primary?2:end-32);b.putInt(16,0);b.putInt(16,crc(x,92));
    }
    static void layout(RandomAccessFile src,RandomAccessFile dst,long size)throws IOException{
        long last=src.length()/512-1,end=size/512-1;
        byte[] m=read(src,0,512),a=header(src,1,last,last,2),b=header(src,last,1,last,last-32);
        require(m[510]==85&&m[511]==(byte)170&&m[450]==(byte)238&&buf(m).getInt(454)==1
            &&m[466]==0&&m[482]==0&&m[498]==0);
        require(Arrays.equals(Arrays.copyOfRange(a,56,72),Arrays.copyOfRange(b,56,72)));
        byte[] table=read(src,2,16384);
        require(Arrays.equals(table,read(src,last-32,16384))&&crc(table,16384)==buf(a).getInt(88)
            &&buf(a).getInt(88)==buf(b).getInt(88));
        ByteBuffer t=buf(table);long high=0;
        for(int i=0;i<table.length;i+=128){
            if(t.getLong(i)==0&&t.getLong(i+8)==0)continue;
            long first=t.getLong(i+32),stop=t.getLong(i+40);
            require(first>=34&&first<=stop&&stop<=last-33);
            high=Math.max(high,stop);
        }
        require(high>0);
        if(high>end-33)throw new IOException("Partition in the way. Shrink the last volume in Windows Disk Management first. Never delete recovery partitions.");
        patch(a,end,true);patch(b,end,false);buf(m).putInt(458,(int)end);
        dst.seek(0);dst.write(m);dst.write(a);dst.write(table);
        dst.seek((end-32)*512);dst.write(table);dst.write(b);
    }
    static void rebuild(File disk,int gib,Archive.Progress progress)throws IOException{
        long size=gib*Engine.G,old=disk.length();
        require(Engine.validDisk(old,false)&&Engine.validDisk(size,false));
        File tmp=new File(disk.getParentFile(),"rebuild.tmp");
        Files.deleteIfExists(tmp.toPath());
        try{
            try(RandomAccessFile src=new RandomAccessFile(disk,"r");RandomAccessFile dst=new RandomAccessFile(tmp,"rw")){
                dst.setLength(size);
                boolean resize=size!=old;
                if(resize)layout(src,dst,size);
                long start=resize?34*512:0,finish=Math.min(size,old)-(resize?33*512:0);
                src.seek(start);
                byte[] block=new byte[65536],zero=new byte[65536];int prev=-1;
                for(long pos=start;pos<finish;pos+=block.length){
                    if((pos-start)%(64L<<20)==0){
                        int percent=(int)(pos*100/finish);if(prev!=percent){progress.update(percent);prev=percent;}
                        if(tmp.getUsableSpace()<3*Engine.G)throw new IOException("Insufficient temporary storage. Original unchanged.");
                    }
                    int len=(int)Math.min(block.length,finish-pos);
                    src.readFully(block,0,len);
                    if(len==block.length&&Arrays.equals(block,zero))continue;
                    dst.seek(pos);dst.write(block,0,len);
                }
                dst.getFD().sync();
            }
            progress.update(100);
            Files.move(tmp.toPath(),disk.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp.toPath());}
    }
}
