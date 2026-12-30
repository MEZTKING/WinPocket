package io.meztking.winpocket;
import java.io.*;
import java.util.*;
import java.nio.file.*;
public class TransferTest {
    static void ok(boolean b){if(!b)throw new AssertionError();}
    static void bad(File dest,byte[] archive,char[] pw)throws Exception{
        try{Archive.restore(dest,new ByteArrayInputStream(archive),pw,x->{});throw new AssertionError();}
        catch(java.security.GeneralSecurityException|IOException expected){}
        ok(!new File(dest,"incoming").exists()&&new File(dest,"machine/keep").exists());
    }
    public static void main(String[] args)throws Exception{
        AutoProfile auto=AutoProfile.choose(8,11100,9000,500,false,false,0,false);
        ok(auto.manual(8,11100,9000,500,false,0,2,4096,true).cpus==6);
        for(int c=2;c<=16;c++)for(int m=0;m<20000;m+=128){
            AutoProfile p=auto.manual(c,11100,m,500,false,0,99,99999,false);
            ok(p.cpus<=AutoProfile.cpuLimit(c)&&p.ram<=7680&&p.ram>=4096&&p.ram%512==0);
            if(m<5120)ok(p.ram==4096&&p.cpus==2);
        }
        ok(auto.manual(8,11100,9000,500,false,3,7,7168,false).cpus==2);
        ok(auto.manual(8,11100,9000,500,false,0,5,7168,false).ram==7168);
        System.out.println("Manual and dedicated limits passed");
        File root=Files.createTempDirectory("wp-test").toFile();
        try{
            File src=new File(root,"src"),dest=new File(root,"dest"),disk=new File(src,"system.raw");
            new File(src,"tpm").mkdirs();new File(dest,"machine").mkdirs();new File(dest,"machine/keep").createNewFile();
            byte[] tpm=args.length>0?Files.readAllBytes(Paths.get(args[0])):new byte[4096];
            Files.write(new File(src,"tpm/tpm2-00.permall").toPath(),tpm);
            new File(src,"tpm/.lock").createNewFile();new File(src,"secret").createNewFile();
            byte[] vars=Files.readAllBytes(Paths.get("assets/rom/OVMF_VARS_4M.ms.fd"));
            Files.write(new File(src,"vars.fd").toPath(),vars);
            char[] pass="test-export-key".toCharArray();
            long size=Long.getLong("size",64L)*Engine.G;
            byte[] data=new byte[Archive.BLOCK];new Random(24).nextBytes(data);
            long[] offsets={0,5*Engine.G,size-data.length};
            try(RandomAccessFile r=new RandomAccessFile(disk,"rw")){
                r.setLength(size);for(long pos:offsets){r.seek(pos);r.write(data);}
            }
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            Archive.save(src,out,pass,x->{});
            byte[] bytes=out.toByteArray();ok(bytes.length<4*Archive.BLOCK);
            bad(dest,bytes,"bad password".toCharArray());
            bad(dest,Arrays.copyOf(bytes,bytes.length-5),pass);
            bad(dest,Arrays.copyOf(bytes,bytes.length+1),pass);
            bytes[1000000]^=1;bad(dest,bytes,pass);bytes[1000000]^=1;
            try{Archive.restore(dest,new ByteArrayInputStream(bytes),pass,x->{throw new IOException("cancelled");});throw new AssertionError();}catch(IOException expected){}
            ok(new File(dest,"machine/keep").exists());
            Archive.restore(dest,new ByteArrayInputStream(bytes),pass,x->{});
            ok(new File(dest,"previous/keep").exists()&&!new File(dest,"machine/secret").exists());
            ok(Arrays.equals(tpm,Files.readAllBytes(new File(dest,"machine/tpm/tpm2-00.permall").toPath())));
            ok(Arrays.equals(vars,Files.readAllBytes(new File(dest,"machine/vars.fd").toPath())));
            try(RandomAccessFile r=new RandomAccessFile(new File(dest,"machine/system.raw"),"r")){
                ok(r.length()==size);byte[] block=new byte[data.length];
                for(long pos:offsets){r.seek(pos);r.readFully(block);ok(Arrays.equals(block,data));}
                r.seek(4*Engine.G);ok(r.readLong()==0);
            }
            ok(new Engine(dest,root).nextMode().equals("start"));
            Archive.swap(dest);ok(new File(dest,"machine/keep").exists());Archive.swap(dest);ok(new File(dest,"previous/keep").exists());
            Archive.clear(new File(dest,"machine"));Archive.recover(dest);ok(new File(dest,"machine/keep").exists());
            System.out.println((size/Engine.G)+" GiB sparse restore, UEFI, TPM, bad password, corruption, truncation, trailing bytes, cancellation and rollback passed");
        }finally{Archive.clear(root);}
    }
}
