package org.jitsi.jigasi.transcription;

import org.eclipse.jetty.websocket.api.StatusCode;
import org.eclipse.jetty.websocket.api.WebSocketAdapter;
import org.eclipse.jetty.websocket.client.ClientUpgradeRequest;
import org.eclipse.jetty.websocket.client.WebSocketClient;
import org.eclipse.jetty.util.ssl.SslContextFactory;
import org.jitsi.utils.logging.Logger;
import org.json.JSONObject;

import javax.media.format.AudioFormat;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** WebSocket client for the meeting-management section 7.1 AMR1 protocol. */
public final class IndependentStreamingTranscriptionService implements TranscriptionService
{
    private static final Logger logger = Logger.getLogger(IndependentStreamingTranscriptionService.class);
    private final MeetingManagementAsrConfig config;

    public IndependentStreamingTranscriptionService(MeetingManagementAsrConfig config) { this.config = config; }
    @Override public boolean supportsFragmentTranscription() { return false; }
    @Override public void sendSingleRequest(TranscriptionRequest request, Consumer<TranscriptionResult> consumer)
    { throw new UnsupportedOperationException("Meeting-management ASR only supports streaming"); }
    @Override public boolean supportsStreamRecognition() { return true; }
    @Override public boolean isConfiguredProperly() { return config != null && config.endpoint != null; }
    @Override public StreamingRecognitionSession initStreamingSession(Participant participant)
    {
        if (!isConfiguredProperly()) throw new IllegalStateException("Meeting-management ASR endpoint is missing");
        return new Session(participant);
    }

    private final class Session implements StreamingRecognitionSession
    {
        private final Participant participant;
        private final WebSocketClient client;
        private final Socket socket = new Socket();
        private final CopyOnWriteArrayList<TranscriptionListener> listeners = new CopyOnWriteArrayList<>();
        private final ThreadPoolExecutor sender = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(100), r -> { Thread t = new Thread(r, "meeting-asr-send"); t.setDaemon(true); return t; },
                (r, executor) -> fail("audio-backpressure"));
        private final AtomicBoolean ended = new AtomicBoolean();
        private final AtomicBoolean completed = new AtomicBoolean();
        private final MeetingAsrMessageIds messageIds = new MeetingAsrMessageIds();
        private final AsrTimelineClock timelineClock = new AsrTimelineClock();
        private final Set<Long> finalSequences = ConcurrentHashMap.newKeySet();
        private long packetsSent;
        private long pcmBytesSent;
        private long partialsSeen;
        private long finalsSeen;
        private long lastAudioSentAtMs;
        private long lastStatsLogAtMs;
        private final CountDownLatch ready = new CountDownLatch(1);
        private volatile org.eclipse.jetty.websocket.api.Session connection;
        private volatile boolean failed;
        private volatile Amr1FrameEncoder encoder;
        private final MeetingAsrPcmAdapter pcmAdapter = new MeetingAsrPcmAdapter(config.sampleRate);

        Session(Participant participant)
        {
            this.participant = participant;
            if (config.insecureTls && "wss".equalsIgnoreCase(config.endpoint.getScheme()))
            {
                logger.warn("Meeting-management ASR TLS certificate verification is DISABLED for this Jigasi process");
                SslContextFactory ssl = new SslContextFactory(true);
                ssl.setTrustAll(true);
                client = new WebSocketClient(ssl);
            }
            else
            {
                client = new WebSocketClient();
            }
        }

        @Override public void sendRequest(TranscriptionRequest request)
        {
            if (ended.get() || failed) return;
            try { sender.execute(() -> sendAudio(request)); }
            catch (RejectedExecutionException error) { fail("audio-backpressure"); }
        }

        private void sendAudio(TranscriptionRequest request)
        {
            try
            {
                byte[] audio = request.getAudio();
                AudioFormat format = request.getFormat();
                if (audio == null || audio.length == 0) return;
                byte[] convertedAudio = pcmAdapter.convert(audio, format);
                if (connection == null) connect();
                if (failed || connection == null || !connection.isOpen()) return;
                if (encoder == null) encoder = new Amr1FrameEncoder(config.sampleRate);
                for (byte[] packet : encoder.accept(convertedAudio))
                    connection.getRemote().sendBytes(ByteBuffer.wrap(packet));
                recordAudioSent(convertedAudio.length);
            }
            catch (Exception error)
            {
                logger.warn("Meeting-management ASR audio-send failed (" + error.getClass().getSimpleName() + ")");
                fail("audio-send");
            }
        }

        private void connect() throws Exception
        {
            client.setConnectTimeout(10000);
            client.start();
            ClientUpgradeRequest upgrade = new ClientUpgradeRequest();
            String base = config.endpoint.getScheme() + "://" + config.endpoint.getRawAuthority() + config.endpoint.getRawPath();
            URI connectUri = URI.create(base + (config.endpoint.getRawQuery() == null ? "" : "?" + config.endpoint.getRawQuery()));
            connection = client.connect(socket, connectUri, upgrade).get(15, TimeUnit.SECONDS);
            if (!ready.await(15, TimeUnit.SECONDS) || failed) throw new IllegalStateException("ASR server did not become ready");
        }

        @Override public void end()
        {
            if (!ended.compareAndSet(false, true)) return;
            try
            {
                sender.execute(() -> {
                    try
                    {
                        if (connection != null && connection.isOpen())
                        {
                            if (encoder != null)
                            {
                                for (byte[] packet : encoder.finishPackets())
                                    connection.getRemote().sendBytes(ByteBuffer.wrap(packet));
                            }
                            connection.getRemote().sendString("{\"cmd\":\"stop\"}");
                            socket.waitDone();
                        }
                    }
                    catch (Exception error) { fail("stop"); }
                    finally { notifyCompleted(); close(); sender.shutdown(); }
                });
            }
            catch (RejectedExecutionException error) { fail("audio-backpressure"); }
        }
        @Override public boolean ended() { return (ended.get() && socket.done.getCount() == 0) || failed; }
        @Override public void addTranscriptionListener(TranscriptionListener listener) { if (listener != null) listeners.add(listener); }

        private void onMessage(String message)
        {
            try
            {
                JSONObject event = new JSONObject(message);
                String type = event.optString("type");
                if ("ready".equals(type)) ready.countDown();
                else if ("done".equals(type))
                {
                    logger.info("Meeting ASR done: reason=" + event.optString("reason", "unknown")
                            + " segments=" + event.optInt("segments", -1)
                            + " chars=" + event.optInt("chars", -1));
                    socket.done.countDown();
                }
                else if ("error".equals(type)) fail("server-error-" + event.optString("code", "unknown"));
                else if ("partial".equals(type) || "final".equals(type))
                {
                    boolean interim = "partial".equals(type);
                    long sequence = event.optLong(interim ? "seq" : "segSeq", -1);
                    if (!interim && sequence >= 0 && !finalSequences.add(sequence)) return;
                    String text = event.optString("text", "");
                    if (text.isBlank()) return;
                    if (interim) partialsSeen++; else finalsSeen++;
                    TranscriptionResult result = new TranscriptionResult(participant,
                            messageIds.forResult(interim),
                            interim, participant == null ? "und" : participant.getSourceLanguage(), 0,
                            new TranscriptionAlternative(text));
                    result.setTimestamp(timelineClock.toWallClock(
                            System.currentTimeMillis(), event.optLong("start", -1), config.sampleRate * 2L / 1000));
                    for (TranscriptionListener listener : listeners) listener.notify(result);
                }
            }
            catch (RuntimeException error) { fail("invalid-server-event"); }
        }

        private synchronized void recordAudioSent(int byteCount)
        {
            long now = System.currentTimeMillis();
            if (lastAudioSentAtMs > 0 && now - lastAudioSentAtMs > 5000)
            {
                logger.info("Meeting ASR audio resumed after " + ((now - lastAudioSentAtMs) / 1000)
                        + "s silence; totalPackets=" + packetsSent + " finals=" + finalsSeen);
            }
            lastAudioSentAtMs = now;
            packetsSent++;
            pcmBytesSent += byteCount;
            timelineClock.onAudioSent(now, byteCount, config.sampleRate * 2L / 1000);
            if (now - lastStatsLogAtMs >= 15000)
            {
                lastStatsLogAtMs = now;
                logger.info("Meeting ASR audio stats: packets=" + packetsSent
                        + " pcmBytes=" + pcmBytesSent + " partials=" + partialsSeen + " finals=" + finalsSeen);
            }
        }

        private void fail(String code)
        {
            if (failed) return;
            failed = true; ready.countDown(); socket.done.countDown();
            logger.warn("Meeting-management ASR session failed: " + code);
            notifyCompleted(); close(); sender.shutdownNow();
        }
        private void notifyCompleted()
        {
            if (completed.compareAndSet(false, true)) for (TranscriptionListener listener : listeners) listener.completed();
        }
        private void close()
        {
            try { if (connection != null && connection.isOpen()) connection.close(StatusCode.NORMAL, "complete"); } catch (RuntimeException ignored) { }
            try { client.stop(); } catch (Exception ignored) { }
        }
        private final class Socket extends WebSocketAdapter
        {
            private final CountDownLatch done = new CountDownLatch(1);
            void waitDone() throws InterruptedException { done.await(10, TimeUnit.SECONDS); }
            @Override public void onWebSocketText(String message) { onMessage(message); }
            @Override public void onWebSocketError(Throwable cause) { fail("websocket-error"); }
            @Override public void onWebSocketClose(int code, String reason) { if (!ended.get() && done.getCount() > 0) fail("websocket-closed"); else done.countDown(); }
        }
    }
}
