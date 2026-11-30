package dev.funvis;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Config {
    public boolean hud = true;
    public boolean clickToJoin = true;
    /** Встроенный публичный список ивентов с funtime.me, без ключа. */
    public boolean officialEvents = true;
    /** Необязательный адрес своего сервиса с таймерами (формат описан в README). */
    public String feedUrl = "";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("funvis.json");
    }

    static Config load() {
        try {
            if (Files.exists(path())) {
                Config c = GSON.fromJson(Files.readString(path()), Config.class);
                if (c != null) {
                    if (c.feedUrl == null) c.feedUrl = "";
                    return c;
                }
            } else {
                new Config().save();
            }
        } catch (IOException | RuntimeException e) {
            FunVisClient.LOG.warn("Не удалось прочитать настройки", e);
        }
        return new Config();
    }

    public void save() {
        try {
            Files.writeString(path(), GSON.toJson(this));
        } catch (IOException e) {
            FunVisClient.LOG.warn("Не удалось сохранить настройки", e);
        }
    }
}
