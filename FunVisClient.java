package dev.funvis;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.funvis.core.Entry;
import dev.funvis.core.Kind;
import dev.funvis.core.Parser;
import dev.funvis.core.Store;
import dev.funvis.gui.Hud;
import dev.funvis.gui.MenuScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class FunVisClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("funvis");
    public static final Store STORE = new Store();
    public static Config config;

    private static boolean openRequested;
    private static int ticks;

    public static int anarchy() {
        return Collector.anarchy();
    }

    @Override
    public void onInitializeClient() {
        config = Config.load();
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("funvis", "main"));
        KeyBinding open = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.funvis.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.wasPressed()) openRequested = true;
            if (openRequested) {
                openRequested = false;
                client.setScreen(new MenuScreen());
            }
            ticks++;
            if (ticks % 20 == 0) Collector.scan(client);
            if (ticks % 300 == 0 && client.world != null) {
                Feed.poll(config.feedUrl);
                if (config.officialEvents) Feed.pollOfficial();
            }
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) Collector.onMessage(message.getString());
        });
        ClientSendMessageEvents.COMMAND.register(Collector::onCommand);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Collector.reset());
        HudElementRegistry.addLast(Identifier.of("funvis", "timers"), Hud::render);
        registerCommands();
    }

    private static void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                literal("fv")
                        .executes(c -> {
                            // Открываем на следующем тике: иначе закрывающийся чат закроет и меню
                            openRequested = true;
                            return 1;
                        })
                        .then(literal("debug").executes(c -> {
                            try {
                                var file = Collector.dump(MinecraftClient.getInstance(),
                                        FabricLoader.getInstance().getConfigDir().resolve("funvis-debug.txt"));
                                c.getSource().sendFeedback(Text.literal("FunVis: записано в " + file));
                            } catch (IOException e) {
                                c.getSource().sendError(Text.literal("FunVis: не удалось записать файл"));
                            }
                            return 1;
                        }))
                        .then(literal("clear").executes(c -> {
                            STORE.clear();
                            return 1;
                        }))
                        .then(literal("apidebug").executes(c -> {
                            try {
                                var file = FabricLoader.getInstance().getConfigDir().resolve("funvis-api-debug.txt");
                                Files.writeString(file, Feed.lastOfficialRaw());
                                c.getSource().sendFeedback(Text.literal("FunVis: ответ funtime.me записан в " + file));
                            } catch (IOException e) {
                                c.getSource().sendError(Text.literal("FunVis: не удалось записать файл"));
                            }
                            return 1;
                        }))
                        .then(literal("add")
                                .then(argument("type", StringArgumentType.word())
                                        .suggests((c, b) -> b.suggest("legendary").suggest("mythic").suggest("common").suggest("event").buildFuture())
                                        .then(argument("anarchy", IntegerArgumentType.integer(1, 9999))
                                                .then(argument("time", StringArgumentType.greedyString()).executes(c -> {
                                                    long seconds = Parser.duration(StringArgumentType.getString(c, "time"));
                                                    Kind kind = null;
                                                    for (Kind k : Kind.values()) {
                                                        if (k.name().equalsIgnoreCase(StringArgumentType.getString(c, "type"))) kind = k;
                                                    }
                                                    if (kind == null || seconds <= 0) {
                                                        c.getSource().sendError(Text.literal("Пример: /fv add legendary 510 1:30"));
                                                        return 0;
                                                    }
                                                    STORE.put(new Entry(kind, IntegerArgumentType.getInteger(c, "anarchy"),
                                                            kind.isMine() ? "" : "Ивент", System.currentTimeMillis() + seconds * 1000));
                                                    return 1;
                                                })))))));
    }
}
