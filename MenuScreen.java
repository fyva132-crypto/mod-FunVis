package dev.funvis.gui;

import dev.funvis.FunVisClient;
import dev.funvis.core.Entry;
import dev.funvis.core.Kind;
import dev.funvis.core.Store;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Главное меню. Вся разметка в окне 480x300, которое масштабируется под экран. */
public final class MenuScreen extends Screen {
    private static final int W = 480, H = 300, SIDE = 102;
    private static final int ROW = 24, LIST_TOP = 98, LIST_BOTTOM = 298;

    private static final int BG = 0xF2161317, SIDEBAR = 0xF21B171C, ACTIVE = 0xFF27232A;
    private static final int LINE = 0x14FFFFFF, WHITE = 0xFFECEAEE, GRAY = 0xFFA29EA7, DIM = 0xFF68646D;
    private static final int ACCENT = 0xFFF28C7E;

    private enum Tab { ALL, EVENTS, MINES }

    // Выбранные вкладки запоминаются между открытиями
    private static Tab tab = Tab.ALL;
    private static int page;
    private static boolean settings;

    private record Zone(float x, float y, float w, float h, Runnable action) {
        boolean has(double px, double py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }
    }

    private final List<Zone> zones = new ArrayList<>();
    private final List<Zone> copyZones = new ArrayList<>();
    private final Map<Kind, Integer> scroll = new HashMap<>();
    private final Map<Kind, float[]> columns = new HashMap<>();
    private boolean searching;
    private String query = "";
    private float scale = 1, ox, oy, q = 1;
    private double mx, my;

    public MenuScreen() {
        super(Text.literal("FunVis"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
        c.fill(0, 0, width, height, 0x38000000);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        float gui = (float) client.getWindow().getScaleFactor();
        scale = Math.min(Math.min((width - 12f) / W, (height - 12f) / H), Math.max(1f, 2f / gui));
        ox = Math.round((width - W * scale) / 2);
        oy = Math.round((height - H * scale) / 2);
        q = gui * scale;
        mx = (mouseX - ox) / scale;
        my = (mouseY - oy) / scale;
        zones.clear();
        copyZones.clear();
        columns.clear();

        c.getMatrices().pushMatrix();
        c.getMatrices().translate(ox, oy);
        c.getMatrices().scale(scale, scale);

        // Мягкая тень
        for (int i = 6; i >= 1; i--) box(c, -i, -i + 2, W + i * 2, H + i * 2, 14 + i, 0x0C000000);
        Draw.round(c, 0, 0, SIDE, H, 14, 0, 0, 14, SIDEBAR, q);
        Draw.round(c, SIDE, 0, W - SIDE, H, 0, 14, 14, 0, BG, q);

        sidebar(c);
        if (settings) settingsPage(c);
        else eventsPage(c);

        c.getMatrices().popMatrix();
    }

    private void box(DrawContext c, float x, float y, float w, float h, float r, int color) {
        Draw.round(c, x, y, w, h, r, color, q);
    }

    private boolean hover(float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private void zone(float x, float y, float w, float h, Runnable action) {
        zones.add(new Zone(x, y, w, h, action));
    }

    private void sidebar(DrawContext c) {
        // Логотип-волна
        float[][] logo = {{39, 24}, {44, 17}, {48, 16}, {52, 21}, {56, 20}, {63, 11}};
        for (int i = 1; i < logo.length; i++) {
            Draw.line(c, logo[i - 1][0], logo[i - 1][1], logo[i][0], logo[i][1], 2.6f, ACCENT, q);
        }
        c.fill(8, 36, SIDE - 7, 37, LINE);
        Draw.text(c, "Общее", 10, 44, DIM);
        navItem(c, "Ивенты", 57, !settings, () -> settings = false, true);
        navItem(c, "Настройки", 79, settings, () -> settings = true, false);

        c.fill(8, 264, SIDE - 7, 265, LINE);
        box(c, 9, 272, 18, 18, 9, 0xFF2A1D14);
        Draw.line(c, 13, 285, 17, 279, 1.6f, 0xFFE9A54B, q);
        Draw.line(c, 17, 279, 19, 282, 1.6f, 0xFFE9A54B, q);
        Draw.line(c, 19, 282, 23, 277, 1.6f, 0xFFE9A54B, q);
        String name = client.getSession().getUsername();
        while (name.length() > 1 && Draw.width(name) > SIDE - 36) name = name.substring(0, name.length() - 1);
        Draw.text(c, name, 32, 272, WHITE);
        int an = FunVisClient.anarchy();
        Draw.text(c, an > 0 ? "Анархия " + an : "Анархия: —", 32, 282, DIM);
    }

    private void navItem(DrawContext c, String label, int y, boolean active, Runnable action, boolean calendar) {
        if (active) box(c, 6, y, SIDE - 11, 19, 6, ACTIVE);
        else if (hover(6, y, SIDE - 11, 19)) box(c, 6, y, SIDE - 11, 19, 6, 0x0CFFFFFF);
        int color = active ? ACCENT : GRAY;
        int cut = active ? ACTIVE : SIDEBAR | 0xFF000000;
        if (calendar) {
            box(c, 12, y + 6, 9, 8.5f, 2, color);
            box(c, 13, y + 9, 7, 4.5f, 1, cut);
            box(c, 13.8f, y + 4.5f, 1.2f, 3, 0.6f, color);
            box(c, 18, y + 4.5f, 1.2f, 3, 0.6f, color);
            box(c, 15.2f, y + 10, 2.6f, 2.6f, 0.8f, color);
        } else {
            box(c, 12, y + 5, 9, 9, 4.5f, color);
            box(c, 14.5f, y + 7.5f, 4, 4, 2, cut);
        }
        Draw.text(c, label, 26, y + 5, active ? WHITE : GRAY);
        zone(6, y, SIDE - 11, 19, action);
    }

    private void eventsPage(DrawContext c) {
        // Поиск
        float sx = 454, sy = 14;
        if (searching) {
            box(c, 114, 8, 356, 21, 7, 0xFF201C22);
            Draw.text(c, query.isEmpty() ? "Номер анархии или ивент…" : query + "_", 122, 14, query.isEmpty() ? DIM : WHITE);
        }
        box(c, sx, sy, 7, 7, 3.5f, GRAY);
        box(c, sx + 1.3f, sy + 1.3f, 4.4f, 4.4f, 2.2f, searching ? 0xFF201C22 : BG | 0xFF000000);
        Draw.line(c, sx + 5.8f, sy + 5.8f, sx + 8.5f, sy + 8.5f, 1.3f, GRAY, q);
        zone(448, 8, 22, 21, () -> {
            searching = !searching;
            query = "";
        });
        c.fill(108, 36, W - 8, 37, LINE);

        pill(c, "FunTime", 108, true, () -> {});
        String[] labels = {"Все", "Ивенты", "Шахты"};
        int x = W - 8;
        for (int i = labels.length - 1; i >= 0; i--) {
            Tab t = Tab.values()[i];
            x -= Draw.width(labels[i]) + 18;
            pill(c, labels[i], x, tab == t, () -> {
                tab = t;
                page = 0;
            });
            x -= 3;
        }

        List<Kind> kinds = switch (tab) {
            case ALL -> List.of(Kind.LEGENDARY, Kind.MYTHIC, Kind.COMMON, Kind.EVENT);
            case MINES -> List.of(Kind.LEGENDARY, Kind.MYTHIC, Kind.COMMON);
            case EVENTS -> List.of(Kind.EVENT);
        };
        int pages = (kinds.size() + 1) / 2;
        page = Math.min(page, pages - 1);

        if (kinds.size() == 1) {
            column(c, kinds.get(0), 108, W - 114);
        } else {
            for (int i = 0; i < 2 && page * 2 + i < kinds.size(); i++) {
                column(c, kinds.get(page * 2 + i), 108 + i * 187, 180);
            }
        }

        // Переключатель страниц
        for (int i = 0; i < pages && pages > 1 && !searching; i++) {
            int index = i;
            float px = 290 - pages * 9 / 2f + i * 9;
            box(c, px, 23, 5, 5, 2.5f, i == page ? ACCENT : 0xFF45404A);
            zone(px - 2, 19, 9, 13, () -> page = index);
        }
    }

    private void pill(DrawContext c, String label, int x, boolean active, Runnable action) {
        int w = Draw.width(label) + 18;
        if (active) box(c, x, 43, w, 19, 6, ACTIVE);
        Draw.text(c, label, x + 9, 48, active || hover(x, 43, w, 19) ? WHITE : GRAY);
        zone(x, 43, w, 19, action);
    }

    private void column(DrawContext c, Kind kind, int x, int w) {
        long now = System.currentTimeMillis();
        List<Entry> list = FunVisClient.STORE.list(kind, query, now);

        box(c, x, 70, w, H - 72, 8, 0xFF19161B);
        Draw.round(c, x, 70, w, 28, 8, 8, 0, 0, Draw.fade(kind.color, 0.09f), q);
        box(c, x + 7, 76, 17, 17, 5, Draw.fade(kind.color, 0.22f));
        Draw.text(c, kind.icon, x + 7 + (17 - Draw.width(kind.icon)) / 2, 80, kind.color);
        Draw.text(c, kind.title, x + 30, 80, WHITE);
        Draw.textRight(c, String.valueOf(list.size()), x + w - 9, 80, DIM);

        columns.put(kind, new float[]{x, w});
        int max = Math.max(0, list.size() * ROW - (LIST_BOTTOM - LIST_TOP));
        int offset = Math.max(0, Math.min(scroll.getOrDefault(kind, 0), max));
        scroll.put(kind, offset);

        if (list.isEmpty()) {
            Draw.text(c, query.isEmpty() ? "Пока нет данных" : "Ничего не найдено", x + 9, 108, GRAY);
            if (query.isEmpty()) {
                Draw.text(c, kind.isMine() ? "Подойдите к шахте" : "Напишите /event delay", x + 9, 121, DIM);
            }
            return;
        }

        c.enableScissor(x, LIST_TOP, x + w, LIST_BOTTOM);
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            int y = LIST_TOP + i * ROW - offset;
            if (y + ROW < LIST_TOP || y > LIST_BOTTOM) continue;
            boolean visibleHover = hover(x, y, w, ROW) && my >= LIST_TOP && my < LIST_BOTTOM;
            if (visibleHover) c.fill(x + 1, y, x + w - 1, y + ROW, 0x0DFFFFFF);
            String label = "Анархия #" + e.anarchy();
            if (!kind.isMine()) label += " · " + e.name();
            // В широкой колонке координаты видны сразу, в узкой копируются правым кликом
            if (!e.coords().isEmpty() && w > 200) label += "   " + e.coords();
            else if (!e.coords().isEmpty()) label += " ⌖";
            Draw.text(c, label, x + 9, y + 8, WHITE);
            long left = e.secondsLeft(now);
            Draw.textRight(c, Store.format(left), x + w - 9, y + 8, left <= 30 ? ACCENT : 0xFF88848D);
            c.fill(x + 8, y + ROW - 1, x + w - 8, y + ROW, 0x0AFFFFFF);

            float top = Math.max(y, LIST_TOP), bottom = Math.min(y + ROW, LIST_BOTTOM);
            if (bottom > top) {
                zone(x, top, w, bottom - top, () -> join(e.anarchy()));
                if (!e.coords().isEmpty()) {
                    copyZones.add(new Zone(x, top, w, bottom - top, () -> {
                        client.keyboard.setClipboard(e.coords());
                        client.player.sendMessage(Text.literal("FunVis: скопированы координаты " + e.coords()), true);
                    }));
                }
            }
        }
        c.disableScissor();
    }

    /** Один клик игрока отправляет одну команду. Автоматических переходов нет. */
    private void join(int anarchy) {
        if (!FunVisClient.config.clickToJoin || client.player == null || anarchy <= 0) return;
        close();
        client.player.networkHandler.sendChatCommand("an" + anarchy);
    }

    private void settingsPage(DrawContext c) {
        Draw.text(c, "Настройки", 116, 15, WHITE);
        c.fill(108, 36, W - 8, 37, LINE);
        toggle(c, "Мини-панель таймеров на экране", 46, FunVisClient.config.hud, () -> {
            FunVisClient.config.hud = !FunVisClient.config.hud;
            FunVisClient.config.save();
        });
        toggle(c, "Клик по строке: переход на анархию", 76, FunVisClient.config.clickToJoin, () -> {
            FunVisClient.config.clickToJoin = !FunVisClient.config.clickToJoin;
            FunVisClient.config.save();
        });
        toggle(c, "Список ивентов с funtime.me (без ключа)", 106, FunVisClient.config.officialEvents, () -> {
            FunVisClient.config.officialEvents = !FunVisClient.config.officialEvents;
            FunVisClient.config.save();
        });
        box(c, 110, 136, 362, 26, 7, ACTIVE);
        Draw.text(c, "Очистить все таймеры", 120, 145, hover(110, 136, 362, 26) ? ACCENT : WHITE);
        zone(110, 136, 362, 26, FunVisClient.STORE::clear);

        Draw.text(c, "Свой источник: " + (FunVisClient.config.feedUrl.isBlank() ? "не задан" : "подключён"), 120, 178, GRAY);
        Draw.text(c, "Задаётся в config/funvis.json (feedUrl)", 120, 191, DIM);
        Draw.text(c, "/fv debug — отчёт по тому, что видно в игре", 120, 211, DIM);
        Draw.text(c, "/fv apidebug — сырой ответ funtime.me", 120, 224, DIM);
        Draw.text(c, "/fv add legendary 510 1:30 — добавить вручную", 120, 237, DIM);
    }

    private void toggle(DrawContext c, String label, int y, boolean on, Runnable action) {
        box(c, 110, y, 362, 26, 7, 0xFF1D1920);
        Draw.text(c, label, 120, y + 9, WHITE);
        box(c, 440, y + 7, 22, 12, 6, on ? ACCENT : 0xFF3A353F);
        box(c, on ? 452 : 442, y + 9, 8, 8, 4, 0xFFFFFFFF);
        zone(110, y, 362, 26, action);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            double px = (click.x() - ox) / scale, py = (click.y() - oy) / scale;
            for (Zone zone : zones) {
                if (zone.has(px, py)) {
                    zone.action().run();
                    return true;
                }
            }
        }
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && client.player != null) {
            double px = (click.x() - ox) / scale, py = (click.y() - oy) / scale;
            for (Zone zone : copyZones) {
                if (zone.has(px, py)) {
                    zone.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        double px = (mouseX - ox) / scale;
        for (Map.Entry<Kind, float[]> col : columns.entrySet()) {
            if (px >= col.getValue()[0] && px < col.getValue()[0] + col.getValue()[1]) {
                scroll.merge(col.getKey(), (int) (-vertical * ROW), Integer::sum);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (searching) {
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE) {
                if (!query.isEmpty()) query = query.substring(0, query.length() - 1);
                return true;
            }
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
                searching = false;
                query = "";
                return true;
            }
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!searching || query.length() >= 24 || input.codepoint() < 32) return false;
        query += Character.toString(input.codepoint());
        return true;
    }
}
