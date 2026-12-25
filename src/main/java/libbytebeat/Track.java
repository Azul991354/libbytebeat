package libbytebeat;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** A bytebeat track: formula, configuration, and streaming playback. */
final class Track {
    static final int STATE_STOPPED = 0;
    static final int STATE_PLAYING = 1;
    static final int STATE_PAUSED = 2;

    private static final int CHUNK_FRAMES = 512;

    final String id;
    final Object lock = new Object();

    volatile String code;
    volatile Expr.Node node;
    volatile float volume = 1.0f;
    volatile int sampleRate = 8000;
    volatile int mode = Engine.MODE_U8;
    volatile boolean loop = true;
    volatile double lengthSeconds = 0.0;

    volatile int state = STATE_STOPPED;
    volatile long currentSample = 0;
    volatile long startSample = 0;
    volatile long pendingSeek = -1;
    volatile String error = "";
    volatile long playToken = 0;
    private volatile Thread thread;

    Track(String id, String code) {
        this.id = id;
        setCode(code);
    }

    void setCode(String newCode) {
        Expr.Node compiled = Expr.compile(newCode);
        this.code = newCode;
        this.node = compiled;
    }

    // --------------------------------------------------------------- transport
    boolean play() {
        synchronized (lock) {
            if (state == STATE_PLAYING) return true;
            if (state == STATE_PAUSED) {
                state = STATE_PLAYING;
                lock.notifyAll();
                return true;
            }
            state = STATE_PLAYING;
            error = "";
            if (startSample < 0) startSample = 0;
            currentSample = startSample;
            final long token = ++playToken;
            Thread th = new Thread(new Runnable() {
                @Override public void run() { runPlayback(token); }
            }, "libbytebeat-" + id);
            th.setDaemon(true);
            thread = th;
            th.start();
            return true;
        }
    }

    boolean pause() {
        synchronized (lock) {
            if (state == STATE_PLAYING) {
                state = STATE_PAUSED;
                lock.notifyAll();
                return true;
            }
            return state == STATE_PAUSED;
        }
    }

    boolean resume() {
        synchronized (lock) {
            if (state != STATE_PAUSED) return false;
            state = STATE_PLAYING;
            lock.notifyAll();
            return true;
        }
    }

    boolean stop() {
        Thread th;
        boolean active;
        synchronized (lock) {
            active = state != STATE_STOPPED || thread != null;
            state = STATE_STOPPED;
            th = thread;
            pendingSeek = -1;
            startSample = 0;
            currentSample = 0;
            playToken++;
            lock.notifyAll();
        }
        if (th != null && th != Thread.currentThread()) {
            th.interrupt();
            try {
                th.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return active;
    }

    boolean seek(double seconds) {
        if (!(seconds >= 0.0) || Double.isNaN(seconds) || Double.isInfinite(seconds)) return false;
        long sample = Math.round(seconds * (double) sampleRate);
        if (sample < 0) sample = 0;
        synchronized (lock) {
            if (state == STATE_PLAYING || state == STATE_PAUSED) {
                pendingSeek = sample;
                lock.notifyAll();
            } else {
                startSample = sample;
                currentSample = sample;
            }
        }
        return true;
    }

    int getState() { return state; }

    boolean isPlaying() { return state == STATE_PLAYING; }

    // ------------------------------------------------------------- render WAV
    private int checkedFrames(double seconds, int rate, int extraBytes) {
        Engine.validateSeconds(seconds);
        double f = Math.round(seconds * (double) rate);
        if (f > ((long) Integer.MAX_VALUE - extraBytes) / 2L) {
            throw new IllegalArgumentException("Duration too long to render in memory");
        }
        return (int) f;
    }

    byte[] renderPcm(double seconds) {
        int rate = sampleRate;
        int md = mode;
        double gain = (double) volume * Engine.masterVolume;
        Expr.Node ev = node;
        int frames = checkedFrames(seconds, rate, 0);
        byte[] out = new byte[frames * 2];
        Expr.Ctx ctx = new Expr.Ctx();
        ctx.sr = rate;
        int p = 0;
        long t = 0;
        for (int k = 0; k < frames; k++) {
            ctx.t = t;
            ctx.time = (double) t / (double) rate;
            short s = encode(ev.eval(ctx), md, gain);
            out[p++] = (byte) (s & 0xFF);
            out[p++] = (byte) ((s >> 8) & 0xFF);
            t++;
        }
        return out;
    }

    byte[] renderWav(double seconds) {
        int rate = sampleRate;
        int md = mode;
        double gain = (double) volume * Engine.masterVolume;
        Expr.Node ev = node;
        int frames = checkedFrames(seconds, rate, 44);
        byte[] out = new byte[44 + frames * 2];
        // Write the header using the same helper as the wrapping path.
        // To avoid an extra copy, PCM is generated directly into out[44..].
        Expr.Ctx ctx = new Expr.Ctx();
        ctx.sr = rate;
        long t = 0;
        int p = 44;
        for (int k = 0; k < frames; k++) {
            ctx.t = t;
            ctx.time = (double) t / (double) rate;
            short s = encode(ev.eval(ctx), md, gain);
            out[p++] = (byte) (s & 0xFF);
            out[p++] = (byte) ((s >> 8) & 0xFF);
            t++;
        }
        // Header: build a 44-byte WAV header with the known size.
        System.arraycopy(Wav.header(rate, frames * 2L), 0, out, 0, 44);
        return out;
    }

    boolean exportWav(String path, double seconds) {
        if (path == null || path.trim().isEmpty()) {
            error = "File path is empty";
            Engine.setError("libbytebeat[" + id + "]: " + error);
            return false;
        }
        int rate = sampleRate;
        int md = mode;
        double gain = (double) volume * Engine.masterVolume;
        Expr.Node ev = node;
        Engine.validateSeconds(seconds);
        double f = Math.round(seconds * (double) rate);
        if (f > (Integer.MAX_VALUE - 44L) / 2L) {
            error = "Duration too long for WAV";
            Engine.setError("libbytebeat[" + id + "]: " + error);
            return false;
        }
        long frames = (long) f;
        File file = new File(path);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        }
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(file);
            fos.write(Wav.header(rate, frames * 2L));
            short[] pcm = new short[CHUNK_FRAMES];
            byte[] bytes = new byte[CHUNK_FRAMES * 2];
            Expr.Ctx ctx = new Expr.Ctx();
            ctx.sr = rate;
            long t = 0;
            long left = frames;
            while (left > 0) {
                int n = (int) Math.min(CHUNK_FRAMES, left);
                for (int k = 0; k < n; k++) {
                    ctx.t = t;
                    ctx.time = (double) t / (double) rate;
                    pcm[k] = encode(ev.eval(ctx), md, gain);
                    t++;
                }
                Wav.pcmChunkToBytes(pcm, n, bytes, 0);
                fos.write(bytes, 0, n * 2);
                left -= n;
            }
            fos.flush();
            return true;
        } catch (IOException e) {
            error = e.toString();
            Engine.setError("libbytebeat[" + id + "]: " + error);
            return false;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (IOException ignore) {}
            }
        }
    }

    // ------------------------------------------------------------- info/error
    String info() {
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"id\":\"").append(escape(id)).append("\",");
        sb.append("\"code\":\"").append(escape(code == null ? "" : code)).append("\",");
        sb.append("\"volume\":").append(volume).append(',');
        sb.append("\"sampleRate\":").append(sampleRate).append(',');
        sb.append("\"mode\":\"").append(Engine.modeName(mode)).append("\",");
        sb.append("\"loop\":").append(loop).append(',');
        sb.append("\"lengthSeconds\":").append(lengthSeconds).append(',');
        sb.append("\"state\":\"").append(stateName(state)).append("\",");
        sb.append("\"currentSample\":").append(currentSample).append(',');
        sb.append("\"currentSeconds\":")
                .append((double) currentSample / (double) Math.max(1, sampleRate)).append(',');
        sb.append("\"error\":\"").append(escape(error == null ? "" : error)).append("\"}");
        return sb.toString();
    }

    static String stateName(int state) {
        switch (state) {
            case STATE_PLAYING: return "playing";
            case STATE_PAUSED: return "paused";
            case STATE_STOPPED:
            default: return "stopped";
        }
    }

    private static String escape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"': sb.append("\\\""); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------- encode
    static short encode(double v, int mode, double gain) {
        double base;
        switch (mode) {
            case Engine.MODE_U16:
                base = (double) ((Expr.toInt32(v) & 0xFFFF) - 32768);
                break;
            case Engine.MODE_S16:
                base = (double) (short) Expr.toInt32(v);
                break;
            case Engine.MODE_S8:
                base = (double) (byte) Expr.toInt32(v) * 256.0;
                break;
            case Engine.MODE_U8:
            default:
                base = (double) ((Expr.toInt32(v) & 0xFF) - 128) * 256.0;
                break;
        }
        double scaled = base * gain;
        if (Double.isNaN(scaled)) return 0;
        long r = Math.round(scaled);
        if (r > 32767) r = 32767;
        if (r < -32768) r = -32768;
        return (short) r;
    }

    // -------------------------------------------------------------- playback
    private void setThreadError(Throwable e) {
        String m = e.getMessage() != null ? e.getMessage() : e.toString();
        setThreadError(m);
    }

    private void setThreadError(String m) {
        error = m;
        Engine.setError("libbytebeat[" + id + "]: " + m);
    }

    private static int bufferBytesFor(int rate) {
        int minBytes = AudioTrack.getMinBufferSize(rate,
                AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minBytes <= 0) minBytes = Math.max(2048, rate / 4);
        int bufBytes = Math.max(minBytes, 2048);
        if ((bufBytes & 1) != 0) bufBytes++;
        return bufBytes;
    }

    private static AudioTrack createAudioTrack(int rate) {
        int bufBytes = bufferBytesFor(rate);

        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        AudioFormat fmt = new AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(rate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build();
        AudioTrack at = new AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(fmt)
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build();
        if (at.getState() != AudioTrack.STATE_INITIALIZED) {
            try { at.release(); } catch (Throwable ignore) {}
            throw new IllegalStateException("AudioTrack failed to initialize (rate=" + rate + ")");
        }
        return at;
    }

    private void runPlayback(long token) {
        final Thread self = Thread.currentThread();
        AudioTrack at = null;
        int atRate = -1;
        int atBufBytes = 0;
        boolean pausedAudio = false;
        boolean naturalEnd = false;
        short[] pcm = new short[CHUNK_FRAMES];
        Expr.Ctx ctx = new Expr.Ctx();
        long t;
        int off = 0;
        int len = 0;
        boolean finishAfterChunk = false;

        try {
            synchronized (lock) {
                if (token != playToken || (state != STATE_PLAYING && state != STATE_PAUSED)) {
                    return;
                }
                t = startSample < 0 ? 0 : startSample;
                currentSample = t;
            }

            mainLoop:
            while (true) {
                synchronized (lock) {
                    while (state == STATE_PAUSED) {
                        if (!pausedAudio && at != null) {
                            try { at.pause(); pausedAudio = true; } catch (Throwable ignore) {}
                        }
                        try {
                            lock.wait();
                        } catch (InterruptedException ie) {
                            if (state == STATE_STOPPED) break;
                        }
                    }
                    if (token != playToken || state != STATE_PLAYING) break mainLoop;
                    if (pausedAudio && at != null) {
                        try {
                            at.play();
                            pausedAudio = false;
                        } catch (Throwable e) {
                            setThreadError(e);
                            break mainLoop;
                        }
                    }
                }

                // Handle a pending seek (also if there was a partially written chunk).
                long seek = pendingSeek;
                if (seek >= 0) {
                    pendingSeek = -1;
                    if (seek < 0) seek = 0;
                    t = seek;
                    currentSample = t;
                    if (at != null) {
                        try {
                            at.pause();
                            at.flush();
                            at.play();
                        } catch (Throwable ignore) {}
                    }
                    pausedAudio = false;
                    len = 0;
                    off = 0;
                    finishAfterChunk = false;
                }

                if (len == 0) {
                    // Live sample rate change: recreate AudioTrack.
                    int desiredRate = sampleRate;
                    if (at == null || desiredRate != atRate) {
                        if (at != null) {
                            try { at.pause(); at.flush(); } catch (Throwable ignore) {}
                            try { at.release(); } catch (Throwable ignore) {}
                            at = null;
                            pausedAudio = false;
                        }
                        try {
                            at = createAudioTrack(desiredRate);
                            atBufBytes = bufferBytesFor(desiredRate);
                            atRate = desiredRate;
                            at.play();
                        } catch (Throwable e) {
                            at = null;
                            setThreadError(e);
                            break mainLoop;
                        }
                        off = 0;
                        len = 0;
                        finishAfterChunk = false;
                    }

                    int rate = sampleRate;
                    int md = mode;
                    double gain = (double) volume * Engine.masterVolume;
                    Expr.Node ev = node;
                    boolean looping = loop;
                    double lengthSec = lengthSeconds;
                    long lengthSamples = lengthSec > 0.0
                            ? Math.max(1L, Math.round(lengthSec * (double) rate)) : 0L;
                    ctx.sr = (double) rate;

                    int produced = 0;
                    boolean ended = false;
                    for (int k = 0; k < pcm.length; k++) {
                        if (lengthSamples > 0 && t >= lengthSamples) {
                            if (looping) {
                                t = 0;
                            } else {
                                ended = true;
                                break;
                            }
                        }
                        ctx.t = t;
                        ctx.time = (double) t / (double) rate;
                        pcm[k] = encode(ev.eval(ctx), md, gain);
                        t++;
                        produced++;
                    }
                    currentSample = t;
                    if (produced == 0) {
                        if (ended) naturalEnd = true;
                        break mainLoop;
                    }
                    off = 0;
                    len = produced;
                    if (ended) finishAfterChunk = true;
                }

                int written;
                try {
                    written = at.write(pcm, off, len - off, AudioTrack.WRITE_NON_BLOCKING);
                } catch (Throwable e) {
                    setThreadError(e);
                    break mainLoop;
                }

                if (written > 0) {
                    off += written;
                    if (off >= len) {
                        len = 0;
                        off = 0;
                        if (finishAfterChunk) {
                            naturalEnd = true;
                            break mainLoop;
                        }
                    }
                } else if (written == 0) {
                    try {
                        Thread.sleep(5);
                    } catch (InterruptedException ie) {
                        synchronized (lock) {
                            if (state != STATE_PLAYING) break mainLoop;
                        }
                    }
                } else {
                    setThreadError("AudioTrack.write returned error " + written);
                    break mainLoop;
                }
            }
        } catch (Throwable e) {
            setThreadError(e);
        } finally {
            if (naturalEnd) {
                synchronized (lock) {
                    if (thread == self) {
                        thread = null;
                        state = STATE_STOPPED;
                        startSample = 0;
                        currentSample = 0;
                        pendingSeek = -1;
                    }
                }
                // Let any buffered audio finish playing before releasing.
                if (at != null) {
                    int drainFrames = Math.max(256, atBufBytes / 2);
                    int sleepMs = (int) Math.min(400L,
                            (long) drainFrames * 1000L / Math.max(1, atRate));
                    try { Thread.sleep(sleepMs); } catch (InterruptedException ignore) {}
                }
            }
            if (at != null) {
                try { at.pause(); } catch (Throwable ignore) {}
                try { at.flush(); } catch (Throwable ignore) {}
                try { at.release(); } catch (Throwable ignore) {}
                at = null;
            }
            synchronized (lock) {
                if (thread == self) {
                    thread = null;
                    state = STATE_STOPPED;
                }
            }
        }
    }
}
