package io.meztking.winpocket;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.io.*;
class ResolverTest {
 public static void main(String[] args)throws Exception{
    List<InetAddress> dns=new ArrayList<>();
    for(String ip:new String[]{"::1","127.0.0.1","2001:db8::1","192.0.2.53","10.1.2.3"})dns.add(InetAddress.getByName(ip));
    String auto=Resolver.config(dns,false),manual=Resolver.config(dns,true);
    if(!auto.equals("nameserver 192.0.2.53\nnameserver 10.1.2.3\n")||!manual.equals("nameserver 1.1.1.1\n"))throw new AssertionError();
    File root=Files.createTempDirectory("dns").toFile();
    try{
        for(String text:new String[]{auto,manual,manual,Resolver.config(Collections.emptyList(),false),auto}){
            Resolver.write(root,text);
            if(!new String(Files.readAllBytes(new File(root,"resolv.conf").toPath()),"US-ASCII").equals(text))throw new AssertionError();
        }
    }finally{Archive.clear(root);}
    System.out.println("Resolver selection, empty network, switching and fallback passed.");
 }
}
