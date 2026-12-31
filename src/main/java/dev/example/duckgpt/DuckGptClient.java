package dev.example.duckgpt;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class DuckGptClient implements ClientModInitializer {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "duckgpt-http");
        t.setDaemon(true);
        return t;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private static volatile String status = "Not checked";
    private static volatile boolean processing;

    @Override
    public void onInitializeClient() {
        DuckGptConfig.load();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(literal("duckgpt").executes(context -> {
                    Minecraft.getInstance().execute(() ->
                            Minecraft.getInstance().setScreen(new DuckGptScreen()));
                    return 1;
                })));

        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            if (processing || !DuckGptConfig.enabled) {
                return true;
            }

            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) {
                return true;
            }

            String username = mc.player.getGameProfile().name();
            if (username == null || username.isBlank()
                    || !message.toLowerCase(java.util.Locale.ROOT)
                    .contains(username.toLowerCase(java.util.Locale.ROOT))) {
                return true;
            }

            String cleaned = ChatText.clean(message.replaceAll(
                    "(?i)" + java.util.regex.Pattern.quote(username), " "));
            if (cleaned.isEmpty()) {
                status = "Skipped: removing your username left no message. Original sent.";
                mc.gui.getChat().addMessage(Component.literal("[DuckGPT] " + status));
                return true;
            }

            // Cancel the original chat send. The worker sends either the AI output or a safe fallback.
            status = "Processing…";
            processing = true;
            final String fallback = cleaned;
            final String selectedModel = DuckGptConfig.modelId();
            final String endpoint = DuckGptConfig.endpoint;

            WORKER.submit(() -> {
                String outgoing = fallback;
                String resultStatus;
                try {
                    String generated = requestModel(endpoint, selectedModel, fallback);
                    String validated = ChatText.clean(generated);
                    if (validated.isEmpty()) {
                        resultStatus = "AI returned an empty/invalid message; sent cleaned original.";
                    } else {
                        outgoing = validated;
                        resultStatus = "AI response sent (" + selectedModel + ").";
                    }
                } catch (Exception e) {
                    resultStatus = "AI unavailable (" + safeMessage(e)
                            + "); sent cleaned original.";
                }

                final String finalOutgoing = outgoing;
                final String finalStatus = resultStatus;
                mc.execute(() -> {
                    try {
                        if (mc.player != null && mc.player.connection != null) {
                            // Direct connection send bypasses the client chat-screen allow event.
                            mc.player.connection.sendChat(finalOutgoing);
                            status = finalStatus;
                            mc.gui.getChat().addMessage(Component.literal("[DuckGPT] " + finalStatus));
                        } else {
                            status = "Cancelled: disconnected before the message could be sent.";
                        }
                    } catch (Exception sendError) {
                        status = "Send failed: " + safeMessage(sendError)
                                + ". Message was not sent; check chat manually.";
                        mc.gui.getChat().addMessage(Component.literal("[DuckGPT] " + status));
                    } finally {
                        processing = false;
                    }
                });
            });
            return false;
        });
    }

    private static String requestModel(String endpoint, String model, String message) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("message", message);

        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(50))
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = HTTP.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + response.statusCode());
        }

        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
        if (!json.has("text") || json.get("text").isJsonNull()) {
            throw new IllegalStateException("service response has no 'text' field");
        }
        return json.get("text").getAsString();
    }

    private static String safeMessage(Exception e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) return e.getClass().getSimpleName();
        return message.length() > 100 ? message.substring(0, 100) : message;
    }

    public static String status() {
        return status;
    }
}
