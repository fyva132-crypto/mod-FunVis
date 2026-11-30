package dev.funvis;

import dev.funvis.core.Entry;
import dev.funvis.core.Parser;
import dev.funvis.mixin.TextDisplayAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Только читает то, что сервер уже прислал клиенту. Ничего не отправляет. */
final class Collector {
    private static final Deque<String> RECENT_CHAT = new ArrayDeque<>();
    private static int anarchy;
    private static int pending;
    private static Object world;

    static int anarchy() {
        return anarchy;
    }

    static void onCommand(String command) {
        Parser.anarchyFromCommand(command).ifPresent(n -> pending = n);
    }

    static void reset() {
        anarchy = 0;
        pending = 0;
        world = null;
    }

    static void onMessage(String text) {
        // Координаты со следующей строки относятся только к ивенту из этого же сообщения
        Entry last = null;
        for (String line : text.split("\n")) {
            RECENT_CHAT.addLast(line);
            while (RECENT_CHAT.size() > 60) RECENT_CHAT.removeFirst();
            if (anarchy > 0) {
                Entry parsed = Parser.chat(line, anarchy, System.currentTimeMillis()).orElse(null);
                if (parsed != null) {
                    last = parsed;
                    FunVisClient.STORE.put(last);
                } else if (last != null && !Parser.coords(line).isEmpty()) {
                    last = last.withCoords(Parser.coords(line));
                    FunVisClient.STORE.put(last);
                }
            }
        }
    }

    static void scan(MinecraftClient client) {
        if (client.world == null || client.player == null) return;
        if (world != client.world) {
            // Смена мира: старый номер больше не действителен
            world = client.world;
            anarchy = pending;
            pending = 0;
        }
        for (String line : sidebar(client)) {
            OptionalInt n = Parser.anarchy(line);
            if (n.isPresent()) {
                anarchy = n.getAsInt();
                break;
            }
        }
        // Без номера анархии таймер некуда записать
        if (anarchy == 0) return;
        long now = System.currentTimeMillis();
        for (List<String> hologram : holograms(client)) {
            Parser.hologram(hologram, anarchy, now).ifPresent(FunVisClient.STORE::put);
        }
    }

    private static List<String> sidebar(MinecraftClient client) {
        List<String> lines = new ArrayList<>();
        Scoreboard board = client.world.getScoreboard();
        ScoreboardObjective objective = board.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (objective == null) return lines;
        lines.add(objective.getDisplayName().getString());
        for (ScoreboardEntry entry : board.getScoreboardEntries(objective)) {
            Team team = board.getScoreHolderTeam(entry.owner());
            lines.add(Team.decorateName(team, entry.name()).getString());
        }
        return lines;
    }

    private record Line(double x, double y, double z, String text) {}

    /** Собирает стойки для брони и text_display, стоящие друг над другом. */
    private static List<List<String>> holograms(MinecraftClient client) {
        List<Line> all = new ArrayList<>();
        for (Entity e : client.world.getEntities()) {
            if (e.squaredDistanceTo(client.player) > 48 * 48) continue;
            Text text = null;
            if (e instanceof ArmorStandEntity) text = e.getCustomName();
            else if (e instanceof DisplayEntity.TextDisplayEntity) text = ((TextDisplayAccessor) e).funvis$getText();
            if (text != null && !text.getString().isBlank()) {
                all.add(new Line(e.getX(), e.getY(), e.getZ(), text.getString()));
            }
        }
        all.sort(Comparator.comparingDouble(Line::y).reversed());
        List<List<Line>> groups = new ArrayList<>();
        for (Line line : all) {
            List<Line> target = null;
            for (List<Line> group : groups) {
                Line last = group.get(group.size() - 1);
                if (Math.abs(last.x - line.x) < 0.5 && Math.abs(last.z - line.z) < 0.5 && last.y - line.y < 1.0) {
                    target = group;
                    break;
                }
            }
            if (target == null) groups.add(target = new ArrayList<>());
            target.add(line);
        }
        return groups.stream().map(g -> g.stream().map(Line::text).toList()).toList();
    }

    /** Дамп того, что видит мод: нужен для подстройки парсера под сервер. */
    static Path dump(MinecraftClient client, Path file) throws IOException {
        StringBuilder out = new StringBuilder("Анархия: " + anarchy + "\n\n== Боковая панель ==\n");
        if (client.world != null && client.player != null) {
            sidebar(client).forEach(l -> out.append(l).append('\n'));
            out.append("\n== Голограммы рядом ==\n");
            holograms(client).forEach(g -> out.append(String.join("\n", g)).append("\n---\n"));
        }
        out.append("\n== Последние системные сообщения ==\n");
        RECENT_CHAT.forEach(l -> out.append(l).append('\n'));
        return Files.writeString(file, out.toString());
    }
}
