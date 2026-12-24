package ru.quickchat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class QuickChatClient implements ClientModInitializer {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("quickchat.json");

    public static final List<QuickBind> BINDS = new ArrayList<>();
    private static final Map<Integer, Boolean> WAS_DOWN = new HashMap<>();
    private static KeyBinding openMenuKey;

    @Override
    public void onInitializeClient() {
        loadConfig();

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.quickchat.open",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                "category.quickchat"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new QuickChatScreen());
            }

            long window = client.getWindow().getHandle();
            for (int i = 0; i < BINDS.size(); i++) {
                QuickBind bind = BINDS.get(i);
                if (bind.keyCode < 0) {
                    WAS_DOWN.put(i, false);
                    continue;
                }

                boolean down = GLFW.glfwGetKey(window, bind.keyCode) == GLFW.GLFW_PRESS;
                boolean wasDown = WAS_DOWN.getOrDefault(i, false);
                if (down && !wasDown && client.currentScreen == null && client.player != null) {
                    String targetName = getLookedAtPlayerName(client);
                    String lekName = getNearestPlayerName(client, 5.0);
                    for (String line : bind.messages) {
                        if (line != null && !line.isBlank()) {
                            String message = line
                                    .replace("{target}", targetName)
                                    .replace("{lek}", lekName);
                            if (message.startsWith("/")) {
    String command = message.substring(1).trim();

    if (!command.isEmpty()) {
        client.player.networkHandler.sendChatCommand(command);
    }
} else {
    client.player.networkHandler.sendChatMessage(message);
}
                        }
                    }
                }
                WAS_DOWN.put(i, down);
            }
        });
    }

    private static String getLookedAtPlayerName(net.minecraft.client.MinecraftClient client) {
        if (client.crosshairTarget instanceof EntityHitResult entityHit
                && entityHit.getType() == HitResult.Type.ENTITY
                && entityHit.getEntity() instanceof PlayerEntity target) {
            return target.getGameProfile().getName();
        }
        // Если при нажатии клавиши игрок не находится под прицелом,
        // оставляем плейсхолдер пустым.
        return "";
    }

    /**
     * Возвращает ник ближайшего другого живого игрока в радиусе.
     * Радиус 5 блоков выбран как разумное значение по умолчанию;
     * фактическую допустимую дальность команды определяет сервер.
     */
    private static String getNearestPlayerName(net.minecraft.client.MinecraftClient client, double radius) {
        if (client.player == null || client.world == null) return "";

        PlayerEntity nearest = null;
        double bestDistanceSquared = radius * radius;

        for (PlayerEntity candidate : client.world.getPlayers()) {
            if (candidate == client.player || !candidate.isAlive()) continue;

            // RPM и другие RP-серверы могут представлять сидение/лежание
            // разными состояниями EntityPose или посадкой на невидимую сущность.
            EntityPose pose = candidate.getPose();
            boolean sittingOrLying =
                    pose == EntityPose.SITTING
                    || pose == EntityPose.SLEEPING
                    || pose == EntityPose.CROUCHING
                    || pose == EntityPose.SWIMMING
                    || candidate.hasVehicle();

            if (!sittingOrLying) continue;

            double distanceSquared = client.player.squaredDistanceTo(candidate);
            if (distanceSquared <= bestDistanceSquared) {
                bestDistanceSquared = distanceSquared;
                nearest = candidate;
            }
        }

        return nearest == null ? "" : nearest.getGameProfile().getName();
    }

    /** Текущее назначение клавиши открытия меню из стандартных настроек управления Minecraft. */
    public static String getOpenMenuKeyName() {
        if (openMenuKey == null) return "G";
        return openMenuKey.getBoundKeyLocalizedText().getString();
    }

    public static void loadConfig() {
        BINDS.clear();
        try {
            if (Files.exists(CONFIG)) {
                JsonObject json = JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
                if (json.has("binds")) {
                    ConfigData data = GSON.fromJson(json, ConfigData.class);
                    if (data != null && data.binds != null) BINDS.addAll(data.binds);
                } else if (json.has("messages")) {
                    // Миграция конфигурации из предыдущей версии мода.
                    LegacyConfig old = GSON.fromJson(json, LegacyConfig.class);
                    if (old.messages != null) {
                        for (LegacyMessage item : old.messages) {
                            QuickBind bind = new QuickBind();
                            bind.keyCode = item.keyCode;
                            if (item.message != null && !item.message.isBlank()) bind.messages.add(item.message);
                            BINDS.add(bind);
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[QuickChat] Не удалось прочитать quickchat.json: " + e.getMessage());
        }

        for (int i = 0; i < BINDS.size(); i++) {
            if (BINDS.get(i) == null) BINDS.set(i, new QuickBind());
            if (BINDS.get(i).messages == null) BINDS.get(i).messages = new ArrayList<>();
        }
        if (BINDS.isEmpty()) BINDS.add(new QuickBind());
    }

    public static void saveConfig() {
        try {
            Files.createDirectories(CONFIG.getParent());
            ConfigData data = new ConfigData();
            data.binds = BINDS;
            Files.writeString(CONFIG, GSON.toJson(data));
        } catch (IOException e) {
            System.err.println("[QuickChat] Не удалось сохранить quickchat.json: " + e.getMessage());
        }
    }

    public static String keyName(int keyCode) {
        if (keyCode < 0) return "Не назначена";
        String name = GLFW.glfwGetKeyName(keyCode, 0);
        if (name != null) return name.toUpperCase();
        return InputUtil.fromKeyCode(keyCode, 0).getLocalizedText().getString();
    }

    public static class QuickBind {
        public int keyCode = -1;
        // Каждая запись — отдельная строка чата, отправляемая по нажатию бинда.
        public List<String> messages = new ArrayList<>();
    }

    private static class ConfigData {
        List<QuickBind> binds = new ArrayList<>();
    }

    private static class LegacyConfig {
        List<LegacyMessage> messages = new ArrayList<>();
    }

    private static class LegacyMessage {
        int keyCode = -1;
        String message = "";
    }
}
