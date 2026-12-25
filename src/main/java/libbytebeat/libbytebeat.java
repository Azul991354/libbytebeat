package libbytebeat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Local LibBytebeat library for Android.
 *
 * Typical usage:
 *
 * <pre>
 * String id = libbytebeat.BYTEBEAT("""
 *     t * ((t >> 12 | t >> 8) &amp; 63 &amp; t >> 4)
 * """);
 * libbytebeat.VOLUME(id, "0.5");
 * libbytebeat.REPRODUCE(id);
 * libbytebeat.STOP(id);
 * </pre>
 *
 * Extra useful methods: PAUSE, RESUME, STOP, RESTART, SEEK, LIST_IDS,
 * SET_SAMPLERATE, SET_MODE, SET_LOOP, SET_LENGTH, RENDER_WAV, EXPORT_WAV,
 * VALIDATE, EVAL, INFO, LAST_ERROR.
 */
public class libbytebeat {
    public static final String VERSION = "1.0.0";

    protected libbytebeat() {}

    // ------------------------------------------------------------ registry
    /** Registers a bytebeat formula and returns the auto-generated ID (bb1, bb2...). */
    public static String BYTEBEAT(String code) {
        return BYTEBEAT(code, null);
    }

    /**
     * Registers a bytebeat formula with an ID.
     * Recommended order: (formula, id). (id, formula) is also accepted if
     * (formula, id) fails to compile and the first argument looks like an ID.
     */
    public static String BYTEBEAT(String a, String b) {
        try {
            return Engine.register(a, b);
        } catch (RuntimeException first) {
            if (a != null && b != null && looksLikeId(a)) {
                try {
                    String id = Engine.register(b, a);
                    Engine.setError("");
                    return id;
                } catch (RuntimeException ignore) {
                    // report the first error, which corresponds to (formula, id) order
                }
            }
            Engine.setError(first.getMessage());
            throw first;
        }
    }

    /** Explicit alias to register with the ID first. */
    public static String REGISTER(String id, String code) {
        return BYTEBEAT(code, id);
    }

    public static String REGISTER(String code) {
        return BYTEBEAT(code);
    }

    private static boolean looksLikeId(String s) {
        String t = s.trim();
        if (t.isEmpty() || t.length() > 128) return false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '.' || c == ':') continue;
            return false;
        }
        return true;
    }

    public static boolean SET_CODE(String id, String code) {
        Track t = Engine.find(id);
        if (t == null) return false;
        try {
            t.setCode(code);
            return true;
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return false;
        }
    }

    public static boolean CODE(String id, String code) {
        return SET_CODE(id, code);
    }

    public static boolean REMOVE(String id) {
        if (id == null) return false;
        Track t = Engine.TRACKS.remove(id.trim());
        if (t == null) {
            Engine.setError("ID not found: " + id);
            return false;
        }
        t.stop();
        return true;
    }

    public static boolean CLEAR(String id) {
        return REMOVE(id);
    }

    public static void REMOVE_ALL() {
        for (Map.Entry<String, Track> e : Engine.TRACKS.entrySet()) {
            Track t = Engine.TRACKS.remove(e.getKey());
            if (t != null) t.stop();
        }
    }

    public static void CLEAR_ALL() {
        REMOVE_ALL();
    }

    // ---------------------------------------------------------------- volume
    /** Volume 0..1 or percentage ("50", "50%", "0.5"). */
    public static boolean VOLUME(String id, String volume) {
        Track t = Engine.find(id);
        if (t == null) return false;
        try {
            t.volume = Engine.parseVolume(volume);
            return true;
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return false;
        }
    }

    /** Numeric volume: 0..1 is a fraction; values greater than 1 are treated as percentages. */
    public static boolean VOLUME(String id, double volume) {
        Track t = Engine.find(id);
        if (t == null) return false;
        if (Double.isNaN(volume) || Double.isInfinite(volume)) {
            Engine.setError("Invalid volume: " + volume);
            return false;
        }
        double v = volume;
        if (v > 1.0) v /= 100.0;
        if (v < 0.0) v = 0.0;
        if (v > 1.0) v = 1.0;
        t.volume = (float) v;
        return true;
    }

    public static float GET_VOLUME(String id) {
        Track t = Engine.find(id);
        return t == null ? -1f : t.volume;
    }

    /** Master volume for all tracks. */
    public static boolean MASTER_VOLUME(String volume) {
        try {
            Engine.masterVolume = Engine.parseVolume(volume);
            return true;
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return false;
        }
    }

    public static boolean MASTER_VOLUME(double volume) {
        if (Double.isNaN(volume) || Double.isInfinite(volume)) {
            Engine.setError("Invalid master volume");
            return false;
        }
        double v = volume;
        if (v > 1.0) v /= 100.0;
        if (v < 0.0) v = 0.0;
        if (v > 1.0) v = 1.0;
        Engine.masterVolume = v;
        return true;
    }

    public static double GET_MASTER_VOLUME() {
        return Engine.masterVolume;
    }

    // -------------------------------------------------------------- playback
    public static boolean REPRODUCE(String id) {
        Track t = Engine.find(id);
        return t != null && t.play();
    }

    public static boolean PLAY(String id) {
        return REPRODUCE(id);
    }

    public static boolean PAUSE(String id) {
        Track t = Engine.find(id);
        return t != null && t.pause();
    }

    public static boolean RESUME(String id) {
        Track t = Engine.find(id);
        return t != null && t.resume();
    }

    public static boolean STOP(String id) {
        Track t = Engine.find(id);
        if (t == null) return false;
        t.stop();
        return true;
    }

    public static boolean RESTART(String id) {
        Track t = Engine.find(id);
        if (t == null) return false;
        t.stop();
        return t.play();
    }

    public static boolean SEEK(String id, String seconds) {
        Track t = Engine.find(id);
        if (t == null) return false;
        try {
            return t.seek(Engine.parseSeconds(seconds));
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return false;
        }
    }

    public static boolean SEEK(String id, double seconds) {
        Track t = Engine.find(id);
        return t != null && t.seek(seconds);
    }

    public static void STOP_ALL() {
        for (Track t : Engine.TRACKS.values()) t.stop();
    }

    public static void PAUSE_ALL() {
        for (Track t : Engine.TRACKS.values()) t.pause();
    }

    public static void RESUME_ALL() {
        for (Track t : Engine.TRACKS.values()) t.resume();
    }

    public static boolean IS_PLAYING(String id) {
        Track t = Engine.find(id);
        return t != null && t.isPlaying();
    }

    public static String STATE(String id) {
        Track t = Engine.find(id);
        return t == null ? "missing" : Track.stateName(t.getState());
    }

    public static String INFO(String id) {
        Track t = Engine.find(id);
        return t == null ? null : t.info();
    }

    // ----------------------------------------------------------- configuration
    public static boolean SET_SAMPLERATE(String id, String rate) {
        Track t = Engine.find(id);
        if (t == null) return false;
        try {
            t.sampleRate = Engine.parseSampleRate(rate);
            return true;
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return false;
        }
    }

    public static boolean SET_SAMPLERATE(String id, double rate) {
        Track t = Engine.find(id);
        if (t == null) return false;
        if (Double.isNaN(rate) || Double.isInfinite(rate)) {
            Engine.setError("Invalid sample rate: " + rate);
            return false;
        }
        int r = (int) Math.round(rate);
        if (r < 4000 || r > 192000) {
            Engine.setError("Sample rate out of range (4000-192000): " + rate);
            return false;
        }
        t.sampleRate = r;
        return true;
    }

    public static boolean SET_SAMPLE_RATE(String id, String rate) {
        return SET_SAMPLERATE(id, rate);
    }

    public static boolean SET_SAMPLE_RATE(String id, double rate) {
        return SET_SAMPLERATE(id, rate);
    }

    public static int GET_SAMPLERATE(String id) {
        Track t = Engine.find(id);
        return t == null ? -1 : t.sampleRate;
    }

    public static int GET_SAMPLE_RATE(String id) {
        return GET_SAMPLERATE(id);
    }

    /** Modes: "u8" (default), "s8", "u16", "s16". */
    public static boolean SET_MODE(String id, String mode) {
        Track t = Engine.find(id);
        if (t == null) return false;
        int m = Engine.parseMode(mode);
        if (m < 0) {
            Engine.setError("Invalid mode (use u8, s8, u16 or s16): " + mode);
            return false;
        }
        t.mode = m;
        return true;
    }

    public static boolean SET_FORMAT(String id, String mode) {
        return SET_MODE(id, mode);
    }

    public static String GET_MODE(String id) {
        Track t = Engine.find(id);
        return t == null ? null : Engine.modeName(t.mode);
    }

    /** When a length is set (SET_LENGTH), whether it repeats; defaults to true. */
    public static boolean SET_LOOP(String id, boolean loop) {
        Track t = Engine.find(id);
        if (t == null) return false;
        t.loop = loop;
        return true;
    }

    public static boolean SET_LOOP_SECONDS(String id, String seconds) {
        Track t = Engine.find(id);
        if (t == null) return false;
        try {
            t.lengthSeconds = Engine.parseSeconds(seconds);
            t.loop = true;
            return true;
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return false;
        }
    }

    public static boolean SET_LOOP_SECONDS(String id, double seconds) {
        Track t = Engine.find(id);
        if (t == null) return false;
        if (!(seconds >= 0.0) || Double.isInfinite(seconds)) {
            Engine.setError("Invalid duration: " + seconds);
            return false;
        }
        t.lengthSeconds = seconds;
        t.loop = true;
        return true;
    }

    /** Track duration in seconds. 0 = runs indefinitely. */
    public static boolean SET_LENGTH(String id, String seconds) {
        Track t = Engine.find(id);
        if (t == null) return false;
        try {
            t.lengthSeconds = Engine.parseSeconds(seconds);
            return true;
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return false;
        }
    }

    public static boolean SET_LENGTH(String id, double seconds) {
        Track t = Engine.find(id);
        if (t == null) return false;
        if (!(seconds >= 0.0) || Double.isInfinite(seconds)) {
            Engine.setError("Invalid duration: " + seconds);
            return false;
        }
        t.lengthSeconds = seconds;
        return true;
    }

    public static boolean SET_DURATION(String id, String seconds) {
        return SET_LENGTH(id, seconds);
    }

    public static boolean SET_DURATION(String id, double seconds) {
        return SET_LENGTH(id, seconds);
    }

    public static boolean GET_LOOP(String id) {
        Track t = Engine.find(id);
        return t != null && t.loop;
    }

    public static double GET_LENGTH(String id) {
        Track t = Engine.find(id);
        return t == null ? -1.0 : t.lengthSeconds;
    }

    // ------------------------------------------------------------- render/WAV
    /** Renders 16-bit mono little-endian PCM (no header). */
    public static byte[] RENDER_PCM(String id, double seconds) {
        Track t = Engine.find(id);
        if (t == null) return null;
        try {
            return t.renderPcm(seconds);
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return null;
        }
    }

    public static byte[] RENDER_PCM(String id, String seconds) {
        Track t = Engine.find(id);
        if (t == null) return null;
        try {
            return t.renderPcm(Engine.parseSeconds(seconds));
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return null;
        }
    }

    /** Renders a complete WAV file in memory. */
    public static byte[] RENDER_WAV(String id, double seconds) {
        Track t = Engine.find(id);
        if (t == null) return null;
        try {
            return t.renderWav(seconds);
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return null;
        }
    }

    public static byte[] RENDER_WAV(String id, String seconds) {
        Track t = Engine.find(id);
        if (t == null) return null;
        try {
            return t.renderWav(Engine.parseSeconds(seconds));
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return null;
        }
    }

    public static boolean EXPORT_WAV(String id, String path, double seconds) {
        Track t = Engine.find(id);
        if (t == null) return false;
        try {
            return t.exportWav(path, seconds);
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return false;
        }
    }

    public static boolean EXPORT_WAV(String id, String path, String seconds) {
        Track t = Engine.find(id);
        if (t == null) return false;
        try {
            return t.exportWav(path, Engine.parseSeconds(seconds));
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return false;
        }
    }

    public static boolean EXPORT_WAV(String id, double seconds, String path) {
        return EXPORT_WAV(id, path, seconds);
    }

    public static boolean SAVE_WAV(String id, String path, double seconds) {
        return EXPORT_WAV(id, path, seconds);
    }

    public static boolean SAVE_WAV(String id, String path, String seconds) {
        return EXPORT_WAV(id, path, seconds);
    }

    // -------------------------------------------------------------- utilities
    /** Returns "" if the formula is valid; otherwise, the error message. */
    public static String VALIDATE(String code) {
        try {
            Expr.compile(code);
            return "";
        } catch (RuntimeException e) {
            return e.getMessage() == null ? e.toString() : e.getMessage();
        }
    }

    /** Evaluates a formula at time t (sample rate 8000) and returns the raw value. */
    public static double EVAL(String code, double t) {
        try {
            Expr.Node n = Expr.compile(code);
            Expr.Ctx c = new Expr.Ctx();
            c.sr = 8000.0;
            c.t = t;
            c.time = t / 8000.0;
            return n.eval(c);
        } catch (RuntimeException e) {
            Engine.setError(e.getMessage());
            return Double.NaN;
        }
    }

    public static String[] LIST_IDS() {
        List<String> ids = new ArrayList<>(Engine.TRACKS.keySet());
        Collections.sort(ids);
        return ids.toArray(new String[0]);
    }

    /** Comma-separated IDs. */
    public static String LIST() {
        List<String> ids = new ArrayList<>(Engine.TRACKS.keySet());
        Collections.sort(ids);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(ids.get(i));
        }
        return sb.toString();
    }

    public static int COUNT() {
        return Engine.TRACKS.size();
    }

    public static String LAST_ERROR() {
        return Engine.lastError == null ? "" : Engine.lastError;
    }

    public static void CLEAR_ERROR() {
        Engine.setError("");
    }
}
