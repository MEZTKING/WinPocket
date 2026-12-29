package io.meztking.winpocket;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.util.Base64;
import java.io.*;
import java.util.concurrent.*;
import java.util.zip.GZIPOutputStream;

public class Main extends Activity {
    static final int MINT=0xff76e5ce, BG=0xff0c121c, TILE=0xff1a2738;
    final ExecutorService input=Executors.newSingleThreadExecutor();
    Rfb session;
    LinearLayout page;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    public void onCreate(Bundle b){
        super.onCreate(b);
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        setContentView(root);host=root;home("");
    }
    FrameLayout host;
    LinearLayout column(){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    void label(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,dp(9),0,dp(8));page.addView(t);
    }
    void button(LinearLayout parent,String name,boolean primary,Runnable action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(name);b.setTextSize(15);
        b.setTextColor(primary?BG:Color.WHITE);
        GradientDrawable bg=new GradientDrawable();bg.setColor(primary?MINT:TILE);bg.setCornerRadius(dp(13));
        b.setBackground(bg);b.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(parent==page?-1:-2,dp(50));
        lp.setMargins(0,dp(4),dp(4),dp(4));parent.addView(b,lp);
    }
    void link(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast(url);}}
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    Intent termux(){return getPackageManager().getLaunchIntentForPackage("com.termux");}
    void home(String status){
        disconnect();host.removeAllViews();
        ScrollView scroll=new ScrollView(this);page=column();scroll.addView(page);host.addView(scroll);
        page.setPadding(dp(22),dp(22),dp(18),dp(32));
        label("LOCAL PC     /     PREVIEW  0.2",12,MINT);
        label("WinPocket",36,Color.WHITE);
        if(!status.isEmpty())label(status,16,0xffffbf86);
        long free=new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes()>>30;
        label("x64   •   2 cores   •   4 GiB RAM    /    "+free+" GiB free on device",14,0xffbbcadb);
        label("First launch",21,Color.WHITE);
        label("Install Termux and open it once. Each launch button copies a command. Long press in Termux, paste and press Enter.",15,0xffbbcadb);
        button(page,"Get Termux",false,()->link("https://f-droid.org/packages/com.termux/"));
        button(page,"1    Prepare and test",true,()->command("setup"));
        label("Allow storage access. When the test starts, enter the eight characters from Termux below. A firmware or PXE screen is expected.",14,0xffbbcadb);
        button(page,"Connect to local display",true,this::connect);
        button(page,"Repeat 90-second test",false,()->command("test"));
        label("Windows 11",21,Color.WHITE);
        label("Save the Microsoft x64 ISO as Download/Win11.iso. Keep 90 GiB free after downloading. The first boot can be very slow. Connect and press Space at the DVD prompt.",15,0xffbbcadb);
        button(page,"Get Windows 11 from Microsoft",false,()->link("https://www.microsoft.com/software-download/windows11"));
        button(page,"2    Boot installation DVD",false,()->command("install"));
        button(page,"3    Start installed Windows",false,()->command("start"));
        label("Leave Termux running. Disconnecting only closes this viewer. Shut down from Windows before closing Termux. Removing Termux deletes the virtual PC.",14,0xffffbf86);
        button(page,"View source and troubleshooting",false,()->link("https://github.com/MEZTKING/WinPocket"));
    }
    void command(String mode){
        Intent i=termux();if(i==null){toast("Install and open Termux first.");return;}
        try{
            String cmd="bash ~/.winpocket/launch.sh "+mode;
            if(mode.equals("setup")){
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                try(InputStream in=getAssets().open("WinPocket.sh");GZIPOutputStream gzip=new GZIPOutputStream(bytes)){
                    byte[] data=new byte[4096];int n;while((n=in.read(data))!=-1)gzip.write(data,0,n);
                }
                String payload=Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP);
                cmd="(set -eo pipefail; umask 077; mkdir -p ~/.winpocket; cd ~/.winpocket; echo "+payload+" | base64 -d | gzip -d > launch.tmp; bash -n launch.tmp; mv launch.tmp launch.sh; bash launch.sh setup; bash launch.sh test)";
            }
            ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("WinPocket "+mode,cmd));
            toast("Paste in Termux and press Enter");startActivity(i);
        }catch(Exception e){toast(e.toString());}
    }
    void connect(){
        EditText code=new EditText(this);code.setHint("8 characters");code.setInputType(129);
        new AlertDialog.Builder(this).setTitle("Termux display password").setView(code).setPositiveButton("Connect",(d,id)->{
            String pass=code.getText().toString().trim();
            if(pass.matches("[A-Za-z0-9]{8}"))viewer(pass);else toast("Check the eight-character password");
        }).setNegativeButton("Cancel",null).show();
    }
    interface Send{void send(Rfb r)throws IOException;}
    void send(Send action){
        Rfb r=session;if(r==null||frame==null)return;
        input.execute(()->{try{action.send(r);}catch(IOException ignored){}});
    }
    void tap(int k){send(r->{r.key(k,true);r.key(k,false);});}
    void type(){
        EditText field=new EditText(this);field.setInputType(129);
        new AlertDialog.Builder(this).setTitle("Type into Windows • US keyboard").setView(field)
            .setPositiveButton("Send",(d,i)->{
                String s=field.getText().toString();
                if(!s.matches("[ -~]*")){toast("Use printable ASCII characters");return;}
                for(char c:s.toCharArray())tap(c);
            }).setNegativeButton("Cancel",null).show();
    }
    void viewer(String pass){
        host.removeAllViews();LinearLayout view=column();host.addView(view);
        ImageView display=new ImageView(this);display.setScaleType(ImageView.ScaleType.FIT_CENTER);
        display.setKeepScreenOn(true);view.addView(display,new LinearLayout.LayoutParams(-1,0,1));
        HorizontalScrollView bar=new HorizontalScrollView(this);LinearLayout keys=new LinearLayout(this);
        bar.addView(keys);view.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        button(keys,"Type",true,this::type);
        String[] names={"Space","Enter","Esc","Tab","⌫","↑","↓","←","→","Win"};
        int[] codes={32,0xff0d,0xff1b,0xff09,0xff08,0xff52,0xff54,0xff51,0xff53,0xffeb};
        for(int i=0;i<codes.length;i++){int k=codes[i];button(keys,names[i],false,()->tap(k));}
        button(keys,"Ctrl Alt Del",false,()->send(r->{int[] chord={0xffe3,0xffe9,0xffff};for(int c:chord)r.key(c,true);for(int j=2;j>=0;j--)r.key(chord[j],false);}));
        button(keys,"Disconnect",false,()->home("Viewer closed. The VM may still be running."));
        display.setOnTouchListener((v,e)->{
            if(display.getDrawable()==null)return true;
            Matrix m=new Matrix();if(!display.getImageMatrix().invert(m))return true;
            float[] p={e.getX(),e.getY()};m.mapPoints(p);
            int x=Math.max(0,Math.min(display.getDrawable().getIntrinsicWidth()-1,(int)p[0]));
            int y=Math.max(0,Math.min(display.getDrawable().getIntrinsicHeight()-1,(int)p[1]));
            int mask=e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL?0:1;
            send(r->r.pointer(x,y,mask));return true;
        });
        Rfb client=new Rfb();session=client;toast("Connecting to 127.0.0.1");
        new Thread(()->{
            try(Rfb r=client){
                r.run(pass,(w,h,pixels)->{
                    CountDownLatch done=new CountDownLatch(1);
                    runOnUiThread(()->{
                        try{
                            if(session!=client)return;
                            if(frame==null||frame.getWidth()!=w||frame.getHeight()!=h){
                                frame=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);frame.setDensity(Bitmap.DENSITY_NONE);
                                display.setImageBitmap(frame);
                            }
                            frame.setPixels(pixels,0,w,0,0,w,h);display.invalidate();
                        }finally{done.countDown();}
                    });
                    try{done.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}
                });
            }catch(Exception e){runOnUiThread(()->{if(session==client)home("Display closed. "+e.getClass().getSimpleName()+" • "+e.getMessage());});}
        }).start();
    }
    Bitmap frame;
    void disconnect(){Rfb old=session;session=null;frame=null;if(old!=null)try{old.close();}catch(IOException ignored){}}
    public void onBackPressed(){if(session!=null)home("Disconnected. Termux still controls the VM.");else super.onBackPressed();}
    protected void onDestroy(){disconnect();input.shutdownNow();super.onDestroy();}
}
