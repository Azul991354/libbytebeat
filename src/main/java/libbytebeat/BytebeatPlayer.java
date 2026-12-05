package libbytebeat;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.util.Log;

public final class BytebeatPlayer {

    private static final String TAG = "LibBytebeat";
    private static final int BUFFER_SAMPLES = 512;

    private final String expression;

    private volatile int sampleRate;
    private volatile String type;
    private volatile int volume;

    private volatile boolean running;
    private volatile boolean paused;
    private volatile boolean released;

    private volatile AudioTrack audioTrack;
    private volatile Thread audioThread;

    public BytebeatPlayer(
            String expression,
            int sampleRate,
            String type,
            int volume
    ) {
        this.expression = expression;
        this.sampleRate = sampleRate;
        this.type = type;
        this.volume = volume;
    }

    public synchronized void start() {
        if (running || released) {
            return;
        }

        int minBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );

        if (minBuffer <= 0) {
            throw new IllegalStateException(
                    "Unsupported audio sample rate: " + sampleRate
            );
        }

        int bufferSize = Math.max(
                minBuffer,
                BUFFER_SAMPLES * 2
        );

        AudioTrack track = new AudioTrack(
                AudioManager.STREAM_MUSIC,
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
                AudioTrack.MODE_STREAM
        );

        if (track.getState() != AudioTrack.STATE_INITIALIZED) {
            track.release();

            throw new IllegalStateException(
                    "Could not initialize AudioTrack"
            );
        }

        track.setStereoVolume(
                volume / 100.0f,
                volume / 100.0f
        );

        audioTrack = track;
        running = true;
        paused = false;

        track.play();

        audioThread = new Thread(new Runnable() {
            @Override
            public void run() {
                generateAudio(track);
            }
        }, "LibBytebeat");

        audioThread.start();
    }

    private void generateAudio(AudioTrack track) {
        short[] buffer = new short[BUFFER_SAMPLES];
        long t = 0;

        try {
            while (running && !released) {

                if (paused) {
                    try {
                        Thread.sleep(10);
                    } catch (InterruptedException e) {
                        if (!running) {
                            break;
                        }
                    }
                    continue;
                }

                int count = 0;

                while (count < BUFFER_SAMPLES
                        && running
                        && !paused) {

                    double value = ExpressionParser.evaluate(
                            expression,
                            t,
                            type
                    );

                    buffer[count] = convertSample(value, type);

                    count++;
                    t++;
                }

                if (count > 0 && running && !paused) {
                    int offset = 0;

                    while (offset < count && running && !paused) {
                        int written = track.write(
                                buffer,
                                offset,
                                count - offset
                        );

                        if (written <= 0) {
                            throw new IllegalStateException(
                                    "AudioTrack write failed: " + written
                            );
                        }

                        offset += written;
                    }
                }
            }

        } catch (Throwable error) {
            Log.e(TAG, "Bytebeat playback error", error);

        } finally {
            running = false;
            paused = false;
        }
    }

    private short convertSample(double value, String format) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0;
        }

        if ("Bytebeat".equals(format)) {
            int sample = ((int) value) & 0xFF;
            return (short) ((sample - 128) << 8);
        }

        if ("Signed_Bytebeat".equals(format)) {
            byte sample = (byte) ((int) value);
            return (short) (sample << 8);
        }

        if ("Floatbeat".equals(format)
                || "Funcbeat".equals(format)) {

            value = Math.max(-1.0, Math.min(1.0, value));

            return (short) (value * 32767.0);
        }

        return 0;
    }

    public synchronized void stop() {
        if (released) {
            return;
        }

        released = true;
        running = false;
        paused = false;

        Thread thread = audioThread;
        AudioTrack track = audioTrack;

        audioThread = null;
        audioTrack = null;

        if (thread != null) {
            thread.interrupt();
        }

        if (track != null) {
            try {
                track.pause();
            } catch (Throwable ignored) {
            }

            try {
                track.flush();
            } catch (Throwable ignored) {
            }

            try {
                track.stop();
            } catch (Throwable ignored) {
            }
        }

        if (thread != null && thread != Thread.currentThread()) {
            try {
                thread.join(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        if (track != null) {
            try {
                track.release();
            } catch (Throwable ignored) {
            }
        }
    }

    public synchronized void pause() {
        if (!running || paused) {
            return;
        }

        paused = true;

        AudioTrack track = audioTrack;

        if (track != null) {
            track.pause();
        }
    }

    public synchronized void resume() {
        if (!running || !paused) {
            return;
        }

        paused = false;

        AudioTrack track = audioTrack;

        if (track != null) {
            track.play();
        }
    }

    public synchronized void setVolume(int value) {
        if (value < 0 || value > 100) {
            throw new IllegalArgumentException(
                    "Volume must be between 0 and 100"
            );
        }

        volume = value;

        AudioTrack track = audioTrack;

        if (track != null) {
            float level = value / 100.0f;
            track.setStereoVolume(level, level);
        }
    }

    public synchronized void setSampleRate(int value) {
        if (value < 1000 || value > 192000) {
            throw new IllegalArgumentException(
                    "HZ must be between 1000 and 192000"
            );
        }

        if (running) {
            throw new IllegalStateException(
                    "Stop the player before changing HZ"
            );
        }

        sampleRate = value;
    }

    public synchronized void setType(String value) {
        if (running) {
            throw new IllegalStateException(
                    "Stop the player before changing TYPE"
            );
        }

        type = value;
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isPaused() {
        return paused;
    }
}
