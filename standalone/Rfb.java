package io.meztking.winpocket;

import java.io.*;
import java.net.*;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

// Loopback only. QEMU RFB 3.8, VNC challenge response, raw pixels and DesktopSize.
final class Rfb implements Closeable {
    interface Screen { void frame(int w,int h,int[] argb); }
    private final int port; Rfb(){this(5907);} Rfb(int port){this.port=port;}
    private final Socket socket=new Socket();
    private DataInputStream in;
    private DataOutputStream out;
    private int w,h;
    private int[] pixels;
    private void resize(int width,int height)throws IOException {
        if(width<1||height<1||width>4096||height>4096||width*height>8500000)
            throw new IOException("Unsupported resolution");
        w=width; h=height; pixels=new int[w*h];
    }
    private void discard(int n)throws IOException {
        if(n<0||n>1048576)throw new IOException("Unexpected server message");
        in.readFully(new byte[n]);
    }
    void run(String password,Screen screen)throws Exception {
        socket.connect(new InetSocketAddress("127.0.0.1",port),4000);
        socket.setSoTimeout(10000);
        socket.setTcpNoDelay(true);
        in=new DataInputStream(new BufferedInputStream(socket.getInputStream(),65536));
        out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        byte[] version=new byte[12]; in.readFully(version);
        if(!"RFB 003.008\n".equals(new String(version,StandardCharsets.US_ASCII)))
            throw new IOException("Expected QEMU RFB 3.8");
        out.write(version);out.flush();
        boolean ok=false;
        for(int i=in.readUnsignedByte();i>0;i--)if(in.readUnsignedByte()==2)ok=true;
        if(!ok)throw new IOException("VNC authentication unavailable");
        out.writeByte(2);out.flush();
        byte[] challenge=new byte[16];in.readFully(challenge);
        byte[] key=password.getBytes(StandardCharsets.US_ASCII);
        if(key.length!=8)throw new IOException("Enter eight characters");
        for(int i=0;i<8;i++)key[i]=(byte)(Integer.reverse(key[i]&255)>>>24);
        Cipher des=Cipher.getInstance("DES/ECB/NoPadding");
        des.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"DES"));
        out.write(des.doFinal(challenge));out.flush();
        if(in.readInt()!=0)throw new IOException("Check the current local session");
        out.writeByte(1);out.flush();
        resize(in.readUnsignedShort(),in.readUnsignedShort());
        discard(16);discard(in.readInt());
        out.writeInt(0);
        out.write(new byte[]{32,24,0,1,0,-1,0,-1,0,-1,16,8,0,0,0,0});
        out.writeInt(0x02000002);out.writeInt(0);out.writeInt(-223);
        request(false);
        socket.setSoTimeout(0);
        while(true){
            int type=in.readUnsignedByte();
            if(type==2)continue;
            if(type==3){discard(3);discard(in.readInt());continue;}
            if(type!=0)throw new IOException("Unsupported update");
            discard(1);int count=in.readUnsignedShort();boolean full=false;
            for(int i=0;i<count;i++){
                int x=in.readUnsignedShort(),y=in.readUnsignedShort();
                int a=in.readUnsignedShort(),b=in.readUnsignedShort(),encoding=in.readInt();
                if(encoding==-223){resize(a,b);full=true;continue;}
                if(encoding!=0||x+a>w||y+b>h)throw new IOException("Invalid rectangle");
                byte[] row=new byte[a*4];
                for(int j=0;j<b;j++){
                    in.readFully(row);
                    for(int k=0;k<a;k++){
                        int p=k*4;
                        pixels[(y+j)*w+x+k]=0xff000000|((row[p+2]&255)<<16)|((row[p+1]&255)<<8)|(row[p]&255);
                    }
                }
            }
            screen.frame(w,h,pixels);
            request(!full);
        }
    }
    private synchronized void request(boolean incremental)throws IOException{
        out.writeByte(3);out.writeBoolean(incremental);out.writeInt(0);
        out.writeShort(w);out.writeShort(h);out.flush();
    }
    synchronized void pointer(int x,int y,int buttons)throws IOException{
        out.writeByte(5);out.writeByte(buttons);out.writeShort(x);out.writeShort(y);out.flush();
    }
    synchronized void key(int code,boolean down)throws IOException{
        out.writeByte(4);out.writeBoolean(down);out.writeShort(0);out.writeInt(code);out.flush();
    }
    public void close()throws IOException{socket.close();}
}
