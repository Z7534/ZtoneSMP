package de.Z7534.ztonesmp.itemstacker.config;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.util.ConfigUtil;
import de.Z7534.ztonesmp.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.*;

public class ItemStackerConfig {

    public static final int CURRENT_CONFIG_VERSION = 2;

    private final ZtoneSMP plugin;
    private volatile YamlConfiguration cfg;

    private volatile double mergeRadius = 3.5;
    private volatile int maxStackSize = -1;
    private volatile int mergeIntervalTicks = 60;
    private volatile boolean resetDespawnTimerOnMerge = true;
    private volatile boolean resetDespawnTimerOnPickup = true;

    private volatile boolean displayEnabled = true;
    private volatile int displayMinAmount = 2;
    private volatile String displayFormat = "<gold><bold>{amount}x</bold></gold> <white>{item}</white>";
    private volatile boolean displaySmallCaps = true;

    private volatile Set<String> disabledWorlds = Set.of();
    private volatile Set<Material> blacklist = Set.of();

    public ItemStackerConfig(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "itemstacker/config.yml");
        if (file.exists()) {
            try {
                YamlConfiguration existing = YamlConfiguration.loadConfiguration(file);
                if (migrateConfig(existing)) {
                    try {
                        existing.setComments("reset-despawn-timer-on-merge", List.of(
                                "Ob der Vanilla-Despawn-Timer (5 Minuten) bei jedem Zusammenfassen",
                                "(Aufsammeln weiterer Items in den Stack) zurueckgesetzt werden soll.",
                                "true = Empfohlen: Solange neue Items dazukommen, despawnt der Stack nicht."
                        ));
                    } catch (Throwable ignored) {
                    }
                    existing.save(file);
                    plugin.getLogger().info("[ItemStacker] Konfiguration auf Version " + CURRENT_CONFIG_VERSION
                            + " migriert: reset-despawn-timer-on-merge wurde aktiviert.");
                }
            } catch (Exception e) {
                plugin.getLogger().warning("[ItemStacker] Konnte bestehende config.yml nicht migrieren: " + e.getMessage());
            }
        }
        YamlConfiguration loaded = ConfigUtil.loadAndSync(plugin, file, "itemstacker/config.yml");
        this.cfg = loaded;

        this.mergeRadius = Math.max(0.5, Math.min(32.0, loaded.getDouble("merge-radius", 3.5)));
        this.maxStackSize = loaded.getInt("max-stack-size", -1);
        this.mergeIntervalTicks = Math.max(0, loaded.getInt("merge-interval-ticks", 60));
        this.resetDespawnTimerOnMerge = loaded.getBoolean("reset-despawn-timer-on-merge", true);
        this.resetDespawnTimerOnPickup = loaded.getBoolean("reset-despawn-timer-on-pickup", true);

        this.displayEnabled = loaded.getBoolean("display.enabled", true);
        this.displayMinAmount = Math.max(1, loaded.getInt("display.min-amount", 2));
        this.displayFormat = loaded.getString("display.format", "<gold><bold>{amount}x</bold></gold> <white>{item}</white>");
        this.displaySmallCaps = loaded.getBoolean("display.small-caps", true);

        Set<String> worlds = new HashSet<>();
        for (String world : loaded.getStringList("disabled-worlds")) {
            if (world != null && !world.isBlank()) {
                worlds.add(world.trim().toLowerCase(Locale.ROOT));
            }
        }
        this.disabledWorlds = Collections.unmodifiableSet(worlds);

        Set<Material> blocked = EnumSet.noneOf(Material.class);
        for (String matName : loaded.getStringList("blacklist")) {
            if (matName == null || matName.isBlank()) continue;
            Material mat = Material.matchMaterial(matName.trim());
            if (mat != null) {
                blocked.add(mat);
            } else {
                plugin.getLogger().warning("[ItemStacker] Unbekanntes Material in blacklist: " + matName);
            }
        }
        this.blacklist = Collections.unmodifiableSet(blocked);
    }

    public double getMergeRadius() {
        return mergeRadius;
    }

    public int getMaxStackSize() {
        return maxStackSize;
    }

    public boolean isUnlimited() {
        return maxStackSize <= 0;
    }

    public int getMergeIntervalTicks() {
        return mergeIntervalTicks;
    }

    /**
     * Migrates legacy v1 ItemStacker configs once so existing installations receive
     * reset-despawn-timer-on-merge: true automatically while preserving later admin changes.
     */
    public static boolean migrateConfig(YamlConfiguration config) {
        if (config == null) {
            return false;
        }
        int version = config.getInt("config-version", 1);
        if (version >= CURRENT_CONFIG_VERSION) {
            return false;
        }
        if (!config.contains("reset-despawn-timer-on-merge", true)
                || !config.getBoolean("reset-despawn-timer-on-merge", false)) {
            config.set("reset-despawn-timer-on-merge", true);
        }
        if (!config.contains("reset-despawn-timer-on-pickup", true)) {
            config.set("reset-despawn-timer-on-pickup", true);
        }
        config.set("config-version", CURRENT_CONFIG_VERSION);
        return true;
    }

    public boolean isResetDespawnTimerOnMerge() {
        return resetDespawnTimerOnMerge;
    }

    public boolean isResetDespawnTimerOnPickup() {
        return resetDespawnTimerOnPickup;
    }

    public boolean isDisplayEnabled() {
        return displayEnabled;
    }

    public int getDisplayMinAmount() {
        return displayMinAmount;
    }

    public String getDisplayFormat() {
        return displayFormat;
    }

    public boolean isDisplaySmallCaps() {
        return displaySmallCaps;
    }

    public boolean isWorldDisabled(String worldName) {
        if (worldName == null) return true;
        return disabledWorlds.contains(worldName.toLowerCase(Locale.ROOT));
    }

    public boolean isBlacklisted(Material material) {
        return material == null || material == Material.AIR || blacklist.contains(material);
    }

    public Component getMessage(String key) {
        return getMessage(key, Map.of());
    }

    public Component getMessage(String key, Map<String, String> placeholders) {
        YamlConfiguration current = this.cfg;
        String prefix = current != null
                ? current.getString("messages.prefix", "<gradient:#FFB75E:#ED8F03><bold>ɪᴛᴇᴍꜱᴛᴀᴄᴋᴇʀ</bold></gradient> <dark_gray>»</dark_gray>")
                : "<gradient:#FFB75E:#ED8F03><bold>ɪᴛᴇᴍꜱᴛᴀᴄᴋᴇʀ</bold></gradient> <dark_gray>»</dark_gray>";
        String raw = current != null ? current.getString("messages." + key, "") : "";
        raw = raw.replace("{prefix}", prefix);
        if (placeholders == null || placeholders.isEmpty()) {
            return Text.line(raw);
        }
        return Text.line(raw, placeholders);
    }
}
