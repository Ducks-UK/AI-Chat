package dev.example.duckgpt;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class DuckGptConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("duckgpt-chat.json");

    public static final List<String> MODELS = List.of(
            "Qwen2.5-Coder-1.5B-Instruct-q4f16_1-MLC",
            "Qwen2.5-3B-Instruct-q4f16_1-MLC",
            "Llama-3.2-3B-Instruct-q4f16_1-MLC",
            "Phi-3.5-mini-instruct-q4f16_1-MLC",
            "gemma-2-2b-it-q4f16_1-MLC",
            "Qwen2.5-1.5B-Instruct-q4f16_1-MLC",
            "SmolLM2-1.7B-Instruct-q4f16_1-MLC",
            "Llama-3.2-1B-Instruct-q4f16_1-MLC",
            "SmolLM2-360M-Instruct-q4f16_1-MLC",
            "Mistral-7B-Instruct-v0.3-q4f16_1-MLC"
    );

    public static boolean enabled = false;
    public static int modelIndex = 0;
    public static String endpoint = "http://127.0.0.1:8765/generate";

    public static String modelId() {
        return MODELS.get(Math.floorMod(modelIndex, MODELS.size()));
    }

    private DuckGptConfig() {}

    public static void load() {
        if (!Files.exists(FILE)) {
            save();
            return;
        }
        try {
            JsonObject json = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), JsonObject.class);
            if (json == null) return;
            if (json.has("enabled")) enabled = json.get("enabled").getAsBoolean();
            if (json.has("modelIndex")) modelIndex = Math.floorMod(json.get("modelIndex").getAsInt(), MODELS.size());
            if (json.has("endpoint")) endpoint = json.get("endpoint").getAsString();
            if (endpoint == null || !(endpoint.startsWith("http://") || endpoint.startsWith("https://"))) {
                endpoint = "http://127.0.0.1:8765/generate";
            }
        } catch (Exception ignored) {
            enabled = false;
        }
    }

    public static void save() {
        try {
            JsonObject json = new JsonObject();
            json.addProperty("enabled", enabled);
            json.addProperty("modelIndex", modelIndex);
            json.addProperty("endpoint", endpoint);
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(json), StandardCharsets.UTF_8);
        } catch (Exception e) {
            DuckGptClientStatus.log("Could not save settings: " + e.getMessage());
        }
    }
}
