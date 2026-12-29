package io.meztking.winpocket;
import java.io.*;
import java.security.*;
import java.util.Locale;

final class UpdateInfo {
    static final String BASE="https://raw.githubusercontent.com/MEZTKING/WinPocket/main/";
    final int code;
    final String name,sha;
    final long length;
    UpdateInfo(String data)throws IOException{
        String[] parts=data.trim().split(" ");
        if(parts.length!=4||!parts[0].matches("[1-9][0-9]{0,8}")||
            !parts[1].matches("[0-9]{1,4}\\.[0-9]{1,4}\\.[0-9]{1,4}")||
            !parts[2].matches("[1-9][0-9]{0,8}")||!parts[3].matches("[0-9a-f]{64}"))
            throw new IOException("Invalid update details");
        code=Integer.parseInt(parts[0]);name=parts[1];length=Long.parseLong(parts[2]);sha=parts[3];
        if(length>100*1024*1024)throw new IOException("Update exceeds 100 MiB");
    }
    String url(){return BASE+"downloads/WinPocket-"+name+".apk";}
    interface Progress{void report(int percent);}
    void copy(InputStream src,OutputStream dest,Progress progress)throws Exception{
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        byte[] buf=new byte[65536];int n,last=-1;long total=0;
        while((n=src.read(buf))!=-1){
            total+=n;
            if(total>length)throw new IOException("Unexpected APK length");
            md.update(buf,0,n);dest.write(buf,0,n);
            int percent=(int)(total*100/length);
            if(last!=percent){last=percent;progress.report(percent);}
        }
        StringBuilder hex=new StringBuilder();
        for(byte b:md.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
        if(total!=length||!sha.equals(hex.toString()))throw new IOException("Incomplete or altered APK");
    }
    boolean accepts(long installed,long fetched,String app,String candidate,String version,boolean signer){
        return code>installed&&code==fetched&&app.equals(candidate)&&name.equals(version)&&signer;
    }
}
