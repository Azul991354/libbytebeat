package libbytebeat;

import java.io.IOException;
import java.io.OutputStream;

/** WAV utilities: 16-bit mono PCM, little-endian. */
final class Wav {
    private Wav() {}

    static byte[] wrapPcm(byte[] pcm, int sampleRate) {
        byte[] out = new byte[44 + pcm.length];
        System.arraycopy(header(sampleRate, pcm.length), 0, out, 0, 44);
        System.arraycopy(pcm, 0, out, 44, pcm.length);
        return out;
    }

    static void writeStreamHeader(OutputStream os, int sampleRate, long pcmBytes) throws IOException {
        os.write(header(sampleRate, pcmBytes));
    }

    static byte[] header(int sampleRate, long pcmBytes) {
        byte[] b = new byte[44];
        long riffSize = 36 + pcmBytes;
        long byteRate = (long) sampleRate * 2L;
        putAscii(b, 0, "RIFF");
        putIntLe(b, 4, (int) riffSize);
        putAscii(b, 8, "WAVE");
        putAscii(b, 12, "fmt ");
        putIntLe(b, 16, 16);          // fmt chunk size
        putShortLe(b, 20, 1);         // PCM
        putShortLe(b, 22, 1);         // mono
        putIntLe(b, 24, sampleRate);
        putIntLe(b, 28, (int) byteRate);
        putShortLe(b, 32, 2);         // block align
        putShortLe(b, 34, 16);        // bits per sample
        putAscii(b, 36, "data");
        putIntLe(b, 40, (int) pcmBytes);
        return b;
    }

    static void pcmChunkToBytes(short[] pcm, int frames, byte[] dst, int dstOff) {
        int p = dstOff;
        for (int i = 0; i < frames; i++) {
            int v = pcm[i];
            dst[p++] = (byte) (v & 0xFF);
            dst[p++] = (byte) ((v >> 8) & 0xFF);
        }
    }

    private static void putAscii(byte[] b, int off, String s) {
        for (int i = 0; i < s.length(); i++) b[off + i] = (byte) s.charAt(i);
    }

    private static void putIntLe(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xFF);
        b[off + 1] = (byte) ((v >> 8) & 0xFF);
        b[off + 2] = (byte) ((v >> 16) & 0xFF);
        b[off + 3] = (byte) ((v >> 24) & 0xFF);
    }

    private static void putShortLe(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xFF);
        b[off + 1] = (byte) ((v >> 8) & 0xFF);
    }
}
