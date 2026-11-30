package dev.funvis.gui;

import dev.funvis.FunVisClient;
import dev.funvis.core.Entry;
import dev.funvis.core.Kind;
import dev.funvis.core.Store;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

import java.util.List;

/** Мини-панель: ближайший таймер каждого типа. */
public final class Hud {
    public static void render(DrawContext c, RenderTickCounter tick) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!FunVisClient.config.hud || client.currentScreen != null) return;
        long now = System.currentTimeMillis();
        List<Entry> nearest = java.util.Arrays.stream(Kind.values())
                .flatMap(k -> FunVisClient.STORE.list(k, "", now).stream().limit(1))
                .toList();
        if (nearest.isEmpty()) return;
        float q = (float) client.getWindow().getScaleFactor();
        Draw.round(c, 6, 6, 164, 10 + nearest.size() * 14, 8, 0xD8151217, q);
        int y = 13;
        for (Entry e : nearest) {
            Draw.round(c, 13, y + 2, 4, 4, 2, e.kind().color, q);
            String title = e.kind().isMine() ? e.kind().title.replace(" шахта", "") : e.name();
            if (title.length() > 15) title = title.substring(0, 14) + "…";
            Draw.text(c, title + " #" + e.anarchy(), 22, y, 0xFFE8E6EA);
            Draw.textRight(c, Store.format(e.secondsLeft(now)), 163, y, 0xFF8E8A93);
            y += 14;
        }
    }
}
