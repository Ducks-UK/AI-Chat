package dev.ducksuk.duckgpt;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** Direct background HTTP client for Google's Gemini Developer API. */
final class GeminiApi {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private GeminiApi() {}

    static CompletableFuture<String> generate(
            String apiKey,
            String model,
            String systemInstruction,
            String prompt,
            int maxOutputTokens
    ) {
        if (apiKey == null || apiKey.isBlank()) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Gemini API key is missing. Open /duckgpt settings."));
        }
        if (model == null || !model.matches("[A-Za-z0-9._-]{1,100}")) {
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException("Model ID contains unsupported characters."));
        }

        JsonObject body = new JsonObject();
        JsonObject system = new JsonObject();
        JsonArray systemParts = new JsonArray();
        JsonObject systemText = new JsonObject();
        systemText.addProperty("text", systemInstruction);
        systemParts.add(systemText);
        system.add("parts", systemParts);
        body.add("systemInstruction", system);

        JsonObject userContent = new JsonObject();
        JsonArray userParts = new JsonArray();
        JsonObject userText = new JsonObject();
        userText.addProperty("text", prompt);
        userParts.add(userText);
        userContent.add("parts", userParts);
        JsonArray contents = new JsonArray();
        contents.add(userContent);
        body.add("contents", contents);

        JsonObject generationConfig = new JsonObject();
        generationConfig.addProperty("maxOutputTokens", Math.max(32, Math.min(2048, maxOutputTokens)));
        body.add("generationConfig", generationConfig);

        URI endpoint = URI.create(
                "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent");

        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofSeconds(45))
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Accept", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();

        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(GeminiApi::readResponse);
    }

    private static String readResponse(HttpResponse<String> response) {
        JsonObject json;
        try {
            json = JsonParser.parseString(response.body()).getAsJsonObject();
        } catch (RuntimeException exception) {
            throw new java.util.concurrent.CompletionException(
                    new IOException("Gemini returned an unreadable response (HTTP "
                            + response.statusCode() + ").", exception));
        }

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String detail = "HTTP " + response.statusCode();
            if (json.has("error") && json.get("error").isJsonObject()) {
                JsonObject error = json.getAsJsonObject("error");
                if (error.has("message")) detail += ": " + error.get("message").getAsString();
            }
            throw new java.util.concurrent.CompletionException(new IOException(limit(detail, 180)));
        }

        if (!json.has("candidates") || !json.get("candidates").isJsonArray()
                || json.getAsJsonArray("candidates").isEmpty()) {
            throw new java.util.concurrent.CompletionException(
                    new IOException("Gemini returned no response candidates."));
        }

        JsonObject candidate = json.getAsJsonArray("candidates").get(0).getAsJsonObject();
        if (!candidate.has("content") || !candidate.get("content").isJsonObject()) {
            throw new java.util.concurrent.CompletionException(
                    new IOException("Gemini response did not contain text content."));
        }

        JsonArray parts = candidate.getAsJsonObject("content").getAsJsonArray("parts");
        if (parts == null) {
            throw new java.util.concurrent.CompletionException(
                    new IOException("Gemini response did not contain text parts."));
        }

        StringBuilder result = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            JsonObject part = parts.get(i).getAsJsonObject();
            if (part.has("text") && !part.get("text").isJsonNull()) {
                if (!result.isEmpty()) result.append('\n');
                result.append(part.get("text").getAsString());
            }
        }

        String text = result.toString().trim();
        if (text.isEmpty()) {
            throw new java.util.concurrent.CompletionException(
                    new IOException("Gemini returned an empty answer."));
        }
        return text;
    }

    private static String limit(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }
}
