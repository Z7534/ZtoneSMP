package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

public class ClanGlowGUI extends AbstractGUI {

    private final Clan clan;
    private final boolean adminView;

    public ClanGlowGUI(ZtoneSMP plugin, Player player, Clan clan) {
        this(plugin, player, clan, false);
    }

    public ClanGlowGUI(ZtoneSMP plugin, Player player, Clan clan, boolean adminView) {
        super(plugin, player, "&8&l✦ &dGlow-Einstellungen", 27);
        this.clan = clan;
        this.adminView = adminView;
    }

    @Override
    public void setup() {
        fillFancyBorder();

        boolean enabled = clan.isGlowEnabled();
        boolean available = plugin.getGlowManager().isPacketFilteringAvailable();

        setItem(13, new ItemBuilder(enabled ? Material.GLOWSTONE_DUST : Material.GUNPOWDER)
                .name(enabled ? "&a&l✔ Glow aktiviert" : "&c&l✘ Glow deaktiviert")
                .lore(available ? List.of(
                        "&7Lässt alle Clan-Mitglieder",
                        "&7durch Wände hindurch leuchten.",
                        "&7Nur dein eigenes Team sieht das!",
                        "&7Namen bleiben dabei normal.",
                        "",
                        "&a▶ &7Klicke zum Umschalten"
                ) : List.of(
                        "&7Lässt alle Clan-Mitglieder",
                        "&7durch Wände hindurch leuchten.",
                        "",
                        "&c✘ Auf diesem Server nicht verfügbar",
                        "&c(ProtocolLib fehlt)"
                ))
                .glow(enabled)
                .build(), () -> {
            if (!available) {
                plugin.getMessageManager().send(player, "glow.protocollib-missing");
                return;
            }
            boolean newState = !clan.isGlowEnabled();
            clan.setGlowEnabled(newState);
            plugin.getClanManager().updateClanInDatabase(clan);
            plugin.getGlowManager().refresh(clan);
            if (plugin.getActivityLogManager() != null) {
                plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                        "SETTING_GLOW", "Glow-Effekt " + (newState ? "aktiviert" : "deaktiviert"));
            }
            refresh();
            player.updateInventory();
        });

        addBackButton(22, () -> new ClanSettingsGUI(plugin, player, clan, adminView).open());

        fillEmpty(Material.BLACK_STAINED_GLASS_PANE);
    }
}
