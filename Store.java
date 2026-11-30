package dev.funvis.core;

import java.util.*;

public final class Store {
    /** Сколько держать строку на 00:00. */
    private static final long GRACE_MS = 30_000;
    private final Map<String, Entry> entries = new HashMap<>();

    public synchronized void put(Entry e) {
        Entry old = entries.get(e.key());
        // Повторное сообщение без координат не стирает их у того же ивента
        if (old != null && e.coords().isEmpty() && Math.abs(old.endsAt() - e.endsAt()) < 15_000) {
            e = e.withCoords(old.coords());
        }
        entries.put(e.key(), e);
    }

    public synchronized List<Entry> list(Kind kind, String query, long now) {
        entries.values().removeIf(e -> now > e.endsAt() + GRACE_MS);
        String q = query.toLowerCase(Locale.ROOT).trim();
        return entries.values().stream()
                .filter(e -> e.kind() == kind)
                .filter(e -> q.isEmpty() || String.valueOf(e.anarchy()).contains(q)
                        || e.name().toLowerCase(Locale.ROOT).contains(q))
                .sorted(Comparator.comparingLong(Entry::endsAt).thenComparingInt(Entry::anarchy))
                .toList();
    }

    public synchronized void clear() {
        entries.clear();
    }

    public static String format(long s) {
        return s >= 3600
                ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format("%02d:%02d", s / 60, s % 60);
    }
}
