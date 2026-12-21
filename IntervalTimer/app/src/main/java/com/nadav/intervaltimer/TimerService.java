package com.nadav.intervaltimer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;


import java.lang.reflect.Method;

/**
 * Runs the whole workout clock natively so it keeps going with the screen off.
 * The web UI sends the list of phases, then polls stateJson().
 */
public class TimerService extends Service {

    public static final String A_START = "it.START";
    public static final String A_PAUSE = "it.PAUSE";
    public static final String A_RESUME = "it.RESUME";
    public static final String A_TOGGLE = "it.TOGGLE";
    public static final String A_SKIP = "it.SKIP";
    public static final String A_ADD = "it.ADD";
    public static final String A_SETREM = "it.SETREM";
    public static final String A_STOP = "it.STOP";
    public static final String A_TEST = "it.TEST";
    public static final String A_LOG = "it.LOG";
    public static final String A_ADD30 = "it.ADD30";
    public static final String A_LOGALL = "it.LOGALL";
    public static final String A_REFRESH = "it.REFRESH";
    public static final String A_RESTORE = "it.RESTORE";

    private static final String CH_LIVE = "live_timer";
    private static final String CH_DONE = "workout_done";
    private static final int NID = 4217;
    private static final int NID_DONE = 4218;
    public static final long MAX_PAUSE = 5 * 60 * 1000L;
    private static final String DOT = " \u00B7 ";
    private static final String RLM = "\u200F"; // right-to-left mark

    // ---- shared state (guarded by L) ----
    private static final Object L = new Object();
    private static JSONArray plan = new JSONArray();
    private static int idx = -1;
    private static boolean running = false;
    private static boolean finished = false;
    private static boolean paused = false;
    private static boolean ringing = false;
    private static long ringStart;
    private static final long MAX_RING = 10 * 60 * 1000L;
    private static final long RING_MS = 10000L; // longest an end-of-timer sound plays before the next timer starts by itself
    private static final long FADE_MS = 5000L;  // volume fades out over the last FADE_MS of it
    private static final long PREP_RING_MS = 5000L; // how long the end sound of a "get ready" timer plays before the set starts
    private static long phaseStart, phaseDur, pausedAccum, pauseStart;
    private static long[] recStart = new long[0], recEnd = new long[0], recPaused = new long[0];
    /** reps / RIR typed into the notification during a rest: { "phaseIdx": {"reps":8,"rir":2,"t":ms} } */
    private static JSONObject nlogs = new JSONObject();

    // ---- service-only ----
    private Handler h;
    private PowerManager.WakeLock wl;
    private AudioManager am;
    private AudioFocusRequest afr;
    private boolean focusHeld = false;
    private int lastTick = -1;
    private long lastNotifKey = Long.MIN_VALUE;
    private String ringKind = "work";

    /** repeats the end sound until the user presses Next */
    private final Runnable ringLoop = new Runnable() {
        @Override
        public void run() {
            boolean r;
            long started;
            synchronized (L) { r = running && ringing; started = ringStart; }
            if (!r) return;
            if (SystemClock.elapsedRealtime() - started > MAX_RING) { Sound.stopLoop(); return; } // safety: 10 min
            vibrate(new long[]{0, 250, 120, 400});
            h.postDelayed(this, 2500);
        }
    };

    private final Runnable abandonFocus = () -> {
        if (afr != null && focusHeld) {
            am.abandonAudioFocusRequest(afr);
            focusHeld = false;
        }
    };

    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            tick();
            boolean r;
            synchronized (L) { r = running; }
            if (r) h.postDelayed(this, 200);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        h = new Handler(Looper.getMainLooper());
        am = getSystemService(AudioManager.class);
        createChannels();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent it, int flags, int startId) {
        String a = it != null ? it.getAction() : null;
        if (a == null) {
            // restarted by the system after the process was killed: pick the workout up again
            if (!isRunning() && !resumeFromSnapshot()) stopSelf();
            return START_NOT_STICKY;
        }
        if (A_RESTORE.equals(a)) {
            if (!resumeFromSnapshot()) stopSelf();
            return START_STICKY;
        }
        switch (a) {
            case A_START:
                startPlan(it.getStringExtra("plan"), it.getIntExtra("startIdx", 0));
                break;
            case A_PAUSE:
                doPause();
                break;
            case A_RESUME:
                doResume();
                break;
            case A_TOGGLE:
                if (isRinging()) {
                    synchronized (L) { stopRing(); endPhase(true); }
                    releaseFocusSoon(250);
                } else if (isPaused()) doResume(); else doPause();
                break;
            case A_SKIP:
                synchronized (L) {
                    if (running) {
                        boolean wasRinging = ringing;
                        stopRing();
                        endPhase(true);
                        if (wasRinging) releaseFocusSoon(250);
                    }
                }
                break;
            case A_REFRESH:
                // app went to background/foreground: repost right away so the Super Island shows immediately
                if (isRunning()) { synchronized (L) { lastNotifKey = Long.MIN_VALUE; } reviveIsland(); }
                break;
            case A_LOGALL:
                logAll(it.getStringExtra("data"));
                reviveIsland();
                break;
            case A_ADD30:
                addTime(30);
                break;
            case A_LOG:
                logFromNotification(it);
                break;
            case A_ADD:
                addTime(it.getIntExtra("sec", 0));
                break;
            case A_SETREM:
                setRemaining(it.getLongExtra("ms", 0));
                break;
            case A_STOP:
                stopAll();
                break;
            case A_TEST:
                requestFocus();
                beepEnd("work");
                vibrate(new long[]{0, 220, 120, 380});
                h.postDelayed(() -> { if (!isRunning()) stopSelf(); }, 4000);
                break;
            default:
                if (!isRunning()) stopSelf();
        }
        if (it.getBooleanExtra("fromNotif", false)) reviveIsland();
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        abandonFocus.run();
        releaseWake();
        super.onDestroy();
    }

    // ================= timer logic =================

    private static boolean isRunning() { synchronized (L) { return running; } }
    private static boolean isPaused() { synchronized (L) { return paused; } }
    private static boolean isRinging() { synchronized (L) { return ringing; } }

    /** must hold L */
    private void stopRing() {
        ringing = false;
        h.removeCallbacks(ringLoop);
        Sound.stopLoop();
    }

    /** must hold L — the "get ready" timer has its own bundled sound (about 5 s); everything else uses the chosen sound */
    private void playRingSound(String kind) {
        JSONObject cur = plan.optJSONObject(idx);
        if (cur != null && cur.optBoolean("prep")) {
            Sound.startRaw(this, R.raw.prep_end, false);
            return;
        }
        if (cur != null && !"rest".equals(cur.optString("kind"))) { // end of a set (or warm-up): bundled sound, repeats until the ring limit
            Sound.startRaw(this, R.raw.set_end, true);
            return;
        }
        String k = "rest".equals(kind) ? "Rest" : "Work";
        Sound.startLoop(this, settingStr("sound" + k, "beep"), settingStr("uri" + k, ""));
    }

    /** must hold L */
    private void startRing(String kind) {
        ringing = true;
        ringStart = SystemClock.elapsedRealtime();
        ringKind = kind;
        requestFocus();
        h.removeCallbacks(abandonFocus); // keep music paused while ringing
        playRingSound(kind);
        h.removeCallbacks(ringLoop);
        h.post(ringLoop);
        lastNotifKey = Long.MIN_VALUE;
    }

    private static long elapsed(long now) {
        long e = now - phaseStart - pausedAccum;
        if (paused) e -= (now - pauseStart);
        return Math.max(0, e);
    }

    private void startPlan(String json, int startIdx) {
        synchronized (L) {
            try {
                plan = new JSONArray(json == null ? "[]" : json);
            } catch (JSONException e) {
                plan = new JSONArray();
            }
            int n = plan.length();
            recStart = new long[n];
            recEnd = new long[n];
            recPaused = new long[n];
            nlogs = new JSONObject();
            running = n > 0;
            finished = false;
            paused = false;
            ringing = false;
            idx = (startIdx > 0 && startIdx < n) ? startIdx : 0; // chosen starting point
            if (running) beginPhase(SystemClock.elapsedRealtime());
        }
        Notification nt = build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(curNid, nt, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(curNid, nt);
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.cancel(NID_DONE);
        if (!isRunning()) {
            stopAll();
            return;
        }
        acquireWake();
        h.removeCallbacks(loop);
        h.post(loop);
    }

    /** must hold L */
    private void beginPhase(long now) {
        phaseStart = now;
        pausedAccum = 0;
        JSONObject ph = plan.optJSONObject(idx);
        phaseDur = ph != null ? ph.optLong("dur", 0) * 1000L : 0;
        recStart[idx] = System.currentTimeMillis();
        lastTick = -1;
        lastNotifKey = Long.MIN_VALUE;
    }

    /** must hold L */
    private void endPhase(boolean skipped) {
        long now = SystemClock.elapsedRealtime();
        if (paused) {
            pausedAccum += now - pauseStart;
            paused = false;
        }
        recEnd[idx] = System.currentTimeMillis();
        recPaused[idx] = pausedAccum;
        JSONObject endedPh = plan.optJSONObject(idx);
        String endedKind = endedPh != null ? endedPh.optString("kind", "work") : "work";
        idx++;
        if (idx >= plan.length()) {
            running = false;
            finished = true;
            persistState();
            if (!skipped) {
                requestFocus();
                beepFinish();
            } else {
                releaseFocusSoon(250);
            }
            vibrate(new long[]{0, 300, 150, 300, 150, 600});
            h.removeCallbacks(loop);
            releaseWake();
            stopForeground(STOP_FOREGROUND_REMOVE);
            postDone();
            h.postDelayed(this::stopSelf, 3000);
            return;
        }
        beginPhase(now);
        persistState();
        if (skipped) {
            vibrate(new long[]{0, 60});
        } else {
            requestFocus();
            beepEnd(endedKind);
            vibrate(new long[]{0, 250, 120, 400});
        }
        postNotif();
    }

    private void tick() {
        long now = SystemClock.elapsedRealtime();
        boolean notify = false;
        synchronized (L) {
            if (!running) return;
            if (paused) {
                // paused: no time limit, waits until "back to workout" in the app
            } else if (phaseDur > 0) {
                if (ringing) {
                    // the end sound plays up to RING_MS (the "get ready" one: 5 s), fading out over the last 5 s, then the next timer starts by itself
                    JSONObject cur = plan.optJSONObject(idx);
                    boolean prep = cur != null && cur.optBoolean("prep");
                    long over = now - ringStart;
                    long limit = prep ? PREP_RING_MS : RING_MS;
                    if (over >= limit) {
                        stopRing();
                        endPhase(true);
                        releaseFocusSoon(250);
                        return;
                    }
                    if (!prep && over > limit - FADE_MS) Sound.setVolume((limit - over) / (float) FADE_MS);
                }
                long rem = phaseDur - elapsed(now);
                if (rem <= 0 && !ringing) {
                    if (setting("ringLoop", true)) {
                        JSONObject ph = plan.optJSONObject(idx);
                        startRing(ph != null && "rest".equals(ph.optString("kind")) ? "rest" : "work");
                    } else {
                        endPhase(false);
                        return;
                    }
                }
                int sec = (int) Math.ceil(rem / 1000.0);
                if (!ringing && setting("ticks", true) && sec <= 3 && sec >= 1 && sec != lastTick) {
                    lastTick = sec;
                    if (sec == 3 || !focusHeld) requestFocus();
                    beepTick();
                }
            }
            // "steady buttons" mode: repost only when the state changes, so a slow tap is never interrupted by a redraw
            long key = setting("liveSeconds", true) ? notifKey(now)
                    : idx * 8L + (paused ? 1 : 0) + (ringing ? 2 : 0) - 9000000L;
            if (key != lastNotifKey) {
                lastNotifKey = key;
                notify = true;
            }
        }
        if (notify) postNotif();
    }

    /** must hold L \u2014 changes once per displayed second */
    private static long notifKey(long now) {
        if (ringing) return -5000000L - (now - ringStart) / 1000;
        if (paused) return -1000000L - (now - pauseStart) / 1000;
        if (phaseDur > 0) return (long) Math.ceil((phaseDur - elapsed(now)) / 1000.0);
        return 1000000L + elapsed(now) / 1000;
    }

    private void doPause() {
        synchronized (L) {
            if (!running || paused || ringing) return;
            paused = true;
            pauseStart = SystemClock.elapsedRealtime();
        }
        vibrate(new long[]{0, 60});
        postNotif();
    }

    private void doResume() {
        synchronized (L) {
            if (!running || !paused) return;
            long now = SystemClock.elapsedRealtime();
            pausedAccum += now - pauseStart;
            paused = false;
            lastTick = -1;
        }
        vibrate(new long[]{0, 60});
        postNotif();
    }

    private void addTime(int sec) {
        synchronized (L) {
            if (!running || phaseDur <= 0) return;
            long el = elapsed(SystemClock.elapsedRealtime());
            if (ringing) {
                if (sec <= 0) return;
                stopRing();
                phaseDur = el + sec * 1000L;
                releaseFocusSoon(200);
            } else {
                phaseDur = Math.max(el + 1000, phaseDur + sec * 1000L);
            }
            lastTick = -1;
            lastNotifKey = Long.MIN_VALUE;
        }
        postNotif();
    }

    /** Dragging the ring in the app: the time left becomes ms (at least 1 s). Works while paused; ends a ringing timer's alarm. */
    private void setRemaining(long ms) {
        synchronized (L) {
            if (!running || phaseDur <= 0) return;
            long el = elapsed(SystemClock.elapsedRealtime());
            if (ringing) {
                stopRing();
                releaseFocusSoon(200);
            }
            phaseDur = el + Math.max(1000L, ms);
            lastTick = -1;
            lastNotifKey = Long.MIN_VALUE;
        }
        postNotif();
    }

    private void stopAll() {
        synchronized (L) {
            if (running && idx >= 0 && idx < recEnd.length) {
                long now = SystemClock.elapsedRealtime();
                if (paused) {
                    pausedAccum += now - pauseStart;
                    paused = false;
                }
                recEnd[idx] = System.currentTimeMillis();
                recPaused[idx] = pausedAccum;
            }
            running = false;
            paused = false;
            ringing = false;
            h.removeCallbacks(ringLoop);
        }
        Sound.stopLoop();
        persistState();
        h.removeCallbacks(loop);
        abandonFocus.run();
        releaseWake();
        stopForeground(STOP_FOREGROUND_REMOVE);
        getSystemService(NotificationManager.class).cancel(NID);
        getSystemService(NotificationManager.class).cancel(NID_ALT);
        stopSelf();
    }

    // ================= state for the web UI =================

    public static String stateJson() {
        synchronized (L) {
            try {
                JSONObject o = new JSONObject();
                long now = SystemClock.elapsedRealtime();
                o.put("running", running);
                o.put("finished", finished);
                o.put("idx", idx);
                o.put("n", plan.length());
                o.put("paused", paused);
                o.put("ringing", ringing);
                if (running) {
                    long el = elapsed(now);
                    o.put("durMs", phaseDur);
                    o.put("elapsedMs", el);
                    o.put("remainingMs", phaseDur > 0 ? phaseDur - el : 0);
                    o.put("pausedForMs", paused ? now - pauseStart : 0);
                    o.put("overMs", ringing ? now - ringStart : 0);
                }
                JSONArray r = new JSONArray();
                for (int i = 0; i < recStart.length; i++) {
                    JSONArray x = new JSONArray();
                    x.put(recStart[i]);
                    x.put(recEnd[i]);
                    x.put(recPaused[i]);
                    r.put(x);
                }
                o.put("records", r);
                o.put("nlogs", nlogs);
                return o.toString();
            } catch (JSONException e) {
                return "{}";
            }
        }
    }

    private void persistState() {
        saveSnapshot();
        try {
            getSharedPreferences("it", MODE_PRIVATE).edit().putString("last_state", stateJson()).apply();
        } catch (Exception ignored) {
        }
    }

    private String settingStr(String key, String def) {
        try {
            SharedPreferences sp = getSharedPreferences("it", MODE_PRIVATE);
            String v = new JSONObject(sp.getString("settings", "{}")).optString(key, def);
            return v == null || v.isEmpty() ? def : v;
        } catch (Exception e) {
            return def;
        }
    }

    private boolean setting(String key, boolean def) {
        try {
            SharedPreferences sp = getSharedPreferences("it", MODE_PRIVATE);
            return new JSONObject(sp.getString("settings", "{}")).optBoolean(key, def);
        } catch (Exception e) {
            return def;
        }
    }

    // ================= notification / Super Island =================

    private void createChannels() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel live = new NotificationChannel(CH_LIVE, getString(R.string.ch_live),
                NotificationManager.IMPORTANCE_DEFAULT);
        live.setSound(null, null);
        live.enableVibration(false);
        live.setShowBadge(false);
        live.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(live);

        NotificationChannel done = new NotificationChannel(CH_DONE, getString(R.string.ch_done),
                NotificationManager.IMPORTANCE_DEFAULT);
        done.setSound(null, null);
        done.enableVibration(false);
        nm.createNotificationChannel(done);
    }

    private PendingIntent openPi() {
        Intent it = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(this, 0, it,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    // HyperOS stops showing a notification in the island once it was tapped. After any tap we
    // republish the timer under the other id, so the island counts as new and appears again.
    private static final int NID_ALT = 4219;
    private int curNid = NID;

    private void reviveIsland() {
        if (!isRunning()) return;
        int old = curNid;
        curNid = (curNid == NID) ? NID_ALT : NID;
        synchronized (L) { lastNotifKey = Long.MIN_VALUE; }
        saveSnapshot();
        try {
            Notification nt = build();
            if (Build.VERSION.SDK_INT >= 34) startForeground(curNid, nt, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(curNid, nt);
            getSystemService(NotificationManager.class).cancel(old);
        } catch (Exception e) {
            curNid = old;
            postNotif();
        }
    }

    private PendingIntent svcPi(String action, int req) {
        Intent it = new Intent(this, TimerService.class).setAction(action).putExtra("fromNotif", true);
        return PendingIntent.getService(this, req, it,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static String mmss(long ms) {
        long t = Math.max(0, ms) / 1000;
        long m = t / 60, s = t % 60;
        return m + ":" + (s < 10 ? "0" : "") + s;
    }

    private static long ceilSec(long ms) {
        return (long) Math.ceil(Math.max(0, ms) / 1000.0);
    }

    private void postNotif() {
        saveSnapshot();
        try {
            getSystemService(NotificationManager.class).notify(curNid, build());
        } catch (Exception ignored) {
        }
    }

    // ================= survive app updates / process restarts =================

    /** Full running state with wall-clock times, so it can be rebuilt in a new process. */
    private void saveSnapshot() {
        try {
            JSONObject o = new JSONObject();
            synchronized (L) {
                long nowE = SystemClock.elapsedRealtime(), nowW = System.currentTimeMillis();
                o.put("running", running);
                if (running) {
                    o.put("plan", plan.toString()).put("idx", idx).put("paused", paused).put("ringing", ringing)
                            .put("ringKind", ringKind).put("phaseDur", phaseDur).put("pausedAccum", pausedAccum)
                            .put("phaseStartW", nowW - (nowE - phaseStart))
                            .put("pauseStartW", nowW - (nowE - pauseStart))
                            .put("ringStartW", nowW - (nowE - ringStart))
                            .put("savedW", nowW);
                    JSONArray rs = new JSONArray(), re = new JSONArray(), rp = new JSONArray();
                    for (int i = 0; i < recStart.length; i++) { rs.put(recStart[i]); re.put(recEnd[i]); rp.put(recPaused[i]); }
                    o.put("recStart", rs).put("recEnd", re).put("recPaused", rp).put("nlogs", nlogs.toString());
                }
            }
            getSharedPreferences("it", MODE_PRIVATE).edit().putString("run_snapshot", o.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private static String restoredRingKind = "work";

    /**
     * Loads a saved running workout into memory (no-op if one is already running).
     * Called from the app's start so the UI sees the workout before it draws anything.
     */
    public static boolean restore(Context c) {
        synchronized (L) {
            if (running) return true;
            try {
                String raw = c.getSharedPreferences("it", Context.MODE_PRIVATE).getString("run_snapshot", "");
                if (raw.isEmpty()) return false;
                JSONObject o = new JSONObject(raw);
                if (!o.optBoolean("running")) return false;
                long nowE = SystemClock.elapsedRealtime(), nowW = System.currentTimeMillis();
                if (nowW - o.optLong("savedW", 0) > 6 * 60 * 60 * 1000L) return false; // too old, ignore
                plan = new JSONArray(o.optString("plan", "[]"));
                int n = plan.length();
                idx = o.optInt("idx", 0);
                if (n == 0 || idx < 0 || idx >= n) return false;
                paused = o.optBoolean("paused");
                ringing = o.optBoolean("ringing");
                restoredRingKind = o.optString("ringKind", "work");
                phaseDur = o.optLong("phaseDur", 0);
                pausedAccum = o.optLong("pausedAccum", 0);
                phaseStart = nowE - (nowW - o.optLong("phaseStartW", nowW));
                pauseStart = nowE - (nowW - o.optLong("pauseStartW", nowW));
                ringStart = nowE - (nowW - o.optLong("ringStartW", nowW));
                JSONArray rs = o.optJSONArray("recStart"), re = o.optJSONArray("recEnd"), rp = o.optJSONArray("recPaused");
                recStart = new long[n]; recEnd = new long[n]; recPaused = new long[n];
                for (int i = 0; i < n; i++) {
                    recStart[i] = rs != null ? rs.optLong(i) : 0;
                    recEnd[i] = re != null ? re.optLong(i) : 0;
                    recPaused[i] = rp != null ? rp.optLong(i) : 0;
                }
                nlogs = new JSONObject(o.optString("nlogs", "{}"));
                finished = false;
                running = true;
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }

    /** True only when a workout was not running in memory and was just loaded from disk. */
    public static boolean restoreIfStopped(Context c) {
        synchronized (L) { if (running) return false; }
        return restore(c);
    }

    /** Restarts the foreground timer for a restored workout (clock, notification, alarm if it was ringing). */
    private boolean resumeFromSnapshot() {
        if (!restore(this)) return false;
        Notification nt = build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(curNid, nt, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(curNid, nt);
        }
        acquireWake();
        synchronized (L) {
            lastNotifKey = Long.MIN_VALUE;
            lastTick = -1;
            if (ringing) {
                ringKind = restoredRingKind;
                requestFocus();
                h.removeCallbacks(abandonFocus);
                playRingSound(ringKind);
                h.removeCallbacks(ringLoop);
                h.post(ringLoop);
            }
        }
        h.removeCallbacks(loop);
        h.post(loop);
        return true;
    }

    private Notification build() {
        String title, label, next;
        long rem, el, dur, pausedFor, over;
        boolean p, rg;
        synchronized (L) {
            JSONObject ph = (idx >= 0 && idx < plan.length()) ? plan.optJSONObject(idx) : null;
            title = ph != null ? ph.optString("title", "") : "";
            label = ph != null ? ph.optString("label", "") : "";
            JSONObject nx = (idx + 1 < plan.length()) ? plan.optJSONObject(idx + 1) : null;
            next = nx != null ? nx.optString("label", "") : "\u05E1\u05D9\u05D5\u05DD"; // "סיום" after the last timer
            long now = SystemClock.elapsedRealtime();
            el = elapsed(now);
            dur = phaseDur;
            rem = dur - el;
            p = paused;
            pausedFor = p ? now - pauseStart : 0;
            rg = ringing;
            over = rg ? now - ringStart : 0;
        }
        if (title.isEmpty()) title = getString(R.string.app_name);
        int logTarget = restLogTarget();
        String logged = loggedText(logTarget);

        String time;
        String crit;
        if (rg) {
            // the timer keeps going below zero while it rings: -1, -2, -3...
            long os = Math.max(1, (long) Math.ceil(over / 1000.0));
            time = "-" + mmss(os * 1000);
            crit = "\u23F0-" + (os < 100 ? String.valueOf(os) : mmss(os * 1000));
        } else if (p) {
            time = mmss(pausedFor);
            long ps = pausedFor / 1000; // how long it has been paused, next to the pause symbol
            crit = "\u23F8" + (ps < 100 ? String.valueOf(ps) : mmss(pausedFor));
        } else if (dur > 0) {
            long s = ceilSec(rem);
            time = mmss(s * 1000);
            crit = s < 100 ? String.valueOf(s) : time;
        } else {
            time = mmss(el);
            crit = time;
        }
        // top line: time + current timer; second line: the exercise
        // steady-buttons mode: no frozen time in the text, the self-ticking timer in the header shows it
        boolean liveText = setting("liveSeconds", true);
        String cur = (rg ? "\u23F0 " : p ? "\u23F8 " : "") + (liveText ? time + " " : "") + label;
        String head = RLM + cur;
        String text = p ? title + DOT + getString(R.string.paused) : title;
        if (logged != null) text = text + DOT + logged;

        final boolean tapLog = !p && logTarget >= 0;
        Notification.Builder b = new Notification.Builder(this, CH_LIVE)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(head)
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setVisibility(Notification.VISIBILITY_PUBLIC);
        if (tapLog) b.setContentIntent(logPi(logTarget)); // tapping anywhere on the card = log set; otherwise not clickable
        // Buttons: pause / back-to-workout live only in the app. "Next" only once the timer has ended
        // (ringing), or for a set with no timer (manual) where it means "done".
        // At most one button. Ringing -> "Next" only; rest -> "Log set"; manual set -> "Done".
        // With one button, tapping the (expanded island) card does the same as the button.
        {
            String btn = null;
            PendingIntent btnPi = null;
            if (p) { btn = getString(R.string.resume); btnPi = svcPi(A_TOGGLE, 1); } // paused: card / button resume the workout
            else if (logTarget >= 0) { btn = getString(R.string.log_set); btnPi = logPi(logTarget); }
            else if (dur <= 0) { btn = getString(R.string.done_set); btnPi = svcPi(A_SKIP, 2); }
            if (btn != null) {
                b.addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_stat), btn, btnPi).build());
            }
        }

        if (rg) {
            b.setUsesChronometer(true).setWhen(System.currentTimeMillis() - over).setShowWhen(true);
        } else if (!p && dur > 0) {
            b.setUsesChronometer(true).setChronometerCountDown(true)
                    .setWhen(stableEnd(ceilSec(rem) * 1000)).setShowWhen(true);
        } else if (!p) {
            b.setUsesChronometer(true).setWhen(System.currentTimeMillis() - el).setShowWhen(true);
        } else {
            b.setShowWhen(false);
        }

        Bundle ex = new Bundle();
        // Android 16 Live Updates (status bar chip / Super Island on HyperOS 3)
        ex.putBoolean("android.requestPromotedOngoing", true);
        boolean live = setting("liveSeconds", true);
        if (live) ex.putString("android.shortCriticalText", crit); // otherwise the system chip shows the self-ticking timer
        // Xiaomi HyperOS focus notification (Super Island + always-on display)
        // HyperOS draws this as a real filled button in the island card (bigger, visible tap area)
        String btnKey = null, btnTitle = null;
        PendingIntent btnPi = null;
        // the expanded island is only a label and not clickable - except during a rest, where the whole card is the "log set" button
        if (!p && logTarget >= 0) { btnKey = "miui.focus.action_log"; btnTitle = getString(R.string.log_set); btnPi = logPi(logTarget); }
        if (live) ex.putString("miui.focus.param", focusJson(title, (rg ? "\u23F0 " : p ? "\u23F8 " : "") + label, next, time, crit, head, btnKey, btnTitle));
        if (btnKey != null) {
            Bundle acts = new Bundle();
            acts.putParcelable(btnKey, new Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_stat), btnTitle, btnPi).build());
            ex.putBundle("miui.focus.actions", acts);
        }
        Bundle pics = new Bundle();
        pics.putParcelable("miui.focus.pic_island", Icon.createWithResource(this, R.drawable.ic_island));
        ex.putBundle("miui.focus.pics", pics);
        b.addExtras(ex);
        return b.build();
    }

    /** During a rest: index of the set that just ended (to log), otherwise -1. */
    private static int restLogTarget() {
        synchronized (L) {
            if (!running || idx < 1 || idx >= plan.length()) return -1;
            JSONObject cur = plan.optJSONObject(idx), prev = plan.optJSONObject(idx - 1);
            if (cur == null || prev == null) return -1;
            if (!"rest".equals(cur.optString("kind"))) return -1;
            int j = idx - 1; // skip back over the rest before a "get ready" phase, to the set that ended
            while (j >= 0) {
                JSONObject q = plan.optJSONObject(j);
                if (q == null) return -1;
                if (!"rest".equals(q.optString("kind"))) return j;
                j--;
            }
            return -1;
        }
    }

    private String loggedText(int target) {
        if (target < 0) return null;
        JSONObject e;
        synchronized (L) { e = nlogs.optJSONObject(String.valueOf(target)); }
        if (e == null) return null;
        StringBuilder sb = new StringBuilder();
        if (e.has("reps")) sb.append(e.optInt("reps")).append(" ").append(getString(R.string.log_reps));
        if (e.has("rir")) {
            if (sb.length() > 0) sb.append(", ");
            int r = e.optInt("rir");
            sb.append("RIR ").append(r >= 5 ? "5+" : String.valueOf(r));
        }
        return sb.length() > 0 ? "\u2713 " + sb : null;
    }

    private PendingIntent logPi(int target) {
        String setLabel = "", exTitle = "";
        synchronized (L) {
            JSONObject ph = plan.optJSONObject(target);
            if (ph != null) { setLabel = ph.optString("label", ""); exTitle = ph.optString("title", ""); } // the set's own exercise
        }
        Intent it = new Intent(this, LogActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("target", target).putExtra("title", exTitle).putExtra("label", setLabel);
        return PendingIntent.getActivity(this, 20 + (target % 50), it,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Notification.Action logAction(int target) {
        return new Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.ic_stat), getString(R.string.log_set), logPi(target)).build();
    }

    /** label with n invisible em-spaces on each side */
    private static String pad(String label, int n) {
        StringBuilder sp = new StringBuilder();
        for (int i = 0; i < n; i++) sp.append('\u2003');
        return sp + label.trim() + sp;
    }

    private static long islandSeq = 0;
    private long lastEnd = 0;

    /** Chronometer end time that doesn't wobble between per-second updates (fewer changes = in-place redraws). */
    private long stableEnd(long remMs) {
        long end = System.currentTimeMillis() + Math.max(0, remMs);
        if (Math.abs(end - lastEnd) > 1500) lastEnd = end;
        return lastEnd;
    }

    /** All loggable sets (warm-ups + work sets) with planned/entered weight, reps, RIR for the popup table. */
    public static JSONArray logRows() {
        JSONArray out = new JSONArray();
        synchronized (L) {
            for (int i = 0; i < plan.length(); i++) {
                JSONObject ph = plan.optJSONObject(i);
                if (ph == null || "rest".equals(ph.optString("kind"))) continue;
                try {
                    JSONObject o = new JSONObject()
                            .put("i", i)
                            .put("title", ph.optString("title"))
                            .put("set", ph.optInt("set", 0))
                            .put("target", ph.optString("reps", ""))
                            .put("done", i < idx || (i == idx && !running));
                    JSONObject e = nlogs.optJSONObject(String.valueOf(i));
                    double kg = e != null && e.has("kg") ? e.optDouble("kg") : ph.optDouble("kg", -1);
                    if (!Double.isNaN(kg) && kg >= 0) o.put("kg", kg);
                    if (e != null && e.has("reps")) o.put("reps", e.optInt("reps"));
                    if (e != null && e.has("rir")) o.put("rir", e.optInt("rir"));
                    out.put(o);
                } catch (Exception ignored) {
                }
            }
        }
        return out;
    }

    public static void setKg(int target, double kg) {
        synchronized (L) {
            try {
                JSONObject e = nlogs.optJSONObject(String.valueOf(target));
                if (e == null) { e = new JSONObject(); nlogs.put(String.valueOf(target), e); }
                if (kg >= 0) e.put("kg", kg); else e.remove("kg");
            } catch (Exception ignored) {
            }
        }
    }

    private void logAll(String json) {
        try {
            JSONArray arr = new JSONArray(json == null ? "[]" : json);
            long now = System.currentTimeMillis();
            synchronized (L) {
                for (int k = 0; k < arr.length(); k++) {
                    JSONObject c = arr.optJSONObject(k);
                    if (c == null) continue;
                    String key = String.valueOf(c.optInt("i"));
                    JSONObject e = nlogs.optJSONObject(key);
                    if (e == null) { e = new JSONObject(); nlogs.put(key, e); }
                    if (c.has("kg")) e.put("kg", c.optDouble("kg"));
                    int rp = c.optInt("reps", -1), ri = c.optInt("rir", -1);
                    if (rp >= 0) e.put("reps", rp); else e.remove("reps");
                    if (ri >= 0) e.put("rir", ri); else e.remove("rir");
                    e.remove("app");
                    e.put("t", now);
                }
            }
            persistState();
        } catch (Exception ignored) {
        }
        if (isRunning()) postNotif(); else stopSelf();
    }

    /** {reps, rir}, -1 = empty */
    public static int[] getLog(int target) {
        synchronized (L) {
            JSONObject e = nlogs.optJSONObject(String.valueOf(target));
            if (e == null) return new int[]{-1, -1};
            return new int[]{e.has("reps") ? e.optInt("reps") : -1, e.has("rir") ? e.optInt("rir") : -1};
        }
    }

    /** values typed in the app, so the popup shows them too */
    public static void setLog(int target, int reps, int rir) {
        synchronized (L) {
            try {
                JSONObject e = nlogs.optJSONObject(String.valueOf(target));
                if (e == null) { e = new JSONObject(); nlogs.put(String.valueOf(target), e); }
                if (reps >= 0) e.put("reps", reps); else e.remove("reps");
                if (rir >= 0) e.put("rir", rir); else e.remove("rir");
                e.put("app", true);
            } catch (Exception ignored) {
            }
        }
    }

    private void logFromNotification(Intent it) {
        if (it.hasExtra("reps") || it.hasExtra("rir")) {
            int target = it.getIntExtra("target", -1);
            int rp = it.getIntExtra("reps", -1), ri = it.getIntExtra("rir", -1);
            if (target >= 0) {
                synchronized (L) {
                    try {
                        JSONObject e = nlogs.optJSONObject(String.valueOf(target));
                        if (e == null) { e = new JSONObject(); nlogs.put(String.valueOf(target), e); }
                        if (rp >= 0) e.put("reps", rp); else e.remove("reps");
                        if (ri >= 0) e.put("rir", ri); else e.remove("rir");
                        e.remove("app");
                        e.put("t", System.currentTimeMillis());
                    } catch (Exception ignored) {
                    }
                }
                persistState();
            }
            if (isRunning()) postNotif(); else stopSelf();
            return;
        }
        Bundle r = android.app.RemoteInput.getResultsFromIntent(it);
        String field = it.getStringExtra("field");
        int target = it.getIntExtra("target", -1);
        if (r != null && field != null && target >= 0) {
            CharSequence v = r.getCharSequence("val");
            String digits = v == null ? "" : v.toString().replaceAll("[^0-9]", "");
            if (!digits.isEmpty()) {
                try {
                    int n = Integer.parseInt(digits.length() > 3 ? digits.substring(0, 3) : digits);
                    if ("rir".equals(field)) n = Math.min(n, 5);
                    synchronized (L) {
                        JSONObject e = nlogs.optJSONObject(String.valueOf(target));
                        if (e == null) { e = new JSONObject(); nlogs.put(String.valueOf(target), e); }
                        e.put(field, n);
                        e.put("t", System.currentTimeMillis());
                    }
                    persistState();
                } catch (Exception ignored) {
                }
            }
        }
        if (isRunning()) postNotif(); // refresh so the reply box closes and shows what was logged
        else stopSelf();
    }

    /**
     * Super Island: icon left of the camera; right of the camera = time left, then the current timer's name;
     * second row = the exercise. (Text is right-to-left: the name is written first so the time sits next to the camera.)
     */
    private static String focusJson(String title, String label, String next, String time, String crit, String head,
                                    String btnKey, String btnTitle) {
        try {
            JSONObject pic = new JSONObject().put("type", 1).put("pic", "miui.focus.pic_island");
            JSONObject left = new JSONObject().put("type", 1).put("picInfo", pic);
            JSONObject island = new JSONObject()
                    .put("islandProperty", 1)
                    .put("bigIslandArea", new JSONObject()
                            .put("imageTextInfoLeft", left)
                            .put("textInfo", new JSONObject()
                                    .put("title", RLM + label + " " + time)
                                    .put("content", title)
                                    .put("useHighLight", true)))
                    .put("smallIslandArea", new JSONObject().put("picInfo", pic)
                            .put("textInfo", new JSONObject().put("title", crit)));
            JSONObject v2 = new JSONObject()
                    .put("protocol", 1)
                    .put("business", "timer")
                    .put("enableFloat", false)
                    .put("updatable", true)
                    .put("orderId", "interval-timer")
                    .put("sequence", ++islandSeq)
                    .put("ticker", label + " " + time)
                    .put("tickerPic", "miui.focus.pic_island")
                    .put("aodTitle", head)
                    .put("aodPic", "miui.focus.pic_island")
                    .put("baseInfo", new JSONObject()
                            .put("type", 2)
                            .put("title", RLM + label))
                    .put("param_island", island);
            if (btnKey != null) {
                JSONObject act = new JSONObject()
                        .put("action", btnKey)
                        .put("actionTitle", btnTitle)
                        .put("actionTitleColor", "#06131D")
                        .put("actionTitleColorDark", "#06131D")
                        .put("actionBgColor", "#5AC8F5")
                        .put("actionBgColorDark", "#5AC8F5")
                        .put("actionBColor", "#5AC8F5");
                v2.put("hintInfo", new JSONObject()
                        .put("type", 1)
                        .put("title", head)
                        .put("actionInfo", act));
            }
            return new JSONObject().put("param_v2", v2).toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    private void postDone() {
        Notification n = new Notification.Builder(this, CH_DONE)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(getString(R.string.done_title))
                .setContentText(getString(R.string.done_text))
                .setAutoCancel(true)
                .setContentIntent(openPi())
                .build();
        getSystemService(NotificationManager.class).notify(NID_DONE, n);
    }

    public static String islandInfo(Context c) {
        StringBuilder sb = new StringBuilder();
        int proto = 0;
        try {
            proto = Settings.System.getInt(c.getContentResolver(), "notification_focus_protocol", 0);
        } catch (Exception ignored) {
        }
        sb.append("focus_protocol=").append(proto);
        String focus = "?";
        try {
            Bundle in = new Bundle();
            in.putString("package", c.getPackageName());
            Bundle out = c.getContentResolver().call(
                    Uri.parse("content://miui.statusbar.notification.public"), "canShowFocus", null, in);
            focus = out != null ? String.valueOf(out.getBoolean("canShowFocus", false)) : "null";
        } catch (Exception e) {
            focus = "n/a";
        }
        sb.append(", canShowFocus=").append(focus);
        String promo = "n/a";
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            Method m = NotificationManager.class.getMethod("canPostPromotedNotifications");
            promo = String.valueOf(m.invoke(nm));
        } catch (Exception ignored) {
        }
        sb.append(", liveUpdates=").append(promo);
        sb.append(", sdk=").append(Build.VERSION.SDK_INT);
        return sb.toString();
    }

    // ================= sound & vibration =================

    private AudioAttributes attrs() {
        return Sound.attrs();
    }

    /** Takes audio focus so music apps pause. Transient = they resume after we let go. */
    private void requestFocus() {
        boolean resumeMusic = setting("resumeMusic", true);
        if (!focusHeld) {
            afr = new AudioFocusRequest.Builder(resumeMusic
                    ? AudioManager.AUDIOFOCUS_GAIN_TRANSIENT : AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs())
                    .setOnAudioFocusChangeListener(fc -> { })
                    .build();
            focusHeld = am.requestAudioFocus(afr) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        }
        h.removeCallbacks(abandonFocus);
        if (!isRinging()) h.postDelayed(abandonFocus, 5000);
    }

    private void releaseFocusSoon(long ms) {
        if (isRinging()) return;
        h.removeCallbacks(abandonFocus);
        h.postDelayed(abandonFocus, ms);
    }

    private void beepTick() {
        Sound.tick();
    }

    /** kind: "work" (end of a set) or "rest" (end of a rest) */
    private void beepEnd(String kind) {
        String k = "rest".equals(kind) ? "Rest" : "Work";
        long len = Sound.play(this, settingStr("sound" + k, "beep"), settingStr("uri" + k, ""));
        releaseFocusSoon(len + 400);
    }

    private void beepFinish() {
        long len = Sound.play(this, settingStr("soundWork", "beep"), settingStr("uriWork", ""));
        releaseFocusSoon(len + 600);
    }

    private void vibrate(long[] pattern) {
        if (!setting("vibrate", true)) return;
        try {
            VibratorManager vm = getSystemService(VibratorManager.class);
            Vibrator v = vm != null ? vm.getDefaultVibrator() : null;
            if (v != null) v.vibrate(VibrationEffect.createWaveform(pattern, -1));
        } catch (Exception ignored) {
        }
    }

    private void acquireWake() {
        if (wl == null) {
            PowerManager pm = getSystemService(PowerManager.class);
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "IntervalTimer:run");
            wl.setReferenceCounted(false);
        }
        wl.acquire(4 * 60 * 60 * 1000L);
    }

    private void releaseWake() {
        try {
            if (wl != null && wl.isHeld()) wl.release();
        } catch (Exception ignored) {
        }
    }
}
