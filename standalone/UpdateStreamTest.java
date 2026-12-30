package io.meztking.winpocket;
import java.io.*;
import java.util.*;
import java.nio.file.*;
final class UpdateStreamTest{
 public static void main(String[] args)throws Exception{
    byte[] data=Files.readAllBytes(Paths.get(args[0]));
    UpdateInfo info=new UpdateInfo(new String(Files.readAllBytes(Paths.get(args[1])),"US-ASCII"));
    for(int test=0;test<4;test++){
        int mode=test;
        try(UpdateStream stream=new UpdateStream(info.length,index->{
            int from=index*UpdateStream.PART;
            int n=Math.min(data.length-from,UpdateStream.PART);
            byte[] part=Arrays.copyOfRange(data,from,from+n+(index==2?(mode==1?-1:mode==2?1:0):0));
            if(index==2&&mode==3)part[0]^=1;
            return new ByteArrayInputStream(part);
        })){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            info.copy(stream,out,x->{});
            if(test!=0||!Arrays.equals(data,out.toByteArray()))throw new AssertionError();
        }catch(IOException e){if(test==0)throw e;}
    }
    System.out.println("Signed APK assembled byte-for-byte. Short, oversized and modified parts rejected.");
 }
}
