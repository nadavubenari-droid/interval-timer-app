package com.nadav.intervaltimer;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.window.OnBackInvokedDispatcher;

import org.json.JSONObject;

public class MainActivity extends Activity {

    private WebView web;
    private static final int REQ_RINGTONE = 77;
    private static final int REQ_EXPORT = 78;
    private static final int REQ_IMPORT = 79;
    private static final int REQ_SHOT = 80;
    private String pendingExport = null;
    private String pickSlot = "Work";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF080B12);
        web = new WebView(this);
        web.setBackgroundColor(0xFF080B12);
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets i = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.ime() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);

        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        // a workout that was running before an update / restart continues where it was
        if (TimerService.restoreIfStopped(this)) {
            try {
                startForegroundService(new Intent(this, TimerService.class).setAction(TimerService.A_RESTORE));
            } catch (Exception ignored) {
            }
        }
        web.loadUrl("file:///android_asset/index.html");

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::jsBack);
        }
    }

    private void jsBack() {
        web.evaluateJavascript("window.onAndroidBack && window.onAndroidBack()", null);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        jsBack();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_EXPORT) {
            boolean ok = false;
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingExport != null) {
                Uri u = data.getData();
                try {
                    getContentResolver().takePersistableUriPermission(u,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                } catch (Exception ignored) {
                }
                ok = writeTo(u, pendingExport);
                if (ok) getSharedPreferences("it", MODE_PRIVATE).edit().putString("backup_uri", u.toString()).apply();
            }
            pendingExport = null;
            web.evaluateJavascript("window.onExportDone && window.onExportDone(" + ok + "," + (resultCode == RESULT_OK) + ")", null);
            return;
        }
        if (requestCode == REQ_SHOT) {
            if (resultCode != RESULT_OK || data == null || data.getData() == null) {
                web.evaluateJavascript("window.onOcr && window.onOcr(null, true)", null);
                return;
            }
            runOcr(data.getData());
            return;
        }
        if (requestCode == REQ_IMPORT) {
            if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
            String text = null;
            try (java.io.InputStream is = getContentResolver().openInputStream(data.getData())) {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
                text = bo.toString("UTF-8");
            } catch (Exception ignored) {
            }
            web.evaluateJavascript("window.onImportFile && window.onImportFile(" + (text == null ? "null" : JSONObject.quote(text)) + ")", null);
            return;
        }
        if (requestCode != REQ_RINGTONE || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
        if (uri == null) return;
        String title = "";
        try {
            Ringtone r = RingtoneManager.getRingtone(this, uri);
            if (r != null) title = r.getTitle(this);
        } catch (Exception ignored) {
        }
        String js = "window.onRingtonePicked && window.onRingtonePicked(" + JSONObject.quote(pickSlot) + ","
                + JSONObject.quote(uri.toString()) + "," + JSONObject.quote(title) + ")";
        web.evaluateJavascript(js, null);
        Sound.play(this, "system", uri.toString());
    }

    @Override
    protected void onPause() {
        if (web != null) web.evaluateJavascript("window.onAppPause && window.onAppPause()", null);
        super.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        refreshTimerNotification();
    }

    private void refreshTimerNotification() {
        if (!TimerService.stateJson().contains("\"running\":true")) return;
        try {
            startService(new Intent(this, TimerService.class).setAction(TimerService.A_REFRESH));
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.evaluateJavascript("window.onAppResume && window.onAppResume()", null);
    }

    private void cmd(String action) {
        Intent it = new Intent(this, TimerService.class).setAction(action);
        try {
            startService(it);
        } catch (Exception ignored) {
        }
    }

    public class Bridge {
        @JavascriptInterface
        public void start(String planJson) {
            startAt(planJson, 0);
        }

        /** start the workout from a chosen point in the plan */
        @JavascriptInterface
        public void startAt(String planJson, int startIdx) {
            Intent it = new Intent(MainActivity.this, TimerService.class)
                    .setAction(TimerService.A_START).putExtra("plan", planJson).putExtra("startIdx", startIdx);
            startForegroundService(it);
        }

        @JavascriptInterface public void pause() { cmd(TimerService.A_PAUSE); }
        @JavascriptInterface public void resume() { cmd(TimerService.A_RESUME); }
        @JavascriptInterface public void skip() { cmd(TimerService.A_SKIP); }
        @JavascriptInterface public void stop() { cmd(TimerService.A_STOP); }
        @JavascriptInterface public void testBeep() { cmd(TimerService.A_TEST); }

        @JavascriptInterface
        public void setRemaining(double ms) {
            Intent it = new Intent(MainActivity.this, TimerService.class)
                    .setAction(TimerService.A_SETREM).putExtra("ms", (long) ms);
            try { startService(it); } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void addTime(int sec) {
            Intent it = new Intent(MainActivity.this, TimerService.class)
                    .setAction(TimerService.A_ADD).putExtra("sec", sec);
            try { startService(it); } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void exportFile(String fileName, String content) {
            pendingExport = content;
            runOnUiThread(() -> {
                Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json")
                        .putExtra(Intent.EXTRA_TITLE, fileName);
                try { startActivityForResult(it, REQ_EXPORT); } catch (Exception ignored) { }
            });
        }

        /** "" if no remembered file, otherwise its display name */
        @JavascriptInterface
        public String backupTarget() {
            Uri u = savedBackupUri();
            if (u == null) return "";
            String n = displayName(u);
            if (n == null) return ""; // file was deleted
            return n;
        }

        @JavascriptInterface
        public void writeBackup(String content) {
            new Thread(() -> {
                Uri u = savedBackupUri();
                boolean ok = u != null && writeTo(u, content);
                runOnUiThread(() -> web.evaluateJavascript(
                        "window.onExportDone && window.onExportDone(" + ok + ",true," + !ok + ")", null));
            }).start();
        }

        @JavascriptInterface
        public void forgetBackupTarget() {
            getSharedPreferences("it", MODE_PRIVATE).edit().remove("backup_uri").apply();
        }

        @JavascriptInterface
        public boolean shareBackup(String content) {
            java.io.File f = BackupProvider.file(MainActivity.this);
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
                out.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (Exception e) {
                return false;
            }
            Uri u = BackupProvider.uri();
            Intent send = new Intent(Intent.ACTION_SEND)
                    .setType("application/json")
                    .putExtra(Intent.EXTRA_STREAM, u)
                    .putExtra(Intent.EXTRA_SUBJECT, BackupProvider.NAME)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(android.content.ClipData.newRawUri(BackupProvider.NAME, u));
            Intent chooser = Intent.createChooser(send, BackupProvider.NAME)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            runOnUiThread(() -> {
                try { startActivity(chooser); } catch (Exception ignored) { }
            });
            return true;
        }

        @JavascriptInterface
        public void setLog(int target, int reps, int rir) {
            TimerService.setLog(target, reps, rir);
        }

        @JavascriptInterface
        public void setKg(int target, double kg) {
            TimerService.setKg(target, kg);
        }

        @JavascriptInterface
        public void pickScreenshot() {
            runOnUiThread(() -> {
                Intent it;
                if (Build.VERSION.SDK_INT >= 33) {
                    it = new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES).setType("image/*");
                } else {
                    it = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
                }
                try { startActivityForResult(it, REQ_SHOT); } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void importFile() {
            runOnUiThread(() -> {
                Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("*/*")
                        .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "application/octet-stream"});
                try { startActivityForResult(it, REQ_IMPORT); } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void previewSound(String name, String uri) {
            Sound.play(MainActivity.this, name, uri);
        }

        @JavascriptInterface
        @SuppressWarnings("deprecation")
        public void pickRingtone(String slot, String currentUri) {
            pickSlot = slot;
            runOnUiThread(() -> {
                Intent it = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "\u05E6\u05DC\u05D9\u05DC \u05E1\u05D5\u05E3 \u05D8\u05D9\u05D9\u05DE\u05E8");
                if (currentUri != null && !currentUri.isEmpty()) {
                    it.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(currentUri));
                }
                try {
                    startActivityForResult(it, REQ_RINGTONE);
                } catch (Exception ignored) {
                }
            });
        }

        @JavascriptInterface
        public void saveData(String key, String value) {
            Store.save(MainActivity.this, key, value);
        }

        @JavascriptInterface
        public String loadData(String key) {
            return Store.load(MainActivity.this, key);
        }

        @JavascriptInterface
        public void githubBackup(String token, String repo, String path, String content) {
            Store.githubBackup(token, repo, path, content, (ok, msg) -> runOnUiThread(() -> {
                if (web == null) return;
                String js = "window.onGhResult && window.onGhResult(" + ok + "," + JSONObject.quote(msg) + ")";
                web.evaluateJavascript(js, null);
            }));
        }

        @JavascriptInterface
        public String getState() {
            return TimerService.stateJson();
        }

        @JavascriptInterface
        public void saveSettings(String json) {
            getSharedPreferences("it", MODE_PRIVATE).edit().putString("settings", json).apply();
        }

        @JavascriptInterface
        public void keepScreenOn(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        @JavascriptInterface
        public void exit() {
            runOnUiThread(() -> moveTaskToBack(true));
        }

        @JavascriptInterface
        public void share(String text) {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, text);
            Intent chooser = Intent.createChooser(send, getString(R.string.share));
            runOnUiThread(() -> startActivity(chooser));
        }

        @JavascriptInterface
        public String islandInfo() {
            return TimerService.islandInfo(MainActivity.this);
        }

        @JavascriptInterface
        public void openBattery() {
            runOnUiThread(() -> {
                try {
                    Intent it = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(it);
                } catch (Exception e) {
                    openAppSettings();
                }
            });
        }

        @JavascriptInterface
        public void openNotifications() {
            runOnUiThread(() -> {
                try {
                    Intent it = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                    startActivity(it);
                } catch (Exception e) {
                    openAppSettings();
                }
            });
        }

        @JavascriptInterface
        public void openAppInfo() {
            runOnUiThread(MainActivity.this::openAppSettings);
        }
    }

    /** Reads all text + positions from an image with ML Kit (offline) and hands them to the web UI. */
    private void runOcr(Uri u) {
        try {
            final com.google.mlkit.vision.common.InputImage img =
                    com.google.mlkit.vision.common.InputImage.fromFilePath(this, u);
            com.google.mlkit.vision.text.TextRecognizer rec = com.google.mlkit.vision.text.TextRecognition.getClient(
                    com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS);
            rec.process(img)
                    .addOnSuccessListener(text -> {
                        String json = "null";
                        try {
                            org.json.JSONArray arr = new org.json.JSONArray();
                            for (com.google.mlkit.vision.text.Text.TextBlock b : text.getTextBlocks()) {
                                for (com.google.mlkit.vision.text.Text.Line l : b.getLines()) {
                                    for (com.google.mlkit.vision.text.Text.Element e : l.getElements()) {
                                        android.graphics.Rect r = e.getBoundingBox();
                                        if (r == null) continue;
                                        arr.put(new JSONObject().put("t", e.getText())
                                                .put("l", r.left).put("t0", r.top).put("r", r.right).put("b", r.bottom));
                                    }
                                }
                            }
                            json = new JSONObject().put("w", img.getWidth()).put("h", img.getHeight())
                                    .put("els", arr).toString();
                        } catch (Exception ignored) {
                        }
                        web.evaluateJavascript("window.onOcr && window.onOcr(" + JSONObject.quote(json) + ")", null);
                        rec.close();
                    })
                    .addOnFailureListener(e -> {
                        web.evaluateJavascript("window.onOcr && window.onOcr(null)", null);
                        rec.close();
                    });
        } catch (Exception e) {
            web.evaluateJavascript("window.onOcr && window.onOcr(null)", null);
        }
    }

    private boolean writeTo(Uri u, String content) {
        try (java.io.OutputStream os = getContentResolver().openOutputStream(u, "wt")) {
            if (os == null) return false;
            os.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            os.flush();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** The backup file chosen last time, if we can still write to it. */
    private Uri savedBackupUri() {
        String s = getSharedPreferences("it", MODE_PRIVATE).getString("backup_uri", "");
        if (s.isEmpty()) return null;
        Uri u = Uri.parse(s);
        for (android.content.UriPermission p : getContentResolver().getPersistedUriPermissions()) {
            if (p.getUri().equals(u) && p.isWritePermission()) return u;
        }
        return null;
    }

    private String displayName(Uri u) {
        try (android.database.Cursor c = getContentResolver().query(u,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {
        }
        return null;
    }

    private void openAppSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception ignored) {
        }
    }
}
