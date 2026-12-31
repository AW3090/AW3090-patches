package app.voidhack.extension.applemusic.effects;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.WeakHashMap;

/** Applies the reverb to 16-bit stereo PCM; anything else passes unchanged. */
public final class ReverbPlayback {
    static volatile float amount;

    private static final class State {
        Reverb reverb;
        int rate;
        float[] samples = new float[0];
        ByteBuffer out;
    }

    private static final WeakHashMap<Object, State> STATES = new WeakHashMap<>();

    public static synchronized ByteBuffer process(Object owner, ByteBuffer in, int rate, int channels, int encoding) {
        float asked = amount;
        // 2 is AudioFormat.ENCODING_PCM_16BIT.
        if (encoding != 2 || channels != 2 || in.remaining() % 4 != 0) return in;
        State state = STATES.get(owner);
        if (state == null) STATES.put(owner, state = new State());
        if (asked <= 0 && state.reverb == null) return in;
        if (state.reverb == null || state.rate != rate) {
            state.reverb = new Reverb(rate);
            state.rate = rate;
        }
        int bytes = in.remaining();
        int count = bytes / 2;
        if (state.samples.length < count) state.samples = new float[count];
        ByteBuffer read = in.duplicate().order(ByteOrder.nativeOrder());
        for (int i = 0; i < count; i++) state.samples[i] = read.getShort() / 32768f;
        state.reverb.process(state.samples, count / 2, asked);
        if (state.out == null || state.out.capacity() < bytes) {
            state.out = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
        }
        state.out.clear();
        for (int i = 0; i < count; i++) {
            int value = Math.round(state.samples[i] * 32768f);
            state.out.putShort((short) Math.max(-32768, Math.min(32767, value)));
        }
        state.out.flip();
        in.position(in.limit());
        return state.out;
    }

    /** Returns the sink's processors with the reverb first. */
    public static Object[] prepend(Object[] processors) {
        if (processors == null) return null;
        Class<?> type = processors.getClass().getComponentType();
        Object[] result = (Object[]) java.lang.reflect.Array.newInstance(type, processors.length + 1);
        // The patch gives this class the processor superclass, so it fits the array.
        result[0] = new ReverbAudioProcessor();
        System.arraycopy(processors, 0, result, 1, processors.length);
        return result;
    }

    /** Drops the echoes after a seek or track change. */
    public static synchronized void flush(Object owner) {
        STATES.remove(owner);
    }
}
