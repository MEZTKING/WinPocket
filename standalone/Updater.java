package io.meztking.winpocket;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import java.io.*;
import java.net.*;
import java.util.Arrays;

final class Updater {
    final Main a;

    Updater(Main activity){a=activity;}
    interface Work{Runnable run(AlertDialog dialog)throws Exception;}
    void task(String title,Work work){
        if(!Main.vm.busy.compareAndSet(false,true)){a.toast("Shut down the PC before updating");return;}
        AlertDialog d=new AlertDialog.Builder(a).setTitle(title).setMessage("Connecting to GitHub…").setCancelable(false).show();
        new Thread(()->{
            Runnable result;
            try{result=work.run(d);}
            catch(Exception e){result=()->new AlertDialog.Builder(a).setTitle("Update failed").setMessage(e.toString()).setNegativeButton("Close",null).setPositiveButton("Retry",(v,i)->check()).show();}
            Runnable done=result;
            a.runOnUiThread(()->{
                Main.vm.busy.set(false);
                if(a.isDestroyed()||a.isFinishing())return;
                d.dismiss();done.run();
            });
        },"update").start();
    }
    HttpURLConnection open(String path)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(path).openConnection();
        c.setConnectTimeout(20000);c.setReadTimeout(60000);c.setRequestProperty("Cache-Control","no-cache");
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);
        c.setRequestProperty("Accept-Encoding","identity");
        try{
            int status=c.getResponseCode();
            if(status!=200)throw new IOException("GitHub returned "+status);
            return c;
        }catch(IOException e){c.disconnect();throw e;}
    }
    PackageInfo installed()throws Exception{
        return a.getPackageManager().getPackageInfo(a.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
    }
    UpdateInfo latest()throws Exception{
        UpdateInfo info=null;
        try{info=manifest("update.txt");}catch(IOException ignored){}
        try{
            UpdateInfo split=manifest("update-parts.txt");
            if(info==null||split.code>info.code)return split;
        }catch(IOException e){if(info==null)throw e;}
        return info;
    }
    UpdateInfo manifest(String path)throws Exception{
            HttpURLConnection c=open(UpdateInfo.BASE+path+"?check="+System.currentTimeMillis()/60000);
            UpdateInfo info;
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream data=new ByteArrayOutputStream();int b;
                while((b=in.read())!=-1){
                    if(data.size()>=256)throw new IOException("Invalid update details");
                    data.write(b);
                }
                info=new UpdateInfo(data.toString("US-ASCII"));
            }finally{c.disconnect();}
            return info;
    }
    void background(){
        SharedPreferences prefs=a.getSharedPreferences("updates",0);
        long now=System.currentTimeMillis();
        long elapsed=now-prefs.getLong("checked",0);
        if(elapsed>=0&&elapsed<86400000L)return;
        new Thread(()->{
            try{
                UpdateInfo info=latest();
                if(info.code<=installed().getLongVersionCode()){
                    prefs.edit().putLong("checked",now).apply();return;
                }
                a.runOnUiThread(()->{
                    if(a.isDestroyed()||a.isFinishing()||Main.vm.busy.get()||!a.hasWindowFocus())return;
                    prefs.edit().putLong("checked",now).apply();
                    new AlertDialog.Builder(a).setTitle("WinPocket "+info.name+" available")
                        .setMessage("Download and verify the update from GitHub?")
                        .setPositiveButton("Download",(d,i)->download(info)).setNegativeButton("Later",null).show();
                });
            }catch(Exception ignored){/* Offline startup stays available. */}
        },"update-check").start();
    }
    void check(){
        task("Checking for updates",d->{
            UpdateInfo info=latest();
            PackageInfo app=installed();
            if(info.code<app.getLongVersionCode())return ()->a.toast("GitHub lists "+info.name+" • installed "+app.versionName+" is newer");
            if(info.code==app.getLongVersionCode())return ()->a.toast("WinPocket "+app.versionName+" is up to date");
            return ()->new AlertDialog.Builder(a).setTitle("WinPocket "+info.name)
                .setMessage("Installed • "+app.versionName+"\nDownload "+((info.length+1048575)/1048576)+" MiB from GitHub? Android will ask before installing.")
                .setPositiveButton("Download",(v,i)->download(info)).setNegativeButton("Later",null).show();
        });
    }
    InputStream stream(String url)throws IOException{
        HttpURLConnection conn=open(url);
        try{
            return new FilterInputStream(conn.getInputStream()){
                public void close()throws IOException{try{super.close();}finally{conn.disconnect();}}
            };
        }catch(IOException e){conn.disconnect();throw e;}
    }
    void download(UpdateInfo info){
        task("Downloading "+info.name,d->{
            File temp=File.createTempFile("download",".apk",a.getCacheDir());
            try{
                try{
                    try(InputStream in=stream(info.url());FileOutputStream out=new FileOutputStream(temp)){
                        info.copy(in,out,n->a.runOnUiThread(()->d.setMessage(n==100?"Verifying APK…":n+"% downloaded")));
                    }
                }catch(IOException first){
                    try(InputStream in=new UpdateStream(info.length,index->stream(info.url()+".part"+index));
                        FileOutputStream out=new FileOutputStream(temp)){
                        info.copy(in,out,n->a.runOnUiThread(()->d.setMessage(n==100?"Verifying APK…":"Backup download • "+n+"%")));
                    }catch(IOException second){throw new IOException(first.getMessage()+" • backup: "+second.getMessage());}
                }
                PackageInfo app=installed(),candidate=a.getPackageManager().getPackageArchiveInfo(temp.getPath(),PackageManager.GET_SIGNING_CERTIFICATES);
                if(candidate==null||candidate.signingInfo==null||app.signingInfo==null||
                   !info.accepts(app.getLongVersionCode(),candidate.getLongVersionCode(),app.packageName,
                     candidate.packageName,candidate.versionName,Arrays.equals(app.signingInfo.getApkContentsSigners(),candidate.signingInfo.getApkContentsSigners())))
                    throw new IOException("Package, version or signer mismatch");
                if(!temp.renameTo(UpdateFile.apk(a)))throw new IOException("Cannot stage update");
            }finally{temp.delete();}
            return ()->{

                if(a.getPackageManager().canRequestPackageInstalls())resumeInstall();
                else new AlertDialog.Builder(a).setTitle("Allow WinPocket updates")
                    .setMessage("Android requires permission to install this verified update. Allow this source, then return to WinPocket.")
                    .setPositiveButton("Open settings",(v,i)->{
                        try{a.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())),42);}
                        catch(Exception e){a.toast("Installation settings unavailable");}
                    }).setNegativeButton("Cancel",null).show();
            };
        });
    }
    void resumeInstall(){

        if(Main.vm.busy.get()||!UpdateFile.apk(a).isFile()){a.toast("Check again after shutdown");return;}
        if(!a.getPackageManager().canRequestPackageInstalls()){a.toast("Installation permission declined");return;}
        try{
            Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(UpdateFile.URI,UpdateFile.MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newRawUri("WinPocket update",UpdateFile.URI));
            a.startActivity(i);
        }catch(Exception e){a.toast("Could not open the Android installer");}
    }
}
