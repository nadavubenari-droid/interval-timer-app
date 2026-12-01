package com.nadav.intervaltimer;

import android.content.Context;
import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Durable on-device storage + GitHub backup that keeps running after the screen closes. */
public final class Store {
    private Store() { }

    private static final Object FILE_LOCK = new Object();

    private static File file(Context c, String key) {
        String safe = key.replaceAll("[^A-Za-z0-9._-]", "_");
        return new File(c.getFilesDir(), safe + ".json");
    }

    public static void save(Context c, String key, String value) {
        synchronized (FILE_LOCK) {
            File f = file(c, key);
            if (value == null || value.isEmpty()) {
                f.delete();
                return;
            }
            File tmp = new File(f.getPath() + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(value.getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            } catch (Exception e) {
                return;
            }
            if (!tmp.renameTo(f)) {
                f.delete();
                tmp.renameTo(f);
            }
        }
    }

    public static String load(Context c, String key) {
        synchronized (FILE_LOCK) {
            File f = file(c, key);
            if (!f.exists()) return "";
            try (FileInputStream in = new FileInputStream(f)) {
                return readAll(in);
            } catch (Exception e) {
                return "";
            }
        }
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return bo.toString("UTF-8");
    }

    public interface Result { void done(boolean ok, String msg); }

    private static int lastCode;

    private static String http(String method, String url, String token, String body) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setRequestMethod(method);
        con.setConnectTimeout(20000);
        con.setReadTimeout(30000);
        con.setRequestProperty("Authorization", "Bearer " + token);
        con.setRequestProperty("Accept", "application/vnd.github+json");
        con.setRequestProperty("User-Agent", "IntervalTimer");
        if (body != null) {
            con.setDoOutput(true);
            con.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream os = con.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }
        lastCode = con.getResponseCode();
        InputStream is = lastCode >= 400 ? con.getErrorStream() : con.getInputStream();
        String res = is != null ? readAll(is) : "";
        con.disconnect();
        return res;
    }

    private static String msgOf(String json) {
        try { return new JSONObject(json).optString("message", ""); } catch (Exception e) { return ""; }
    }

    /** Uploads content to repo/path, creating a private repo if it does not exist. Runs on a background thread. */
    public static void githubBackup(String token, String repo, String path, String content, Result cb) {
        new Thread(() -> {
            try {
                String api = "https://api.github.com";
                http("GET", api + "/repos/" + repo, token, null);
                if (lastCode == 404) {
                    String name = repo.contains("/") ? repo.substring(repo.indexOf('/') + 1) : repo;
                    String body = new JSONObject().put("name", name).put("private", true)
                            .put("auto_init", true).put("description", "Interval Timer backup").toString();
                    String r = http("POST", api + "/user/repos", token, body);
                    if (lastCode != 201) throw new Exception("create repo " + lastCode + " " + msgOf(r));
                    Thread.sleep(1500);
                } else if (lastCode != 200) {
                    throw new Exception("GitHub " + lastCode);
                }
                String url = api + "/repos/" + repo + "/contents/" + URLEncoder.encode(path, "UTF-8").replace("+", "%20");
                String cur = http("GET", url, token, null);
                String sha = lastCode == 200 ? new JSONObject(cur).optString("sha", "") : "";
                JSONObject put = new JSONObject()
                        .put("message", "backup " + System.currentTimeMillis())
                        .put("content", Base64.encodeToString(content.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
                if (!sha.isEmpty()) put.put("sha", sha);
                String r = http("PUT", url, token, put.toString());
                if (lastCode != 200 && lastCode != 201) throw new Exception("GitHub " + lastCode + " " + msgOf(r));
                cb.done(true, "");
            } catch (Exception e) {
                cb.done(false, String.valueOf(e.getMessage()));
            }
        }).start();
    }
}
