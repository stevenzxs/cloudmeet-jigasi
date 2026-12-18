package org.jitsi.jigasi.transcription;

import org.junit.Test;

import javax.media.format.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

import static org.junit.Assert.*;

public class MeetingAsrPcmAdapterTest
{
    @Test
    public void convertsStereo48kToMono16k()
    {
        MeetingAsrPcmAdapter adapter = new MeetingAsrPcmAdapter(16000);
        byte[] input = pcm(new short[] {
                1000, 3000, 2000, 4000, 3000, 5000,
                4000, 6000, 5000, 7000, 6000, 8000,
                7000, 9000, 8000, 10000, 9000, 11000
        }, ByteOrder.LITTLE_ENDIAN);

        byte[] output = adapter.convert(input, format(48000, 2, AudioFormat.LITTLE_ENDIAN));

        assertArrayEquals(pcm(new short[] { 2000, 5000, 8000 }, ByteOrder.LITTLE_ENDIAN), output);
    }

    @Test
    public void chunkedConversionMatchesWholeStream()
    {
        short[] samples = new short[480];
        for (int i = 0; i < samples.length; i++) samples[i] = (short) (i * 17 - 3000);
        byte[] all = pcm(samples, ByteOrder.LITTLE_ENDIAN);
        AudioFormat format = format(48000, 1, AudioFormat.LITTLE_ENDIAN);

        byte[] whole = new MeetingAsrPcmAdapter(16000).convert(all, format);
        MeetingAsrPcmAdapter splitAdapter = new MeetingAsrPcmAdapter(16000);
        byte[] first = splitAdapter.convert(Arrays.copyOfRange(all, 0, 314), format);
        byte[] second = splitAdapter.convert(Arrays.copyOfRange(all, 314, all.length), format);
        byte[] split = new byte[first.length + second.length];
        System.arraycopy(first, 0, split, 0, first.length);
        System.arraycopy(second, 0, split, first.length, second.length);

        assertArrayEquals(whole, split);
        assertEquals(samples.length / 3 * 2, whole.length);
    }

    @Test
    public void matchingMonoRateIsLittleEndianPcm()
    {
        MeetingAsrPcmAdapter adapter = new MeetingAsrPcmAdapter(16000);
        byte[] input = pcm(new short[] { -1234, 2345 }, ByteOrder.LITTLE_ENDIAN);

        assertArrayEquals(input, adapter.convert(input,
                format(16000, 1, AudioFormat.LITTLE_ENDIAN)));
    }

    @Test
    public void decodesBigEndianInput()
    {
        MeetingAsrPcmAdapter adapter = new MeetingAsrPcmAdapter(16000);
        byte[] input = pcm(new short[] { -1234, 2345 }, ByteOrder.BIG_ENDIAN);

        assertArrayEquals(pcm(new short[] { -1234, 2345 }, ByteOrder.LITTLE_ENDIAN),
                adapter.convert(input, format(16000, 1, AudioFormat.BIG_ENDIAN)));
    }

    @Test
    public void downmixDoesNotOverflowAtPcmLimits()
    {
        MeetingAsrPcmAdapter adapter = new MeetingAsrPcmAdapter(48000);
        byte[] input = pcm(new short[] { Short.MAX_VALUE, Short.MAX_VALUE,
                Short.MIN_VALUE, Short.MIN_VALUE }, ByteOrder.LITTLE_ENDIAN);

        assertArrayEquals(pcm(new short[] { Short.MAX_VALUE, Short.MIN_VALUE }, ByteOrder.LITTLE_ENDIAN),
                adapter.convert(input, format(48000, 2, AudioFormat.LITTLE_ENDIAN)));
    }

    @Test
    public void rejectsRateChangeAfterStreamStarts()
    {
        MeetingAsrPcmAdapter adapter = new MeetingAsrPcmAdapter(16000);
        adapter.convert(pcm(new short[] { 1, 2, 3 }, ByteOrder.LITTLE_ENDIAN),
                format(48000, 1, AudioFormat.LITTLE_ENDIAN));

        assertRejected(adapter, pcm(new short[] { 1, 2 }, ByteOrder.LITTLE_ENDIAN),
                format(44100, 1, AudioFormat.LITTLE_ENDIAN));
    }

    @Test
    public void retainsOnlyResamplingBoundaryAcrossLongStreams()
    {
        MeetingAsrPcmAdapter adapter = new MeetingAsrPcmAdapter(16000);
        AudioFormat format = format(48000, 1, AudioFormat.LITTLE_ENDIAN);
        byte[] chunk = pcm(new short[960], ByteOrder.LITTLE_ENDIAN);

        for (int i = 0; i < 1000; i++) adapter.convert(chunk, format);

        assertEquals("steady-state resampling emits 320 output samples per 960 input samples",
                320, adapter.convert(chunk, format).length / 2);
    }

    @Test
    public void rejectsUnsupportedAndMalformedAudio()
    {
        MeetingAsrPcmAdapter adapter = new MeetingAsrPcmAdapter(16000);
        assertRejected(adapter, new byte[2], format(16000, 1, AudioFormat.LITTLE_ENDIAN, "ULAW", 16));
        assertRejected(adapter, new byte[2], format(16000, 1, AudioFormat.LITTLE_ENDIAN, "LINEAR", 8));
        assertRejected(adapter, new byte[2], format(16000, 3, AudioFormat.LITTLE_ENDIAN));
        assertRejected(adapter, new byte[2], format(0, 1, AudioFormat.LITTLE_ENDIAN));
        assertRejected(adapter, new byte[2], null);
        assertRejected(adapter, new byte[1], format(16000, 1, AudioFormat.LITTLE_ENDIAN));
    }

    @Test
    public void convertedAudioCanBeFramedAtTargetRate()
    {
        MeetingAsrPcmAdapter adapter = new MeetingAsrPcmAdapter(16000);
        Amr1FrameEncoder encoder = new Amr1FrameEncoder(16000);
        byte[] conferenceAudio = pcm(new short[23040], ByteOrder.LITTLE_ENDIAN);

        byte[] converted = adapter.convert(conferenceAudio,
                format(48000, 2, AudioFormat.LITTLE_ENDIAN));
        byte[][] packets = encoder.accept(converted);

        assertEquals(3, packets.length);
        assertEquals(16 + 3 * (16000 * 2 / 50), packets[0].length);
        assertEquals('A', packets[0][0]);
        assertEquals(16000, ByteBuffer.wrap(packets[0]).order(ByteOrder.LITTLE_ENDIAN).getShort(12));
    }

    private static void assertRejected(MeetingAsrPcmAdapter adapter, byte[] audio, AudioFormat format)
    {
        try
        {
            adapter.convert(audio, format);
            fail("expected unsupported input to be rejected");
        }
        catch (IllegalArgumentException expected) { }
    }

    private static AudioFormat format(double rate, int channels, int endian)
    {
        return format(rate, channels, endian, "LINEAR", 16);
    }

    private static AudioFormat format(double rate, int channels, int endian, String encoding, int bits)
    {
        return new AudioFormat(encoding, rate, bits, channels, endian,
                AudioFormat.SIGNED, bits, rate, AudioFormat.byteArray);
    }

    private static byte[] pcm(short[] samples, ByteOrder order)
    {
        ByteBuffer buffer = ByteBuffer.allocate(samples.length * 2).order(order);
        for (short sample : samples) buffer.putShort(sample);
        return buffer.array();
    }
}
