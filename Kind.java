package dev.funvis.core;

/** Колонки меню. */
public enum Kind {
    LEGENDARY("Легендарная шахта", "{ }", 0xFFE5B84B),
    MYTHIC("Мифическая шахта", "{ }", 0xFFE661C0),
    COMMON("Обычная шахта", "{ }", 0xFF8FB4D9),
    EVENT("Ивенты", "★", 0xFFF08A7E);

    public final String title;
    public final String icon;
    public final int color;

    Kind(String title, String icon, int color) {
        this.title = title;
        this.icon = icon;
        this.color = color;
    }

    public boolean isMine() {
        return this != EVENT;
    }
}
