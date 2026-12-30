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
            if(fullscreen){v.setPadding(0,0,0,0);return i;}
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
    boolean fixed(){return getSharedPreferences(vm.distro!=null?vm.distro.id:vm.linux?"linux_resources":"resources",0).getBoolean("fixed",false);}
    AutoProfile detect(){
        int cores=Runtime.getRuntime().availableProcessors();
        try{
            ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();
            getSystemService(ActivityManager.class).getMemoryInfo(m);
            PowerManager power=getSystemService(PowerManager.class);
            AutoProfile auto=AutoProfile.choose(cores,m.totalMem>>20,m.availMem>>20,m.threshold>>20,
                m.lowMemory,power.isPowerSaveMode(),power.getCurrentThermalStatus(),mode()==3);
            if(mode()==1||mode()==2)return auto.manual(cores,m.totalMem>>20,m.availMem>>20,m.threshold>>20,m.lowMemory,
                power.getCurrentThermalStatus(),prefs().getInt("cpu",4),prefs().getInt("ram",6144),mode()==1);
            return auto;
        }catch(RuntimeException e){
            return new AutoProfile(2,4096,"Compatibility • device readings unavailable",e.toString());
        }
    }
    void catalog(){
        String[] options={"Debian 13 • Xfce","Ubuntu 24.04 LTS • Xfce","Other Linux • bring your own ISO"};
        new AlertDialog.Builder(this).setTitle("Choose Linux").setItems(options,(dialog,i)->{
            if(vm.busy.get())return;
            Provision p=i==0?Provision.DEBIAN:i==1?Provision.UBUNTU:null;
            getSharedPreferences("system",0).edit().putString("choice",p==null?"":p.id).apply();
            selectSystem(true);home("");
        }).show();
    }
    void login(){
        try{
            String password=new String(java.nio.file.Files.readAllBytes(vm.file("machine/login.txt").toPath()),"US-ASCII");
            AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle("Initial login • "+vm.os)
                .setMessage("Username   pocket\nPassword   "+password+"\n\nWait for the graphical login screen. After logging in, change this temporary password with passwd in Terminal.")
                .setPositiveButton("Close",null);
            if(session!=null)b.setNeutralButton("Type password",(d,w)->{
                for(char ch:password.toCharArray())tap(ch);
            });
            AlertDialog dialog=b.create();
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            dialog.show();
        }catch(IOException e){toast("Use the existing account on this disk.");}
    }
    void automatic(boolean start,int size){
        label("Xfce desktop   /   x86-64",16,MINT);
        if(start){
            button(page,"Start "+vm.os,true,()->runPC("start",null));
            if(vm.distro==Provision.UBUNTU){
                if(vm.file("machine/seed.img").isFile()&&vm.file("machine/login.txt").isFile())
                    button(page,"Repair & open Ubuntu desktop",false,()->new AlertDialog.Builder(this)
                        .setTitle("Repair Ubuntu and sign in automatically?")
                        .setMessage("Use this after Ubuntu has reached a text login. Keeps the disk and password. Re-runs cloud-init, checks DNS and installs Xfce over Wi-Fi or mobile data. If network DNS fails, Ubuntu tries Cloudflare (1.1.1.1). Anyone who can open this VM can use the pocket desktop. Save your work before starting.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Repair & start",(d,w)->runPC("repair",null)).show());
                label("Keep Wi-Fi connected. During desktop setup you can ignore the text login. Setup can take hours. If your older installation stays at a console, shut it down and use Repair.",14,0xffbbcadb);
                return;
            }
            label("First boot installs Xfce over the internet. A text console can appear while packages install. Wait for the graphical login screen. Open ☰ for the initial login.",14,0xffbbcadb);
        }else{
            label("Download a verified system image, prepare a separate disk, then install Xfce on first boot. Keep WinPocket open and stay connected to Wi-Fi. Setup can take hours.",15,0xffbbcadb);
            button(page,"Download and install "+vm.os,true,()->{
                if(size==0||vm.base.getUsableSpace()<(size+6)*Engine.G){toast("Free "+(Math.max(16,size)+6)+" GiB or choose a smaller disk.");return;}
                new AlertDialog.Builder(this).setTitle("Install "+vm.os+"?")
                    .setMessage("Creates a "+size+" GiB disk. The system image and packages may use several GB of data. WinPocket saves a generated initial password privately on this phone. Other systems stay separate."+(vm.distro==Provision.UBUNTU?" Ubuntu tries Cloudflare DNS if network DNS fails. Automatic sign-in gives anyone who opens this VM access to the pocket desktop.":""))
                    .setNegativeButton("Cancel",null).setPositiveButton("Install",(d,w)->runPC("provision",null)).show();
            });
        }
    }
    void selectSystem(boolean linux){
        if(vm!=null&&vm.busy.get())return;
        vm=new Engine(getFilesDir(),new File(getApplicationInfo().nativeLibraryDir),linux,linux?Provision.byId(getSharedPreferences("system",0).getString("choice","")):null);
        getSharedPreferences("system",0).edit().putBoolean("linux",linux).apply();
    }
    void home(String status){
        disconnect();host.removeAllViews();
        if(vm==null)selectSystem(getSharedPreferences("system",0).getBoolean("linux",false));
        ScrollView scroll=new ScrollView(this);page=column();scroll.addView(page);host.addView(scroll);
        page.setPadding(dp(22),dp(22),dp(18),dp(32));
        label("ON DEVICE     /     ARM64     •     0.12.0",12,MINT);
        label(vm.os,32,Color.WHITE);
        if(!vm.busy.get())button(page,vm.linux?"Switch to Windows":"Switch to Linux",false,()->{
            selectSystem(!vm.linux);home("");
        });
        if(!vm.busy.get()&&vm.linux)button(page,"Choose Linux distro",false,this::catalog);
        if(vm.distro!=null&&vm.file("machine/login.txt").isFile())button(page,"Initial Linux login",false,this::login);
        if(!vm.base.isDirectory()&&!vm.base.mkdirs()){label("Cannot open VM folder",16,MINT);return;}
        label(status.isEmpty()?vm.status:status,16,MINT);
        AutoProfile info=vm.live()?vm.profile:detect();
        label((vm.live()?"Running":"Next boot estimate")+" • "+info.summary(),15,MINT);
        label("Storage • "+getFilesDir().getUsableSpace()/Engine.G+" GiB free",14,0xffbbcadb);
        if(vm.live()){
            button(page,"Show desktop",true,()->viewer(vm.password));
            button(page,vm.test?"End test":"Request shutdown",false,()->{
                try{vm.power();toast("Power request sent");}catch(IOException e){toast(e.toString());}
            });
        }else if(!vm.busy.get()){
            try{if(vm.distro!=null)Archive.clear(vm.file("provisioning"));Archive.recover(vm.base);Archive.clear(vm.file("incoming"));java.nio.file.Files.deleteIfExists(vm.file("machine/rebuild.tmp").toPath());}
            catch(IOException e){label(e.toString(),15,MINT);return;}
            String action=vm.nextMode();
            File disk=vm.file("machine/system.raw");
            long free=getFilesDir().getUsableSpace();
            int size=requested()>0?requested():vm.defaultSize(free);
            label(Build.MODEL+"  /  Android "+Build.VERSION.RELEASE,14,0xffbbcadb);
            if(disk.exists())label("Existing virtual disk • "+disk.length()/Engine.G+" GiB",15,MINT);
            else if(vm.distro!=null)label(size==0?"Free at least 22 GiB to install.":size+" GiB separate virtual disk",15,MINT);
            else if(size==0)label(vm.needSpace(free)+(vm.file(vm.media).exists()?"":" Allow extra room for the ISO."),15,0xffffbf86);
            else label((size==64?"Compact":"Standard")+" • "+size+" GiB virtual disk"+(vm.file(vm.media).exists()?"":" • Size confirmed after import"),15,MINT);
            boolean choose=action.equals("choose"),start=action.equals("start");
            if(vm.distro!=null)automatic(start,size);
            else{
            label(vm.linux?(start?"Boot your installed system or try a live ISO separately.":"Use a 64-bit x86 UEFI ISO. Live mode has no hard disk. Install mode attaches only the Linux disk."):start?"Your virtual disk has data. Booting from disk keeps it in place.":
                "WinPocket checks the emulator, boots your x64 ISO and sends the DVD key. On a new disk it also supplies partition settings to Windows Setup.",14,0xffbbcadb);
            if(vm.linux){
                button(page,choose?"Try a live ISO":"Try saved ISO • no disk",!start,()->{
                    if(choose)pickLive();else runPC("live",null);
                });
                if(!choose)button(page,"Choose another live ISO",false,this::pickLive);
            }
            button(page,vm.linux?(choose?"Choose ISO and install Linux":start?"Start Linux":"Boot installer with Linux disk"):choose?"Choose ISO and start setup":start?"Start Windows":"Continue setup",true,()->{
                if(choose)pick();else runPC(action,null);
            });
            label(vm.linux?"Live changes disappear at shutdown. To keep files, boot the installer with the Linux disk and finish installation. After shutdown, select Start Linux.":"Keep this screen open. Windows may ask for your language, edition, licence or account. Setup can take hours.",14,0xffbbcadb);
            }
            label("Tools",18,Color.WHITE);
            button(page,dnsConfig().isEmpty()?"Guest DNS • no IPv4 server":"Guest DNS",false,this::dnsOptions);
            button(page,"CPU and RAM",false,this::settings);
            button(page,"Virtual storage • resize or compact",false,this::storage);
            if((start||vm.linux)&&vm.file(vm.media).isFile())button(page,"Remove saved installer",false,()->new AlertDialog.Builder(this)
                .setTitle("Remove WinPocket’s ISO copy?").setMessage("Your virtual disk and original download stay in place.")
                .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->home(vm.file(vm.media).delete()?"Installer copy removed":"Cannot remove installer")).show());
            label("Transfer "+vm.os,18,Color.WHITE);
            label("Shut down inside the VM before exporting. Use a private drive with space for the backup. A complete installation needs no ISO.",14,0xffbbcadb);
            if(start)button(page,"Export VM",false,()->pickBackup(true));
            if(vm.file("previous").exists()){
                label("Previous VM retained. Verify the imported desktop before removing the old copy.",14,0xffffbf86);
                button(page,"Switch to previous VM",false,()->{
                    try{Archive.swap(vm.base);home("Switched virtual machines");}catch(IOException e){home(e.toString());}
                });
                button(page,"Remove previous VM",false,()->new AlertDialog.Builder(this).setTitle("Delete previous VM permanently?")
                    .setMessage("Deletes the inactive disk and its TPM. This cannot be undone. Your active VM stays in place.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Delete previous",(d,w)->{
                        try{Archive.clear(vm.file("previous"));home("Previous VM removed");}catch(IOException e){home(e.toString());}
                    }).show());
            }else button(page,"Import VM",false,()->pickBackup(false));
            button(page,"Check for updates",false,updater::check);
            if(vm.distro==null&&!choose)button(page,"Choose another ISO",false,this::pick);
            if(vm.file(vm.media).isFile()){
                if(start)button(page,vm.linux?"Boot installer with Linux disk":"Boot saved DVD",false,()->runPC("install",null));
                if(!vm.linux)button(page,"Boot DVD without automation",false,()->runPC("manual",null));
            }
            button(page,"Run firmware test",false,()->runPC("test",null));
            if(vm.linux&&vm.distro==null){
                button(page,"Debian Live download",false,()->link("https://www.debian.org/CD/live/"));
                label("Suggested image • Debian Live Xfce amd64. Use x86-64, even on an ARM phone. Secure Boot is off for Linux. Only boot trusted images.",14,0xffbbcadb);
            }else if(!vm.linux){
            button(page,"Microsoft ISO download",false,()->link("https://www.microsoft.com/software-download/windows11"));
            label("Use Microsoft’s x64 ISO. A new disk requires at least 70 GiB free after copying it. Update checks run on launch, at most once per day.",14,0xffbbcadb);
            }
        }
        if(transferring)button(page,"Cancel transfer",false,()->{cancelTransfer=true;toast("Cancelling…");});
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
    SharedPreferences prefs(){return getSharedPreferences(vm.distro!=null?vm.distro.id:vm.linux?"linux_resources":"resources",0);}
    int mode(){return prefs().getInt("mode",fixed()?3:0);}
    void settings(){
        ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(m);
        int cpus=AutoProfile.cpuLimit(Runtime.getRuntime().availableProcessors());
        int max=AutoProfile.ramLimit(m.totalMem>>20);
        LinearLayout l=column();l.setPadding(dp(20),dp(10),dp(20),dp(10));
        ScrollView scroll=new ScrollView(this);scroll.addView(l);
        Spinner choice=new Spinner(this);
        choice.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,
            new String[]{"Automatic","Dedicated "+vm.os,"Custom","Compatibility"}));
        l.addView(choice);
        TextView note=new TextView(this);note.setPadding(0,dp(12),0,dp(12));l.addView(note);
        TextView cpu=new TextView(this),ram=new TextView(this);
        SeekBar c=new SeekBar(this),r=new SeekBar(this);
        c.setMax(cpus-2);r.setMax((max-4096)/512);
        c.setProgress(prefs().getInt("cpu",Math.min(4,cpus))-2);
        r.setProgress((prefs().getInt("ram",Math.min(max,6144))-4096)/512);
        l.addView(cpu);l.addView(c);l.addView(ram);l.addView(r);
        Runnable refresh=()->{
            int i=choice.getSelectedItemPosition();
            note.setText((i==1?"Up to "+Math.min(cpus,6)+" vCPUs and "+max+" MiB. Android stays running.":
                i==2?"Pick limits for the next boot. More cores can increase heat and slow emulation.":
                i==3?"2 vCPUs and 4096 MiB.":"Balances CPU, memory, heat and battery saver.")+
                "\n\n"+(m.availMem>>20)+" MiB available now. Heat or memory pressure may reduce allocation.");
            for(View v:new View[]{cpu,ram,c,r})v.setVisibility(i==2?View.VISIBLE:View.GONE);
            cpu.setText((2+c.getProgress())+" virtual CPUs");
            ram.setText((4096+r.getProgress()*512)+" MiB guest RAM");
        };
        SeekBar.OnSeekBarChangeListener change=new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int n,boolean user){refresh.run();}
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        };
        c.setOnSeekBarChangeListener(change);r.setOnSeekBarChangeListener(change);
        choice.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> v,View item,int pos,long id){refresh.run();}
            public void onNothingSelected(AdapterView<?> v){}
        });
        choice.setSelection(mode());refresh.run();
        new AlertDialog.Builder(this).setTitle("CPU and RAM").setView(scroll).setNegativeButton("Cancel",null)
            .setPositiveButton("Save",(d,w)->{
                prefs().edit().putInt("mode",choice.getSelectedItemPosition()).putInt("cpu",2+c.getProgress())
                    .putInt("ram",4096+512*r.getProgress()).apply();home("");
            }).show();
    }
    void pickBackup(boolean save){
        Intent i=new Intent(save?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
            .setType(save?"application/octet-stream":"*/*").addCategory(Intent.CATEGORY_OPENABLE);
        if(save)i.putExtra(Intent.EXTRA_TITLE,"WinPocket-"+System.currentTimeMillis()+".wpvm");
        startActivityForResult(i,save?21:22);
    }
    void unlock(Uri uri,boolean save){
        LinearLayout l=column();l.setPadding(dp(20),0,dp(20),0);
        EditText first=new EditText(this),again=new EditText(this);
        for(EditText t:new EditText[]{first,again}){
            t.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            t.setSingleLine(true);t.setSaveEnabled(false);
        }
        first.setHint("Backup passphrase");again.setHint("Repeat passphrase");
        l.addView(first);if(save)l.addView(again);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(save?"Export full VM":"Import full VM")
            .setMessage(save?"Use a unique passphrase of 12+ characters. Keep it safe. It cannot be recovered. The file includes your virtual disk and virtual TPM.":
                "Only open your own backups. The restored VM becomes active after verification. Any current VM is kept separately. Keep the app open.")
            .setView(l).setNegativeButton("Cancel",null).setPositiveButton(save?"Export":"Restore",null).create();
        dialog.show();
        dialog.getButton(-1).setOnClickListener(v->{
            if(first.length()<12){first.setError("Use at least 12 characters");return;}
            if(save&&!android.text.TextUtils.equals(first.getText(),again.getText())){again.setError("Passphrases differ");return;}
            char[] pass=new char[first.length()];first.getText().getChars(0,pass.length,pass,0);
            first.setText("");again.setText("");dialog.dismiss();transfer(uri,save,pass);
        });
    }
    static volatile boolean transferring,cancelTransfer;
    void transfer(Uri uri,boolean save,char[] pass){
        if(!vm.busy.compareAndSet(false,true)){java.util.Arrays.fill(pass,'\0');return;}
        transferring=true;cancelTransfer=false;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        String action=save?"Exporting":"Restoring";
        showStatus(action+" • Keep WinPocket open");
        new Thread(()->{
            int[] last={-1};
            Archive.Progress progress=p->{
                if(cancelTransfer)throw new IOException("Transfer cancelled");
                if(p!=last[0]){last[0]=p;showStatus(action+" • "+p+"% • Keep open");}
            };
            try{
                if(save){
                    try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                        if(out==null)throw new IOException("Cannot write backup");
                        Archive.save(vm.file("machine"),out,pass,progress,vm.linux);
                    }
                    vm.status="Export complete • Keep your original until the restored VM boots.";
                }else{
                    try(InputStream in=getContentResolver().openInputStream(uri)){
                        if(in==null)throw new IOException("Cannot read backup");
                        Archive.restore(vm.base,in,pass,progress,vm.linux);
                    }
                    vm.status="Restore complete • Select Start "+vm.os;
                }
            }catch(Exception e){
                vm.status=(save?"Export incomplete • Discard this output file. ":"Restore failed • ")+
                    (e instanceof java.security.GeneralSecurityException||e instanceof EOFException?"Wrong passphrase or damaged backup.":e.toString());
            }finally{
                java.util.Arrays.fill(pass,'\0');transferring=false;vm.busy.set(false);
                runOnUiThread(()->{if(!isDestroyed()){getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);home("");}});
            }
        }).start();
    }
    void pickLive(){
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),12);
    }
    void pick(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i,11);
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if((request==21||request==22)&&result==RESULT_OK&&data!=null&&data.getData()!=null)unlock(data.getData(),request==21);
        if(request==42)updater.resumeInstall();
        if(request==12&&vm.linux&&result==RESULT_OK&&data!=null&&data.getData()!=null)runPC("live",data.getData());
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
    void importMedia(Uri uri,boolean live)throws IOException{
        File tmp=vm.file("import.part");tmp.delete();
        boolean fresh=!live&&!vm.file("machine/system.raw").exists();
        long replaced=vm.file(vm.media).length();
        long known=-1;
        try(android.content.res.AssetFileDescriptor fd=getContentResolver().openAssetFileDescriptor(uri,"r")){
            if(fd!=null)known=fd.getLength();
        }catch(IOException ignored){}
        if(!vm.linux&&(known>12*Engine.G||known>=0&&known<3*Engine.G))throw new IOException("Choose a complete Windows 11 x64 ISO (3–12 GiB).");
        long remaining=getFilesDir().getUsableSpace()-Math.max(known,0);
        if(fresh&&remaining+replaced<vm.minFree())throw new IOException(vm.needSpace(remaining+replaced));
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
            vm.validateMedia(tmp);
            long after=getFilesDir().getUsableSpace()+replaced;
            if(fresh&&after<vm.minFree())throw new IOException(vm.needSpace(after));
            if(!tmp.renameTo(vm.file(vm.media)))throw new IOException("Could not save DVD");
        }finally{tmp.delete();}
    }
    void runPC(String mode,Uri uri){
        if(!vm.busy.compareAndSet(false,true))return;
        boolean setup=mode.equals("provision");
        if(setup){transferring=true;cancelTransfer=false;}
        showStatus("Preparing local PC…");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(()->{
            try{
                if(uri!=null)importMedia(uri,mode.equals("live"));
                copyAsset("map.txt");if(vm.linux)copyAsset("rom/OVMF_VARS_4M.fd");else copyAsset("setup.img");
                for(String f:new String[]{"OVMF_CODE_4M.ms.fd","OVMF_VARS_4M.ms.fd","vgabios-stdvga.bin","efi-e1000e.rom","kvmvapic.bin","keymaps/en-us"})copyAsset("rom/"+f);
                vm.link();
                vm.requestedGiB=requested();
                if(setup){
                    String[] last={""};
                    try{
                        vm.distro.install(vm,requested()==0?vm.defaultSize(vm.base.getUsableSpace()):requested(),message->{
                            if(cancelTransfer)throw new IOException("Installation cancelled");
                            if(!last[0].equals(message)){last[0]=message;showStatus(message);}
                        });
                    }finally{transferring=false;}
                }
                vm.resolver=this::dnsConfig;vm.profile=detect();
                vm.boot(mode,()->runOnUiThread(()->{if(!isDestroyed()&&vm.live()&&session==null)viewer(vm.password);}));
            }catch(Exception e){vm.status=e.toString()+" • Open diagnostics";}
            finally{
                if(setup)transferring=false;vm.busy.set(false);
                runOnUiThread(()->{if(!isDestroyed()){
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    home("");
                }});
            }
        }).start();
    }
    int requested(){return prefs().getInt("disk",0);}
    void storage(){
        File disk=vm.file("machine/system.raw");
        boolean existing=disk.exists();
        int old=existing?(int)(disk.length()/Engine.G):requested();
        LinearLayout l=column();l.setPadding(dp(20),dp(10),dp(20),dp(12));
        TextView title=new TextView(this);l.addView(title);
        int minimum=vm.linux?16:64;SeekBar slider=new SeekBar(this);slider.setMax((256-minimum)/8+(existing?0:1));l.addView(slider);
        slider.setProgress(old==0?0:(old-minimum)/8+(existing?0:1));
        java.util.function.IntSupplier target=()->slider.getProgress()==0&&!existing?0:minimum+8*(slider.getProgress()-(existing?0:1));
        Runnable refresh=()->{
            int g=target.getAsInt();
            title.setText((g==0?"Automatic":g+" GiB")+(existing?(g==old?" • Compact only":g<old?" • Shrink disk":" • Expand disk"):" • New disk"));
        };
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int i,boolean user){refresh.run();}
        });refresh.run();
        ScrollView scroll=new ScrollView(this);scroll.addView(l);
        new AlertDialog.Builder(this).setTitle("Virtual storage").setView(scroll).setMessage(existing?
            "Export a backup first. Keep the current size to reclaim zeroed space. A temporary copy needs room for nonzero blocks plus 3 GiB.\n\nUse your guest partition manager to shrink a volume before reducing capacity, or extend it after growing. Partitions are never resized here.":
            "Choose a new virtual disk size. Leave 6 GiB beyond that size after copying the ISO.")
            .setNegativeButton("Cancel",null).setPositiveButton(existing?"Review":"Save",(d,w)->{
                int g=target.getAsInt();
                if(!existing){prefs().edit().putInt("disk",g).apply();home("");return;}
                new AlertDialog.Builder(this).setTitle(old==g?"Compact disk?":"Change "+old+" to "+g+" GiB?")
                  .setMessage("Only proceed after a full guest shutdown and backup. Keep WinPocket open. This may take a long time.")
                  .setNegativeButton("Cancel",null).setPositiveButton("Proceed",(a,b)->resizeDisk(disk,g)).show();
            }).show();
    }
    void resizeDisk(File disk,int g){
        if(!vm.busy.compareAndSet(false,true))return;
        transferring=true;cancelTransfer=false;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);showStatus("Preparing disk copy…");
        new Thread(()->{
            try{
                Storage.rebuild(disk,g,p->{
                    if(cancelTransfer)throw new IOException("Cancelled • original unchanged");
                    showStatus("Rebuilding disk • "+p+"%");
                });
                vm.status="Disk ready • "+g+" GiB";
            }catch(Exception e){vm.status=e.toString();}
            finally{
                transferring=false;vm.busy.set(false);
                runOnUiThread(()->{if(!isDestroyed()){getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);home("");}});
            }
        }).start();
    }
    boolean pad,drag,fn;
    int mods;
    LinearLayout keyboard;
    float px,py,travel,scrollDistance;
    boolean multi;
    void mouse(int mask){
        int x=cursorX,y=cursorY;heldMask=mask;send(r->r.pointer(x,y,mask));
    }
    void click(int mask){
        int x=cursorX,y=cursorY;drag=false;heldMask=0;
        send(r->{r.pointer(x,y,mask);r.pointer(x,y,0);});
    }
    boolean touchpad(MotionEvent e){
        if(frame==null)return true;
        float x=e.getX(),y=e.getY();int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            px=x;py=y;travel=scrollDistance=0;multi=false;vm.dvd.cancel();
        }else if(a==MotionEvent.ACTION_POINTER_DOWN){multi=true;py=y;}
        else if(a==MotionEvent.ACTION_MOVE){
            float dx=x-px,dy=y-py;px=x;py=y;
            if(multi&&e.getPointerCount()<2)return true;
            travel+=Math.abs(dx)+Math.abs(dy);
            if(multi){
                scrollDistance+=dy;
                if(Math.abs(scrollDistance)>dp(12)){click(scrollDistance<0?16:8);scrollDistance=0;}
            }else{
                float speed=1.35f/getResources().getDisplayMetrics().density;
                cursorX=Touch.clamp(cursorX+Math.round(dx*speed),frame.getWidth());
                cursorY=Touch.clamp(cursorY+Math.round(dy*speed),frame.getHeight());
                mouse(drag?1:0);
            }
        }else if(a==MotionEvent.ACTION_UP&&travel<dp(9)){
            if(drag){drag=false;mouse(0);}
            else click(multi||e.getEventTime()-e.getDownTime()>500?4:1);
        }else if(a==MotionEvent.ACTION_CANCEL){drag=false;mouse(0);}
        return true;
    }
    void virtualKey(String s){
        if(s.equals("Fn")){fn=!fn;drawKeys();return;}
        if(s.equals("Hide")){mods=0;keyboard.setVisibility(View.GONE);return;}
        int bit=s.equals("Shift")?1:s.equals("Ctrl")?2:s.equals("Alt")?4:s.equals("Win")?8:0;
        if(bit!=0){mods^=bit;drawKeys();return;}
        int[] chord=Touch.chord(mods,Touch.key(s));
        send(r->{for(int k:chord)r.key(k,true);for(int i=chord.length-1;i>=0;i--)r.key(chord[i],false);});
        if(mods!=0){mods=0;drawKeys();}
    }
    void drawKeys(){
        keyboard.removeAllViews();
        String[] rows=fn?new String[]{"F1 F2 F3 F4 F5 F6","F7 F8 F9 F10 F11 F12","Esc Tab Caps Ins Del ⌫","Home End PgUp PgDn ← ↑ ↓ →","` - = [ ] \\ ; ' , . /","Ctrl Alt Win Shift Space Enter Fn Hide"}:
            new String[]{"1 2 3 4 5 6 7 8 9 0 ⌫","q w e r t y u i o p","a s d f g h j k l Enter","Shift z x c v b n m , .","Ctrl Alt Win Tab Space Esc Fn Hide"};
        for(String row:rows){
            LinearLayout strip=new LinearLayout(this);keyboard.addView(strip);
            for(String s:row.split(" ")){
                int bit=s.equals("Shift")?1:s.equals("Ctrl")?2:s.equals("Alt")?4:s.equals("Win")?8:0;
                boolean active=(mods&bit)!=0||s.equals("Fn")&&fn;
                TextView t=new TextView(this);t.setGravity(Gravity.CENTER);t.setSingleLine(true);
                t.setTextSize(s.length()>2?12:15);t.setTextColor(active?BG:Color.WHITE);
                t.setText((mods&1)!=0&&s.length()==1?s.toUpperCase(java.util.Locale.US):s);
                GradientDrawable shape=new GradientDrawable();shape.setColor(active?MINT:TILE);shape.setCornerRadius(dp(5));t.setBackground(shape);
                t.setOnClickListener(v->virtualKey(s));
                boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(wide?31:42),s.equals("Space")?2.3f:s.length()>2?1.6f:1);
                lp.setMargins(dp(1),dp(1),dp(1),dp(1));strip.addView(t,lp);
            }
        }
    }
    void toggleKeys(){
        vm.dvd.cancel();mods=0;fn=false;
        if(keyboard.getVisibility()==View.VISIBLE)keyboard.setVisibility(View.GONE);
        else{drawKeys();keyboard.setVisibility(View.VISIBLE);}
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration c){
        super.onConfigurationChanged(c);if(session!=null&&keyboard!=null)drawKeys();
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
        new AlertDialog.Builder(this).setTitle("Type into "+vm.os+" • US keyboard").setView(field)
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
        held.clear();heldMask=0;drag=false;
    }
    public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(!focus)releaseInput();else if(fullscreen)systemBars(true);
    }
    boolean pointer(ImageView display,MotionEvent e,boolean physical){
        if(display.getDrawable()==null)return false;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_HOVER_EXIT)return true;
        int w=display.getDrawable().getIntrinsicWidth(),h=display.getDrawable().getIntrinsicHeight();
        float[] p={e.getX(),e.getY()};
        if(stretch){
            p[0]=Touch.scale(p[0],display.getWidth(),w);
            p[1]=Touch.scale(p[1],display.getHeight(),h);
        }else{
            Matrix m=new Matrix();if(!display.getImageMatrix().invert(m))return false;
            m.mapPoints(p);
        }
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
    String dnsConfig(){
        boolean manual=prefs().getBoolean("cloudflare",false);
        java.util.List<java.net.InetAddress> addresses=java.util.Collections.emptyList();
        try{
            android.net.ConnectivityManager cm=getSystemService(android.net.ConnectivityManager.class);
            android.net.Network n=cm.getActiveNetwork();
            android.net.LinkProperties lp=n==null?null:cm.getLinkProperties(n);
            if(lp!=null)addresses=lp.getDnsServers();
        }catch(RuntimeException ignored){}
        return Resolver.config(addresses,manual);
    }
    void dnsOptions(){
        boolean manual=prefs().getBoolean("cloudflare",false);
        String label=dnsConfig().isEmpty()?"No IPv4 resolver detected. Connect to Wi-Fi or choose Cloudflare.":"A resolver is configured.";
        new AlertDialog.Builder(this).setTitle("Guest DNS")
            .setMessage(label+"\n\nAutomatic uses the active network’s IPv4 DNS. Cloudflare sends guest lookups to 1.1.1.1 instead. Guest DNS uses standard DNS and can differ from Android Private DNS. This setting only affects this VM. Changes apply within 10 seconds.")
            .setNeutralButton("Cancel",null).setPositiveButton(manual?"Use automatic":"Use Cloudflare",(d,w)->{
                prefs().edit().putBoolean("cloudflare",!manual).apply();
                toast(manual?"Using network DNS":"Using Cloudflare for guest DNS");
            }).show();
    }
    boolean fullscreen,stretch;
    ImageView desktop;
    View toolbar,menuHandle;
    void systemBars(boolean hide){
        Window w=getWindow();
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController c=w.getInsetsController();
            if(c!=null){
                c.setSystemBarsBehavior(hide?WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE:WindowInsetsController.BEHAVIOR_SHOW_BARS_BY_SWIPE);
                if(hide)c.hide(WindowInsets.Type.systemBars());else c.show(WindowInsets.Type.systemBars());
            }
        }else w.getDecorView().setSystemUiVisibility(hide?
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION:View.SYSTEM_UI_FLAG_VISIBLE);
        if(host!=null)host.requestApplyInsets();
    }
    void full(boolean enable){
        fullscreen=enable;
        prefs().edit().putBoolean("fullscreen",enable).apply();
        if(enable){
            keyboard.setVisibility(View.GONE);mods=0;
            toast("Back exits fullscreen • long-press ☰ to hide it");
        }
        toolbar.setVisibility(enable||hideKeys?View.GONE:View.VISIBLE);
        menuHandle.setVisibility(View.VISIBLE);
        menuHandle.setAlpha(enable?0.55f:1f);
        systemBars(enable);
    }
    void picture(){
        desktop.setScaleType(stretch?ImageView.ScaleType.FIT_XY:ImageView.ScaleType.FIT_CENTER);
    }
    void panelRow(View row){
        closePanel();
        Dialog d=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        drawer=d;
        ScrollView scroll=new ScrollView(this);
        LinearLayout list=column();list.setPadding(dp(16),dp(32),dp(16),dp(36));list.setBackgroundColor(BG);
        scroll.addView(list);d.setContentView(scroll);
        button(list,"Back to desktop",true,this::closePanel);
        option(list,fullscreen?"Exit fullscreen":"Fullscreen",()->full(!fullscreen));
        option(list,stretch?"Keep desktop proportions":"Stretch to fill screen",()->{
            stretch=!stretch;prefs().edit().putBoolean("stretch",stretch).apply();picture();
        });
        if(fullscreen)option(list,"Hide menu • Back to exit",()->menuHandle.setVisibility(View.GONE));
        option(list,"Guest DNS",this::dnsOptions);
        section(list,"VIRTUAL PC");
        if(vm.distro!=null&&vm.file("machine/login.txt").isFile())option(list,"Initial Linux login",this::login);
        option(list,vm.linux?"Super key":"Windows Start",()->tap(0xffeb));
        option(list,"Ctrl + Alt + Delete",()->send(r->{
            int[] k={0xffe3,0xffe9,0xffff};for(int c:k)r.key(c,true);
            for(int i=2;i>=0;i--)r.key(k[i],false);
        }));
        option(list,"Disconnect display",()->home("Virtual PC still running. Tap Show desktop to return."));
        if(vm.test)option(list,"End firmware test",()->powerDialog("End test","Close the temporary test PC?","quit"));
        else option(list,"Shut down "+vm.os,()->powerDialog("Request shutdown","Send the power button request to the guest? Save your work first. The installer may ignore it. Wait for the PC to stop.","system_powerdown"));
        section(list,"DISPLAY");
        option(list,"Toggle on-screen keyboard",this::toggleKeys);
        option(list,row.getVisibility()==View.VISIBLE?"Hide keyboard toolbar":"Show keyboard toolbar",()->{hideKeys=row.getVisibility()==View.VISIBLE;row.setVisibility(hideKeys?View.GONE:View.VISIBLE);});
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
        ImageView display=new ImageView(this);desktop=display;stretch=prefs().getBoolean("stretch",false);picture();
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
        keyboard=column();keyboard.setVisibility(View.GONE);view.addView(keyboard,new LinearLayout.LayoutParams(-1,-2));
        pad=prefs().getBoolean("pad",false);
        toolbar=bar;menuHandle=gear;
        gear.setOnLongClickListener(v->{if(!fullscreen)return false;v.setVisibility(View.GONE);toast("Back exits fullscreen");return true;});
        button(keys,"Keys",true,this::toggleKeys);
        button(keys,"Full",false,()->full(!fullscreen));
        if(prefs().getBoolean("fullscreen",false))full(true);
        button(keys,pad?"Touchpad":"Touch",false,()->{
            drag=false;mouse(0);pad=!pad;prefs().edit().putBoolean("pad",pad).apply();
            ((Button)keys.getChildAt(1)).setText(pad?"Touchpad":"Touch");
            toast(pad?"Slide to move • tap to click • two fingers to scroll or right-click":"Tap and drag directly on the desktop");
        });
        button(keys,"Left",false,()->click(1));
        button(keys,"Right",false,()->click(4));
        button(keys,"Drag",false,()->{
            if(!pad){toast("Switch to Touchpad first");return;}
            drag=!drag;mouse(drag?1:0);toast(drag?"Drag locked • tap to release":"Released");
        });
        button(keys,"Scroll ↑",false,()->click(8));button(keys,"Scroll ↓",false,()->click(16));
        button(keys,"Type",true,()->{vm.dvd.cancel();type();});
        String[] names={"Space","Enter","Esc","Tab","⌫","↑","↓","←","→","Win"};
        int[] codes={32,0xff0d,0xff1b,0xff09,0xff08,0xff52,0xff54,0xff51,0xff53,0xffeb};
        for(int i=0;i<codes.length;i++){int k=codes[i];button(keys,names[i],false,()->tap(k));}
        button(keys,"Ctrl Alt Del",false,()->send(r->{int[] chord={0xffe3,0xffe9,0xffff};for(int c:chord)r.key(c,true);for(int j=2;j>=0;j--)r.key(chord[j],false);}));
        button(keys,"Disconnect",false,()->home("Viewer closed. The VM may still be running."));
        display.setOnTouchListener((v,e)->pad&&!e.isFromSource(InputDevice.SOURCE_MOUSE)?touchpad(e):pointer(display,e,e.isFromSource(InputDevice.SOURCE_MOUSE)));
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
                                display.setImageBitmap(frame);cursorX=w/2;cursorY=h/2;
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
    void disconnect(){if(fullscreen){fullscreen=false;systemBars(false);}closePanel();releaseInput();Rfb old=session;session=null;frame=null;if(old!=null)try{old.close();}catch(IOException ignored){}}
    public void onBackPressed(){if(session!=null&&keyboard!=null&&keyboard.getVisibility()==View.VISIBLE)toggleKeys();else if(fullscreen)full(false);else if(session!=null)home("Disconnected. The VM is still running.");else super.onBackPressed();}
    protected void onDestroy(){disconnect();input.shutdownNow();super.onDestroy();}
}
