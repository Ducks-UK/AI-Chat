package dev.ducksuk.duckgpt;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Local per-player settings. The API key is never written to the log. */
public final class DuckGptConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("duckgpt.json");

    private static DuckGptConfig current = new DuckGptConfig();

    public boolean enabled = true;
    public String apiKey = "";
    public String model = "gemini-3.8-flash";
    public String systemInstruction = "You are DuckGPT, a helpful Minecraft chat assistant. Answer the player's question directly and clearly. Keep replies suitable for Minecraft chat.";
    public int maxOutputTokens = 256;

    private DuckGptConfig() {}

    public static DuckGptConfig get() {
        return current;
    }

    public static synchronized void load() {
        if (!Files.exists(FILE)) {
            save();
            return;
        }

        try (Reader reader = Files.newBufferedReader(FILE)) {
            DuckGptConfig loaded = GSON.fromJson(reader, DuckGptConfig.class);
            if (loaded != null) {
                if (loaded.apiKey == null) loaded.apiKey = "";
                if (loaded.model == null || loaded.model.isBlank()) loaded.model = "gemini-3.8-flash";
                if (loaded.systemInstruction == null || loaded.systemInstruction.isBlank()) {
                    loaded.systemInstruction = current.systemInstruction;
                }
                loaded.maxOutputTokens = Math.max(32, Math.min(2048, loaded.maxOutputTokens));
                current = loaded;
            }
        } catch (Exception exception) {
            DuckGptClient.LOGGER.error("Could not read DuckGPT config; keeping defaults.", exception);
        }
    }

    public static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE)) {
                GSON.toJson(current, writer);
            }
        } catch (IOException exception) {
            DuckGptClient.LOGGER.error("Could not save DuckGPT config.", exception);
        }
    }
}
