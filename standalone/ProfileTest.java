package io.meztking.winpocket;
class ProfileTest {
    public static void main(String[] args){
        int n=0;
        for(int cores:new int[]{2,4,6,8,12})
        for(int total:new int[]{3700,7550,11100,15100,23000})
        for(int free=0;free<=total;free+=128)
        for(int flag=0;flag<16;flag++){
            AutoProfile p=AutoProfile.choose(cores,total,free,1024,(flag&1)!=0,(flag&2)!=0,flag&4,(flag&8)!=0);
            if(p.cpus<2||p.cpus>4||p.cpus>cores||p.ram<4096||p.ram>8192||p.ram%512!=0||
               (p.ram>4096&&(p.ram>total*55/100||p.ram>free-1792))||
               (flag!=0&&(p.ram!=4096||p.cpus!=2)))throw new AssertionError(p.host);
            n++;
        }
        for(int[] a:new int[][]{{7550,5200,2,4096},{11100,7600,3,5632},{15100,11000,4,8192}}){
            AutoProfile p=AutoProfile.choose(8,a[0],a[1],650,false,false,0,false);
            if(p.cpus!=a[2]||p.ram!=a[3]||!p.smp().equals(a[2]+",sockets=1,cores="+a[2]+",threads=1"))throw new AssertionError();
            System.out.println(p.summary());
        }
        System.out.println(n+" profile combinations passed");
    }
}
