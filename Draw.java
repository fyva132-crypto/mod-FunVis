package dev.funvis.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Примитивы интерфейса: сглаженные скругления и шрифт Inter. */
final class Draw {
    private static final Style FONT = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("funvis", "ui")));

    private static TextRenderer renderer() {
        return MinecraftClient.getInstance().textRenderer;
    }

    private static Text styled(String s) {
        return Text.literal(s).setStyle(FONT);
    }

    static int width(String s) {
        return renderer().getWidth(styled(s));
    }

    static void text(DrawContext c, String s, int x, int y, int color) {
        c.drawText(renderer(), styled(s), x, y, color, false);
    }

    static void textRight(DrawContext c, String s, int right, int y, int color) {
        text(c, s, right - width(s), y, color);
    }

    static void round(DrawContext c, float x, float y, float w, float h, float radius, int color, float q) {
        round(c, x, y, w, h, radius, radius, radius, radius, color, q);
    }

    /**
     * q: сколько физических пикселей в одной единице интерфейса.
     * Рисуем в физических пикселях, чтобы углы не были "лесенкой".
     * Радиусы: левый верхний, правый верхний, правый нижний, левый нижний.
     */
    static void round(DrawContext c, float x, float y, float w, float h,
                      float tl, float tr, float br, float bl, int color, float q) {
        c.getMatrices().pushMatrix();
        c.getMatrices().scale(1f / q, 1f / q);
        int x1 = Math.round(x * q), y1 = Math.round(y * q);
        int x2 = Math.round((x + w) * q), y2 = Math.round((y + h) * q);
        int rtl = Math.round(tl * q), rtr = Math.round(tr * q), rbr = Math.round(br * q), rbl = Math.round(bl * q);
        int top = Math.max(rtl, rtr), bottom = Math.max(rbl, rbr);
        for (int i = 0; i < top; i++) row(c, x1, x2, y1 + i, inset(rtl, i), inset(rtr, i), color);
        c.fill(x1, y1 + top, x2, y2 - bottom, color);
        for (int i = 0; i < bottom; i++) row(c, x1, x2, y2 - 1 - i, inset(rbl, i), inset(rbr, i), color);
        c.getMatrices().popMatrix();
    }

    private static float inset(int r, int row) {
        if (row >= r) return 0;
        float dy = r - row - 0.5f;
        return r - (float) Math.sqrt(r * r - dy * dy);
    }

    private static void row(DrawContext c, int x1, int x2, int y, float left, float right, int color) {
        int l = (int) Math.ceil(left), r = (int) Math.ceil(right);
        c.fill(x1 + l, y, x2 - r, y + 1, color);
        if (l > left) c.fill(x1 + l - 1, y, x1 + l, y + 1, fade(color, l - left));
        if (r > right) c.fill(x2 - r, y, x2 - r + 1, y + 1, fade(color, r - right));
    }

    static int fade(int color, float k) {
        int a = Math.round((color >>> 24) * k);
        return (a << 24) | (color & 0xFFFFFF);
    }

    /** Ломаная из кружков: для логотипа и ручки лупы. */
    static void line(DrawContext c, float x1, float y1, float x2, float y2, float t, int color, float q) {
        int steps = (int) Math.ceil(Math.hypot(x2 - x1, y2 - y1) * q / 1.5);
        for (int i = 0; i <= steps; i++) {
            float k = steps == 0 ? 0 : (float) i / steps;
            round(c, x1 + (x2 - x1) * k - t / 2, y1 + (y2 - y1) * k - t / 2, t, t, t / 2, color, q);
        }
    }
}
