package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.MessageManager;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.utils.ColorUtils;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Farbauswahl für die Gradient-Start- bzw. Endfarbe.
 */
public class ClanGradientColorGUI extends AbstractGUI {

    private final Clan clan;
    private final boolean isStart;
    private final boolean adminView;

    public ClanGradientColorGUI(ZtoneSMP plugin, Player player, Clan clan, boolean isStart) {
        this(plugin, player, clan, isStart, false);
    }

    public ClanGradientColorGUI(ZtoneSMP plugin, Player player, Clan clan, boolean isStart, boolean adminView) {
        super(plugin, player, "&8&l✦ &6" + (isStart ? "Startfarbe" : "Endfarbe"), 45);
        this.clan = clan;
        this.isStart = isStart;
        this.adminView = adminView;
    }

    @Override
    public void setup() {
        fillFancyBorder();

        String currentHex = isStart ? clan.getGradientColorStart() : clan.getGradientColorEnd();

        setItem(4, new ItemBuilder(Material.NAME_TAG)
                .name("&6&l✦ Vorschau")
                .lore(
                        "",
                        clan.getColoredName(),
                        "",
                        "&7Wähle unten die " + (isStart ? "Startfarbe" : "Endfarbe") + " für",
                        "&7deinen Farbverlauf aus."
                )
                .glow()
                .build());

        int slot = 10;
        for (Map.Entry<String, String> entry : ColorUtils.NAMED_COLORS.entrySet()) {
            String code = entry.getKey();
            String colorName = entry.getValue();
            String hex = ColorUtils.hexForNamedColor(code);

            while (slot % 9 == 0 || slot % 9 == 8) {
                slot++;
            }
            if (slot >= 35) break;

            boolean selected = hex.equalsIgnoreCase(currentHex);

            List<String> lore = new ArrayList<>();
            lore.add(selected ? "&7Aktuell ausgewählt" : "&a▶ &7Klicke zum Auswählen");

            setItem(slot, new ItemBuilder(ClanColorGUI.materialFor(code))
                    .name((selected ? "&a&l✔ " : "&f") + colorName)
                    .lore(lore)
                    .glow(selected)
                    .build(), () -> {
                String oldHex = isStart ? clan.getGradientColorStart() : clan.getGradientColorEnd();
                if (isStart) {
                    clan.setGradientColorStart(hex);
                } else {
                    clan.setGradientColorEnd(hex);
                }

                plugin.getClanManager().updateClanInDatabase(clan);
                if (plugin.getActivityLogManager() != null) {
                    plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                            "SETTING_GRADIENT_COLOR", "Gradient-" + (isStart ? "Startfarbe" : "Endfarbe") + " geändert: " + oldHex + " → " + hex + " (" + colorName + ")");
                }
                plugin.getMessageManager().send(player, "clan-color.gradient-set",
                        MessageManager.of("preview", clan.getColoredName()));
                new ClanGradientGUI(plugin, player, clan, adminView).open();
            });

            slot++;
        }

        addBackButton(36, () -> new ClanGradientGUI(plugin, player, clan, adminView).open());
        addCloseButton(44);

        fillEmpty(Material.BLACK_STAINED_GLASS_PANE);
    }
}
