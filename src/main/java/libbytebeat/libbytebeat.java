package libbytebeat;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class libbytebeat {

    private static final Map<String, BytebeatPlayer> players =
            new ConcurrentHashMap<String, BytebeatPlayer>();

    private static final Map<String, PlayerConfig> configs =
            new ConcurrentHashMap<String, PlayerConfig>();

    private static final int DEFAULT_HZ = 8000;
    private static final String DEFAULT_TYPE = "Bytebeat";
    private static final int DEFAULT_VOLUME = 75;

    private libbytebeat() {
    }

    private static final class PlayerConfig {
        volatile int hz = DEFAULT_HZ;
        volatile String type = DEFAULT_TYPE;
        volatile int volume = DEFAULT_VOLUME;
    }

    private static void validateId(String id) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Player ID cannot be empty"
            );
        }
    }

    private static PlayerConfig getConfig(String id) {
        PlayerConfig config = configs.get(id);

        if (config == null) {
            PlayerConfig created = new PlayerConfig();
            PlayerConfig previous = configs.putIfAbsent(id, created);
            config = previous == null ? created : previous;
        }

        return config;
    }

    private static String normalizeType(String type) {
        if (type == null) {
            throw new IllegalArgumentException("Type cannot be null");
        }

        String value = type.trim();

        if (value.equalsIgnoreCase("Bytebeat")) {
            return "Bytebeat";
        }

        if (value.equalsIgnoreCase("Signed_Bytebeat")) {
            return "Signed_Bytebeat";
        }

        if (value.equalsIgnoreCase("Floatbeat")) {
            return "Floatbeat";
        }

        if (value.equalsIgnoreCase("Funcbeat")) {
            return "Funcbeat";
        }

        throw new IllegalArgumentException(
                "Unsupported type: " + type
        );
    }

    public static synchronized void BYTEBEAT(
            String id,
            String expression
    ) {
        validateId(id);

        if (expression == null || expression.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Expression cannot be empty"
            );
        }

        STOP(id);

        PlayerConfig config = getConfig(id);

        BytebeatPlayer player = new BytebeatPlayer(
                expression,
                config.hz,
                config.type,
                config.volume
        );

        players.put(id, player);
    }

    public static void INIT(String id) {
        validateId(id);

        BytebeatPlayer player = players.get(id);

        if (player == null) {
            throw new IllegalStateException(
                    "Player does not exist: " + id
            );
        }

        player.start();
    }

    public static synchronized void STOP(String id) {
        if (id == null) {
            return;
        }

        BytebeatPlayer player = players.remove(id);

        if (player != null) {
            player.stop();
        }
    }

    public static void STOPALL() {
        for (String id : players.keySet()) {
            STOP(id);
        }
    }

    public static void HZ(String id, int hz) {
        validateId(id);

        if (hz < 1000 || hz > 192000) {
            throw new IllegalArgumentException(
                    "HZ must be between 1000 and 192000"
            );
        }

        PlayerConfig config = getConfig(id);
        BytebeatPlayer player = players.get(id);

        config.hz = hz;

        if (player != null) {
            player.setSampleRate(hz);
        }
    }

    public static void HZ(String id, String hz) {
        if (hz == null) {
            throw new IllegalArgumentException("HZ cannot be null");
        }

        try {
            HZ(id, Integer.parseInt(hz.trim()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Invalid HZ value",
                    e
            );
        }
    }

    public static void TYPE(String id, String type) {
        validateId(id);

        String normalized = normalizeType(type);

        PlayerConfig config = getConfig(id);
        BytebeatPlayer player = players.get(id);

        config.type = normalized;

        if (player != null) {
            player.setType(normalized);
        }
    }

    public static void VOLUME(String id, int volume) {
        validateId(id);

        if (volume < 0 || volume > 100) {
            throw new IllegalArgumentException(
                    "Volume must be between 0 and 100"
            );
        }

        PlayerConfig config = getConfig(id);
        BytebeatPlayer player = players.get(id);

        config.volume = volume;

        if (player != null) {
            player.setVolume(volume);
        }
    }

    public static void VOLUME(String id, String volume) {
        if (volume == null) {
            throw new IllegalArgumentException(
                    "Volume cannot be null"
            );
        }

        try {
            VOLUME(id, Integer.parseInt(volume.trim()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Invalid volume value",
                    e
            );
        }
    }

    public static void PAUSE(String id) {
        BytebeatPlayer player = players.get(id);

        if (player != null) {
            player.pause();
        }
    }

    public static void RESUME(String id) {
        BytebeatPlayer player = players.get(id);

        if (player != null) {
            player.resume();
        }
    }

    public static boolean ISPLAYING(String id) {
        BytebeatPlayer player = players.get(id);
        return player != null && player.isRunning();
    }

    public static boolean ISPAUSED(String id) {
        BytebeatPlayer player = players.get(id);
        return player != null && player.isPaused();
    }

    public static synchronized void CLEARCONFIG(String id) {
        if (id == null) {
            return;
        }

        STOP(id);
        configs.remove(id);
    }
}
