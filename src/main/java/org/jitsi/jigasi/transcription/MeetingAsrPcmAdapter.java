package org.jitsi.jigasi.transcription;

import javax.media.format.AudioFormat;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

/** Converts conference PCM to the mono S16LE format required by meeting ASR. */
final class MeetingAsrPcmAdapter
{
    private final int targetSampleRate;
    private final List<Short> pending = new ArrayList<>();
    private long baseSampleIndex;
    private long totalInputSamples;
    private double nextOutputPosition;
    private int sourceSampleRate = -1;

    MeetingAsrPcmAdapter(int targetSampleRate)
    {
        if (targetSampleRate <= 0)
            throw new IllegalArgumentException("Target sample rate must be positive");
        this.targetSampleRate = targetSampleRate;
    }

    synchronized byte[] convert(byte[] input, AudioFormat format)
    {
        validate(input, format);
        int sampleRate = (int) format.getSampleRate();
        if (sourceSampleRate != -1 && sourceSampleRate != sampleRate)
            throw new IllegalArgumentException("Input sample rate changed during meeting ASR session");
        sourceSampleRate = sampleRate;

        ByteOrder order = format.getEndian() == AudioFormat.BIG_ENDIAN
                ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN;
        ByteBuffer samples = ByteBuffer.wrap(input).order(order);
        int channels = format.getChannels();
        while (samples.remaining() >= channels * 2)
        {
            int sum = 0;
            for (int channel = 0; channel < channels; channel++) sum += samples.getShort();
            pending.add((short) (sum / channels));
            totalInputSamples++;
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        double step = (double) sampleRate / targetSampleRate;
        while (nextOutputPosition <= totalInputSamples - 1)
        {
            long leftIndex = (long) Math.floor(nextOutputPosition);
            double fraction = nextOutputPosition - leftIndex;
            if (fraction > 1e-9 && leftIndex + 1 >= totalInputSamples) break;

            short left = sampleAt(leftIndex);
            int value;
            if (fraction <= 1e-9)
            {
                value = left;
            }
            else
            {
                short right = sampleAt(leftIndex + 1);
                value = (int) Math.round(left + (right - left) * fraction);
            }
            output.write(value & 0xff);
            output.write((value >>> 8) & 0xff);
            nextOutputPosition += step;
        }

        long keepFrom = Math.max(baseSampleIndex, (long) Math.floor(nextOutputPosition));
        int discard = (int) Math.min(pending.size(), keepFrom - baseSampleIndex);
        if (discard > 0)
        {
            pending.subList(0, discard).clear();
            baseSampleIndex += discard;
        }
        return output.toByteArray();
    }

    private short sampleAt(long absoluteIndex)
    {
        long relative = absoluteIndex - baseSampleIndex;
        if (relative < 0 || relative >= pending.size())
            throw new IllegalStateException("Resampler sample fell outside retained input");
        return pending.get((int) relative);
    }

    private static void validate(byte[] input, AudioFormat format)
    {
        if (input == null || format == null || !"LINEAR".equalsIgnoreCase(format.getEncoding())
                || format.getSampleSizeInBits() != 16
                || (format.getChannels() != 1 && format.getChannels() != 2)
                || !Double.isFinite(format.getSampleRate()) || format.getSampleRate() <= 0
                || format.getSampleRate() != Math.rint(format.getSampleRate())
                || (format.getEndian() != AudioFormat.LITTLE_ENDIAN
                    && format.getEndian() != AudioFormat.BIG_ENDIAN
                    && format.getEndian() != AudioFormat.NOT_SPECIFIED)
                || input.length % (format.getChannels() * 2) != 0)
            throw new IllegalArgumentException("Unsupported or malformed meeting ASR PCM input");
    }
}
