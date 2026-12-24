package com.oso.gameconsolehome.core;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import java.io.File;

/** What Android knows about an installed app, for the themes' information screens; blank if it's gone. */
public final class PackageFacts {
    public static final PackageFacts NONE = new PackageFacts("", 0, 0, 0, 0);

    public final String version;
    public final long installed, updated, sizeKb;
    public final int targetSdk;

    private PackageFacts(String version, long installed, long updated, long sizeKb, int targetSdk) {
        this.version = version;
        this.installed = installed;
        this.updated = updated;
        this.sizeKb = sizeKb;
        this.targetSdk = targetSdk;
    }

    public static PackageFacts of(PackageManager pm, String pkg) {
        try {
            PackageInfo info = pm.getPackageInfo(Catalog.realPackage(pkg), 0);
            ApplicationInfo ai = info.applicationInfo;
            return new PackageFacts(info.versionName != null ? info.versionName : "", info.firstInstallTime,
                    info.lastUpdateTime, ai != null ? apkBytes(ai) / 1024 : 0, ai != null ? ai.targetSdkVersion : 0);
        } catch (PackageManager.NameNotFoundException e) {
            return NONE;
        }
    }

    private static long apkBytes(ApplicationInfo ai) {
        long bytes = ai.sourceDir != null ? new File(ai.sourceDir).length() : 0;
        if (ai.splitSourceDirs != null) for (String split : ai.splitSourceDirs) bytes += new File(split).length();
        return bytes;
    }
}
