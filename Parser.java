package dev.funvis.core;

import java.util.*;
import java.util.regex.*;

/**
 * Разбор текстов сервера. Не зависит от Minecraft, поэтому тестируется отдельно.
 * Если FunTime поменяет формат сообщений, править нужно только этот файл.
 */
public final class Parser {
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static Pattern p(String regex) {
        return Pattern.compile(regex, FLAGS);
    }

    private static final Pattern COLOR = p("§.");
    private static final Pattern ANARCHY = p("анархи[яи]\\s*[-–—#№:]*\\s*(\\d{3,4})");
    private static final Pattern AN_COMMAND = p("^an(\\d{3,4})$");
    private static final Pattern CLOCK = p("(?<!\\d)(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})(?!\\d)");
    private static final Pattern HOURS = p("(\\d+)\\s*(?:час[а-я]*|ч(?![а-я]))");
    private static final Pattern MINUTES = p("(\\d+)\\s*(?:мин[а-я]*|м(?![а-я]))");
    private static final Pattern SECONDS = p("(\\d+)\\s*(?:сек[а-я]*|с(?![а-я]))");
    private static final Pattern RARITY = p("(обычн|легендарн|мифическ)[а-я]*");
    // Якорь ^ отсекает сообщения игроков: перед их текстом всегда стоит ник
    private static final Pattern NEXT_EVENT = p("^\\W*до следующего ивента\\s*:?\\s*(.+)$");
    private static final Pattern EVENT_LINE = p("^\\[ивенты]\\s*(?:\\[\\d+]\\s*)?(.+)$");

    // "Координаты: 120 64 -300", "координатах [x: 120, z: -300]"
    private static final Pattern COORDS = p("(?:координат[а-я]*|корды)\\s*[:\\-–—»]*\\s*[\\[(]?\\s*"
            + "(?:x\\s*[:=]?\\s*)?(-?\\d{1,7})[\\s,;/]+(?:[yz]\\s*[:=]?\\s*)?(-?\\d{1,7})"
            + "(?:[\\s,;/]+(?:z\\s*[:=]?\\s*)?(-?\\d{1,7}))?");

    /** "120 64 -300", "120 -300" или пустая строка. */
    public static String coords(String text) {
        Matcher m = COORDS.matcher(clean(text));
        if (!m.find()) return "";
        return m.group(1) + " " + m.group(2) + (m.group(3) == null ? "" : " " + m.group(3));
    }

    public static String clean(String s) {
        return COLOR.matcher(s).replaceAll("").replace(' ', ' ').trim();
    }

    public static OptionalInt anarchy(String text) {
        Matcher m = ANARCHY.matcher(clean(text));
        return m.find() ? OptionalInt.of(Integer.parseInt(m.group(1))) : OptionalInt.empty();
    }

    public static OptionalInt anarchyFromCommand(String command) {
        Matcher m = AN_COMMAND.matcher(command.trim());
        return m.find() ? OptionalInt.of(Integer.parseInt(m.group(1))) : OptionalInt.empty();
    }

    /** Секунды или -1. */
    public static long duration(String text) {
        Matcher c = CLOCK.matcher(text);
        if (c.find()) {
            long h = c.group(1) == null ? 0 : Long.parseLong(c.group(1));
            return h * 3600 + Long.parseLong(c.group(2)) * 60 + Long.parseLong(c.group(3));
        }
        long total = 0;
        boolean found = false;
        Pattern[] parts = {HOURS, MINUTES, SECONDS};
        int[] mult = {3600, 60, 1};
        for (int i = 0; i < parts.length; i++) {
            Matcher m = parts[i].matcher(text);
            if (m.find() && m.group(1).length() < 7) {
                total += Long.parseLong(m.group(1)) * mult[i];
                found = true;
            }
        }
        return found ? total : -1;
    }

    private static Kind rarity(String stem) {
        return switch (stem.toLowerCase(Locale.ROOT)) {
            case "легендарн" -> Kind.LEGENDARY;
            case "мифическ" -> Kind.MYTHIC;
            default -> Kind.COMMON;
        };
    }

    /** Голограмма шахты: все её строки сверху вниз. */
    public static Optional<Entry> hologram(List<String> lines, int anarchy, long now) {
        String all = clean(String.join("\n", lines)).toLowerCase(Locale.ROOT);
        if (!all.contains("шахт")) return Optional.empty();

        // Редкость и время берём после слова "следующ", чтобы не спутать с текущей шахтой
        int next = all.indexOf("следующ");
        if (next < 0) return Optional.empty();
        String tail = all.substring(next);

        Matcher m = RARITY.matcher(tail);
        if (!m.find()) return Optional.empty();
        long seconds = duration(tail);
        if (seconds < 0) seconds = duration(all);
        if (seconds <= 0) return Optional.empty();
        return Optional.of(new Entry(rarity(m.group(1)), anarchy, "", now + seconds * 1000));
    }

    /** Системное сообщение чата об ивенте. */
    public static Optional<Entry> chat(String raw, int anarchy, long now) {
        String line = clean(raw);
        Matcher next = NEXT_EVENT.matcher(line);
        if (next.find()) {
            long s = duration(next.group(1));
            // Бывает просто число без единиц измерения
            if (s < 0 && next.group(1).trim().matches("\\d{1,6}\\.?")) {
                s = Long.parseLong(next.group(1).replace(".", "").trim());
            }
            return s > 0
                    ? Optional.of(new Entry(Kind.EVENT, anarchy, "Следующий ивент", now + s * 1000))
                    : Optional.empty();
        }
        Matcher ev = EVENT_LINE.matcher(line);
        if (!ev.find()) return Optional.empty();
        String body = ev.group(1);
        int through = body.toLowerCase(Locale.ROOT).indexOf("через");
        if (through < 0) return Optional.empty();
        long s = duration(body.substring(through));
        String name = body.split("\\|\\||:|»", 2)[0].trim();
        if (s <= 0 || name.isEmpty() || name.length() > 32) return Optional.empty();
        return Optional.of(new Entry(Kind.EVENT, anarchy, name, now + s * 1000, coords(body)));
    }
}
