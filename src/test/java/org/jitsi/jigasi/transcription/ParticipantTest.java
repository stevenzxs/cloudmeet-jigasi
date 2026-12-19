package org.jitsi.jigasi.transcription;

import org.jitsi.jigasi.JigasiBundleActivator;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import org.jivesoftware.smack.packet.Presence;
import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceReference;

import javax.media.Buffer;
import javax.media.format.AudioFormat;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class ParticipantTest
{
    private BundleContext previousContext;

    @Before
    public void setUpConfigurationService()
    {
        previousContext = JigasiBundleActivator.osgiContext;
        Object configService = Proxy.newProxyInstance(
            getClass().getClassLoader(),
            new Class<?>[]{ org.jitsi.service.configuration.ConfigurationService.class },
            (proxy, method, args) -> {
                if ("getBoolean".equals(method.getName()))
                {
                    return args[1];
                }
                if ("getString".equals(method.getName()))
                {
                    return args[1];
                }
                if ("getPropertyNamesByPrefix".equals(method.getName()))
                {
                    return java.util.Collections.emptyList();
                }
                return null;
            });
        JigasiBundleActivator.osgiContext = (BundleContext) Proxy.newProxyInstance(
            getClass().getClassLoader(),
            new Class<?>[]{ BundleContext.class },
            (proxy, method, args) -> {
                if ("getServiceReference".equals(method.getName()))
                {
                    if (args[0] != org.jitsi.service.configuration.ConfigurationService.class)
                    {
                        return null;
                    }
                    return Proxy.newProxyInstance(
                        getClass().getClassLoader(),
                        new Class<?>[]{ ServiceReference.class },
                        (ref, m, a) -> null);
                }
                if ("getService".equals(method.getName()))
                {
                    return configService;
                }
                return null;
            });
    }

    @After
    public void tearDownConfigurationService()
    {
        JigasiBundleActivator.osgiContext = previousContext;
    }

    @Test
    public void participantWithoutChatRoomMemberIsNotRequestingTranscription()
    {
        Participant participant = new Participant(null, "participant-id");

        assertFalse(participant.isRequestingTranscription());
    }

    @Test
    public void nullPresenceIsNotRequestingTranscription()
    {
        assertFalse(Participant.isRequestingTranscription((Presence) null));
    }

    @Test
    public void joinedParticipantStreamsBufferedAudio() throws Exception
    {
        AtomicInteger streamChunks = new AtomicInteger();
        AtomicInteger singleRequests = new AtomicInteger();
        Transcriber transcriber = new Transcriber(
            fakeService(streamChunks, singleRequests));
        transcriber.executorService =
            java.util.concurrent.Executors.newSingleThreadExecutor();

        Participant participant = new Participant(transcriber, "7fc6a145");
        participant.joined();
        feedHalfSecondOfAudio(participant);

        waitForCount(streamChunks, 1);
        assertEquals(0, singleRequests.get());
        transcriber.executorService.shutdownNow();
    }

    @Test
    public void participantWithoutActiveStreamDoesNotFallBackToSingleRequest()
        throws Exception
    {
        AtomicInteger streamChunks = new AtomicInteger();
        AtomicInteger singleRequests = new AtomicInteger();
        Transcriber transcriber = new Transcriber(
            fakeService(streamChunks, singleRequests));
        transcriber.executorService =
            java.util.concurrent.Executors.newSingleThreadExecutor();

        Participant participant = new Participant(transcriber, "7fc6a145");
        feedHalfSecondOfAudio(participant);

        Thread.sleep(200);
        assertEquals(0, streamChunks.get());
        assertEquals(0, singleRequests.get());
        transcriber.executorService.shutdownNow();
    }

    @Test
    public void joinedParticipantAutomaticallyRestartsFailedStreamingSession()
        throws Exception
    {
        AtomicInteger createdSessions = new AtomicInteger();
        AtomicInteger secondSessionChunks = new AtomicInteger();
        TranscriptionService service = new TranscriptionService()
        {
            @Override public boolean supportsFragmentTranscription() { return false; }
            @Override public void sendSingleRequest(TranscriptionRequest r, java.util.function.Consumer<TranscriptionResult> c) { }
            @Override public boolean supportsStreamRecognition() { return true; }
            @Override public boolean isConfiguredProperly() { return true; }
            @Override public StreamingRecognitionSession initStreamingSession(Participant p)
            {
                int index = createdSessions.incrementAndGet();
                return new StreamingRecognitionSession()
                {
                    @Override public void sendRequest(TranscriptionRequest r)
                    {
                        if (index == 2) secondSessionChunks.incrementAndGet();
                    }
                    @Override public void end() { }
                    @Override public boolean ended() { return index == 1; }
                    @Override public void addTranscriptionListener(TranscriptionListener l) { }
                };
            }
        };
        Transcriber transcriber = new Transcriber(service);
        transcriber.executorService = java.util.concurrent.Executors.newSingleThreadExecutor();
        Participant participant = new Participant(transcriber, "7fc6a145");
        participant.joined();

        feedHalfSecondOfAudio(participant);
        feedHalfSecondOfAudio(participant);

        waitForCount(secondSessionChunks, 1);
        org.junit.Assert.assertTrue(secondSessionChunks.get() >= 1);
        assertEquals(2, createdSessions.get());
        transcriber.executorService.shutdownNow();
    }

    @Test
    public void sessionRestartIsRateLimitedAfterProviderFailure()
        throws Exception
    {
        AtomicInteger attempts = new AtomicInteger();
        TranscriptionService service = new TranscriptionService()
        {
            @Override public boolean supportsFragmentTranscription() { return false; }
            @Override public void sendSingleRequest(TranscriptionRequest r, java.util.function.Consumer<TranscriptionResult> c) { }
            @Override public boolean supportsStreamRecognition() { return true; }
            @Override public boolean isConfiguredProperly() { return true; }
            @Override public StreamingRecognitionSession initStreamingSession(Participant p)
            {
                attempts.incrementAndGet();
                throw new IllegalStateException("provider temporarily unavailable");
            }
        };
        Transcriber transcriber = new Transcriber(service);
        transcriber.executorService = java.util.concurrent.Executors.newSingleThreadExecutor();
        Participant participant = new Participant(transcriber, "7fc6a145");
        try
        {
            participant.joined();
        }
        catch (IllegalStateException expected)
        {
            // simulate provider failing at join time; next audio chunk must respect backoff
        }
        int afterJoin = attempts.get();

        feedHalfSecondOfAudio(participant);
        Thread.sleep(200);

        assertEquals("should retry once and then back off instead of retrying on every audio chunk", afterJoin + 1, attempts.get());
        transcriber.executorService.shutdownNow();
    }

    @Test
    public void transcriberStopEndsActiveParticipantStreamingSessions()
        throws Exception
    {
        AtomicInteger endedSessions = new AtomicInteger();
        Transcriber transcriber = new Transcriber(
            fakeService(new AtomicInteger(), new AtomicInteger(), endedSessions));
        org.jitsi.jigasi.transcription.action.ActionServicesHandler
            .init(JigasiBundleActivator.osgiContext);
        transcriber.start();
        transcriber.maybeAddParticipant("7fc6a145");
        transcriber.participantJoined("7fc6a145");

        assertEquals(0, endedSessions.get());
        transcriber.stop();
        assertEquals(1, endedSessions.get());
    }

    private static void feedHalfSecondOfAudio(Participant participant)
    {
        AudioFormat format = new AudioFormat(
            AudioFormat.LINEAR, 48000, 16, 2);
        for (int i = 0; i < 25; i++)
        {
            Buffer buffer = new Buffer();
            buffer.setData(new byte[1920]);
            buffer.setLength(1920);
            buffer.setFormat(format);
            participant.giveBuffer(buffer);
        }
    }

    private static void waitForCount(AtomicInteger counter, int expected)
        throws InterruptedException
    {
        long deadline = System.currentTimeMillis() + 2000;
        while (counter.get() < expected && System.currentTimeMillis() < deadline)
        {
            Thread.sleep(20);
        }
        org.junit.Assert.assertTrue("expected at least " + expected + " but was " + counter.get(), counter.get() >= expected);
    }

    private static TranscriptionService fakeService(
        AtomicInteger streamChunks, AtomicInteger singleRequests)
    {
        return fakeService(streamChunks, singleRequests, new AtomicInteger());
    }

    private static TranscriptionService fakeService(
        AtomicInteger streamChunks, AtomicInteger singleRequests,
        AtomicInteger endedSessions)
    {
        return new TranscriptionService()
        {
            @Override
            public boolean supportsFragmentTranscription()
            {
                return false;
            }

            @Override
            public void sendSingleRequest(
                TranscriptionRequest request,
                java.util.function.Consumer<TranscriptionResult> consumer)
            {
                singleRequests.incrementAndGet();
                throw new UnsupportedOperationException("streaming only");
            }

            @Override
            public boolean supportsStreamRecognition()
            {
                return true;
            }

            @Override
            public StreamingRecognitionSession initStreamingSession(
                Participant participant)
            {
                return new StreamingRecognitionSession()
                {
                    private boolean ended;

                    @Override
                    public void sendRequest(TranscriptionRequest request)
                    {
                        streamChunks.incrementAndGet();
                    }

                    @Override
                    public void end()
                    {
                        if (!ended)
                        {
                            ended = true;
                            endedSessions.incrementAndGet();
                        }
                    }

                    @Override
                    public boolean ended()
                    {
                        return ended;
                    }

                    @Override
                    public void addTranscriptionListener(
                        TranscriptionListener listener)
                    {
                    }
                };
            }

            @Override
            public boolean isConfiguredProperly()
            {
                return true;
            }
        };
    }
}
