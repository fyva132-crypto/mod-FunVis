import dev.funvis.core.*;
import java.util.*;

public class ParserTest {
    static int n;
    static void check(boolean ok, String what) {
        n++;
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        check(Parser.duration("1393 секунд") == 1393, "sec");
        check(Parser.duration("23 минут 13 секунд") == 1393, "min sec");
        check(Parser.duration("1ч 5м") == 3900, "h m");
        check(Parser.duration("01:30") == 90, "mm:ss");
        check(Parser.duration("1:02:03") == 3723, "h:mm:ss");
        check(Parser.duration("без времени") == -1, "none");
        check(Parser.anarchy("§cАнархия-510").getAsInt() == 510, "anarchy dash");
        check(Parser.anarchy("Анархия #208").getAsInt() == 208, "anarchy hash");
        check(Parser.anarchyFromCommand("an317").getAsInt() == 317, "cmd");
        check(Parser.anarchyFromCommand("ann").isEmpty(), "bad cmd");

        var h = Parser.hologram(List.of("Авто-шахта", "Текущая: Обычная", "Следующая шахта: §6Легендарная", "Обновление через 1 мин 30 сек"), 510, 0);
        check(h.isPresent() && h.get().kind() == Kind.LEGENDARY && h.get().endsAt() == 90_000, "holo");
        check(Parser.hologram(List.of("Магазин", "через 10 сек"), 510, 0).isEmpty(), "not mine");

        check(Parser.chat("До следующего ивента: 1393 сек", 201, 0).get().endsAt() == 1_393_000, "delay");
        check(Parser.chat("[Ивенты] [1] Вулкан: || Статус: » Начнётся через 32 сек || Редкость", 201, 0).get().name().equals("Вулкан"), "event");
        check(Parser.chat("Игрок228: до следующего ивента 5 сек", 201, 0).isEmpty(), "spoof");

        check(Parser.coords("Координаты: 120 64 -300").equals("120 64 -300"), "xyz");
        check(Parser.coords("на координатах [x: 120, z: -300]").equals("120 -300"), "xz");
        check(Parser.coords("До ивента 120 секунд").isEmpty(), "no coords");
        check(Parser.chat("[Ивенты] Вулкан: Начнётся через 32 сек || Координаты: 15 70 -8", 201, 0).get().coords().equals("15 70 -8"), "event coords");

        Store s = new Store();
        s.put(new Entry(Kind.LEGENDARY, 510, "", 90_000));
        s.put(new Entry(Kind.MYTHIC, 510, "", 50_000));
        check(s.list(Kind.LEGENDARY, "", 0).isEmpty() && s.list(Kind.MYTHIC, "51", 0).size() == 1, "replace");
        check(s.list(Kind.MYTHIC, "", 81_000).isEmpty(), "expire");
        check(Store.format(90).equals("01:30"), "format");
        System.out.println("OK: " + n + " проверок");
    }
}
