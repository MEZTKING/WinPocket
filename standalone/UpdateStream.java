package io.meztking.winpocket;
import java.io.*;

// One authenticated package, delivered as fixed-size repository files.
final class UpdateStream extends InputStream {
    static final int PART=4*1024*1024;
    interface Source {InputStream open(int index)throws IOException;}
    final long length;
    final Source source;
    long read;
    InputStream current;
    boolean closed;
    UpdateStream(long length,Source source){this.length=length;this.source=source;}
    public int read()throws IOException{byte[] b=new byte[1];return read(b,0,1)<0?-1:b[0]&255;}
    public int read(byte[] b,int off,int len)throws IOException{
        if(closed)throw new IOException("Stream closed");
        if(len==0)return 0;
        if(read==length)return -1;
        if(current==null)current=source.open((int)(read/PART));
        int size=(int)Math.min(Math.min(length-read,PART-read%PART),len);
        int n=current.read(b,off,size);
        if(n<0)throw new EOFException("Incomplete update part "+(read/PART+1));
        read+=n;
        if(read%PART==0||read==length){
            if(current.read()!=-1)throw new IOException("Oversized update part");
            current.close();current=null;
        }
        return n;
    }
    public void close()throws IOException{closed=true;if(current!=null)current.close();}
}
