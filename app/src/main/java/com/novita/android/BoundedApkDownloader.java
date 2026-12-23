package com.novita.android;

import java.io.*;
import java.net.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Foreground-only, cancellable APK transfer; never writes more than the declared size. */
final class BoundedApkDownloader implements AppUpdateActivity.Transfer {
    interface Connections { HttpURLConnection open(URL url) throws IOException; }
    private final Connections connections;
    private final AtomicBoolean cancelled=new AtomicBoolean();
    private volatile HttpURLConnection active;
    BoundedApkDownloader(){this(url->(HttpURLConnection)url.openConnection());}
    BoundedApkDownloader(Connections connections){this.connections=connections;}
    @Override public void cancel(){cancelled.set(true);HttpURLConnection c=active;if(c!=null)c.disconnect();}
    @Override public void download(File target,UpdateManifest manifest)throws IOException {
        if(manifest.size<=0||manifest.size>512L*1024*1024)throw new IOException("Invalid APK size");
        UpdateManifest.validateReleaseUrl(manifest.apkUrl,true);
        File partial=new File(target.getPath()+".part");
        boolean complete=false;
        try {
            URL url=new URL(manifest.apkUrl);
            for(int redirects=0;redirects<=4;redirects++){
                checkCancelled();
                HttpURLConnection connection=connections.open(url);active=connection;
                try {
                    connection.setConnectTimeout(15000);connection.setReadTimeout(15000);connection.setInstanceFollowRedirects(false);
                    connection.setRequestProperty("User-Agent","Notiva-Android-Updater");connection.setRequestProperty("Accept-Encoding","identity");
                    int status=connection.getResponseCode();
                    if(status==301||status==302||status==303||status==307||status==308){
                        String location=connection.getHeaderField("Location");if(location==null)throw new IOException("Missing redirect");
                        url=new URL(url,location);validateRedirect(url);continue;
                    }
                    if(status!=200)throw new IOException("APK download HTTP "+status);
                    // API1 method: APK/JSON caps fit a signed 32-bit length. Unknown/overflow lengths still stream through the hard cap.
                    int declared=connection.getContentLength();
                    if(declared>=0&&declared!=manifest.size)throw new IOException("APK response size mismatch");
                    long total=0;
                    try(InputStream input=connection.getInputStream();FileOutputStream output=new FileOutputStream(partial)){
                        byte[] buffer=new byte[32768];
                        while(true){
                            checkCancelled();int count=input.read(buffer,0,(int)Math.min(buffer.length,manifest.size-total+1));
                            if(count<0)break;
                            checkCancelled();total+=count;
                            if(total>manifest.size)throw new IOException("APK response exceeds declared size");
                            output.write(buffer,0,count);
                        }
                    }
                    checkCancelled();UpdatePackageVerifier.verifyFile(partial,manifest);
                    if(target.exists()&&!target.delete())throw new IOException("Cannot replace cached APK");
                    if(!partial.renameTo(target))throw new IOException("Cannot finalize APK");
                    complete=true;return;
                }finally{active=null;connection.disconnect();}
            }
            throw new IOException("Too many APK redirects");
        }finally{if(!complete&&partial.exists())partial.delete();}
    }
    private void checkCancelled()throws IOException{if(cancelled.get()||Thread.currentThread().isInterrupted())throw new IOException("Download cancelled");}
    static void validateRedirect(URL url)throws IOException{
        try{
            URI uri=url.toURI();String host=uri.getHost();
            if(!"https".equals(uri.getScheme())||uri.getRawUserInfo()!=null||uri.getRawFragment()!=null||uri.getPort()!=-1
                ||!("github.com".equals(host)||"release-assets.githubusercontent.com".equals(host)||"objects.githubusercontent.com".equals(host)))throw new IOException("Untrusted APK redirect");
            if("github.com".equals(host))UpdateManifest.validateReleaseUrl(url.toString(),true);
        }catch(URISyntaxException error){throw new IOException("Invalid APK URL",error);}
    }
}
