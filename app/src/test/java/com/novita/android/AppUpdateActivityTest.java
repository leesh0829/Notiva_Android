package com.novita.android;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.TextView;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={29,34})
public class AppUpdateActivityTest {
    final List<ActivityController<AppUpdateActivity>> opened=new ArrayList<>();
    final AtomicInteger transfers=new AtomicInteger();
    final AtomicBoolean cancelled=new AtomicBoolean();
    volatile boolean hold,fail;
    final CountDownLatch release=new CountDownLatch(1);
    @Before public void reset()throws Exception {
        java.lang.reflect.Field cache=androidx.core.content.FileProvider.class.getDeclaredField("sCache");cache.setAccessible(true);((java.util.Map<?,?>)cache.get(null)).clear();
        RuntimeEnvironment.getApplication().getSharedPreferences("app_update",Context.MODE_PRIVATE).edit().clear().commit();
        File dir=new File(RuntimeEnvironment.getApplication().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"updates");
        if(dir.isDirectory())for(File file:Objects.requireNonNull(dir.listFiles()))file.delete();
        AppUpdateActivity.transfers=()->new AppUpdateActivity.Transfer(){
            public void cancel(){cancelled.set(true);release.countDown();}
            public void download(File file,UpdateManifest manifest)throws IOException{
                transfers.incrementAndGet();
                try{if(hold)release.await(5,TimeUnit.SECONDS);}catch(InterruptedException error){Thread.currentThread().interrupt();throw new IOException(error);}
                if(cancelled.get()||fail)throw new IOException("cancelled/offline");
                Files.write(file.toPath(),new byte[]{'a','b','c'});
            }
        };
    }
    @After public void close(){for(ActivityController<AppUpdateActivity> c:opened)c.pause().stop().destroy();AppUpdateActivity.transfers=BoundedApkDownloader::new;}
    UpdateManifest manifest(long code){return new UpdateManifest(code,"9.9.9","com.novita.android","https://github.com/leesh0829/Notiva_Android/releases/download/android-v9.9.9/App.apk","ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",3,"https://github.com/leesh0829/Notiva_Android/releases/tag/android-v9.9.9");}
    ActivityController<AppUpdateActivity> open(long code){Intent i=new Intent(RuntimeEnvironment.getApplication(),AppUpdateActivity.class).putExtra(AppUpdateActivity.EXTRA_MANIFEST,manifest(code).toJson());ActivityController<AppUpdateActivity> c=Robolectric.buildActivity(AppUpdateActivity.class,i).setup();opened.add(c);return c;}
    View find(View v,String text){if(v instanceof TextView&&text.contentEquals(((TextView)v).getText()))return v;if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int x=0;x<group.getChildCount();x++){View found=find(group.getChildAt(x),text);if(found!=null)return found;}}return null;}
    void await(AppUpdateActivity a,String label)throws Exception{long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(System.nanoTime()<deadline){Shadows.shadowOf(Looper.getMainLooper()).idle();if(find(a.getWindow().getDecorView(),label)!=null)return;Thread.sleep(10);}fail("Missing label "+label);}
    void click(AppUpdateActivity a){find(a.getWindow().getDecorView(),"업데이트").performClick();}
    File apk(AppUpdateActivity a){return new File(a.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"updates/notiva-update-999.apk");}
    void signing(AppUpdateActivity a,boolean match){
        org.robolectric.shadows.ShadowPackageManager pm=Shadows.shadowOf(a.getPackageManager());
        PackageInfo installed=pm.getInternalMutablePackageInfo(a.getPackageName());installed.signingInfo=new SigningInfo();Shadows.shadowOf(installed.signingInfo).setSignatures(new Signature[]{new Signature(new byte[]{1,2,3})});
        PackageInfo archive=new PackageInfo();archive.packageName=a.getPackageName();archive.setLongVersionCode(999);archive.signingInfo=new SigningInfo();Shadows.shadowOf(archive.signingInfo).setSignatures(new Signature[]{new Signature(match?new byte[]{1,2,3}:new byte[]{4,5,6})});pm.setPackageArchiveInfo(apk(a).getAbsolutePath(),archive);
    }
    @Test public void openingNeverDownloadsBeforeUserClick(){AppUpdateActivity a=open(999).get();assertNotNull(find(a.getWindow().getDecorView(),"업데이트"));assertEquals(0,transfers.get());assertNull(Shadows.shadowOf(a).getNextStartedActivity());}
    @Test public void rejectsInstalledOrOlderRelease(){AppUpdateActivity a=open(1).get();assertNotNull(find(a.getWindow().getDecorView(),"최신 버전을 사용하고 있어요."));assertNull(find(a.getWindow().getDecorView(),"업데이트"));}
    @Test public void verifiedDownloadOpensInstallerOnceAndCancelDoesNotReopen()throws Exception{ActivityController<AppUpdateActivity> c=open(999);AppUpdateActivity a=c.get();signing(a,true);Shadows.shadowOf(a.getPackageManager()).setCanRequestPackageInstalls(true);click(a);await(a,"설치하기");Intent i=Shadows.shadowOf(a).getNextStartedActivity();assertNotNull(i);assertEquals(Intent.ACTION_VIEW,i.getAction());assertEquals("content",i.getData().getScheme());assertNotEquals(0,i.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION);c.pause().resume();await(a,"설치하기");assertNull(Shadows.shadowOf(a).getNextStartedActivity());assertEquals(1,transfers.get());}
    @Test public void wrongSignerNeverLaunchesInstaller()throws Exception{AppUpdateActivity a=open(999).get();signing(a,false);Shadows.shadowOf(a.getPackageManager()).setCanRequestPackageInstalls(true);click(a);await(a,"다시 다운로드");assertNull(Shadows.shadowOf(a).getNextStartedActivity());assertFalse(apk(a).exists());}
    @Test public void deniedPermissionDoesNotReopenSettings()throws Exception{ActivityController<AppUpdateActivity> c=open(999);AppUpdateActivity a=c.get();signing(a,true);Shadows.shadowOf(a.getPackageManager()).setCanRequestPackageInstalls(false);click(a);await(a,"설치 허용");assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Shadows.shadowOf(a).getNextStartedActivity().getAction());c.pause().resume();await(a,"설치 허용");assertNull(Shadows.shadowOf(a).getNextStartedActivity());}
    @Test public void grantingPermissionReverifiesBeforeInstaller()throws Exception{ActivityController<AppUpdateActivity> c=open(999);AppUpdateActivity a=c.get();signing(a,true);Shadows.shadowOf(a.getPackageManager()).setCanRequestPackageInstalls(false);click(a);await(a,"설치 허용");Shadows.shadowOf(a).getNextStartedActivity();c.pause();Shadows.shadowOf(a.getPackageManager()).setCanRequestPackageInstalls(true);c.resume();await(a,"설치하기");assertEquals(Intent.ACTION_VIEW,Shadows.shadowOf(a).getNextStartedActivity().getAction());}
    @Test public void modifiedFileDuringPermissionSettingsNeverInstalls()throws Exception{ActivityController<AppUpdateActivity> c=open(999);AppUpdateActivity a=c.get();signing(a,true);Shadows.shadowOf(a.getPackageManager()).setCanRequestPackageInstalls(false);click(a);await(a,"설치 허용");Shadows.shadowOf(a).getNextStartedActivity();c.pause();Files.write(apk(a).toPath(),new byte[]{'x','y','z'});Shadows.shadowOf(a.getPackageManager()).setCanRequestPackageInstalls(true);c.resume();await(a,"다시 다운로드");assertNull(Shadows.shadowOf(a).getNextStartedActivity());}
    @Test public void pauseCancelsActiveTransferAndNeverInstallsInBackground()throws Exception{hold=true;ActivityController<AppUpdateActivity> c=open(999);AppUpdateActivity a=c.get();click(a);long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);while(transfers.get()==0&&System.nanoTime()<until)Thread.sleep(10);c.pause();await(a,"다시 다운로드");assertTrue(cancelled.get());assertFalse(apk(a).exists());assertNull(Shadows.shadowOf(a).getNextStartedActivity());c.resume();}
    @Test public void offlineDownloadOffersRetryWithoutInstaller()throws Exception{fail=true;AppUpdateActivity a=open(999).get();click(a);await(a,"다시 다운로드");assertNull(Shadows.shadowOf(a).getNextStartedActivity());}
}
