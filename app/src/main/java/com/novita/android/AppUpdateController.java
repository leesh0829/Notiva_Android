package com.novita.android;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Non-blocking startup recommendation, plus a permanent user-initiated update check. */
public final class AppUpdateController implements AutoCloseable {
    private final Activity activity;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final SharedPreferences preferences;
    private TextView message;
    private Button action;
    private boolean closed;
    private UpdateManifest available;

    private AppUpdateController(Activity activity){
        this.activity=activity;preferences=activity.getSharedPreferences("update_checks",Context.MODE_PRIVATE);
    }
    public static AppUpdateController attach(Activity activity){
        AppUpdateController controller=new AppUpdateController(activity);controller.main.post(controller::mount);return controller;
    }
    private void mount(){
        if(closed||activity.isDestroyed())return;
        ViewGroup root=activity.findViewById(android.R.id.content);
        LinearLayout wrapper=new LinearLayout(activity);wrapper.setOrientation(LinearLayout.VERTICAL);
        android.widget.FrameLayout original=new android.widget.FrameLayout(activity);
        while(root.getChildCount()>0){View child=root.getChildAt(0);root.removeView(child);original.addView(child);}
        wrapper.addView(original,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout row=new LinearLayout(activity);row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        message=Ui.text(activity,"",13,false);message.setPadding(Ui.dp(activity,12),0,0,0);
        row.addView(message,new LinearLayout.LayoutParams(0,-2,1));
        action=Ui.button(activity,"업데이트 확인",false,v->activity.startActivity(new Intent(activity,AppUpdateActivity.class)));
        row.addView(action,new LinearLayout.LayoutParams(-2,-2));
        row.setOnApplyWindowInsetsListener((view,insets)->{view.setPadding(0,0,0,insets.getSystemWindowInsetBottom());return insets;});
        wrapper.addView(row);root.addView(wrapper,new ViewGroup.LayoutParams(-1,-1));
        String cached=preferences.getString("manifest",null);
        if(cached!=null)try{show(UpdateManifest.parse(cached));}catch(IOException invalid){preferences.edit().remove("manifest").apply();}
        long now=System.currentTimeMillis(),last=preferences.getLong("last_attempt",0);
        if(now>=last&&now-last<15*60*1000)return;
        preferences.edit().putLong("last_attempt",now).apply();
        worker.execute(()->{
            try{
                UpdateManifest release=new GitHubUpdateClient().latest();
                main.post(()->{
                    if(closed||activity.isDestroyed()||activity.isFinishing())return;
                    if(release==null)preferences.edit().remove("manifest").apply();
                    else preferences.edit().putString("manifest",release.toJson()).apply();
                    show(release);
                });
            }catch(IOException|RuntimeException offline){/* Normal app use remains available. */}
        });
    }
    private void show(UpdateManifest release){
        try{
            long installed=UpdatePackageVerifier.version(activity.getPackageManager().getPackageInfo(activity.getPackageName(),0));
            available=release!=null&&release.isNewerThan(installed)?release:null;
            message.setText(available==null?"":"새 버전 "+available.versionName);
            action.setText(available==null?"업데이트 확인":"업데이트");
            action.setOnClickListener(v->{
                Intent intent=new Intent(activity,AppUpdateActivity.class);
                if(available!=null)intent.putExtra(AppUpdateActivity.EXTRA_MANIFEST,available.toJson());
                activity.startActivity(intent);
            });
        }catch(android.content.pm.PackageManager.NameNotFoundException unavailable){message.setText("");}
    }
    @Override public void close(){closed=true;main.removeCallbacksAndMessages(null);worker.shutdownNow();}
}
