package app.voidhack.extension.applemusic.effects;

/** Reverb for the little-endian PCM that USB Direct takes before the processor chain. */
public final class UsbReverb {
    private static Reverb reverb;
    private static int rate;

    public static synchronized void process(byte[] data, int encoding, int channels, int sampleRate) {
        process(data, encoding, channels, sampleRate, ReverbPlayback.amount);
    }

    static void process(byte[] data, int encoding, int channels, int sampleRate, float amount) {
        // ExoPlayer and Android use different constants for 24 and 32 bit.
        int width = encoding == 2 ? 2
                : encoding == 21 || encoding == 0x20000000 ? 3
                : encoding == 4 || encoding == 22 || encoding == 0x30000000 ? 4 : 0;
        // At 0% the bytes stay untouched, so output remains bit-perfect.
        if (width == 0 || channels < 2 || sampleRate <= 0 || (amount <= 0 && reverb == null)) return;
        if (reverb == null || rate != sampleRate) {
            reverb = new Reverb(sampleRate);
            rate = sampleRate;
        }
        int stride = width * channels, frames = data.length / stride;
        float[] samples = new float[frames * 2];
        for (int i = 0; i < samples.length; i++) {
            int at = (i / 2) * stride + (i % 2) * width, bits = 0;
            // Left-align in 32 bits so every integer width scales the same way.
            for (int b = 0; b < width; b++) bits |= (data[at + b] & 0xFF) << (32 - 8 * (width - b));
            samples[i] = encoding == 4 ? Float.intBitsToFloat(bits) : bits / 2147483648f;
        }
        reverb.process(samples, frames, amount);
        for (int i = 0; i < samples.length; i++) {
            int at = (i / 2) * stride + (i % 2) * width;
            float value = Math.max(-1f, Math.min(1f, samples[i]));
            int bits = encoding == 4 ? Float.floatToIntBits(value)
                    : (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, Math.round(value * 2147483648d)));
            for (int b = 0; b < width; b++) data[at + b] = (byte) (bits >> (32 - 8 * (width - b)));
        }
    }

    /** Drops the echoes after a seek or track change. */
    public static synchronized void flush() {
        reverb = null;
    }
}
