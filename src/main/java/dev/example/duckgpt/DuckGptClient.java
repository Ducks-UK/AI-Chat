
package dev.example.duckgpt;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class DuckGptClient implements ClientModInitializer {

    private static final ExecutorService WORKER =
            Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, "duckgpt-http");
                thread.setDaemon(true);
                return thread;
            });

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private static volatile String status = "Not checked";
    private static volatile boolean processing;

    @Override
    public void onInitializeClient() {
        DuckGptConfig.load();

        // Register /duckgpt to open the settings screen.
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(
                        ClientCommands.literal("duckgpt").executes(context -> {
                            Minecraft mc = context.getSource().getClient();
                            mc.execute(() ->
                                    mc.gui.setScreen(new DuckGptScreen()));
                            return 1;
                        })
                )
        );

        // Intercept outgoing chat.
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
                    || !message.toLowerCase(Locale.ROOT)
                    .contains(username.toLowerCase(Locale.ROOT))) {
                return true;
            }

            String cleaned = ChatText.clean(message.replaceAll(
                    "(?i)" + java.util.regex.Pattern.quote(username), " "
            ));

            if (cleaned.isEmpty()) {
                status = "Username removal left no message; original sent.";
                showChatMessage(mc, status);
                return true;
            }

            // Cancel the original message while the AI processes it.
            processing = true;
            status = "Processing...";

            final String fallback = cleaned;
            final String selectedModel = DuckGptConfig.modelId();
            final String endpoint = DuckGptConfig.endpoint;

            WORKER.submit(() -> {
                String outgoing = fallback;
                String resultStatus;

                try {
                    String generated =
                            requestModel(endpoint, selectedModel, fallback);

                    String validated = ChatText.clean(generated);

                    if (validated.isEmpty()) {
                        resultStatus =
                                "AI returned an empty message; sent cleaned original.";
                    } else {
                        outgoing = validated;
                        resultStatus =
                                "AI response sent (" + selectedModel + ").";
                    }
                } catch (Exception exception) {
                    resultStatus = "AI unavailable (" + safeMessage(exception)
                            + "); sent cleaned original.";
                }

                final String finalOutgoing = outgoing;
                final String finalStatus = resultStatus;

                mc.execute(() -> {
                    try {
                        if (mc.player != null
                                && mc.player.connection != null) {
                            mc.player.connection.sendChat(finalOutgoing);
                            status = finalStatus;
                            showChatMessage(mc, finalStatus);
                        } else {
                            status =
                                    "Disconnected before the message could be sent.";
                            showChatMessage(mc, status);
                        }
                    } catch (Exception sendError) {
                        status = "Send failed: " + safeMessage(sendError)
                                + ". Check chat manually.";
                        showChatMessage(mc, status);
                    } finally {
                        processing = false;
                    }
                });
            });

            return false;
        });
    }

    private static void showChatMessage(Minecraft mc, String message) {
        mc.gui.hud.getChat().addClientSystemMessage(
                Component.literal("[DuckGPT] " + message)
        );
    }

    private static String requestModel(
            String endpoint,
            String model,
            String message
    ) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("message", message);

        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(50))
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        body.toString(), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = HTTP.send(
                request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException(
                    "HTTP " + response.statusCode());
        }

        JsonObject json = JsonParser.parseString(
                response.body()).getAsJsonObject();

        if (!json.has("text") || json.get("text").isJsonNull()) {
            throw new IllegalStateException(
                    "Service response has no 'text' field");
        }

        return json.get("text").getAsString();
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();

        if (message == null || message.isBlank()) {
            return exception.getClass().getSimpleName();
        }

        return message.length() > 100
                ? message.substring(0, 100)
                : message;
    }

    public static String status() {
        return status;
    }
}
