package com.novita.android;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.io.*;
import java.net.*;
import java.nio.file.Files;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=29)
public class BoundedApkDownloaderTest {
    final String url="https://github.com/leesh0829/Notiva_Android/releases/download/android-v9.9.9/App.apk";
    UpdateManifest manifest(){return new UpdateManifest(999,"9.9.9","com.novita.android",url,"ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",3,"https://github.com/leesh0829/Notiva_Android/releases/tag/android-v9.9.9");}
    HttpURLConnection response(byte[] data,int length)throws Exception{return new HttpURLConnection(new URL(url)){
        public void disconnect(){}public boolean usingProxy(){return false;}public void connect(){}
        public int getResponseCode(){return 200;}public int getContentLength(){return length;}
        public InputStream getInputStream(){return new ByteArrayInputStream(data);}
    };}
    File target()throws Exception{return new File(Files.createTempDirectory("bounded-apk").toFile(),"update.apk");}
    void rejects(HttpURLConnection c)throws Exception{File file=target();try{new BoundedApkDownloader(u->c).download(file,manifest());fail("Accepted invalid response");}catch(IOException expected){assertFalse(file.exists());assertFalse(new File(file+".part").exists());}}
    @Test public void exactKnownLengthDownloadSucceeds()throws Exception{File file=target();new BoundedApkDownloader(u->{try{return response(new byte[]{'a','b','c'},3);}catch(Exception e){throw new IOException(e);}}).download(file,manifest());assertArrayEquals(new byte[]{'a','b','c'},Files.readAllBytes(file.toPath()));}
    @Test public void unknownLengthCannotExceedDeclaredSize()throws Exception{rejects(response(new byte[]{'a','b','c','d'},-1));}
    @Test public void oversizedResponseIsRejectedBeforeReading()throws Exception{rejects(response(new byte[0],Integer.MAX_VALUE));}
    @Test public void shortOrCorruptResponseIsRejected()throws Exception{rejects(response(new byte[]{'a','b'},-1));rejects(response(new byte[]{'x','y','z'},3));}
    @Test public void cancellationIsEffectiveBeforeTransfer()throws Exception{BoundedApkDownloader d=new BoundedApkDownloader(u->{throw new AssertionError("cancelled request opened");});d.cancel();File file=target();try{d.download(file,manifest());fail("Accepted cancelled transfer");}catch(IOException expected){assertFalse(file.exists());}}
    @Test public void foreignRedirectIsRejected()throws Exception{try{BoundedApkDownloader.validateRedirect(new URL("https://evil.example/App.apk"));fail("Accepted foreign redirect");}catch(IOException expected){assertNotNull(expected.getMessage());}}
}
