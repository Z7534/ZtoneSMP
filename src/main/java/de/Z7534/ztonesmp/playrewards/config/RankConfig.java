package de.Z7534.ztonesmp.playrewards.config;

import de.Z7534.ztonesmp.playrewards.model.RewardItem;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RankConfig {

    private final File file;
    private FileConfiguration config;
    private String title;
    private Material frameGlass;
    private final Map<String, RewardItem> rewards = new LinkedHashMap<>();

    public RankConfig(File folder) {
        this.file = new File(folder, "rewards/ranks.yml");
    }

    public void load() {
        rewards.clear();
        if (!file.exists()) {
            return;
        }
        this.config = YamlConfiguration.loadConfiguration(file);
        this.title = config.getString("title", "<gradient:#AA55FF:#FF55FF><bold>Wöchentliche Rang-Belohnungen</bold></gradient>");
        String glassName = config.getString("frame_glass", "PURPLE_STAINED_GLASS_PANE");
        Material glassMat = Material.matchMaterial(glassName);
        this.frameGlass = glassMat != null ? glassMat : Material.PURPLE_STAINED_GLASS_PANE;

        ConfigurationSection section = config.getConfigurationSection("rewards");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection itemSec = section.getConfigurationSection(key);
                if (itemSec == null) continue;

                int slot = itemSec.getInt("slot", -1);
                String luckPermsGroup = itemSec.getString("luckperms_group", itemSec.getString("group", ""));
                String name = itemSec.getString("name", key);
                String matName = itemSec.getString("material", "CHEST");
                Material mat = Material.matchMaterial(matName);
                if (mat == null) mat = Material.CHEST;

                String headTexture = itemSec.getString("custom_head_texture", "");
                List<String> lore = itemSec.getStringList("lore_preview");
                List<String> commands = itemSec.getStringList("commands");

                RewardItem item = new RewardItem(key, name, mat, headTexture, slot, 0L, 0, luckPermsGroup, lore, commands);
                rewards.put(key, item);
            }
        }
    }

    public String getTitle() {
        return title;
    }

    public Material getFrameGlass() {
        return frameGlass;
    }

    public Map<String, RewardItem> getRewards() {
        return rewards;
    }

    public RewardItem getReward(String id) {
        return rewards.get(id);
    }
}
