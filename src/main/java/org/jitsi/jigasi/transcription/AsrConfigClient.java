package org.jitsi.jigasi.transcription;

import org.json.JSONObject;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;

/** Fetches the effective configuration once for each newly created transcript session. */
public final class AsrConfigClient
{
    private static final String DEFAULT_URL = "http://api:9000/mapi/internal/jigasi/v1/asr-config";

    public static final class Config
    {
        public boolean enabled;
        public String apiKey;
        public String workspaceId;
        public String model;
        public String servicePlan = "BAILIAN";
        public String asrWebSocketUrl;
        public int sampleRate = 16000;
        public String directToken;
    }

    private AsrConfigClient() { }

    public static Config fetchConfigured()
    {
        String url = System.getenv().getOrDefault("JIGASI_BAILIAN_ASR_CONFIG_URL", DEFAULT_URL);
        return fetch(url);
    }

    static Config fetch(String url)
    {
        try
        {
            URI uri = URI.create(url);
            if (uri.getHost() == null || uri.getUserInfo() != null || !"http".equalsIgnoreCase(uri.getScheme())
                    || !"api".equalsIgnoreCase(uri.getHost()) || uri.getPort() != 9000
                    || !"/mapi/internal/jigasi/v1/asr-config".equals(uri.getPath()))
                throw new IllegalStateException("ASR config endpoint must use the internal API host");
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
            HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(3)).GET().build();
            HttpResponse<String> response = sendWithBoundedRetry(client, request);
            if (response.statusCode() != 200) throw new IllegalStateException("ASR config request failed");
            return parse(response.body());
        }
        catch (InterruptedException error)
        {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("ASR config request interrupted");
        }
        catch (IllegalStateException error) { throw error; }
        catch (Exception error) { throw new IllegalStateException("ASR config is unavailable"); }
    }

    static Config parse(String json)
    {
        try
        {
            JSONObject body = new JSONObject(json);
            Config config = new Config();
            config.enabled = body.optBoolean("enabled", false);
            config.apiKey = body.optString("apiKey", null);
            config.workspaceId = body.optString("workspaceId", null);
            config.model = body.optString("model", null);
            config.servicePlan = body.optString("servicePlan", "BAILIAN");
            config.asrWebSocketUrl = body.optString("asrWebSocketUrl", null);
            config.sampleRate = body.optInt("sampleRate", 16000);
            if (!"BAILIAN".equals(config.servicePlan) && !"MEETING_MANAGEMENT".equals(config.servicePlan))
                throw new IllegalStateException("ASR config response has an unsupported service plan");
            if ("BAILIAN".equals(config.servicePlan) && config.enabled && (blank(config.apiKey) || config.apiKey.length() > 4096
                    || blank(config.workspaceId) || !config.workspaceId.matches("[A-Za-z0-9_-]{1,128}")
                    || blank(config.model) || config.model.length() > 128))
                throw new IllegalStateException("ASR config response is invalid");
            if ("MEETING_MANAGEMENT".equals(config.servicePlan) && config.enabled && (!validWebSocket(config.asrWebSocketUrl)
                    || (config.sampleRate != 16000 && config.sampleRate != 44100 && config.sampleRate != 48000)))
                throw new IllegalStateException("ASR config response is invalid");
            return config;
        }
        catch (IllegalStateException error) { throw error; }
        catch (Exception error) { throw new IllegalStateException("ASR config is unavailable"); }
    }

    private static HttpResponse<String> sendWithBoundedRetry(HttpClient client, HttpRequest request) throws Exception
    {
        Exception last = null;
        for (int attempt = 0; attempt < 2; attempt++)
        {
            try
            {
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200 || response.statusCode() < 500) return response;
                last = new IllegalStateException("ASR config request failed");
            }
            catch (java.io.IOException error) { last = error; }
        }
        if (last != null) throw last;
        throw new IllegalStateException("ASR config request failed");
    }

    private static boolean blank(String value) { return value == null || value.trim().isEmpty(); }
    private static boolean validWebSocket(String value)
    {
        try
        {
            URI uri = URI.create(value);
            return ("ws".equalsIgnoreCase(uri.getScheme()) || "wss".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null && uri.getFragment() == null;
        }
        catch (Exception error) { return false; }
    }
}
