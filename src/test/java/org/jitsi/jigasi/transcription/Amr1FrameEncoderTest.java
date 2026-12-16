package org.jitsi.jigasi.transcription;

import org.junit.Test;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import static org.junit.Assert.*;

public class Amr1FrameEncoderTest
{
    @Test public void encodesHeaderAndPayload()
    {
        Amr1FrameEncoder encoder = new Amr1FrameEncoder(16000);
        byte[] pcm = new byte[16000 * 2 * 3 / 50];
        pcm[0] = 42;
        byte[] packet = encoder.encode(pcm, 0, 3, 0);
        assertEquals(16 + pcm.length, packet.length);
        assertEquals('A', packet[0]); assertEquals('M', packet[1]);
        assertEquals('R', packet[2]); assertEquals('1', packet[3]);
        ByteBuffer header = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(0L, header.getLong(4));
        assertEquals(16000, Short.toUnsignedInt(header.getShort(12)));
        assertEquals(3, packet[14]); assertEquals(Amr1FrameEncoder.FLAG_FIRST, packet[15]);
        assertEquals(42, packet[16]);
    }

    @Test public void advancesSampleIndexAndMarksLast()
    {
        Amr1FrameEncoder encoder = new Amr1FrameEncoder(16000);
        byte[] pcm = new byte[16000 * 2 / 50];
        encoder.encode(pcm, 0, 1, 0);
        byte[] last = encoder.encode(pcm, 0, 1, Amr1FrameEncoder.FLAG_LAST);
        assertEquals(320L, ByteBuffer.wrap(last).order(ByteOrder.LITTLE_ENDIAN).getLong(4));
        assertEquals(Amr1FrameEncoder.FLAG_LAST, last[15]);
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsUnsupportedSampleRate()
    {
        new Amr1FrameEncoder(22050);
    }

    @Test public void carriesAcrossArbitraryCallbackBoundaries()
    {
        Amr1FrameEncoder encoder = new Amr1FrameEncoder(16000);
        byte[] first = new byte[200];
        byte[] second = new byte[2800];
        assertEquals(0, encoder.accept(first).length);
        byte[][] packets = encoder.accept(second);
        assertEquals(0, packets.length);
        byte[][] more = encoder.accept(new byte[3400]);
        assertEquals(2, more.length);
        byte[][] finalPackets = encoder.finishPackets();
        assertEquals(3, finalPackets[0][14]);
        assertEquals(0, finalPackets[0][15] & Amr1FrameEncoder.FLAG_LAST);
        assertEquals(1, finalPackets[1][14]);
        assertEquals(Amr1FrameEncoder.FLAG_LAST, finalPackets[1][15]);
    }
}
