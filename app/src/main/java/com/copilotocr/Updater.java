package com.copilotocr;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Updates Copiloto from inside the app: asks GitHub for the latest build, downloads the APK and hands it to
 * Android's own installer, which shows its usual "Update" prompt. Same signing key every build, so settings,
 * zones and history stay. Nothing about the driver is sent anywhere: it only reads the public release page.
 */
public final class Updater {
    private Updater() {}

    private static final String LATEST = "https://api.github.com/repos/manguitoverde-a11y/CopilotoCR/releases/latest";
    static final String ACTION_STATUS = "com.copilotocr.INSTALL_STATUS";

    public static final class Release {
        public int build;
        public String apkUrl;
        public long size;
    }

    /** Builds are tagged "build-N"; N is also the app's versionCode. Runs on a background thread. */
    public static Release latest() throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(LATEST).openConnection();
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "CopilotoCR");
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        try (InputStream in = c.getInputStream()) {
            JSONObject j = new JSONObject(new String(readAll(in), "UTF-8"));
            Release r = new Release();
            r.build = Integer.parseInt(j.getString("tag_name").replaceAll("\\D", ""));
            JSONArray assets = j.getJSONArray("assets");
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                if (a.getString("name").endsWith(".apk")) {
                    r.apkUrl = a.getString("browser_download_url");
                    r.size = a.optLong("size", -1);
                }
            }
            return r.apkUrl == null ? null : r;
        } finally {
            c.disconnect();
        }
    }

    public static int currentBuild(Context ctx) {
        try {
            return (int) (Build.VERSION.SDK_INT >= 28
                    ? ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).getLongVersionCode()
                    : ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionCode);
        } catch (Exception e) { return 0; }
    }

    /** Android asks once whether Copiloto may install updates. */
    public static boolean canInstall(Context ctx) {
        return Build.VERSION.SDK_INT < 26 || ctx.getPackageManager().canRequestPackageInstalls();
    }

    public static Intent installPermissionIntent(Context ctx) {
        return new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.getPackageName()));
    }

    public interface Progress { void on(int percent); }

    /** Downloads straight into an installer session and commits it. Background thread. */
    public static void install(Context ctx, Release r, Progress progress) throws Exception {
        PackageInstaller pi = ctx.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(ctx.getPackageName());
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        int id = pi.createSession(params);
        PackageInstaller.Session s = pi.openSession(id);
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(r.apkUrl).openConnection();
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "CopilotoCR");
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            long total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : r.size;
            try (InputStream in = c.getInputStream(); OutputStream out = s.openWrite("copiloto.apk", 0, total > 0 ? total : -1)) {
                byte[] buf = new byte[64 * 1024];
                long done = 0;
                int n, last = -1;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    done += n;
                    int pct = total > 0 ? (int) (100 * done / total) : -1;
                    if (pct != last) { last = pct; progress.on(pct); }
                }
                s.fsync(out);
            }
            Intent status = new Intent(ACTION_STATUS).setPackage(ctx.getPackageName());
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            s.commit(PendingIntent.getBroadcast(ctx, id, status, flags).getIntentSender());
        } catch (Exception e) {
            s.abandon();
            throw e;
        } finally {
            s.close();
            if (c != null) c.disconnect();
        }
    }

    /** Android's answer: show its confirmation screen, or report a failure. */
    public static class StatusReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(confirm);
                }
            } else if (st != PackageInstaller.STATUS_SUCCESS) {
                new Store(ctx).setDiag("error", "update: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            }
        }
    }

    private static byte[] readAll(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        return b.toByteArray();
    }
}
