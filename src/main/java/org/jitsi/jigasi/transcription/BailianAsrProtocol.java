/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026 CloudMeet
 * Licensed under the Apache License, Version 2.0.
 */
package org.jitsi.jigasi.transcription;

import org.json.*;

import java.util.UUID;

/** Serialization and safe result extraction for Bailian Qwen ASR events. */
final class BailianAsrProtocol
{
    private BailianAsrProtocol()
    {
    }

    static String runTask(UUID taskId, String model, String format,
                          int sampleRate)
    {
        JSONObject header = new JSONObject();
        header.put("action", "run-task");
        header.put("task_id", taskId.toString());
        header.put("streaming", "duplex");

        JSONObject parameters = new JSONObject();
        parameters.put("format", format);
        parameters.put("sample_rate", sampleRate);

        JSONObject payload = new JSONObject();
        payload.put("task_group", "audio");
        payload.put("task", "asr");
        payload.put("function", "recognition");
        payload.put("model", model);
        payload.put("parameters", parameters);
        payload.put("input", new JSONObject());

        JSONObject message = new JSONObject();
        message.put("header", header);
        message.put("payload", payload);
        return message.toString();
    }

    static String finishTask(UUID taskId)
    {
        JSONObject header = new JSONObject();
        header.put("action", "finish-task");
        header.put("task_id", taskId.toString());
        header.put("streaming", "duplex");

        JSONObject payload = new JSONObject();
        payload.put("input", new JSONObject());

        JSONObject message = new JSONObject();
        message.put("header", header);
        message.put("payload", payload);
        return message.toString();
    }

    static String finalText(String eventText)
    {
        try
        {
            JSONObject event = new JSONObject(eventText);
            if (!"result-generated".equals(
                event.getJSONObject("header").optString("event")))
            {
                return null;
            }

            JSONObject payload = event.getJSONObject("payload");
            JSONObject output = payload.optJSONObject("output");
            if (output == null)
            {
                return null;
            }
            JSONObject sentence = output.optJSONObject("sentence");
            if (sentence == null
                || sentence.optBoolean("heartbeat", false)
                || !sentence.optBoolean("sentence_end", false))
            {
                return null;
            }

            String text = sentence.optString("text", "").trim();
            return text.isEmpty() ? null : text;
        }
        catch (JSONException e)
        {
            return null;
        }
    }
}
