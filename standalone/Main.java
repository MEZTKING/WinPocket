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
        if(b==null&&!vm.busy.get())updater.background();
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
    static Engine vm;
    final Updater updater=new Updater(this);
    void home(String status){
        disconnect();host.removeAllViews();
        if(vm==null)vm=new Engine(getFilesDir(),new File(getApplicationInfo().nativeLibraryDir));
        ScrollView scroll=new ScrollView(this);page=column();scroll.addView(page);host.addView(scroll);
        page.setPadding(dp(22),dp(22),dp(18),dp(32));
        label("ON DEVICE     /     ARM64     •     0.4.2",12,MINT);
        label("WinPocket Local",32,Color.WHITE);
        label(status.isEmpty()?vm.status:status,16,MINT);
        label("2 cores   /   4 GiB RAM   /   "+getFilesDir().getUsableSpace()/Engine.G+" GiB free",14,0xffbbcadb);
        if(vm.live()){
            button(page,"Show desktop",true,()->viewer(vm.password));
            button(page,vm.test?"End test":"Request shutdown",false,()->{
                try{vm.power();toast("Power request sent");}catch(IOException e){toast(e.toString());}
            });
        }else if(!vm.busy.get()){
            String action=vm.nextMode();
            boolean choose=action.equals("choose"),start=action.equals("start");
            label(start?"Your virtual disk has data. Booting from disk keeps it in place.":
                "WinPocket checks the emulator, boots your x64 ISO and sends the DVD key. On a new disk it also supplies partition settings to Windows Setup.",14,0xffbbcadb);
            button(page,choose?"Choose ISO and start setup":start?"Start Windows":"Continue setup",true,()->{
                if(choose)pick();else runPC(action,null);
            });
            label("Keep this screen open. Windows may ask for your language, edition, licence or account. Setup can take hours.",14,0xffbbcadb);
            label("Tools",18,Color.WHITE);
            button(page,"Check for updates",false,updater::check);
            if(!choose)button(page,"Choose another ISO",false,this::pick);
            if(vm.file("windows.iso").isFile()){
                if(start)button(page,"Boot saved DVD",false,()->runPC("install",null));
                button(page,"Boot DVD without automation",false,()->runPC("manual",null));
            }
            button(page,"Run firmware test",false,()->runPC("test",null));
            button(page,"Microsoft ISO download",false,()->link("https://www.microsoft.com/software-download/windows11"));
            label("Use Microsoft’s x64 ISO. Allow 90 GiB free after copying it. Update checks run on launch, at most once per day.",14,0xffbbcadb);
        }
        button(page,"Diagnostics",false,()->{
            String log;
            try(RandomAccessFile r=new RandomAccessFile(vm.file("engine.log"),"r")){
                int n=(int)Math.min(r.length(),2200);r.seek(r.length()-n);
                byte[] buf=new byte[n];r.readFully(buf);log=new String(buf,"UTF-8");
            }catch(Exception e){log="No emulator log yet.";}
            new AlertDialog.Builder(this).setTitle("Local diagnostics").setMessage(vm.status+"\n"+log).setPositiveButton("Close",null).show();
        });
        label("Experimental • Clearing this app’s data or uninstalling it deletes its virtual disk. Existing Termux disks are separate.",14,0xffffbf86);
        button(page,"Source and licences",false,()->link("https://github.com/MEZTKING/WinPocket"));
    }
    void pick(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i,11);
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==42)updater.resumeInstall();
        if(request==11&&result==RESULT_OK&&data!=null&&data.getData()!=null)runPC("install",data.getData());
    }
    void copyAsset(String name)throws IOException{
        File dst=vm.file(name);dst.getParentFile().mkdirs();
        try(InputStream in=getAssets().open(name);OutputStream out=new FileOutputStream(dst)){
            byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
    }
    void showStatus(String value){
        vm.status=value;
        runOnUiThread(()->{if(!isDestroyed()&&session==null)home("");});
    }
    void importMedia(Uri uri)throws IOException{
        File tmp=vm.file("import.part");tmp.delete();
        try{
            try(InputStream in=getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(tmp)){
                if(in==null)throw new IOException("Cannot read selection");
                long bytes=0,last=0;
                byte[] buf=new byte[1048576];int n;
                while((n=in.read(buf))!=-1){
                    bytes+=n;
                    if(bytes>12*Engine.G||tmp.getParentFile().getUsableSpace()<2*Engine.G)throw new IOException("ISO too large or storage full");
                    out.write(buf,0,n);
                    if(bytes-last>=128*1048576L){showStatus("Copying DVD • "+(bytes>>20)+" MiB");last=bytes;}
                }
                out.getFD().sync();
            }
            Engine.validate(tmp);
            if(!tmp.renameTo(vm.file("windows.iso")))throw new IOException("Could not save DVD");
        }finally{tmp.delete();}
    }
    void runPC(String mode,Uri uri){
        if(!vm.busy.compareAndSet(false,true))return;
        showStatus("Preparing local PC…");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(()->{
            try{
                if(uri!=null)importMedia(uri);
                copyAsset("map.txt");copyAsset("setup.img");
                for(String f:new String[]{"OVMF_CODE_4M.ms.fd","OVMF_VARS_4M.ms.fd","vgabios-stdvga.bin","efi-e1000e.rom","kvmvapic.bin","keymaps/en-us"})copyAsset("rom/"+f);
                vm.link();
                vm.boot(mode,()->runOnUiThread(()->{if(!isDestroyed()&&vm.live()&&session==null)viewer(vm.password);}));
            }catch(Exception e){vm.status=e.toString()+" • Open diagnostics";}
            finally{
                vm.busy.set(false);
                runOnUiThread(()->{if(!isDestroyed()){
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    home("");
                }});
            }
        }).start();
    }
    interface Send{void send(Rfb r)throws IOException;}
    void send(Send action){
        vm.dvd.cancel();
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
        button(keys,"Type",true,()->{vm.dvd.cancel();type();});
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
        DvdBoot dvd=vm.dvd;
        Rfb client=new Rfb(vm.port);session=client;toast(dvd.active()?"Automatic DVD boot • Touch to take over":"Opening local display");
        new Thread(()->{
            try(Rfb r=client){
                r.run(pass,(w,h,pixels)->{
                    dvd.frame(w,h,pixels,DvdBoot.now());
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
    public void onBackPressed(){if(session!=null)home("Disconnected. The VM is still running.");else super.onBackPressed();}
    protected void onDestroy(){disconnect();input.shutdownNow();super.onDestroy();}
}
