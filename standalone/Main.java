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
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    static Engine vm;
    final Updater updater=new Updater(this);
    void home(String status){
        disconnect();host.removeAllViews();
        if(vm==null)vm=new Engine(getFilesDir(),new File(getApplicationInfo().nativeLibraryDir));
        ScrollView scroll=new ScrollView(this);page=column();scroll.addView(page);host.addView(scroll);
        page.setPadding(dp(22),dp(22),dp(18),dp(32));
        label("ON DEVICE     /     ARM64     •     0.5.2",12,MINT);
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
            File disk=vm.file("machine/system.raw");
            long free=getFilesDir().getUsableSpace();
            int size=Engine.newDiskGiB(getFilesDir().getTotalSpace(),free);
            label(Build.MODEL+"  /  Android "+Build.VERSION.RELEASE,14,0xffbbcadb);
            if(disk.exists())label("Existing virtual disk • "+disk.length()/Engine.G+" GiB",15,MINT);
            else if(size==0)label(Engine.shortage(free)+(vm.file("windows.iso").exists()?"":" Allow extra room for the ISO."),15,0xffffbf86);
            else label((size==64?"Compact":"Standard")+" • "+size+" GiB virtual disk"+(vm.file("windows.iso").exists()?"":" • Size confirmed after import"),15,MINT);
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
            label("Use Microsoft’s x64 ISO. A new disk requires at least 70 GiB free after copying it. Update checks run on launch, at most once per day.",14,0xffbbcadb);
        }
        button(page,"USB desktop guide",false,()->link("https://github.com/MEZTKING/WinPocket/tree/main/desktop"));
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
        boolean fresh=!vm.file("machine/system.raw").exists();
        long replaced=vm.file("windows.iso").length();
        long known=-1;
        try(android.content.res.AssetFileDescriptor fd=getContentResolver().openAssetFileDescriptor(uri,"r")){
            if(fd!=null)known=fd.getLength();
        }catch(IOException ignored){}
        if(known>12*Engine.G||known>=0&&known<3*Engine.G)throw new IOException("Choose a complete Windows 11 x64 ISO (3–12 GiB).");
        long remaining=getFilesDir().getUsableSpace()-Math.max(known,0);
        if(fresh&&remaining+replaced<Engine.MIN_FREE)throw new IOException(Engine.shortage(remaining+replaced));
        if(remaining<2*Engine.G)throw new IOException("Not enough space to copy the ISO.");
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
            long after=getFilesDir().getUsableSpace()+replaced;
            if(fresh&&after<Engine.MIN_FREE)throw new IOException(Engine.shortage(after));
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
    final java.util.HashSet<Integer> held=new java.util.HashSet<>();
    int cursorX,cursorY,heldMask;
    public boolean dispatchKeyEvent(KeyEvent event){
        if(session!=null&&frame!=null&&hasWindowFocus()&&event.getAction()!=KeyEvent.ACTION_MULTIPLE){
            int symbol=DesktopInput.key(event.getKeyCode());
            if(symbol!=0){
                boolean down=event.getAction()==KeyEvent.ACTION_DOWN;
                if(down)held.add(symbol);else held.remove(symbol);
                if(event.getRepeatCount()==0)send(r->r.key(symbol,down));
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }
    void releaseInput(){
        Rfb r=session;
        if(r!=null&&!input.isShutdown()&&(!held.isEmpty()||heldMask!=0)){
            Integer[] keys=held.toArray(new Integer[0]);
            int mask=heldMask,x=cursorX,y=cursorY;
            input.execute(()->{
                try{
                    for(int k:keys)r.key(k,false);
                    if(mask!=0)r.pointer(x,y,0);
                }catch(IOException ignored){}
            });
        }
        held.clear();heldMask=0;
    }
    public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(!focus)releaseInput();
    }
    boolean pointer(ImageView display,MotionEvent e,boolean physical){
        if(display.getDrawable()==null)return false;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_HOVER_EXIT)return true;
        Matrix m=new Matrix();if(!display.getImageMatrix().invert(m))return false;
        float[] p={e.getX(),e.getY()};m.mapPoints(p);
        int w=display.getDrawable().getIntrinsicWidth(),h=display.getDrawable().getIntrinsicHeight();
        if(heldMask==0&&(p[0]<0||p[1]<0||p[0]>=w||p[1]>=h))return true;
        int x=cursorX=Math.max(0,Math.min(w-1,(int)p[0]));
        int y=cursorY=Math.max(0,Math.min(h-1,(int)p[1]));
        int mask=heldMask=(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP)?0:
            physical?DesktopInput.buttons(e.getButtonState()):1;
        int wheel=action==MotionEvent.ACTION_SCROLL?DesktopInput.scroll(e.getAxisValue(MotionEvent.AXIS_VSCROLL)):0;
        Rfb r=session;
        if(r==null||frame==null)return true;
        if(mask!=0||wheel!=0)vm.dvd.cancel();
        input.execute(()->{
            try{
                r.pointer(x,y,mask);
                for(int i=0;i<Math.abs(wheel);i++){
                    r.pointer(x,y,mask|(wheel>0?8:16));r.pointer(x,y,mask);
                }
            }catch(IOException ignored){}
        });
        return true;
    }
    Dialog drawer;
    boolean hideKeys;
    void closePanel(){
        if(drawer!=null){drawer.dismiss();drawer=null;}
    }
    void section(LinearLayout list,String text){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(15);t.setTextColor(MINT);
        t.setPadding(0,dp(14),0,dp(6));list.addView(t);
    }
    void option(LinearLayout list,String name,Runnable action){
        button(list,name,false,()->{closePanel();action.run();});
        list.getChildAt(list.getChildCount()-1).getLayoutParams().width=-1;
    }
    void androidPanel(String action){
        try{startActivity(new Intent(action));}catch(Exception e){toast("Unavailable on this phone");}
    }
    void powerDialog(String title,String message,String command){
        java.lang.Process current=vm.pc;
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("Cancel",null).setPositiveButton(title,(d,i)->{
                if(current==null||current!=vm.pc||!current.isAlive()){toast("PC already stopped");return;}
                vm.dvd.cancel();
                new Thread(()->{
                    try{
                        DvdBoot.command(current.getOutputStream(),"{\"execute\":\""+command+"\"}");
                        runOnUiThread(()->toast("Request sent to the virtual PC"));
                    }catch(IOException e){runOnUiThread(()->toast("Power request failed"));}
                }).start();
            }).show();
    }
    void panelRow(View row){
        closePanel();
        Dialog d=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        drawer=d;
        ScrollView scroll=new ScrollView(this);
        LinearLayout list=column();list.setPadding(dp(16),dp(32),dp(16),dp(36));list.setBackgroundColor(BG);
        scroll.addView(list);d.setContentView(scroll);
        button(list,"Back to desktop",true,this::closePanel);
        section(list,"VIRTUAL PC");
        option(list,"Windows Start",()->tap(0xffeb));
        option(list,"Ctrl + Alt + Delete",()->send(r->{
            int[] k={0xffe3,0xffe9,0xffff};for(int c:k)r.key(c,true);
            for(int i=2;i>=0;i--)r.key(k[i],false);
        }));
        option(list,"Disconnect display",()->home("Virtual PC still running. Tap Show desktop to return."));
        if(vm.test)option(list,"End firmware test",()->powerDialog("End test","Close the temporary test PC?","quit"));
        else option(list,"Shut down Windows",()->powerDialog("Request shutdown","Send the power button request to Windows? Save your work first. Windows Setup may ignore it. Wait for the PC to stop.","system_powerdown"));
        section(list,"DISPLAY");
        option(list,hideKeys?"Show keyboard toolbar":"Hide keyboard toolbar",()->{hideKeys=!hideKeys;row.setVisibility(hideKeys?View.GONE:View.VISIBLE);});
        option(list,"Type text",()->{vm.dvd.cancel();type();});
        option(list,"Landscape",()->setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE));
        option(list,"Follow phone rotation",()->setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED));
        section(list,"WinPocket brightness");
        SeekBar bright=new SeekBar(this);
        bright.setMax(95);
        float level=getWindow().getAttributes().screenBrightness;
        bright.setProgress(level<0?45:Math.round(level*100)-5);
        bright.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int v,boolean user){
                if(user){brightness(getWindow(),(v+5)/100f);brightness(d.getWindow(),(v+5)/100f);}
            }
        });
        list.addView(bright,new LinearLayout.LayoutParams(-1,dp(44)));
        option(list,"Use phone brightness",()->brightness(getWindow(),-1));
        section(list,"PHONE SETTINGS");
        option(list,"Wi-Fi",()->androidPanel(android.provider.Settings.Panel.ACTION_WIFI));
        option(list,"Sound and volume",()->androidPanel(android.provider.Settings.Panel.ACTION_VOLUME));
        option(list,"Bluetooth",()->androidPanel(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
        option(list,"USB debugging settings",()->androidPanel(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        section(list,"RECOVERY ONLY");
        option(list,"Force restart VM",()->powerDialog("Force restart","This is a hardware reset. Unsaved data may be lost and installation may break. Use only if the PC is frozen.","system_reset"));
        option(list,"Force power off VM",()->powerDialog("Force off","This immediately stops the VM and may corrupt the disk. Use only if normal shutdown failed.","quit"));
        Window w=d.getWindow();
        w.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        d.show();
        w.setLayout(Math.min(dp(325),getResources().getDisplayMetrics().widthPixels*9/10),-1);
        w.setDimAmount(.40f);
        d.setCanceledOnTouchOutside(true);
    }
    static void brightness(Window w,float b){
        WindowManager.LayoutParams lp=w.getAttributes();lp.screenBrightness=b;w.setAttributes(lp);
    }
    void viewer(String pass){
        host.removeAllViews();LinearLayout view=column();host.addView(view);
        ImageView display=new ImageView(this);display.setScaleType(ImageView.ScaleType.FIT_CENTER);
        display.setKeepScreenOn(true);
        FrameLayout surface=new FrameLayout(this);
        surface.addView(display,new FrameLayout.LayoutParams(-1,-1));
        view.addView(surface,new LinearLayout.LayoutParams(-1,0,1));
        HorizontalScrollView bar=new HorizontalScrollView(this);LinearLayout keys=new LinearLayout(this);
        bar.addView(keys);view.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        bar.setVisibility(hideKeys?View.GONE:View.VISIBLE);
        Button gear=new Button(this);
        gear.setText("☰");gear.setContentDescription("Desktop and phone controls");
        gear.setTextSize(21);gear.setTextColor(MINT);gear.setPadding(0,0,0,0);
        GradientDrawable edge=new GradientDrawable();edge.setColor(0xe01a2738);edge.setCornerRadius(dp(12));
        gear.setBackground(edge);
        FrameLayout.LayoutParams edgeParams=new FrameLayout.LayoutParams(dp(42),dp(48),Gravity.END|Gravity.CENTER_VERTICAL);
        gear.setOnClickListener(v->panelRow(bar));surface.addView(gear,edgeParams);
        button(keys,"Type",true,()->{vm.dvd.cancel();type();});
        String[] names={"Space","Enter","Esc","Tab","⌫","↑","↓","←","→","Win"};
        int[] codes={32,0xff0d,0xff1b,0xff09,0xff08,0xff52,0xff54,0xff51,0xff53,0xffeb};
        for(int i=0;i<codes.length;i++){int k=codes[i];button(keys,names[i],false,()->tap(k));}
        button(keys,"Ctrl Alt Del",false,()->send(r->{int[] chord={0xffe3,0xffe9,0xffff};for(int c:chord)r.key(c,true);for(int j=2;j>=0;j--)r.key(chord[j],false);}));
        button(keys,"Disconnect",false,()->home("Viewer closed. The VM may still be running."));
        display.setOnTouchListener((v,e)->pointer(display,e,e.isFromSource(InputDevice.SOURCE_MOUSE)));
        display.setOnHoverListener((v,e)->pointer(display,e,true));
        display.setOnGenericMotionListener((v,e)->{
            int action=e.getActionMasked();
            return (action==MotionEvent.ACTION_SCROLL||action==MotionEvent.ACTION_BUTTON_PRESS||
                    action==MotionEvent.ACTION_BUTTON_RELEASE)&&pointer(display,e,true);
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
    void disconnect(){closePanel();releaseInput();Rfb old=session;session=null;frame=null;if(old!=null)try{old.close();}catch(IOException ignored){}}
    public void onBackPressed(){if(session!=null)home("Disconnected. The VM is still running.");else super.onBackPressed();}
    protected void onDestroy(){disconnect();input.shutdownNow();super.onDestroy();}
}
