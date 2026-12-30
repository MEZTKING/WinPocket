package io.meztking.winpocket;
import java.io.*;
import java.util.*;
import java.net.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

final class Resolver {
    static String config(List<InetAddress> servers,boolean publicDns){
        if(publicDns)return "nameserver 1.1.1.1\n";
        StringBuilder s=new StringBuilder();
        for(InetAddress addr:servers){
            if(addr.isAnyLocalAddress()||addr.isLoopbackAddress()||addr.isMulticastAddress()||addr.isLinkLocalAddress())continue;
            if(addr instanceof Inet4Address)s.append("nameserver ").append(addr.getHostAddress()).append('\n');
        }
        return s.toString();
    }
    static void write(File dir,String data)throws IOException{
        File dest=new File(dir,"resolv.conf"),temp=new File(dir,"dns.tmp");
        byte[] bytes=data.getBytes(StandardCharsets.US_ASCII);
        if(dest.isFile()&&Arrays.equals(bytes,Files.readAllBytes(dest.toPath())))return;
        Files.write(temp.toPath(),bytes);
        Files.move(temp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
    interface Provider {String current();}
}
