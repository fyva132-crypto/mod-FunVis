package dev.funvis.core;

/** anarchy = 0, если номер неизвестен; name заполняется только у ивентов. */
public record Entry(Kind kind, int anarchy, String name, long endsAt, String coords) {
    public Entry(Kind kind, int anarchy, String name, long endsAt) {
        this(kind, anarchy, name, endsAt, "");
    }

    public Entry withCoords(String value) {
        return new Entry(kind, anarchy, name, endsAt, value);
    }

    public long secondsLeft(long now) {
        return Math.max(0, (endsAt - now + 999) / 1000);
    }

    public String key() {
        // На одной анархии есть только одна "следующая шахта"
        return (kind.isMine() ? "mine" : "event:" + name) + "@" + anarchy;
    }
}
