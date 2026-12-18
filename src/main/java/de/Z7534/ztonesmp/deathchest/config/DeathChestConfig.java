package de.Z7534.ztonesmp.deathchest.config;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.util.Text;
import de.Z7534.ztonesmp.util.ConfigUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class DeathChestConfig {

    private final ZtoneSMP plugin;
    private File configFile;
    private FileConfiguration config;

    private int killerLockSeconds;
    private int totalDespawnSeconds;
    private boolean persistenceEnabled;
    private final Set<String> disabledWorlds = ConcurrentHashMap.newKeySet();

    private String hologramLine1;
    private String hologramLine2Locked;
    private String hologramLine2Unlocked;
    private String hologramLine3;

    private String prefix;
    private String messageLockedForKiller;
    private String messageTakeOnly;
    private String messageChestCreated;
    private String messageChestDespawned;
    private String messageAllChestsCleared;
    private String messageItemLooted;

    public DeathChestConfig(ZtoneSMP plugin) {
        this.plugin = plugin;
        this.configFile = new File(plugin.getDataFolder(), "deathchest/config.yml");
    }

    public void load() {
        this.config = ConfigUtil.loadAndSync(plugin, configFile, "deathchest/config.yml");

        this.killerLockSeconds = config.getInt("killer-lock-seconds", 30);
        this.totalDespawnSeconds = config.getInt("total-despawn-seconds", 300);
        this.persistenceEnabled = config.getBoolean("persistence", true);

        this.disabledWorlds.clear();
        for (String worldName : config.getStringList("disabled-worlds")) {
            if (worldName != null && !worldName.isBlank()) {
                this.disabledWorlds.add(worldName.trim().toLowerCase(Locale.ROOT));
            }
        }

        this.hologramLine1 = config.getString("hologram.line-1",
                "<gradient:#FF0844:#FFB199><bold>☠ TODESBEUTE</bold></gradient> <dark_gray>•</dark_gray> <gradient:#FFAA00:#FFD700><bold>{victim}</bold></gradient> <gradient:#FF0844:#FFB199><bold>☠</bold></gradient>");
        this.hologramLine2Locked = config.getString("hologram.line-2-locked",
                "<red>🔒</red> <gradient:#FF416C:#FF4B2B><bold>GESPERRT</bold></gradient> <dark_gray>»</dark_gray> <yellow><bold>{killer}</bold></yellow> <dark_gray>(</dark_gray><gold><bold>{seconds}s</bold></gold><dark_gray>)</dark_gray>");
        this.hologramLine2Unlocked = config.getString("hologram.line-2-unlocked",
                "<green>🔓</green> <gradient:#00B4DB:#0083B0><bold>FREIGEGEBEN</bold></gradient> <dark_gray>»</dark_gray> <gradient:#56AB2F:#A8E063>Jeder darf plündern!</gradient>");
        this.hologramLine3 = config.getString("hologram.line-3",
                "<gold>⌛</gold> <gray>Despawn in</gray> <dark_gray>»</dark_gray> <gradient:#F7971E:#FFD200><bold>{minutes}m {seconds}s</bold></gradient>");

        this.prefix = config.getString("messages.prefix",
                "<gradient:#FF5555:#FFAA00><bold>ᴅᴇᴀᴛʜᴄʜᴇꜱᴛ</bold></gradient> <dark_gray>»</dark_gray>");
        this.messageLockedForKiller = config.getString("messages.locked-for-killer",
                "<prefix> <red>Diese Todeskiste ist noch für <yellow>{killer}</yellow> gesperrt! (<gold>{seconds}s</gold>)</red>");
        this.messageTakeOnly = config.getString("messages.take-only",
                "<prefix> <red>Du kannst keine Items in die Todeskiste legen!</red>");
        this.messageChestCreated = config.getString("messages.chest-created",
                "<prefix> <gray>Deine Todeskiste wurde bei <yellow>{x}, {y}, {z}</yellow> erstellt.</gray>");
        this.messageChestDespawned = config.getString("messages.chest-despawned",
                "<prefix> <gray>Deine Todeskiste ist verfallen.</gray>");
        this.messageAllChestsCleared = config.getString("messages.all-chests-cleared",
                "<prefix> <green>Es wurden <yellow>{count}</yellow> aktive Todeskisten entfernt.</green>");
        this.messageItemLooted = config.getString("messages.item-looted",
                "<prefix> <yellow>{player}</yellow> hat <gold>{amount}x {item}</gold> aus deiner Todeskiste genommen!");
    }

    public Component getMessage(String key, Map<String, String> placeholders) {
        String template = switch (key) {
            case "locked-for-killer" -> messageLockedForKiller;
            case "take-only" -> messageTakeOnly;
            case "chest-created" -> messageChestCreated;
            case "chest-despawned" -> messageChestDespawned;
            case "all-chests-cleared" -> messageAllChestsCleared;
            case "item-looted" -> messageItemLooted;
            default -> config.getString("messages." + key, "");
        };
        template = template.replace("<prefix>", prefix);
        return Text.line(template, placeholders);
    }

    public Component getMessage(String key) {
        return getMessage(key, Map.of());
    }

    public boolean isWorldDisabled(World world) {
        if (world == null || disabledWorlds.isEmpty()) {
            return false;
        }
        String nameLower = world.getName().toLowerCase(Locale.ROOT);
        if (disabledWorlds.contains(nameLower) || disabledWorlds.contains("minecraft:" + nameLower)) {
            return true;
        }

        String keyLower = null;
        try {
            keyLower = world.getKey().asString().toLowerCase(Locale.ROOT);
            if (disabledWorlds.contains(keyLower)) {
                return true;
            }
        } catch (Throwable ignored) {
        }

        if ("minecraft:overworld".equals(keyLower) || "world".equals(nameLower)) {
            return disabledWorlds.contains("overworld") || disabledWorlds.contains("minecraft:overworld");
        }
        if ("minecraft:the_nether".equals(keyLower) || "world_nether".equals(nameLower)) {
            return disabledWorlds.contains("nether")
                    || disabledWorlds.contains("the_nether")
                    || disabledWorlds.contains("minecraft:the_nether");
        }
        if ("minecraft:the_end".equals(keyLower) || "world_the_end".equals(nameLower)) {
            return disabledWorlds.contains("end")
                    || disabledWorlds.contains("the_end")
                    || disabledWorlds.contains("minecraft:the_end");
        }
        return false;
    }

    public boolean isWorldNameDisabled(String worldName) {
        if (worldName == null || worldName.isBlank()) {
            return false;
        }
        World loaded = findLoadedWorld(worldName);
        if (loaded != null) {
            return isWorldDisabled(loaded);
        }
        String lower = worldName.trim().toLowerCase(Locale.ROOT);
        return disabledWorlds.contains(lower) || disabledWorlds.contains("minecraft:" + lower);
    }

    public void setWorldDisabled(String worldName, boolean disabled) {
        if (worldName == null || worldName.isBlank()) {
            return;
        }
        String lower = worldName.trim().toLowerCase(Locale.ROOT);
        if (disabled) {
            disabledWorlds.add(lower);
        } else {
            disabledWorlds.remove(lower);
            disabledWorlds.remove("minecraft:" + lower);
            World loaded = findLoadedWorld(worldName);
            String keyLower = null;
            if (loaded != null) {
                String loadedLower = loaded.getName().toLowerCase(Locale.ROOT);
                disabledWorlds.remove(loadedLower);
                disabledWorlds.remove("minecraft:" + loadedLower);
                try {
                    keyLower = loaded.getKey().asString().toLowerCase(Locale.ROOT);
                    disabledWorlds.remove(keyLower);
                } catch (Throwable ignored) {
                }
            }
            if ("world".equals(lower) || "minecraft:overworld".equals(keyLower) || "overworld".equals(lower)) {
                disabledWorlds.remove("overworld");
                disabledWorlds.remove("minecraft:overworld");
            } else if ("world_nether".equals(lower) || "minecraft:the_nether".equals(keyLower) || "nether".equals(lower) || "the_nether".equals(lower)) {
                disabledWorlds.remove("nether");
                disabledWorlds.remove("the_nether");
                disabledWorlds.remove("minecraft:the_nether");
            } else if ("world_the_end".equals(lower) || "minecraft:the_end".equals(keyLower) || "end".equals(lower) || "the_end".equals(lower)) {
                disabledWorlds.remove("end");
                disabledWorlds.remove("the_end");
                disabledWorlds.remove("minecraft:the_end");
            }
        }
        saveDisabledWorlds();
    }

    public void setAllWorldsDisabled(boolean disabled) {
        if (disabled) {
            for (String worldName : discoverAllWorldNames()) {
                disabledWorlds.add(worldName.toLowerCase(Locale.ROOT));
            }
        } else {
            disabledWorlds.clear();
        }
        saveDisabledWorlds();
    }

    public Set<String> getDisabledWorlds() {
        List<String> sorted = new ArrayList<>(disabledWorlds);
        Collections.sort(sorted);
        return Collections.unmodifiableSet(new LinkedHashSet<>(sorted));
    }

    public void saveDisabledWorlds() {
        if (config == null) {
            return;
        }
        List<String> sorted = new ArrayList<>(disabledWorlds);
        Collections.sort(sorted);
        config.set("disabled-worlds", sorted);
        try {
            config.save(configFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Konnte disabled-worlds in deathchest/config.yml nicht speichern: " + e.getMessage());
        }
    }

    public Set<String> discoverAllWorldNames() {
        Map<String, String> byLower = new LinkedHashMap<>();
        for (World w : Bukkit.getWorlds()) {
            byLower.putIfAbsent(w.getName().toLowerCase(Locale.ROOT), w.getName());
        }
        for (String mvName : discoverMultiverseWorldNames()) {
            if (mvName != null && !mvName.isBlank()) {
                byLower.putIfAbsent(mvName.toLowerCase(Locale.ROOT), mvName);
            }
        }
        for (String saved : disabledWorlds) {
            String resolved = resolveAliasToLoadedWorldName(saved);
            if (resolved != null && byLower.containsKey(resolved.toLowerCase(Locale.ROOT))) {
                continue;
            }
            byLower.putIfAbsent(saved.toLowerCase(Locale.ROOT), saved);
        }
        return new LinkedHashSet<>(byLower.values());
    }

    public String resolveWorldInput(String input, Player sender) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String trimmed = input.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);

        if ("here".equals(lower)) {
            return sender != null ? sender.getWorld().getName() : null;
        }

        World loaded = findLoadedWorld(trimmed);
        if (loaded != null) {
            return loaded.getName();
        }

        for (String mvName : discoverMultiverseWorldNames()) {
            if (mvName.equalsIgnoreCase(trimmed)) {
                return mvName;
            }
        }

        String aliasResolved = resolveAliasToLoadedWorldName(lower);
        if (aliasResolved != null) {
            return aliasResolved;
        }

        if (lower.startsWith("minecraft:")) {
            String stripped = trimmed.substring("minecraft:".length());
            World strippedWorld = findLoadedWorld(stripped);
            if (strippedWorld != null) {
                return strippedWorld.getName();
            }
            for (String mvName : discoverMultiverseWorldNames()) {
                if (mvName.equalsIgnoreCase(stripped)) {
                    return mvName;
                }
            }
        }

        if (disabledWorlds.contains(lower)) {
            return lower;
        }
        return null;
    }

    private World findLoadedWorld(String name) {
        World direct = Bukkit.getWorld(name);
        if (direct != null) {
            return direct;
        }
        for (World w : Bukkit.getWorlds()) {
            if (w.getName().equalsIgnoreCase(name)) {
                return w;
            }
            try {
                if (w.getKey().asString().equalsIgnoreCase(name)) {
                    return w;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private String resolveAliasToLoadedWorldName(String lower) {
        return switch (lower) {
            case "minecraft:overworld", "overworld" -> findPrimaryWorldName("minecraft:overworld", "world", World.Environment.NORMAL);
            case "minecraft:the_nether", "the_nether", "nether" -> findPrimaryWorldName("minecraft:the_nether", "world_nether", World.Environment.NETHER);
            case "minecraft:the_end", "the_end", "end" -> findPrimaryWorldName("minecraft:the_end", "world_the_end", World.Environment.THE_END);
            default -> null;
        };
    }

    private String findPrimaryWorldName(String expectedKey, String fallbackName, World.Environment env) {
        for (World w : Bukkit.getWorlds()) {
            try {
                if (expectedKey.equalsIgnoreCase(w.getKey().asString())) {
                    return w.getName();
                }
            } catch (Throwable ignored) {
            }
        }
        World byName = Bukkit.getWorld(fallbackName);
        if (byName != null) {
            return byName.getName();
        }
        for (World w : Bukkit.getWorlds()) {
            if (w.getEnvironment() == env) {
                return w.getName();
            }
        }
        return fallbackName;
    }

    private Set<String> discoverMultiverseWorldNames() {
        Set<String> names = new LinkedHashSet<>();
        Plugin mvPlugin = Bukkit.getPluginManager().getPlugin("Multiverse-Core");
        if (mvPlugin == null || !mvPlugin.isEnabled()) {
            return names;
        }
        try {
            Method getWorldManager = mvPlugin.getClass().getMethod("getMVWorldManager");
            Object worldManager = getWorldManager.invoke(mvPlugin);
            if (worldManager != null) {
                collectMvWorlds(worldManager, "getMVWorlds", names);
                collectStringNames(worldManager, "getUnloadedWorlds", names);
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> apiClass = Class.forName("org.mvplugins.multiverse.core.MultiverseCoreApi");
            Object api = apiClass.getMethod("get").invoke(null);
            if (api != null) {
                Object worldManager = api.getClass().getMethod("getWorldManager").invoke(api);
                if (worldManager != null) {
                    collectMvWorlds(worldManager, "getWorlds", names);
                    collectMvWorlds(worldManager, "getLoadedWorlds", names);
                    collectMvWorlds(worldManager, "getUnloadedWorlds", names);
                }
            }
        } catch (Throwable ignored) {
        }
        return names;
    }

    private void collectMvWorlds(Object worldManager, String methodName, Set<String> target) {
        try {
            Object res = worldManager.getClass().getMethod(methodName).invoke(worldManager);
            if (res instanceof Collection<?> col) {
                for (Object item : col) {
                    if (item instanceof String s && !s.isBlank()) {
                        target.add(s);
                    } else if (item != null) {
                        try {
                            Object name = item.getClass().getMethod("getName").invoke(item);
                            if (name instanceof String s && !s.isBlank()) {
                                target.add(s);
                            }
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void collectStringNames(Object worldManager, String methodName, Set<String> target) {
        try {
            Object res = worldManager.getClass().getMethod(methodName).invoke(worldManager);
            if (res instanceof Collection<?> col) {
                for (Object item : col) {
                    if (item instanceof String s && !s.isBlank()) {
                        target.add(s);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public int getKillerLockSeconds() { return killerLockSeconds; }
    public int getTotalDespawnSeconds() { return totalDespawnSeconds; }
    public boolean isPersistenceEnabled() { return persistenceEnabled; }
    public String getHologramLine1() { return hologramLine1; }
    public String getHologramLine2Locked() { return hologramLine2Locked; }
    public String getHologramLine2Unlocked() { return hologramLine2Unlocked; }
    public String getHologramLine3() { return hologramLine3; }
    public String getPrefix() { return prefix; }
}
