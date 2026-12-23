package com.novita.android;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/** Checks release integrity and update identity before handing an APK to Android. */
final class UpdatePackageVerifier {
    private UpdatePackageVerifier() {}

    static void verify(File file, UpdateManifest manifest, PackageManager packages, String packageName) throws IOException {
        verifyFile(file, manifest);
        try {
            int flags=android.os.Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
            PackageInfo installed = packages.getPackageInfo(packageName, flags);
            PackageInfo archive = packages.getPackageArchiveInfo(file.getAbsolutePath(), flags);
            if (archive == null) throw new IOException("설치 파일을 읽을 수 없어요.");
            verifyIdentity(manifest, packageName, version(installed), archive.packageName,
                    version(archive), certificates(installed), certificates(archive));
        } catch (PackageManager.NameNotFoundException | RuntimeException error) {
            throw new IOException("앱 서명을 확인할 수 없어요.", error);
        }
    }

    static void verifyFile(File file, UpdateManifest manifest) throws IOException {
        if (!file.isFile() || file.length() != manifest.size) throw new IOException("다운로드한 파일 크기가 일치하지 않아요.");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (FileInputStream input = new FileInputStream(file)) {
                byte[] buffer = new byte[32 * 1024];
                int read;
                while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
            }
            StringBuilder actual = new StringBuilder(64);
            for (byte value : digest.digest()) actual.append(String.format(java.util.Locale.ROOT, "%02x", value & 255));
            if (!actual.toString().equalsIgnoreCase(manifest.sha256)) throw new IOException("다운로드한 파일의 무결성을 확인하지 못했어요.");
        } catch (NoSuchAlgorithmException error) {
            throw new IOException("파일 검증을 지원하지 않는 기기예요.", error);
        }
    }

    static void verifyIdentity(UpdateManifest manifest, String installedPackage, long installedVersion,
                               String archivePackage, long archiveVersion, byte[][] installedCertificates,
                               byte[][] archiveCertificates) throws IOException {
        if (!"com.novita.android".equals(installedPackage) || !installedPackage.equals(manifest.packageName)
                || !installedPackage.equals(archivePackage)) throw new IOException("Notiva 설치 파일이 아니에요.");
        if (archiveVersion != manifest.versionCode || archiveVersion <= installedVersion)
            throw new IOException("업데이트 버전이 일치하지 않아요.");
        if (!sameCertificates(installedCertificates, archiveCertificates))
            throw new IOException("현재 앱과 설치 파일의 서명이 달라요. 같은 서명으로 배포한 파일이 필요해요.");
    }

    static boolean sameCertificates(byte[][] first, byte[][] second) {
        if (first == null || second == null || first.length == 0 || first.length != second.length) return false;
        boolean[] matched = new boolean[second.length];
        for (byte[] certificate : first) {
            if (certificate == null || certificate.length == 0) return false;
            boolean found = false;
            for (int i = 0; i < second.length; i++) {
                if (!matched[i] && Arrays.equals(certificate, second[i])) { matched[i] = true; found = true; break; }
            }
            if (!found) return false;
        }
        return true;
    }

    static long version(PackageInfo info){return android.os.Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;}

    private static byte[][] certificates(PackageInfo info) {
        Signature[] signatures;
        if(android.os.Build.VERSION.SDK_INT>=28){
            if(info.signingInfo==null)return null;
            signatures=info.signingInfo.getApkContentsSigners();
        }else signatures=info.signatures;
        if (signatures == null) return null;
        byte[][] certificates = new byte[signatures.length][];
        for (int i = 0; i < signatures.length; i++) certificates[i] = signatures[i].toByteArray();
        return certificates;
    }
}
