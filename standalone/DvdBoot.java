package io.meztking.winpocket;
import java.io.*;
import java.util.concurrent.TimeUnit;

// Bound to a single explicit installer launch. QEMU sends a timed key press even
// before the Android viewer connects. A reset ends this session permanently.
final class DvdBoot {
    static final String SPACE="{\"execute\":\"send-key\",\"arguments\":{\"keys\":[{\"type\":\"qcode\",\"data\":\"spc\"}],\"hold-time\":130}}";
    interface Tap {void space() throws IOException;}
    final long start;
    private boolean armed,video;
    private long last=-1,firstFrame=-1;
    int count;
    DvdBoot(String mode,long now){start=now;armed="install".equals(mode);}
    synchronized void cancel(){armed=false;}
    synchronized boolean active(){return armed;}
    synchronized void frame(int w,int h,int[] p,long now){
        if(!armed||w<800||h<480)return;
        // A bright setup UI or a large blue area means Windows has taken over.
        int filled=0;
        for(int y=0;y<h;y+=24)for(int x=0;x<w;x+=24)
            if((p[y*w+x]&255)>65)filled++;
        if(filled>w*h/(24*24*4)){cancel();return;}
        if(!video){video=true;firstFrame=now;}
    }
    synchronized boolean step(long now,Tap tap)throws IOException{
        if(!armed)return false;
        if(now-start>=120000||(video&&now-firstFrame>=65000)){cancel();return false;}
        if((video||now-start>=3000)&&(last<0||now-last>=550)){
            tap.space();last=now;count++;
        }
        return true;
    }
    static long now(){return TimeUnit.NANOSECONDS.toMillis(System.nanoTime());}
    static void command(OutputStream out,String msg)throws IOException{
        synchronized(out){out.write((msg+"\n").getBytes("US-ASCII"));out.flush();}
    }
    void run(OutputStream out)throws Exception{
        while(step(now(),()->command(out,SPACE)))Thread.sleep(600);
    }
}
