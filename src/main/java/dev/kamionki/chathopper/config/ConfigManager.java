package dev.kamionki.chathopper.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.kamionki.chathopper.ChatHopperClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .serializeNulls()
            .create();

    private final Path configPath;
    private ModConfig config;

    public ConfigManager() {
        this(FabricLoader.getInstance().getConfigDir().resolve("chathopper.json"));
    }

    public ConfigManager(Path configPath) {
        this.configPath = configPath;
        this.config = ModConfig.createDefault();
    }

    public ModConfig getConfig() {
        return config;
    }

    public void load() {
        if (!Files.exists(configPath)) {
            this.config = ModConfig.createDefault();
            save();
            return;
        }

        try {
            String json = Files.readString(configPath);
            ModConfig loaded = GSON.fromJson(json, ModConfig.class);
            if (loaded == null) {
                loaded = ModConfig.createDefault();
            }
            loaded.sanitize();
            this.config = loaded;
        } catch (IOException | JsonParseException e) {
            ChatHopperClient.LOGGER.error("Failed to parse chathopper.json! Backing up to .bak and loading defaults.", e);
            backupCorruptFile();
            this.config = ModConfig.createDefault();
            save();
        }
    }

    public void save() {
        try {
            Files.createDirectories(configPath.getParent());
            Path tmpPath = configPath.resolveSibling(configPath.getFileName() + ".tmp");
            Files.writeString(tmpPath, GSON.toJson(config));
            Files.move(tmpPath, configPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            ChatHopperClient.LOGGER.error("Failed to save chathopper.json!", e);
        }
    }

    private void backupCorruptFile() {
        try {
            Path bakPath = configPath.resolveSibling(configPath.getFileName() + ".bak");
            Files.copy(configPath, bakPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
        }
    }
}