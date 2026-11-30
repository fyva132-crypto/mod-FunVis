package dev.funvis;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.funvis.core.Entry;
import dev.funvis.core.Kind;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Загрузка таймеров всех анархий из внешнего JSON, если пользователь указал адрес. */
final class Feed {
    /**
     * Публичный адрес, которым пользуется сам сайт funtime.me/events. Найден на стороннем форуме
     * (https://yougame.biz/threads/388979/), с официальной стороны FunTime не подтверждён.
     * Ключ не требуется. Формат ответа мода не проверялся на настоящем сервере — только по примеру из той темы.
     */
    private static final String OFFICIAL_URL =
            "https://funtime.me/api/backend/api/v1/events?event-type=all&server-type=";
    private static final Pattern TRAILING_DIGITS = Pattern.compile("(\\d+)$");

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static volatile boolean busyCustom;
    private static volatile boolean busyOfficial;
    private static volatile String lastOfficialRaw = "";

    static void poll(String url) {
        if (busyCustom || url.isBlank()) return;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).build();
            busyCustom = true;
            HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, error) -> {
                try {
                    if (error == null && response.statusCode() == 200) applyCustom(response.body());
                } catch (RuntimeException e) {
                    FunVisClient.LOG.warn("Неверный ответ источника таймеров", e);
                } finally {
                    busyCustom = false;
                }
            });
        } catch (IllegalArgumentException e) {
            FunVisClient.LOG.warn("Неверный feedUrl: {}", url);
        }
    }

    static void pollOfficial() {
        if (busyOfficial) return;
        HttpRequest request = HttpRequest.newBuilder(URI.create(OFFICIAL_URL))
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "application/json")
                .header("Referer", "https://funtime.me/events")
                .header("User-Agent", "FunVis-Minecraft-Mod/1.0 (+https://funtime.me/events; клиентский мод, не бот-аккаунт)")
                .build();
        busyOfficial = true;
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, error) -> {
            try {
                if (error == null && response.statusCode() == 200) {
                    lastOfficialRaw = response.body();
                    applyOfficial(response.body());
                } else if (error != null) {
                    FunVisClient.LOG.warn("funtime.me недоступен: {}", error.toString());
                } else {
                    FunVisClient.LOG.warn("funtime.me вернул код {}", response.statusCode());
                }
            } catch (RuntimeException e) {
                FunVisClient.LOG.warn("Не удалось разобрать ответ funtime.me, формат мог измениться", e);
            } finally {
                busyOfficial = false;
            }
        });
    }

    /** Для /fv apidebug: последний сырой ответ или пояснение, что его ещё не было. */
    static String lastOfficialRaw() {
        return lastOfficialRaw.isEmpty() ? "(пока нет ответа; подождите или проверьте интернет)" : lastOfficialRaw;
    }

    private static void applyCustom(String body) {
        long now = System.currentTimeMillis();
        for (JsonElement element : JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("entries")) {
            JsonObject o = element.getAsJsonObject();
            Kind kind = Kind.valueOf(o.get("kind").getAsString().toUpperCase(Locale.ROOT));
            String name = o.has("name") ? o.get("name").getAsString() : kind.isMine() ? "" : "Ивент";
            FunVisClient.STORE.put(new Entry(kind, o.get("anarchy").getAsInt(), kind.isMine() ? "" : name,
                    now + o.get("seconds").getAsLong() * 1000,
                    o.has("coords") ? o.get("coords").getAsString() : ""));
        }
    }

    /**
     * Разбор формата {"response":[{"server":"anarchy501","events":[{"time-seconds-left":1097,...}]}]}.
     * Поля вроде названия ивента и редкости (id/loot) встречались в другом примере с того же форума,
     * но в примере с кодом их нет — читаем их как необязательные, чтобы не падать, если их не окажется.
     */
    private static void applyOfficial(String body) {
        long now = System.currentTimeMillis();
        JsonElement root = JsonParser.parseString(body);
        if (!root.isJsonObject() || !root.getAsJsonObject().has("response")) return;
        for (JsonElement serverElement : root.getAsJsonObject().getAsJsonArray("response")) {
            JsonObject server = serverElement.getAsJsonObject();
            if (!server.has("server") || !server.has("events")) continue;
            Matcher m = TRAILING_DIGITS.matcher(server.get("server").getAsString());
            if (!m.find()) continue;
            int anarchy = Integer.parseInt(m.group(1));
            for (JsonElement eventElement : server.getAsJsonArray("events")) {
                JsonObject event = eventElement.getAsJsonObject();
                long seconds = event.has("time-seconds-left") ? event.get("time-seconds-left").getAsLong()
                        : event.has("time-ms-left") ? event.get("time-ms-left").getAsLong() / 1000 : -1;
                if (seconds <= 0) continue;
                String name = event.has("id") ? event.get("id").getAsString() : "Ивент";
                if (event.has("loot")) name += " · " + event.get("loot").getAsString();
                FunVisClient.STORE.put(new Entry(Kind.EVENT, anarchy, name, now + seconds * 1000, ""));
            }
        }
    }
}
