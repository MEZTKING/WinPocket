package io.meztking.winpocket;
import java.io.*;
import java.nio.file.*;
final class UpdateTest {
    public static void main(String[] args)throws Exception{
        String sha="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        UpdateInfo info=new UpdateInfo("8 0.4.1 3 "+sha);
        if(!info.accepts(7,8,"wp","wp","0.4.1",true)
            ||info.accepts(8,8,"wp","wp","0.4.1",true)
            ||info.accepts(9,8,"wp","wp","0.4.1",true)
            ||info.accepts(7,8,"wp","wp","0.4.1",false)
            ||info.accepts(7,8,"wp","other","0.4.1",true)
            ||info.accepts(7,9,"wp","wp","0.4.1",true)
            ||info.accepts(7,8,"wp","wp","0.4.2",true))throw new AssertionError();
        for(String bad:new String[]{"","8 ../../evil 3 "+sha,"8 0.4.1 999999999 "+sha,"8 0.4.1 3 x"})
            try{new UpdateInfo(bad);throw new AssertionError();}catch(IOException ok){}
        for(String value:new String[]{"ab","abc","axc","abcd"}){
            try{
                info.copy(new ByteArrayInputStream(value.getBytes("US-ASCII")),new ByteArrayOutputStream(),p->{});
                if(!value.equals("abc"))throw new AssertionError();
            }catch(IOException e){if(value.equals("abc"))throw e;}
        }
        if(args.length==2){
            UpdateInfo real=new UpdateInfo(new String(Files.readAllBytes(Paths.get(args[0])),"US-ASCII"));
            try(FileInputStream in=new FileInputStream(args[1])){real.copy(in,OutputStream.nullOutputStream(),p->{});}
            System.out.println("Verified actual APK "+real.name);
        }
        System.out.println("Update validation and refusal tests passed.");
    }
}
