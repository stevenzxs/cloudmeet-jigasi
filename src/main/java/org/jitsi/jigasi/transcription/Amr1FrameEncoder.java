package org.jitsi.jigasi.transcription;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Encodes one to three 20ms mono PCM S16LE frames using the AMR1 wire header. */
public final class Amr1FrameEncoder
{
    public static final int FLAG_FIRST = 0x01;
    public static final int FLAG_LAST = 0x02;
    public static final int FLAG_SILENCE = 0x04;

    private final int sampleRate;
    private long nextSampleIndex;
    private boolean first = true;
    private byte[] pending = new byte[0];
    private byte[] terminalGroup;

    public Amr1FrameEncoder(int sampleRate)
    {
        if (sampleRate != 16000 && sampleRate != 44100 && sampleRate != 48000)
            throw new IllegalArgumentException("Unsupported AMR1 sample rate");
        this.sampleRate = sampleRate;
    }

    public synchronized byte[] encode(byte[] pcm, int offset, int frameCount, int flags)
    {
        int frameBytes = sampleRate * 2 / 50;
        if (pcm == null || frameCount < 1 || frameCount > 3 || offset < 0
                || offset > pcm.length || pcm.length - offset < frameCount * frameBytes)
            throw new IllegalArgumentException("PCM payload must contain complete 20ms frames");
        int actualFlags = flags & (FLAG_LAST | FLAG_SILENCE);
        if (first) actualFlags |= FLAG_FIRST;
        ByteBuffer out = ByteBuffer.allocate(16 + frameCount * frameBytes).order(ByteOrder.LITTLE_ENDIAN);
        out.put((byte)'A').put((byte)'M').put((byte)'R').put((byte)'1');
        out.putLong(nextSampleIndex);
        out.putShort((short) sampleRate);
        out.put((byte) frameCount).put((byte) actualFlags);
        out.put(pcm, offset, frameCount * frameBytes);
        nextSampleIndex += (long) sampleRate * frameCount / 50;
        first = false;
        return out.array();
    }

    /** Accumulates arbitrary callback boundaries and emits complete 20ms frames, grouped by three. */
    public synchronized byte[][] accept(byte[] pcm)
    {
        if (pcm == null || (pcm.length & 1) != 0) throw new IllegalArgumentException("PCM must be sample-aligned");
        byte[] joined = new byte[pending.length + pcm.length];
        System.arraycopy(pending, 0, joined, 0, pending.length);
        System.arraycopy(pcm, 0, joined, pending.length, pcm.length);
        int frameBytes = sampleRate * 2 / 50;
        int frames = joined.length / frameBytes;
        int fullGroups = frames / 3;
        int consumedFrames = fullGroups * 3;
        java.util.List<byte[]> packets = new java.util.ArrayList<>();
        int offset = 0;
        for (int i = 0; i < fullGroups; i++)
        {
            byte[] group = java.util.Arrays.copyOfRange(joined, offset, offset + 3 * frameBytes);
            if (terminalGroup != null) packets.add(encode(terminalGroup, 0, 3, 0));
            terminalGroup = group;
            offset += 3 * frameBytes;
        }
        pending = java.util.Arrays.copyOfRange(joined, consumedFrames * frameBytes, joined.length);
        return packets.toArray(new byte[0][]);
    }

    public synchronized byte[] finish()
    {
        byte[][] packets = finishPackets();
        if (packets.length != 1) throw new IllegalStateException("Terminal audio spans multiple AMR1 packets");
        return packets[0];
    }

    public synchronized byte[][] finishPackets()
    {
        int frameBytes = sampleRate * 2 / 50;
        int completeFrames = pending.length / frameBytes;
        if (pending.length % frameBytes != 0) throw new IllegalStateException("Incomplete PCM sample frame at stream end");
        java.util.List<byte[]> packets = new java.util.ArrayList<>();
        if (terminalGroup != null)
        {
            packets.add(encode(terminalGroup, 0, 3, completeFrames == 0 ? FLAG_LAST : 0));
            terminalGroup = null;
        }
        if (completeFrames > 0)
        {
            int offset = 0;
            while (completeFrames > 0)
            {
                int count = Math.min(3, completeFrames);
                boolean last = count == completeFrames;
                packets.add(encode(pending, offset, count, last ? FLAG_LAST : 0));
                offset += count * frameBytes;
                completeFrames -= count;
            }
            pending = new byte[0];
            return packets.toArray(new byte[0][]);
        }
        if (packets.isEmpty()) packets.add(encode(new byte[frameBytes], 0, 1, FLAG_LAST));
        return packets.toArray(new byte[0][]);
    }
}
