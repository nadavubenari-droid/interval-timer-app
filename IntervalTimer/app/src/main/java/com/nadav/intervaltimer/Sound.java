package com.nadav.intervaltimer;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Random;

/** Synthesized end-of-timer sounds + phone ringtones. */
public final class Sound {
    private Sound() { }

    static final int SR = 44100;
    private static final HashMap<String, short[]> CACHE = new HashMap<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static MediaPlayer current;
    private static AudioTrack loopTrack;
    private static MediaPlayer loopPlayer;

    /** Starts the sound repeating until stopLoop(). Call on the main thread. */
    public static void startLoop(Context c, String name, String uri) {
        stopLoop();
        if ("system".equals(name) && uri != null && !uri.isEmpty()) {
            try {
                MediaPlayer mp = new MediaPlayer();
                mp.setAudioAttributes(attrs());
                mp.setDataSource(c.getApplicationContext(), Uri.parse(uri));
                mp.setLooping(true);
                mp.prepare();
                mp.start();
                loopPlayer = mp;
                return;
            } catch (Exception e) {
                name = "beep";
            }
        }
        if ("system".equals(name)) name = "beep";
        short[] s = pcm(name);
        short[] buf = Arrays.copyOf(s, s.length + SR * 6 / 10); // short silence between repeats
        try {
            AudioTrack tr = new AudioTrack.Builder()
                    .setAudioAttributes(attrs())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SR)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(buf.length * 2)
                    .build();
            tr.write(buf, 0, buf.length);
            tr.setLoopPoints(0, buf.length, -1);
            tr.play();
            loopTrack = tr;
        } catch (Exception ignored) {
        }
    }

    /** Volume 0..1 of the sound started by startLoop/startRaw (used for the fade-out). */
    public static void setVolume(float v) {
        v = Math.max(0f, Math.min(1f, v));
        AudioTrack t = loopTrack;
        if (t != null) { try { t.setVolume(v); } catch (Exception ignored) { } }
        MediaPlayer m = loopPlayer;
        if (m != null) { try { m.setVolume(v, v); } catch (Exception ignored) { } }
    }

    /** Plays a bundled sound (res/raw) once, as the "ring"; stopLoop() stops it. Call on the main thread. */
    public static void startRaw(Context c, int resId, boolean loop) {
        stopLoop();
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(attrs());
            android.content.res.AssetFileDescriptor fd = c.getResources().openRawResourceFd(resId);
            mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            fd.close();
            mp.setLooping(loop);
            mp.prepare();
            mp.start();
            loopPlayer = mp;
        } catch (Exception e) {
            startLoop(c, "beep", "");
        }
    }

    public static void stopLoop() {
        AudioTrack t = loopTrack;
        loopTrack = null;
        if (t != null) {
            try { t.stop(); } catch (Exception ignored) { }
            try { t.release(); } catch (Exception ignored) { }
        }
        MediaPlayer m = loopPlayer;
        loopPlayer = null;
        if (m != null) {
            try { m.stop(); } catch (Exception ignored) { }
            try { m.release(); } catch (Exception ignored) { }
        }
    }

    public static AudioAttributes attrs() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
    }

    /** Plays a sound and returns its length in ms (ringtones are cut at 4 s). */
    public static long play(Context c, String name, String uri) {
        if ("system".equals(name)) {
            long d = (uri != null && !uri.isEmpty()) ? playUri(c, Uri.parse(uri)) : 0;
            if (d > 0) return d;
            name = "beep";
        }
        short[] s = pcm(name);
        playPcm(s);
        return s.length * 1000L / SR;
    }

    public static void tick() {
        playPcm(pcm("tick"));
    }

    private static short[] pcm(String name) {
        synchronized (CACHE) {
            short[] s = CACHE.get(name);
            if (s == null) {
                s = synth(name);
                CACHE.put(name, s);
            }
            return s;
        }
    }

    // ---------------- playback ----------------

    private static long playUri(Context c, Uri u) {
        try {
            stopCurrent();
            final MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(attrs());
            mp.setDataSource(c.getApplicationContext(), u);
            mp.prepare();
            int d = mp.getDuration();
            final long len = d > 0 ? Math.min(d, 4000) : 4000;
            current = mp;
            mp.start();
            // short fade-out, then release
            for (int i = 1; i <= 5; i++) {
                final float v = 1f - i / 5f;
                MAIN.postDelayed(() -> {
                    try { mp.setVolume(v, v); } catch (Exception ignored) { }
                }, Math.max(0, len - 500 + i * 100L));
            }
            MAIN.postDelayed(() -> {
                try { if (mp.isPlaying()) mp.stop(); } catch (Exception ignored) { }
                try { mp.release(); } catch (Exception ignored) { }
                if (current == mp) current = null;
            }, len + 120);
            return len;
        } catch (Exception e) {
            return 0;
        }
    }

    private static void stopCurrent() {
        MediaPlayer mp = current;
        current = null;
        if (mp != null) {
            try { mp.stop(); } catch (Exception ignored) { }
            try { mp.release(); } catch (Exception ignored) { }
        }
    }

    private static void playPcm(final short[] buf) {
        final AudioAttributes at = attrs();
        new Thread(() -> {
            try {
                AudioTrack tr = new AudioTrack.Builder()
                        .setAudioAttributes(at)
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(SR)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build())
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(buf.length * 2)
                        .build();
                tr.write(buf, 0, buf.length);
                tr.play();
                Thread.sleep(buf.length * 1000L / SR + 200);
                tr.release();
            } catch (Exception ignored) {
            }
        }).start();
    }

    // ---------------- synthesis ----------------

    private static short[] synth(String n) {
        double[] b;
        switch (n) {
            case "gong": b = gong(); break;
            case "bell": b = bell(); break;
            case "electronic": b = electronic(); break;
            case "piano": b = piano(); break;
            case "marimba": b = marimba(); break;
            case "guitar": b = guitar(); break;
            case "harp": b = harp(); break;
            case "alarm": b = alarm(); break;
            case "tick": b = tickSound(); break;
            default: b = beep();
        }
        return toPcm(b, "tick".equals(n) ? 0.45 : 0.62);
    }

    private static double[] alloc(double sec) {
        return new double[(int) (SR * sec)];
    }

    /** decaying sine partial */
    private static void partial(double[] b, double start, double f, double amp, double decay, double attack) {
        int s0 = (int) (start * SR);
        for (int i = 0; s0 + i < b.length; i++) {
            double t = (double) i / SR;
            double env = (t < attack ? t / attack : 1.0) * Math.exp(-t * decay);
            if (t > attack && env < 0.0003) break;
            b[s0 + i] += amp * env * Math.sin(2 * Math.PI * f * t);
        }
    }

    /** gated tone with 5 ms fades, optional odd harmonics for a buzzy timbre */
    private static void tone(double[] b, double start, double len, double f, double amp, int harmonics) {
        int s0 = (int) (start * SR);
        int n = (int) (len * SR);
        int fade = SR / 200;
        for (int i = 0; i < n && s0 + i < b.length; i++) {
            double t = (double) i / SR;
            double env = Math.min(1.0, Math.min(i, n - i) / (double) fade);
            double v = 0;
            for (int k = 1; k <= harmonics; k += 2) v += Math.sin(2 * Math.PI * f * k * t) / k;
            b[s0 + i] += amp * env * v;
        }
    }

    private static double[] beep() {
        double[] b = alloc(0.75);
        tone(b, 0, 0.18, 988, 1, 1);
        tone(b, 0.25, 0.42, 1319, 1, 1);
        return b;
    }

    private static double[] tickSound() {
        double[] b = alloc(0.13);
        tone(b, 0, 0.11, 880, 1, 1);
        return b;
    }

    private static double[] gong() {
        double[] b = alloc(3.4);
        double f = 98;
        double[] r = {1, 1.52, 2.03, 2.61, 3.17, 4.21, 5.43};
        double[] a = {1, .7, .55, .4, .3, .18, .1};
        double[] d = {.75, 1.0, 1.4, 1.9, 2.5, 3.3, 4.5};
        for (int i = 0; i < r.length; i++) {
            partial(b, 0, f * r[i], a[i], d[i], 0.015);
            partial(b, 0, f * r[i] * 1.004, a[i] * .5, d[i] * 1.1, 0.02);
        }
        // mallet thump
        partial(b, 0, 60, .6, 18, 0.002);
        return b;
    }

    private static double[] bell() {
        double[] b = alloc(2.6);
        double f = 784;
        double[] r = {0.5, 1, 1.19, 1.5, 2, 2.74, 3.0, 4.07};
        double[] a = {.45, 1, .5, .35, .6, .25, .2, .12};
        double[] d = {.8, 1.3, 1.8, 2.0, 1.6, 3.0, 3.6, 5};
        for (int i = 0; i < r.length; i++) partial(b, 0, f * r[i], a[i], d[i], 0.002);
        partial(b, 0.55, f * 1.5, .5, 1.6, 0.002);
        partial(b, 0.55, f * 3.0, .25, 2.6, 0.002);
        return b;
    }

    private static double[] electronic() {
        double[] b = alloc(0.8);
        double[] notes = {1047, 1319, 1568, 2093};
        for (int i = 0; i < notes.length; i++) {
            tone(b, i * 0.11, i == notes.length - 1 ? 0.3 : 0.095, notes[i], .8, 7);
        }
        return b;
    }

    private static void pianoNote(double[] b, double start, double f, double amp) {
        for (int n = 1; n <= 7; n++) {
            double inh = f * n * Math.sqrt(1 + 0.0004 * n * n);
            partial(b, start, inh, amp / Math.pow(n, 1.3), 2.2 + n * 0.9, 0.004);
        }
    }

    private static double[] piano() {
        double[] b = alloc(2.0);
        pianoNote(b, 0, 659.3, 1);
        pianoNote(b, 0.18, 880, 1);
        pianoNote(b, 0.18, 1108.7, .6);
        return b;
    }

    private static void marimbaNote(double[] b, double start, double f) {
        partial(b, start, f, 1, 4.5, 0.002);
        partial(b, start, f * 3.93, .35, 16, 0.001);
        partial(b, start, f * 9.2, .1, 40, 0.001);
    }

    private static double[] marimba() {
        double[] b = alloc(1.3);
        marimbaNote(b, 0, 784);
        marimbaNote(b, 0.14, 1047);
        marimbaNote(b, 0.28, 1319);
        return b;
    }

    /** Karplus-Strong plucked string */
    private static void pluck(double[] b, double start, double f, double amp, Random rnd) {
        int period = (int) Math.round(SR / f);
        double[] ring = new double[period];
        for (int i = 0; i < period; i++) ring[i] = rnd.nextDouble() * 2 - 1;
        int s0 = (int) (start * SR);
        int idx = 0;
        for (int i = 0; s0 + i < b.length; i++) {
            int nx = (idx + 1) % period;
            double v = ring[idx];
            b[s0 + i] += amp * v;
            ring[idx] = 0.996 * 0.5 * (ring[idx] + ring[nx]);
            idx = nx;
        }
    }

    private static double[] guitar() {
        double[] b = alloc(2.0);
        Random rnd = new Random(7);
        double[] notes = {329.6, 415.3, 493.9, 659.3};
        for (int i = 0; i < notes.length; i++) pluck(b, i * 0.045, notes[i], .5, rnd);
        return b;
    }

    private static double[] harp() {
        double[] b = alloc(1.8);
        double[] notes = {523.3, 659.3, 784, 1047, 1319};
        for (int i = 0; i < notes.length; i++) {
            partial(b, i * 0.085, notes[i], 1, 3, 0.003);
            partial(b, i * 0.085, notes[i] * 2, .3, 5, 0.003);
        }
        return b;
    }

    private static double[] alarm() {
        double[] b = alloc(1.0);
        for (int i = 0; i < 3; i++) {
            tone(b, i * 0.3, 0.09, 2093, .8, 3);
            tone(b, i * 0.3 + 0.11, 0.09, 2093, .8, 3);
        }
        return b;
    }

    private static short[] toPcm(double[] b, double peak) {
        double max = 1e-9;
        for (double v : b) max = Math.max(max, Math.abs(v));
        int fade = SR / 50;
        short[] out = new short[b.length];
        for (int i = 0; i < b.length; i++) {
            double v = b[i] / max * peak;
            int left = b.length - i;
            if (left < fade) v *= left / (double) fade;
            out[i] = (short) Math.round(v * 32767);
        }
        return out;
    }
}
