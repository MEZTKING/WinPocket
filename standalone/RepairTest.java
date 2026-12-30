package io.meztking.winpocket;
import java.nio.file.*;
import java.util.*;
import java.io.*;
public class RepairTest {
    static void check(boolean v){if(!v)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Path d=Paths.get(args[0]),seed=d.resolve("seed.img"),disk=d.resolve("system.raw"),login=d.resolve("login.txt");
        String password=Provision.password();
        Files.write(login,password.getBytes("US-ASCII"));
        Files.write(disk,new byte[]{1,2,3});
        try{Provision.repair(d.toFile());throw new AssertionError();}catch(IOException expected){}
        Files.write(seed,Provision.seed(password));
        Files.write(d.resolve("fresh.img"),Provision.volume(Provision.ubuntuConfig(password)));
        Provision.repair(d.toFile());
        check(Arrays.equals(Files.readAllBytes(disk),new byte[]{1,2,3}));
        check(Arrays.equals(Files.readAllBytes(login),password.getBytes("US-ASCII")));
        byte[] first=Files.readAllBytes(seed);
        check(!new String(first,"US-ASCII").contains(password));
        Provision.repair(d.toFile());
        check(!Arrays.equals(first,Files.readAllBytes(seed)));
        System.out.println("Repair retains disk and password, renews instance ID and excludes credentials.");
    }
}
