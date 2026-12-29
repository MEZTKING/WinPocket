package io.meztking.winpocket;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

// One instance per explicit DVD launch. A viewer reconnect cannot restart it.
final class DvdBoot {
    interface Tap { void space() throws IOException; }
    private final long start;
    private boolean armed, triggered;
    private int count;
    private long first, last;
    DvdBoot(String mode,long now){armed="install".equals(mode);start=now;}
    synchronized void cancel(){armed=false;}
    synchronized boolean frame(int w,int h,int[] pixels,long now){
        if(!armed||triggered)return false;
        if(now-start>=120000){cancel();return false;}
        if(w<640||h<480)return false;
        // The bundled OVMF splash has a centered white panel and orange lettering.
        int white=0,orange=0;
        for(int y=h/2-28;y<h/2+28;y+=2){
            for(int x=w/2-96;x<w/2+96;x+=2){
                int c=pixels[y*w+x]&0xffffff;
                if(c==0xffffff)white++;
                if((c>>16)>215&&((c>>8)&255)>45&&((c>>8)&255)<155&&(c&255)<70)orange++;
            }
        }
        if(white<850||orange<10)return false;
        triggered=true;first=now;
        return true;
    }
    synchronized boolean step(long now,Tap tap)throws IOException{
        if(!armed||!triggered)return false;
        if(now-first>=20000||count>=40){cancel();return false;}
        if(count==0||now-last>=450){
            last=now;count++;tap.space();
        }
        return true;
    }
    static long now(){return TimeUnit.NANOSECONDS.toMillis(System.nanoTime());}
    void run(Rfb r){
        try{
            while(step(now(),()->{r.key(32,true);r.key(32,false);}))Thread.sleep(500);
        }catch(IOException ignored){}
        catch(InterruptedException e){Thread.currentThread().interrupt();}
        finally{cancel();}
    }
}
