package dev.ducksuk.duckgpt;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

public final class DuckGptClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("duckgpt");
    private static final AtomicBoolean REQUEST_IN_PROGRESS = new AtomicBoolean(false);
    private static volatile String status = "Ready";

    @Override
    public void onInitializeClient() {
        DuckGptConfig.load();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("duckgpt")
                        .executes(context -> {
                            MinecraftClient client = MinecraftClient.getInstance();
                            client.execute(() -> client.setScreen(new DuckGptScreen()));
                            return 1;
                        })));

        ClientSendMessageEvents.ALLOW_CHAT.register(DuckGptClient::allowChat);
        LOGGER.info("DuckGPT loaded for Minecraft 1.21.11.");
    }

    private static boolean allowChat(String originalMessage) {
        MinecraftClient client = MinecraftClient.getInstance();
        DuckGptConfig config = DuckGptConfig.get();

        if (!config.enabled || client.player == null) return true;

        String username = client.player.getName().getString();
        if (username.isBlank() || !originalMessage.toLowerCase(Locale.ROOT)
                .contains(username.toLowerCase(Locale.ROOT))) {
            return true;
        }

        String prompt = originalMessage.replaceAll(
                "(?i)" + Pattern.quote(username), " ");
        prompt = ChatText.clean(prompt);
        if (prompt.isEmpty()) {
            setStatus(client, "Your username was found, but there was no question after removing it.");
            return true;
        }

        if (config.apiKey == null || config.apiKey.isBlank()) {
            setStatus(client, "API key missing. Open /duckgpt and add your Gemini key; original chat sent.");
            return true;
        }

        if (!REQUEST_IN_PROGRESS.compareAndSet(false, true)) {
            setStatus(client, "A DuckGPT request is already running; this message was sent unchanged.");
            return true;
        }

        // Cancel the original message; only the AI response (or fallback) will be sent.
        status = "Waiting for Gemini…";
        showStatus(client, status);

        String fallback = prompt;
        String model = config.model;
        String apiKey = config.apiKey;
        String systemInstruction = config.systemInstruction;
        int maxTokens = config.maxOutputTokens;

        GeminiApi.generate(apiKey, model, systemInstruction, prompt, maxTokens)
                .whenComplete((answer, error) -> {
                    String outgoing;
                    String finalStatus;

                    if (error != null) {
                        outgoing = fallback;
                        Throwable cause = error;
                        while (cause.getCause() != null) cause = cause.getCause();
                        String detail = cause.getMessage() == null
                                ? cause.getClass().getSimpleName() : cause.getMessage();
                        finalStatus = "Gemini failed; sent the cleaned question instead ("
                                + safe(detail) + ").";
                    } else {
                        outgoing = ChatText.clean(answer);
                        if (outgoing.isEmpty()) {
                            outgoing = fallback;
                            finalStatus = "Gemini returned no usable text; sent the cleaned question instead.";
                        } else {
                            finalStatus = "Gemini reply sent.";
                        }
                    }

                    final String finalOutgoing = outgoing;
                    final String finalMessage = finalStatus;
                    client.execute(() -> {
                        try {
                            if (client.getNetworkHandler() != null && client.player != null) {
                                // Direct network call bypasses ALLOW_CHAT, preventing processing loops.
                                client.getNetworkHandler().sendChatMessage(finalOutgoing);
                                status = finalMessage;
                                showStatus(client, finalMessage);
                            } else {
                                status = "Disconnected before DuckGPT could send its reply.";
                                showStatus(client, status);
                            }
                        } finally {
                            REQUEST_IN_PROGRESS.set(false);
                        }
                    });
                });

        return false;
    }

    private static String safe(String text) {
        String clean = text.replaceAll("[\\r\\n\\t]+", " ").trim();
        return clean.length() > 140 ? clean.substring(0, 140) + "…" : clean;
    }

    private static void setStatus(MinecraftClient client, String message) {
        status = message;
        showStatus(client, message);
    }

    private static void showStatus(MinecraftClient client, String message) {
        client.execute(() -> {
            if (client.inGameHud != null) {
                client.inGameHud.getChatHud().addMessage(Text.literal("[DuckGPT] " + message));
            }
        });
    }

    public static String status() {
        return status;
    }
}
