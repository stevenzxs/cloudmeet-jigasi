/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026 CloudMeet
 * Licensed under the Apache License, Version 2.0.
 */
package org.jitsi.jigasi.transcription;

import org.eclipse.jetty.websocket.api.*;
import org.eclipse.jetty.websocket.client.*;
import org.jitsi.jigasi.*;
import org.jitsi.utils.logging.*;

import javax.media.format.*;
import java.net.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;

/** Bailian Beijing Qwen Audio streaming transcription service. */
public class BailianStreamingTranscriptionService
    implements TranscriptionService
{
    public static final String P_ENABLED
        = "org.jitsi.jigasi.transcription.bailian.enabled";
    public static final String P_API_KEY
        = "org.jitsi.jigasi.transcription.bailian.apiKey";
    public static final String P_WORKSPACE_ID
        = "org.jitsi.jigasi.transcription.bailian.workspaceId";
    public static final String P_MODEL
        = "org.jitsi.jigasi.transcription.bailian.model";

    public static final String DEFAULT_MODEL
        = "qwen-audio-3.0-asr-flash-streaming";
    private static final String ENDPOINT_TEMPLATE
        = "wss://%s.cn-beijing.maas.aliyuncs.com/api-ws/v1/inference";

    private static final Logger logger
        = Logger.getLogger(BailianStreamingTranscriptionService.class);

    private final String apiKey;
    private final String workspaceId;
    private final String model;
    private final String endpoint;

    public BailianStreamingTranscriptionService()
    {
        this(JigasiBundleActivator.getConfigurationService()
                 .getString(P_API_KEY, null),
             JigasiBundleActivator.getConfigurationService()
                 .getString(P_WORKSPACE_ID, null),
             JigasiBundleActivator.getConfigurationService()
                 .getString(P_MODEL, DEFAULT_MODEL));
    }

    public BailianStreamingTranscriptionService(String apiKey, String workspaceId,
                                         String model)
    {
        this.apiKey = trimToNull(apiKey);
        this.workspaceId = trimToNull(workspaceId);
        this.model = trimToNull(model);
        this.endpoint = this.workspaceId == null ? null
            : endpointFor(this.workspaceId);
    }

    static String endpointFor(String workspaceId)
    {
        if (workspaceId == null || !workspaceId.matches("[A-Za-z0-9_-]+"))
        {
            throw new IllegalArgumentException("Invalid Bailian Workspace ID");
        }
        return String.format(ENDPOINT_TEMPLATE, workspaceId);
    }

    private static String trimToNull(String value)
    {
        if (value == null || value.trim().isEmpty())
        {
            return null;
        }
        return value.trim();
    }

    @Override
    public boolean supportsFragmentTranscription()
    {
        return false;
    }

    @Override
    public void sendSingleRequest(TranscriptionRequest request,
                                  Consumer<TranscriptionResult> resultConsumer)
    {
        throw new UnsupportedOperationException(
            "Bailian provider supports streaming transcription only");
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
        if (!isConfiguredProperly())
        {
            throw new IllegalStateException(
                "Bailian ASR is enabled but required configuration is missing");
        }
        return new Session(participant);
    }

    @Override
    public boolean isConfiguredProperly()
    {
        return apiKey != null && workspaceId != null && model != null
            && endpoint != null;
    }

    private final class Session implements StreamingRecognitionSession
    {
        private final Participant participant;
        private final UUID taskId = UUID.randomUUID();
        private final WebSocketClient client = new WebSocketClient();
        private final Endpoint socket = new Endpoint();
        private final List<TranscriptionListener> listeners
            = new CopyOnWriteArrayList<>();
        private final ExecutorService sender
            = Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, "bailian-asr-send");
                thread.setDaemon(true);
                return thread;
            });
        private final AtomicBoolean ended = new AtomicBoolean();
        private final AtomicBoolean completionNotified = new AtomicBoolean();
        private final CountDownLatch taskStarted = new CountDownLatch(1);
        private final CountDownLatch taskFinished = new CountDownLatch(1);
        private volatile org.eclipse.jetty.websocket.api.Session connection;
        private volatile boolean failed;

        Session(Participant participant)
        {
            this.participant = participant;
        }

        @Override
        public void sendRequest(TranscriptionRequest request)
        {
            if (ended.get() || failed)
            {
                return;
            }

            if (!isConfiguredProperly())
            {
                fail("configuration");
                throw new IllegalStateException(
                    "Bailian ASR is enabled but is not configured properly");
            }

            sender.execute(() -> {
                try
                {
                    byte[] audio = request.getAudio();
                    if (audio == null || audio.length == 0)
                    {
                        return;
                    }
                    if (connection == null)
                    {
                        startConnection(request.getFormat());
                    }
                    if (connection == null
                        || !connection.isOpen())
                    {
                        return;
                    }
                    connection.getRemote().sendBytes(ByteBuffer.wrap(audio));
                }
                catch (Exception e)
                {
                    fail("audio-send");
                }
            });
        }

        private void startConnection(AudioFormat format) throws Exception
        {
            if (format == null || !"LINEAR".equals(format.getEncoding())
                || format.getSampleRate() <= 0)
            {
                throw new IllegalArgumentException(
                    "Bailian requires LINEAR PCM audio with a sample rate");
            }

            client.setConnectTimeout(10000);
            client.start();
            ClientUpgradeRequest request = new ClientUpgradeRequest();
            request.setHeader("Authorization", "Bearer " + apiKey);
            request.setHeader("X-DashScope-WorkSpace", workspaceId);
            connection = client.connect(socket, new URI(endpoint), request)
                .get(15, TimeUnit.SECONDS);
            connection.getRemote().sendString(BailianAsrProtocol.runTask(
                taskId, model, "pcm", (int) format.getSampleRate()));
            if (!taskStarted.await(15, TimeUnit.SECONDS) || failed)
            {
                throw new IllegalStateException("Bailian ASR task did not start");
            }
        }

        @Override
        public void end()
        {
            if (!ended.compareAndSet(false, true))
            {
                return;
            }

            sender.execute(() -> {
                try
                {
                    if (connection != null && connection.isOpen() && !failed)
                    {
                        connection.getRemote().sendString(
                            BailianAsrProtocol.finishTask(taskId));
                        if (!taskFinished.await(10, TimeUnit.SECONDS))
                        {
                            fail("finish-timeout");
                        }
                    }
                }
                catch (Exception e)
                {
                    fail("finish-task");
                }
                finally
                {
                    notifyCompleted();
                    closeTransport();
                    sender.shutdown();
                }
            });
        }

        @Override
        public boolean ended()
        {
            return ended.get() || failed;
        }

        @Override
        public void addTranscriptionListener(TranscriptionListener listener)
        {
            if (listener != null)
            {
                listeners.add(listener);
            }
        }

        private void onMessage(String message)
        {
            try
            {
                org.json.JSONObject event = new org.json.JSONObject(message);
                String eventType = event.getJSONObject("header")
                    .optString("event");
                if ("task-started".equals(eventType))
                {
                    taskStarted.countDown();
                }
                else if ("task-finished".equals(eventType))
                {
                    taskFinished.countDown();
                }
                else if ("task-failed".equals(eventType))
                {
                    fail("task-failed:"
                        + event.getJSONObject("header")
                            .optString("error_code", "unknown"));
                }

                String text = BailianAsrProtocol.finalText(message);
                if (text != null)
                {
                    TranscriptionResult result = new TranscriptionResult(
                        participant, UUID.randomUUID(), false,
                        participant.getSourceLanguage(), 0,
                        new TranscriptionAlternative(text));
                    for (TranscriptionListener listener : listeners)
                    {
                        listener.notify(result);
                    }
                }
            }
            catch (RuntimeException e)
            {
                fail("invalid-server-event");
            }
        }

        private void fail(String safeCode)
        {
            if (failed)
            {
                return;
            }
            failed = true;
            taskStarted.countDown();
            taskFinished.countDown();
            logger.warn("Bailian ASR session failed: " + safeCode);
            notifyCompleted();
            closeTransport();
            sender.shutdownNow();
        }

        private void notifyCompleted()
        {
            if (completionNotified.compareAndSet(false, true))
            {
                for (TranscriptionListener listener : listeners)
                {
                    listener.completed();
                }
            }
        }

        private void closeTransport()
        {
            try
            {
                if (connection != null && connection.isOpen())
                {
                    connection.close(StatusCode.NORMAL, "session complete");
                }
            }
            catch (RuntimeException e)
            {
                logger.debug("Bailian WebSocket close failed");
            }
            try
            {
                client.stop();
            }
            catch (Exception e)
            {
                logger.debug("Bailian WebSocket client stop failed");
            }
        }

        private final class Endpoint extends WebSocketAdapter
        {
            @Override
            public void onWebSocketConnect(
                org.eclipse.jetty.websocket.api.Session session)
            {
                super.onWebSocketConnect(session);
            }

            @Override
            public void onWebSocketText(String message)
            {
                onMessage(message);
            }

            @Override
            public void onWebSocketError(Throwable cause)
            {
                fail("websocket-error");
            }

            @Override
            public void onWebSocketClose(int statusCode, String reason)
            {
                if (!ended.get() && taskFinished.getCount() != 0)
                {
                    fail("websocket-closed");
                }
            }
        }
    }
}
