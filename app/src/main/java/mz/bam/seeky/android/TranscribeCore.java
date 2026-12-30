package mz.bam.seeky.android;

import java.io.IOException;
import org.json.*;

/** 5.103 · O pedido de transcrição ao Gemini e a leitura da resposta, iguais no telemóvel e no computador. */
class TranscribeCore {
    static final String SOURCE = "Transcrição automática (Gemini)", PARTIAL = SOURCE + " · em curso";
    static final long CHUNK_MS = 2 * 60 * 1000L, RETRY_MS = 24 * 3600 * 1000L;
    static final int MAX_PIECE = 12 * 1024 * 1024;

    /** Um pedaço de som com a instrução do que escrever ({@link LyricsText#prompt}). */
    static JSONObject payload(byte[] audio, String mime, String prompt) throws JSONException {
        return new JSONObject()
                .put("contents", new JSONArray().put(new JSONObject().put("role", "user").put("parts", new JSONArray()
                        .put(new JSONObject().put("inline_data", new JSONObject().put("mime_type", mime.isEmpty() ? "audio/aac" : mime).put("data", java.util.Base64.getEncoder().encodeToString(audio))))
                        .put(new JSONObject().put("text", prompt)))))
                .put("generationConfig", new JSONObject().put("temperature", 0).put("maxOutputTokens", 8192));
    }
    static LyricsText.Reply answer(String raw) throws IOException {
        try { return reply(raw); }
        catch (JSONException e) { throw new IOException(e.getMessage() != null && e.getMessage().startsWith("blocked") ? "O Gemini recusou este áudio." : "Resposta do Gemini inválida."); }
    }
    /** Text and finish reason of a Gemini answer; a blocked prompt is an error. */
    static LyricsText.Reply reply(String raw) throws JSONException {
        JSONObject data = new JSONObject(raw);
        JSONObject feedback = data.optJSONObject("promptFeedback");
        if (feedback != null && !feedback.optString("blockReason", "").isEmpty()) throw new JSONException("blocked:" + feedback.optString("blockReason"));
        JSONArray candidates = data.optJSONArray("candidates");
        if (candidates == null || candidates.length() == 0) return new LyricsText.Reply("", "EMPTY");
        JSONObject first = candidates.getJSONObject(0);
        StringBuilder text = new StringBuilder();
        JSONObject content = first.optJSONObject("content");
        JSONArray parts = content == null ? null : content.optJSONArray("parts");
        if (parts != null) for (int i = 0; i < parts.length(); i++) { JSONObject p = parts.optJSONObject(i); if (p != null && !p.optBoolean("thought")) text.append(p.optString("text", "")); }
        return new LyricsText.Reply(text.toString(), first.optString("finishReason", ""));
    }
}
