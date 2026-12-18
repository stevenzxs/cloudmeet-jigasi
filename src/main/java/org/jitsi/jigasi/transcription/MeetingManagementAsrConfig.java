package org.jitsi.jigasi.transcription;

import java.net.URI;
import org.jitsi.service.configuration.ConfigurationService;

/** Explicit endpoint configuration for the meeting-management direct ASR service. */
public final class MeetingManagementAsrConfig
{
    public final URI endpoint;
    public final String directToken;
    public final int sampleRate;
    public final boolean insecureTls;

    private MeetingManagementAsrConfig(URI endpoint, String directToken, int sampleRate, boolean insecureTls)
    {
        this.endpoint = endpoint;
        this.directToken = directToken;
        this.sampleRate = sampleRate;
        this.insecureTls = insecureTls;
    }

    public static MeetingManagementAsrConfig fetchConfigured()
    {
        ConfigurationService configuration
            = org.jitsi.jigasi.JigasiBundleActivator.getConfigurationService();
        String endpoint = configuration.getString("org.jitsi.jigasi.transcription.meetingManagement.asrWebSocketUrl",
                System.getenv().getOrDefault("MEETING_MANAGEMENT_ASR_WS_URL", ""));
        String token = configuration.getString("org.jitsi.jigasi.transcription.meetingManagement.directToken",
                System.getenv().getOrDefault("MEETING_MANAGEMENT_ASR_DIRECT_TOKEN", ""));
        String rateValue = configuration.getString("org.jitsi.jigasi.transcription.meetingManagement.sampleRate",
                System.getenv().getOrDefault("MEETING_MANAGEMENT_ASR_SAMPLE_RATE", "16000"));
        boolean insecureTls = Boolean.parseBoolean(configuration.getString(
                "org.jitsi.jigasi.transcription.meetingManagement.insecureTls",
                System.getenv().getOrDefault("MEETING_MANAGEMENT_ASR_INSECURE_TLS", "false")));
        int rate;
        try { rate = Integer.parseInt(rateValue); }
        catch (NumberFormatException error) { throw new IllegalStateException("Invalid meeting-management ASR sample rate"); }
        return from(endpoint, token, rate, insecureTls);
    }

    public static MeetingManagementAsrConfig from(String endpoint, String token, int rate)
    {
        return from(endpoint, token, rate, false);
    }

    public static MeetingManagementAsrConfig from(String endpoint, String token, int rate, boolean insecureTls)
    {
        try
        {
            URI uri = URI.create(endpoint);
            if (!("ws".equalsIgnoreCase(uri.getScheme()) || "wss".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null
                    || (rate != 16000 && rate != 44100 && rate != 48000))
                throw new IllegalArgumentException();
            java.util.List<String> queryParts = new java.util.ArrayList<>();
            String query = uri.getRawQuery();
            if (query != null && !query.isBlank()) queryParts.add(query);
            if (query == null || !query.matches("(?:^|&)sample_rate=[^&]*(?:&|$).*")) queryParts.add("sample_rate=" + rate);
            if (query == null || !query.matches("(?:^|&)diarization=[^&]*(?:&|$).*")) queryParts.add("diarization=0");
            if (token != null && !token.isBlank() && (query == null || !query.matches("(?:^|&)token=[^&]*(?:&|$).*")))
                queryParts.add("token=" + java.net.URLEncoder.encode(token, java.nio.charset.StandardCharsets.UTF_8));
            URI configured = new URI(uri.getScheme(), uri.getRawAuthority(), uri.getRawPath(), String.join("&", queryParts), null);
            return new MeetingManagementAsrConfig(configured, token == null ? "" : token, rate, insecureTls);
        }
        catch (Exception error) { throw new IllegalStateException("Meeting-management ASR endpoint configuration is invalid"); }
    }
}
