package io.meztking.winpocket;

final class AutoProfile {
    final int cpus, ram;
    final String reason, host;
    AutoProfile(int c,int m,String r,String h){cpus=c;ram=m;reason=r;host=h;}
    static AutoProfile choose(int cores,long total,long available,long threshold,
                              boolean low,boolean saver,int heat,boolean fixed){
        // MiB. Keep space for Android and QEMU outside guest RAM.
        long budget=Math.min(total*55/100,available-Math.max(1536,threshold+768));
        int memory=(int)Math.max(4096,Math.min(8192,budget/512*512));
        int count=Math.min(4,Math.max(2,cores/2));
        if(memory<6144)count=Math.min(3,count);
        String reason="Automatic";
        if(fixed || low || saver || heat>=2 || memory==4096){
            count=2;memory=4096;
            reason=low||budget<4096?"Low memory • close unused apps before starting":
                heat>=2?"Phone warm • reduced load":saver?"Battery saver":fixed?"Compatibility":"Automatic";
        }
        return new AutoProfile(count,memory,reason,cores+" CPUs, "+total+" MiB total, "+available+
            " MiB available, threshold "+threshold+", low="+low+", saver="+saver+", thermal="+heat+", fixed="+fixed);
    }
    static int cpuLimit(int cores){return Math.max(2,Math.min(8,cores-1));}
    static int ramLimit(long total){return (int)Math.max(4096,Math.min(8192,(total-3072)/512*512));}
    AutoProfile manual(int cores,long total,long available,long threshold,boolean low,int heat,int c,int m,boolean dedicated){
        int limit=ramLimit(total);
        int requested=dedicated?limit:Math.min(limit,Math.max(4096,m/512*512));
        int maxCpu=cpuLimit(cores);
        int cpu=dedicated?Math.min(maxCpu,6):Math.min(maxCpu,Math.max(2,c));
        long budget=available-Math.max(1024,threshold+512);
        int actual=(int)Math.max(4096,Math.min(requested,budget/512*512));
        String note=dedicated?"Dedicated":"Custom";
        if(actual<requested)note+=" • limited by available RAM";
        if(heat>=3||low||budget<4096){
            cpu=2;actual=4096;note=heat>=3?"Hot • let the phone cool":"Low memory • close unused apps";
        }
        return new AutoProfile(cpu,actual,note,host+", requested="+c+"/"+m+", dedicated="+dedicated);
    }
    String smp(){return cpus+",sockets=1,cores="+cpus+",threads=1";}
    String summary(){return cpus+" vCPUs  /  "+ram+" MiB RAM  •  "+reason;}
}
