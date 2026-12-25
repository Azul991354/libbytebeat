package libbytebeat;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Global track registry and configuration utilities. */
final class Engine {
    private Engine() {}

    static final int MODE_U8 = 0;
    static final int MODE_S8 = 1;
    static final int MODE_U16 = 2;
    static final int MODE_S16 = 3;

    static final ConcurrentHashMap<String, Track> TRACKS = new ConcurrentHashMap<>();
    private static final AtomicInteger SEQ = new AtomicInteger();

    static volatile double masterVolume = 1.0;
    static volatile String lastError = "";

    static void setError(String msg) {
        lastError = msg == null ? "" : msg;
    }

    static String nextId() {
        while (true) {
            String id = "bb" + SEQ.incrementAndGet();
            if (!TRACKS.containsKey(id)) return id;
        }
    }

    static String register(String code, String requestedId) {
        String id;
        if (requestedId == null || requestedId.trim().isEmpty()) {
            id = nextId();
        } else {
            id = requestedId.trim();
        }
        Track track = new Track(id, code); // compile before registering
        Track old = TRACKS.put(id, track);
        if (old != null) old.stop();
        return id;
    }

    static Track find(String id) {
        if (id == null) {
            setError("ID is null");
            return null;
        }
        Track t = TRACKS.get(id.trim());
        if (t == null) setError("ID not found: " + id);
        return t;
    }

    static float parseVolume(String raw) {
        if (raw == null) throw new IllegalArgumentException("Volume is null");
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) throw new IllegalArgumentException("Volume is empty");
        boolean percent = s.endsWith("%");
        if (percent) s = s.substring(0, s.length() - 1).trim();
        if (s.indexOf(',') >= 0 && s.indexOf('.') < 0) s = s.replace(',', '.');
        double v = Double.parseDouble(s);
        if (!Double.isFinite(v)) throw new IllegalArgumentException("Invalid volume: " + raw);
        if (percent || v > 1.0) v /= 100.0;
        if (v < 0.0) v = 0.0;
        if (v > 1.0) v = 1.0;
        return (float) v;
    }

    static int parseSampleRate(String raw) {
        if (raw == null) throw new IllegalArgumentException("Sample rate is null");
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.endsWith("hz")) s = s.substring(0, s.length() - 2).trim();
        double d = Double.parseDouble(s);
        if (!Double.isFinite(d)) throw new IllegalArgumentException("Invalid sample rate: " + raw);
        int rate = (int) Math.round(d);
        if (rate < 4000 || rate > 192000) {
            throw new IllegalArgumentException("Sample rate out of range (4000-192000): " + raw);
        }
        return rate;
    }

    static double parseSeconds(String raw) {
        if (raw == null) throw new IllegalArgumentException("Duration is null");
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.endsWith("s")) s = s.substring(0, s.length() - 1).trim();
        if (s.indexOf(',') >= 0 && s.indexOf('.') < 0) s = s.replace(',', '.');
        double v = Double.parseDouble(s);
        if (!Double.isFinite(v) || v < 0.0) {
            throw new IllegalArgumentException("Invalid duration: " + raw);
        }
        return v;
    }

    static int parseMode(String raw) {
        if (raw == null) return -1;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.equals("u8") || s.equals("uint8") || s.equals("8") || s.equals("unsigned8")) return MODE_U8;
        if (s.equals("s8") || s.equals("int8") || s.equals("signed8")) return MODE_S8;
        if (s.equals("u16") || s.equals("uint16") || s.equals("unsigned16")) return MODE_U16;
        if (s.equals("s16") || s.equals("int16") || s.equals("signed16") || s.equals("pcm16")) return MODE_S16;
        return -1;
    }

    static String modeName(int mode) {
        switch (mode) {
            case MODE_S8: return "s8";
            case MODE_U16: return "u16";
            case MODE_S16: return "s16";
            case MODE_U8:
            default: return "u8";
        }
    }

    static void validateSeconds(double seconds) {
        if (!(seconds >= 0.0) || Double.isNaN(seconds) || Double.isInfinite(seconds)) {
            throw new IllegalArgumentException("Invalid duration: " + seconds);
        }
    }
}
