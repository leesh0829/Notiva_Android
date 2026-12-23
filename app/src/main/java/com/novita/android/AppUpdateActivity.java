package com.novita.android;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.util.concurrent.*;

/** User-initiated, bounded foreground transfer followed by the normal Android installer. */
public class AppUpdateActivity extends Activity {
    public static final String EXTRA_MANIFEST="update_manifest";
    interface Transfer { void download(File target,UpdateManifest manifest)throws IOException; void cancel(); }
    interface Transfers { Transfer create(); }
    static Transfers transfers=BoundedApkDownloader::new;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private android.content.SharedPreferences preferences;
    private UpdateManifest manifest;
    private TextView status;
    private Button action;
    private ProgressBar progress;
    private volatile Transfer transfer;
    private boolean foreground,working,verified,autoInstall,waitingPermission;
    private int generation;

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);preferences=getSharedPreferences("app_update",MODE_PRIVATE);
        ScrollView scroll=new ScrollView(this);LinearLayout content=Ui.column(this,24);scroll.addView(content);
        scroll.setOnApplyWindowInsetsListener((view,insets)->{view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());return insets;});
        content.addView(Ui.text(this,"Notiva 업데이트",26,true));
        content.addView(Ui.text(this,"다운로드 화면을 벗어나면 전송을 취소합니다. Android 설치 화면에서 업데이트를 확인해 주세요.",14,false));
        status=Ui.text(this,"업데이트를 확인하고 있어요…",16,false);content.addView(status);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);progress.setVisibility(android.view.View.GONE);content.addView(progress);
        action=Ui.button(this,"확인 중…",true,v->{});action.setEnabled(false);content.addView(action);
        content.addView(Ui.button(this,"최신 버전 다시 확인",false,v->checkRelease()));
        content.addView(Ui.button(this,"돌아가기",false,v->finish()));setContentView(scroll);
        try{
            String json=getIntent().getStringExtra(EXTRA_MANIFEST);
            if(json==null)json=preferences.getString("manifest",null);
            if(json!=null){manifest=UpdateManifest.parse(json);showRelease();}else checkRelease();
        }catch(IOException|RuntimeException invalid){preferences.edit().clear().apply();showError("업데이트 정보를 읽지 못했어요.","다시 확인",this::checkRelease);}
    }
    @Override protected void onResume(){
        super.onResume();foreground=true;
        if(waitingPermission){waitingPermission=false;autoInstall=canInstallPackages();}
        if(manifest!=null&&!working){
            try{if(!manifest.isNewerThan(installedVersion())){preferences.edit().clear().apply();showCurrent();return;}}
            catch(IOException invalid){showError("현재 앱 버전을 확인하지 못했어요.","다시 확인",this::checkRelease);return;}
            try{if(downloadFile().isFile())verifyDownload();else showRelease();}catch(IOException unavailable){showRelease();}
        }
    }
    @Override protected void onPause(){
        foreground=false;verified=false;generation++;autoInstall=waitingPermission&&autoInstall;
        Transfer active=transfer;if(active!=null)active.cancel();
        super.onPause();
    }
    @Override protected void onDestroy(){Transfer active=transfer;if(active!=null)active.cancel();main.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();}
    private long installedVersion()throws IOException{try{return UpdatePackageVerifier.version(getPackageManager().getPackageInfo(getPackageName(),0));}catch(android.content.pm.PackageManager.NameNotFoundException error){throw new IOException(error);}}
    private File downloadFile()throws IOException{
        File base=getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);if(base==null)throw new IOException("다운로드 저장 공간을 사용할 수 없어요.");
        File dir=new File(base,"updates");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("다운로드 폴더를 만들 수 없어요.");
        return new File(dir,"notiva-update-"+manifest.versionCode+".apk");
    }
    private void checkRelease(){
        if(working)return;working=true;setAction("확인 중…",null);status.setText("업데이트를 확인하고 있어요…");
        worker.execute(()->{
            try{UpdateManifest latest=new GitHubUpdateClient().latest();main.post(()->{if(isDestroyed())return;working=false;manifest=latest;showRelease();});}
            catch(IOException|RuntimeException offline){main.post(()->{if(isDestroyed())return;working=false;showError("업데이트를 확인하지 못했어요. 인터넷 연결을 확인해 주세요.","다시 확인",this::checkRelease);});}
        });
    }
    private void showRelease(){
        try{if(manifest==null||!manifest.isNewerThan(installedVersion())){showCurrent();return;}
            status.setText("새 버전 "+manifest.versionName+"을 사용할 수 있어요.\n다운로드 크기: "+android.text.format.Formatter.formatFileSize(this,manifest.size));progress.setVisibility(android.view.View.GONE);setAction("업데이트",this::startDownload);
        }catch(IOException error){showError("현재 앱 버전을 확인하지 못했어요.","다시 확인",this::checkRelease);}
    }
    private void showCurrent(){status.setText("최신 버전을 사용하고 있어요.");progress.setVisibility(android.view.View.GONE);setAction("다시 확인",this::checkRelease);}
    private void startDownload(){
        if(working||manifest==null||!foreground)return;
        try{if(!manifest.isNewerThan(installedVersion())){showCurrent();return;}}
        catch(IOException unavailable){showRelease();return;}
        working=true;verified=false;autoInstall=true;int attempt=++generation;UpdateManifest selected=manifest;
        status.setText("업데이트를 다운로드하고 있어요…");progress.setVisibility(android.view.View.VISIBLE);setAction("다운로드 중…",null);
        Transfer active=transfers.create();transfer=active;
        worker.execute(()->{
            try{
                active.download(downloadFile(),selected);
                main.post(()->{if(isDestroyed())return;transfer=null;working=false;preferences.edit().putString("manifest",selected.toJson()).commit();if(attempt!=generation||!foreground){autoInstall=false;showRelease();return;}verifyDownload();});
            }catch(IOException|RuntimeException error){main.post(()->{if(isDestroyed())return;transfer=null;working=false;autoInstall=false;showError("다운로드가 중단됐어요. 화면을 열어 둔 채 다시 시도해 주세요.","다시 다운로드",this::startDownload);});}
        });
    }
    private void verifyDownload(){
        if(working||manifest==null||!foreground)return;working=true;verified=false;int attempt=generation;
        status.setText("설치 파일의 버전과 서명을 확인하고 있어요…");setAction("검증 중…",null);
        worker.execute(()->{
            try{UpdatePackageVerifier.verify(downloadFile(),manifest,getPackageManager(),getPackageName());
                main.post(()->{if(isDestroyed())return;working=false;if(attempt!=generation||!foreground){verified=false;if(foreground)verifyDownload();return;}verified=true;showReady();continueInstall();});
            }catch(IOException|RuntimeException invalid){main.post(()->{if(isDestroyed())return;working=false;autoInstall=false;try{downloadFile().delete();}catch(IOException ignored){}preferences.edit().clear().apply();showError("설치 파일 검증에 실패했어요.","다시 다운로드",this::startDownload);});}
        });
    }
    private boolean canInstallPackages(){return Build.VERSION.SDK_INT<26||getPackageManager().canRequestPackageInstalls();}
    private void showReady(){progress.setVisibility(android.view.View.GONE);status.setText(canInstallPackages()?"검증을 마쳤어요. Android 설치 화면에서 업데이트를 확인해 주세요.":"검증을 마쳤어요. 이 앱의 ‘알 수 없는 앱 설치’를 허용해 주세요.");setAction(canInstallPackages()?"설치하기":"설치 허용",()->{autoInstall=true;continueInstall();});}
    private void continueInstall(){
        if(!foreground||working||!verified||!autoInstall||isDestroyed()||isFinishing())return;
        if(!canInstallPackages()){
            autoInstall=false;waitingPermission=true;
            try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}
            catch(ActivityNotFoundException|SecurityException error){waitingPermission=false;showError("Android 설정에서 앱 설치를 허용해 주세요.","설치 허용",()->{autoInstall=true;continueInstall();});}
            return;
        }
        try{
            Uri uri=FileProvider.getUriForFile(this,getPackageName()+".updates",downloadFile());
            Intent install=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            install.setClipData(ClipData.newRawUri("Notiva 업데이트",uri));autoInstall=false;waitingPermission=false;startActivity(install);
        }catch(IOException|RuntimeException error){android.util.Log.w("AppUpdate","Installer could not open",error);autoInstall=false;showError("Android 설치 화면을 열지 못했어요.","설치하기",()->{autoInstall=true;continueInstall();});}
    }
    private void showError(String text,String label,Runnable task){progress.setVisibility(android.view.View.GONE);status.setText(text);setAction(label,task);}
    private void setAction(String label,Runnable task){action.setText(label);action.setEnabled(task!=null);action.setOnClickListener(task==null?null:v->task.run());}
}
