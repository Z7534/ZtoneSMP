package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.utils.ClanIcons;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public class ClanIconGUI extends AbstractGUI {

    private final Clan clan;
    private final boolean adminView;

    public ClanIconGUI(ZtoneSMP plugin, Player player, Clan clan) {
        this(plugin, player, clan, false);
    }

    public ClanIconGUI(ZtoneSMP plugin, Player player, Clan clan, boolean adminView) {
        super(plugin, player, plugin.getMessageManager().getRaw("gui.icon-picker"), 45);
        this.clan = clan;
        this.adminView = adminView;
    }

    @Override
    public void setup() {
        fillFancyBorder();

        int slot = 10;
        for (String iconName : plugin.getConfigManager().getAvailableIcons()) {
            Material material = ClanIcons.fromName(iconName);

            while (slot % 9 == 0 || slot % 9 == 8) {
                slot++;
            }
            if (slot >= 35) break;

            boolean selected = material.name().equalsIgnoreCase(clan.getIcon());

            setItem(slot, new ItemBuilder(material)
                    .name((selected ? "&a&l✔ " : "&f") + formatName(material))
                    .lore(selected ? "&7Aktuell ausgewählt" : "&a▶ &7Klicke zum Auswählen")
                    .glow(selected)
                    .build(), () -> {
                String oldIcon = clan.getIcon();
                clan.setIcon(material.name());
                plugin.getClanManager().updateClanInDatabase(clan);
                if (plugin.getActivityLogManager() != null) {
                    plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                            "SETTING_ICON", "Clan-Icon geändert: " + oldIcon + " → " + material.name());
                }
                refresh();
                player.updateInventory();
            });

            slot++;
        }

        addBackButton(40, () -> new ClanSettingsGUI(plugin, player, clan, adminView).open());

        fillEmpty(Material.BLACK_STAINED_GLASS_PANE);
    }

    private String formatName(Material material) {
        String[] parts = material.name().split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1).toLowerCase()).append(" ");
        }
        return sb.toString().trim();
    }
}
