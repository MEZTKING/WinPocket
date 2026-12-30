package io.meztking.winpocket;
import java.io.*;
import java.util.*;
import java.nio.*;
import java.nio.file.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;

final class Archive {
    static final int BLOCK=1<<20, MAGIC=0x57505631;
    interface Progress {void update(int percent)throws IOException;}
    final int magic;
    final SecretKeySpec key;
    final Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
    long counter;
    Archive(char[] password,byte[] salt,int magic)throws Exception{
        this.magic=magic;
        PBEKeySpec spec=new PBEKeySpec(password,salt,600000,256);
        try{key=new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(),"AES");}
        finally{spec.clearPassword();}
    }
    // A fresh salt derives a per-archive key. Sequence numbers bind record order.
    byte[] crypt(int mode,byte[] bytes)throws Exception{
        cipher.init(mode,key,new GCMParameterSpec(128,ByteBuffer.allocate(12).putInt(magic).putLong(counter++).array()));
        return cipher.doFinal(bytes);
    }
    void write(DataOutputStream out,byte[] data)throws Exception{
        byte[] record=crypt(Cipher.ENCRYPT_MODE,data);
        out.writeInt(record.length);out.write(record);
    }
    byte[] read(DataInputStream in,int max)throws Exception{
        int n=in.readInt();check(n>=16&&n<=max+16);
        byte[] record=new byte[n];in.readFully(record);
        return crypt(Cipher.DECRYPT_MODE,record);
    }
    static void check(boolean ok)throws IOException{
        if(!ok)throw new IOException("Invalid or incomplete WinPocket backup");
    }
    static boolean tpmName(String name){return name.matches("tpm2-[0-9a-fA-F]{2}\\.(permall|volatilestate|savestate)");}
    static void save(File dir,OutputStream dest,char[] pass,Progress progress)throws Exception{save(dir,dest,pass,progress,false);}
    static void save(File dir,OutputStream dest,char[] pass,Progress progress,boolean linux)throws Exception{
        int magic=linux?0x57504c31:MAGIC;
        File disk=new File(dir,"system.raw"),vars=new File(dir,"vars.fd"),tpm=new File(dir,"tpm");
        check((linux||disk.length()>=64*Engine.G)&&Engine.validDisk(disk.length(),false)&&Engine.hasLayout(disk)&&vars.length()==540672);
        File[] files=tpm.listFiles();check(files!=null);
        ArrayList<File> states=new ArrayList<>();
        for(File f:files){
            if(f.getName().equals(".lock"))continue;
            if(!tpmName(f.getName())||!f.isFile()||f.length()>BLOCK)throw new IOException("Unsupported TPM state. Backup stopped.");
            states.add(f);
        }
        check(states.size()<=8&&new File(tpm,"tpm2-00.permall").length()>0);
        DataOutputStream out=new DataOutputStream(dest);
        byte[] salt=new byte[32];new SecureRandom().nextBytes(salt);
        Archive a=new Archive(pass,salt,magic);
        out.writeInt(magic);out.write(salt);
        a.write(out,ByteBuffer.allocate(12).putLong(disk.length()).putInt(states.size()).array());
        a.write(out,Files.readAllBytes(vars.toPath()));
        for(File f:states){
            a.write(out,f.getName().getBytes("US-ASCII"));a.write(out,Files.readAllBytes(f.toPath()));
        }
        byte[] page=new byte[BLOCK+4],empty=new byte[BLOCK+4];
        int pages=(int)(disk.length()/BLOCK);
        try(DataInputStream in=new DataInputStream(new FileInputStream(disk))){
            for(int i=0;i<pages;i++){
                if(i%128==0)progress.update(i*100/pages);
                in.readFully(page,4,BLOCK);
                if(Arrays.equals(page,empty))continue;
                ByteBuffer.wrap(page).putInt(i);a.write(out,page);ByteBuffer.wrap(page).putInt(0);
            }
        }
        a.write(out,new byte[0]);out.flush();
    }
    static void clear(File f)throws IOException{
        if(f.isDirectory()&&!Files.isSymbolicLink(f.toPath())){
            File[] files=f.listFiles();if(files==null)throw new IOException("Cannot inspect staging folder");
            for(File child:files)clear(child);
        }
        Files.deleteIfExists(f.toPath());
    }
    static void swap(File base)throws IOException{
        File old=new File(base,"previous"),live=new File(base,"machine"),temp=new File(base,"swap");
        check(old.isDirectory()&&live.isDirectory()&&!temp.exists());
        if(!live.renameTo(temp))throw new IOException("Cannot start switch");
        recover(base);
    }
    static void recover(File base)throws IOException{
        File old=new File(base,"previous"),live=new File(base,"machine");
        if(old.exists()&&!live.exists()&&!old.renameTo(live))throw new IOException("Cannot recover previous VM");
        File temp=new File(base,"swap");
        if(temp.exists()&&(old.exists()||!live.exists()||!temp.renameTo(old)))throw new IOException("Cannot finish VM switch");
    }
    static void restore(File base,InputStream source,char[] pass,Progress progress)throws Exception{restore(base,source,pass,progress,false);}
    static void restore(File base,InputStream source,char[] pass,Progress progress,boolean linux)throws Exception{
        int magic=linux?0x57504c31:MAGIC;
        recover(base);
        File live=new File(base,"machine"),stage=new File(base,"incoming"),old=new File(base,"previous");
        if(old.exists())throw new IOException("Previous VM still saved. Resolve it before another import.");
        clear(stage);
        DataInputStream in=new DataInputStream(source);
        if(in.readInt()!=magic)throw new IOException("Choose a "+(linux?"Linux":"Windows")+" backup or switch systems first.");
        byte[] salt=new byte[32];in.readFully(salt);
        Archive a=new Archive(pass,salt,magic);
        byte[] header=a.read(in,12);check(header.length==12);
        ByteBuffer b=ByteBuffer.wrap(header);
        long size=b.getLong();int count=b.getInt();
        check((linux||size>=64*Engine.G)&&Engine.validDisk(size,false)&&count>0&&count<=8);
        File tpm=new File(stage,"tpm"),disk=new File(stage,"system.raw");
        try{
            check(tpm.mkdirs());
            byte[] vars=a.read(in,540672);check(vars.length==540672);
            Files.write(new File(stage,"vars.fd").toPath(),vars);
            for(int i=0;i<count;i++){
                String name=new String(a.read(in,64),"US-ASCII");check(tpmName(name));
                Files.write(new File(tpm,name).toPath(),a.read(in,BLOCK),StandardOpenOption.CREATE_NEW);
            }
            check(new File(tpm,"tpm2-00.permall").length()>0);
            try(RandomAccessFile out=new RandomAccessFile(disk,"rw")){
                out.setLength(size);
                int last=-1,n=0;
                for(;;){
                    byte[] data=a.read(in,BLOCK+4);
                    if(data.length==0)break;
                    check(data.length==BLOCK+4);
                    int index=ByteBuffer.wrap(data).getInt();check(index>last&&index<size/BLOCK);
                    if(n++%64==0){
                        progress.update((int)(index*100L*BLOCK/size));
                        if(base.getUsableSpace()<3*Engine.G)throw new IOException("Free more space. Restore needs 3 GiB of headroom.");
                    }
                    out.seek((long)index*BLOCK);out.write(data,4,BLOCK);last=index;
                }
                check(in.read()==-1&&Engine.hasLayout(disk));out.getFD().sync();
            }
            progress.update(100);
            if(live.exists()&&!live.renameTo(old))throw new IOException("Could not preserve existing VM");
            if(!stage.renameTo(live)){recover(base);throw new IOException("Could not activate imported VM");}
        }finally{clear(stage);}
    }
}
