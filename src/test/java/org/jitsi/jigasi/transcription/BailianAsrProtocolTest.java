package org.jitsi.jigasi.transcription;

import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

/** Contract tests for the documented Bailian Qwen streaming WebSocket events. */
public class BailianAsrProtocolTest
{
    @Test
    public void runTaskContainsWorkspaceModelAndAudioFormat()
    {
        UUID taskId = UUID.fromString("e484a7a7-32e2-415c-9cd0-9c4abf6c45ce");
        String message = BailianAsrProtocol.runTask(taskId,
            "qwen-audio-3.0-asr-flash-streaming", "pcm", 48000);

        assertTrue(message.contains("\"action\":\"run-task\""));
        assertTrue(message.contains(taskId.toString()));
        assertTrue(message.contains("\"streaming\":\"duplex\""));
        assertTrue(message.contains("\"model\":\"qwen-audio-3.0-asr-flash-streaming\""));
        assertTrue(message.contains("\"sample_rate\":48000"));
    }

    @Test
    public void endpointIsWorkspaceScopedInBeijing()
    {
        assertEquals("wss://workspace-123.cn-beijing.maas.aliyuncs.com/" +
                "api-ws/v1/inference",
            BailianStreamingTranscriptionService.endpointFor("workspace-123"));
    }

    @Test
    public void onlyCompletedSentencesProduceFinalResults()
    {
        String interim = "{\"header\":{\"event\":\"result-generated\"}," +
            "\"payload\":{\"output\":{\"sentence\":{\"sentence_id\":1," +
            "\"sentence_end\":false,\"text\":\"partial\"}}}}";
        String complete = "{\"header\":{\"event\":\"result-generated\"}," +
            "\"payload\":{\"output\":{\"sentence\":{\"sentence_id\":2," +
            "\"sentence_end\":true,\"text\":\"请把报告发给罗科。\"}}}}";
        String heartbeat = "{\"header\":{\"event\":\"result-generated\"}," +
            "\"payload\":{\"output\":{\"sentence\":{\"sentence_id\":0," +
            "\"sentence_end\":false,\"heartbeat\":true,\"text\":\"\"}}}}";

        assertNull(BailianAsrProtocol.finalText(interim));
        assertEquals("请把报告发给罗科。", BailianAsrProtocol.finalText(complete));
        assertNull(BailianAsrProtocol.finalText(heartbeat));
    }

    @Test
    public void finishTaskUsesSameTaskId()
    {
        UUID taskId = UUID.randomUUID();
        String message = BailianAsrProtocol.finishTask(taskId);

        assertTrue(message.contains("\"action\":\"finish-task\""));
        assertTrue(message.contains(taskId.toString()));
    }

    @Test
    public void malformedAndNonResultEventsDoNotCreateTranscriptText()
    {
        assertNull(BailianAsrProtocol.finalText("not-json"));
        assertNull(BailianAsrProtocol.finalText(
            "{\"header\":{\"event\":\"task-started\"},\"payload\":{}}"));
        assertNull(BailianAsrProtocol.finalText(
            "{\"header\":{\"event\":\"result-generated\"}," +
                "\"payload\":{\"output\":{\"sentence\":{" +
                "\"sentence_end\":true,\"text\":\" \"}}}}"));
        assertNull(BailianAsrProtocol.finalText(
            "{\"header\":{\"event\":\"result-generated\"}," +
                "\"payload\":{\"sentence_end\":true,\"text\":\"legacy\"}}"));
    }
}
