package de.Z7534.ztonesmp.dragonegg.config;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.util.ConfigUtil;
import de.Z7534.ztonesmp.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.Map;

public class DragonEggConfig {

    private final ZtoneSMP plugin;
    private volatile YamlConfiguration cfg;

    public DragonEggConfig(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "dragonegg/config.yml");
        this.cfg = ConfigUtil.loadAndSync(plugin, file, "dragonegg/config.yml");
    }

    public boolean isDragonEgg(ItemStack item) {
        return item != null && item.getType() == Material.DRAGON_EGG;
    }

    public String getPrefix() {
        return cfg.getString("messages.prefix", "<gradient:#DDA0DD:#BA55D3><bold>DRAGONEGG</bold></gradient> <dark_gray>»</dark_gray>");
    }

    public Component getMessage(String key) {
        return getMessage(key, Map.of());
    }

    public Component getMessage(String key, Map<String, String> placeholders) {
        String raw = cfg.getString("messages." + key, "<prefix> <red>Fehlende Nachricht: " + key + "</red>");
        raw = raw.replace("<prefix>", getPrefix());
        return Text.line(raw, placeholders);
    }

    public String getRawMessage(String key, String def) {
        return cfg.getString("messages." + key, def);
    }

    public boolean isBlockContainers() { return cfg.getBoolean("block-containers", true); }
    public boolean isQuestEnabled() { return cfg.getBoolean("quest.enabled", true); }
    public int getQuestCycleDays() { return Math.max(1, cfg.getInt("quest.cycle-days", 7)); }
    public int getQuestOfflineMaxDays() { return Math.max(1, cfg.getInt("quest.offline-max-days", 7)); }
    public int getQuestPlaytimeHours() { return Math.max(1, cfg.getInt("quest.playtime-hours", 8)); }
    public int getQuestBlocksBroken() { return Math.max(1, cfg.getInt("quest.blocks-broken", 1500)); }
    public int getQuestMobsKilled() { return Math.max(1, cfg.getInt("quest.mobs-killed", 150)); }
}
