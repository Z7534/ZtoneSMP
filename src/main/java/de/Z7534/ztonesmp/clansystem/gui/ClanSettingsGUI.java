package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.MessageManager;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanMember;
import de.Z7534.ztonesmp.clansystem.models.Permission;
import de.Z7534.ztonesmp.clansystem.utils.ClanIcons;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class ClanSettingsGUI extends AbstractGUI {

    private final Clan clan;
    private final ClanMember member;
    private final boolean adminView;

    public ClanSettingsGUI(ZtoneSMP plugin, Player player, Clan clan) {
        this(plugin, player, clan, false);
    }

    public ClanSettingsGUI(ZtoneSMP plugin, Player player, Clan clan, boolean adminView) {
        super(plugin, player, plugin.getMessageManager().getRaw("gui.settings"), 54);
        this.clan = clan;
        this.member = clan.getMember(player.getUniqueId());
        this.adminView = adminView;
    }

    private boolean hasPerm(Permission permission) {
        return adminView || (member != null && member.hasPermission(permission));
    }

    @Override
    public void setup() {
        fillFancyBorder();

        // REIHE 1 (Slots 11 - 15): IDENTITÄT & AUSSEHEN
        if (clan.isLeader(player.getUniqueId()) || adminView || hasPerm(Permission.SETTINGS)) {
            setItem(11, new ItemBuilder(Material.NAME_TAG)
                    .name("&6&l➤ Clan umbenennen")
                    .lore(
                            "&7Aktueller Name: &e" + clan.getName(),
                            "&7Ändere den Namen deines Clans.",
                            "",
                            "&a▶ &7Klicke zum Umbenennen"
                    )
                    .build(), () -> {
                plugin.getChatInputManager().request(player, "Bitte gib den neuen Clannamen im Chat ein:", input -> {
                    if (adminView) {
                        String newName = input.trim();
                        if (!plugin.getClanManager().isValidClanName(newName)) {
                            plugin.getMessageManager().send(player, "clan.name-invalid");
                        } else if (plugin.getClanManager().clanExists(newName)) {
                            plugin.getMessageManager().send(player, "clan.name-taken");
                        } else {
                            String oldName = clan.getName();
                            plugin.getClanManager().renameClan(clan, newName);
                            if (plugin.getActivityLogManager() != null) {
                                plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                                        "CLAN_RENAME", "Clan umbenannt (Admin): '" + oldName + "' → '" + newName + "'");
                            }
                            plugin.getMessageManager().send(player, "clan.renamed",
                                    MessageManager.of("old", oldName, "new", clan.getColoredName()));
                        }
                        new ClanSettingsGUI(plugin, player, clan, true).open();
                    } else {
                        player.performCommand("clan rename " + input);
                    }
                });
            });
        }

        if (hasPerm(Permission.SETTINGS)) {
            setItem(12, new ItemBuilder(Material.CYAN_DYE)
                    .name("&b&l➤ Clan-Farbe &8(" + clan.getColoredName() + "&r&8)")
                    .lore(
                            "&7Färbt deinen Clan-Namen in",
                            "&7Nachrichten und deinen",
                            "&7Clan-Suffix ein - wahlweise",
                            "&7einfarbig oder als Gradient.",
                            "",
                            "&a▶ &7Klicke zum Ändern"
                    )
                    .build(), () -> new ClanColorGUI(plugin, player, clan, adminView).open());
        }

        if (hasPerm(Permission.SETTINGS)) {
            setItem(13, new ItemBuilder(ClanIcons.fromName(clan.getIcon()))
                    .name("&e&l➤ Clan-Icon")
                    .lore(
                            "&7Aktuell: &f" + clan.getIcon(),
                            "&7Wähle ein Icon, das den",
                            "&7Clan in Menüs repräsentiert.",
                            "",
                            "&a▶ &7Klicke zum Ändern"
                    )
                    .build(), () -> new ClanIconGUI(plugin, player, clan, adminView).open());
        }

        if (hasPerm(Permission.SET_SUFFIX)) {
            setItem(14, new ItemBuilder(Material.FEATHER)
                    .name("&a&l➤ Clan-Suffix")
                    .lore(
                            "&7Aktuell: &r" + (clan.getSuffix().isEmpty() ? "&8Keiner" : clan.getColoredSuffix()),
                            "&7Passe das Kürzel deines Clans an.",
                            "",
                            "&a▶ &7Klicke zum Bearbeiten"
                    )
                    .build(), () -> new ClanSuffixGUI(plugin, player, clan, adminView).open());
        }

        if (hasPerm(Permission.SETTINGS)) {
            setItem(15, new ItemBuilder(clan.isGlowEnabled() ? Material.GLOWSTONE_DUST : Material.GUNPOWDER)
                    .name("&d&l➤ Glow-Effekt")
                    .lore(
                            "&7Status: " + (clan.isGlowEnabled() ? "&aAktiviert" : "&cDeaktiviert"),
                            "&7Lässt Clan-Mitglieder durch",
                            "&7Wände hindurch leuchten.",
                            "",
                            "&a▶ &7Klicke zum Umschalten"
                    )
                    .glow(clan.isGlowEnabled())
                    .build(), () -> new ClanGlowGUI(plugin, player, clan, adminView).open());
        }

        // REIHE 2 (Slots 20, 21 | 22 Trenner | 23, 24): VERWALTUNG & RECHTE
        if (hasPerm(Permission.SETTINGS)) {
            Material joinMaterial;
            String joinTypeName;
            String joinTypeDesc;

            switch (clan.getJoinType()) {
                case OPEN:
                    joinMaterial = Material.OAK_DOOR;
                    joinTypeName = "&aOffen";
                    joinTypeDesc = "&7Jeder kann beitreten.";
                    break;
                case APPLY:
                    joinMaterial = Material.WRITABLE_BOOK;
                    joinTypeName = "&eBewerbung";
                    joinTypeDesc = "&7Spieler müssen sich bewerben.";
                    break;
                default:
                    joinMaterial = Material.IRON_DOOR;
                    joinTypeName = "&cNur Einladung";
                    joinTypeDesc = "&7Spieler müssen eingeladen werden.";
                    break;
            }

            setItem(20, new ItemBuilder(joinMaterial)
                    .name("&6&l➤ Beitrittsart: " + joinTypeName)
                    .lore(
                            joinTypeDesc,
                            "",
                            "&eKlicke zum Ändern"
                    )
                    .build(), () -> {
                Clan.JoinType oldType = clan.getJoinType();
                Clan.JoinType[] types = Clan.JoinType.values();
                int nextIndex = (oldType.ordinal() + 1) % types.length;
                Clan.JoinType newType = types[nextIndex];
                clan.setJoinType(newType);
                plugin.getClanManager().updateClanInDatabase(clan);
                if (plugin.getActivityLogManager() != null) {
                    plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                            "SETTING_JOIN_TYPE", "Beitrittsart geändert: " + formatJoinType(oldType) + " → " + formatJoinType(newType));
                }
                refresh();
                player.updateInventory();
            });
        }

        if (hasPerm(Permission.INVITE)) {
            int applicationCount = clan.getPendingApplications().size();
            boolean isApply = clan.getJoinType() == Clan.JoinType.APPLY;
            setItem(21, new ItemBuilder(Material.PAPER)
                    .name("&e&l➤ Bewerbungen")
                    .lore(
                            "&7Ausstehende Bewerbungen: &e" + applicationCount,
                            (isApply ? "&7Verwalte Anfragen von Spielern." : "&8(Beitrittsart ist nicht 'Bewerbung')"),
                            "",
                            "&eKlicke zum Öffnen"
                    )
                    .glow(applicationCount > 0)
                    .build(), () -> new ClanApplicationsGUI(plugin, player, clan, adminView).open());
        }

        setItem(22, new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name("&8").build());

        if (hasPerm(Permission.SETTINGS)) {
            int visibleWarps = (int) clan.getWarps().values().stream()
                    .filter(w -> w.isVisibleToAllies())
                    .count();

            setItem(23, new ItemBuilder(Material.ENDER_EYE)
                    .name("&5&l➤ Warp-Sichtbarkeit")
                    .lore(
                            "&7Warps für Allianzen sichtbar:",
                            "&e" + visibleWarps + "&8/&e" + clan.getWarpCount(),
                            "",
                            "&7Bearbeite einzelne Warps",
                            "&7in den Warp-Einstellungen."
                    )
                    .build());
        }

        if (hasPerm(Permission.RANK_MANAGE)) {
            setItem(24, new ItemBuilder(Material.EMERALD)
                    .name("&a&l➤ Ränge verwalten")
                    .lore(
                            "&7Erstelle, bearbeite und",
                            "&7lösche Clan-Ränge.",
                            "",
                            "&eKlicke zum Öffnen"
                    )
                    .build(), () -> new ClanRankGUI(plugin, player, clan, adminView).open());
        }

        // REIHE 3 (Slots 30 & 32): KAMPF & PVP
        if (hasPerm(Permission.SETTINGS)) {
            boolean clanPvp = clan.isClanPvpEnabled();
            setItem(30, new ItemBuilder(clanPvp ? Material.DIAMOND_SWORD : Material.STONE_SWORD)
                    .name("&c&l⚔ Clan-PvP: " + (clanPvp ? "&aAktiviert" : "&cDeaktiviert"))
                    .lore(
                            "&7Status: " + (clanPvp ? "&aAktiv" : "&cDeaktiviert"),
                            "",
                            "&7Wenn aktiviert, können sich",
                            "&7Mitglieder deines Clans",
                            "&7gegenseitig angreifen (PvP).",
                            "",
                            "&eKlicke zum Umschalten"
                    )
                    .hideFlags()
                    .glow(clanPvp)
                    .build(), () -> {
                boolean newState = !clan.isClanPvpEnabled();
                clan.setClanPvpEnabled(newState);
                plugin.getClanManager().updateClanInDatabase(clan);
                if (plugin.getActivityLogManager() != null) {
                    plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                            "SETTING_CLAN_PVP", "Clan-PvP " + (newState ? "aktiviert" : "deaktiviert"));
                }
                plugin.getMessageManager().send(player, newState ? "settings.clan-pvp-enabled" : "settings.clan-pvp-disabled");
                clan.broadcastMessage(plugin.getMessageManager().get(
                        newState ? "settings.clan-pvp-broadcast-enabled" : "settings.clan-pvp-broadcast-disabled",
                        MessageManager.of("player", player.getName())), player.getUniqueId());
                refresh();
                player.updateInventory();
            });

            boolean allyPvp = clan.isAllyPvpEnabled();
            int totalAllies = clan.getAllies().size();
            int alliesWithPvp = 0;
            for (int allyId : clan.getAllies()) {
                Clan ally = plugin.getClanManager().getClan(allyId);
                if (ally != null && ally.isAllyPvpEnabled()) {
                    alliesWithPvp++;
                }
            }
            List<String> allyPvpLore = new ArrayList<>();
            allyPvpLore.add("&7Status: " + (allyPvp ? "&aAktiv" : "&cDeaktiviert"));
            allyPvpLore.add("");
            allyPvpLore.add("&7Ermöglicht PvP mit verbündeten");
            allyPvpLore.add("&7Clans, sobald &eBEIDE Allianzen");
            allyPvpLore.add("&7Allianz-PvP aktiviert haben.");
            if (totalAllies > 0) {
                allyPvpLore.add("");
                allyPvpLore.add("&7Allianzen mit aktivem PvP: &e" + alliesWithPvp + "&8/&e" + totalAllies);
            }
            allyPvpLore.add("");
            allyPvpLore.add("&eKlicke zum Umschalten");

            setItem(32, new ItemBuilder(allyPvp ? Material.GOLDEN_SWORD : Material.SHIELD)
                    .name("&e&l⚔ Allianz-PvP: " + (allyPvp ? "&aAktiviert" : "&cDeaktiviert"))
                    .lore(allyPvpLore)
                    .hideFlags()
                    .glow(allyPvp)
                    .build(), () -> {
                boolean newState = !clan.isAllyPvpEnabled();
                clan.setAllyPvpEnabled(newState);
                plugin.getClanManager().updateClanInDatabase(clan);
                if (plugin.getActivityLogManager() != null) {
                    plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                            "SETTING_ALLY_PVP", "Allianz-PvP " + (newState ? "aktiviert" : "deaktiviert"));
                }
                plugin.getMessageManager().send(player, newState ? "settings.ally-pvp-enabled" : "settings.ally-pvp-disabled");
                clan.broadcastMessage(plugin.getMessageManager().get(
                        newState ? "settings.ally-pvp-broadcast-enabled" : "settings.ally-pvp-broadcast-disabled",
                        MessageManager.of("player", player.getName())), player.getUniqueId());
                refresh();
                player.updateInventory();
            });
        }

        // REIHE 4 (Slot 40: DANGER ZONE)
        if (clan.isLeader(player.getUniqueId()) || adminView) {
            setItem(40, new ItemBuilder(Material.TNT)
                    .name("&c&l➤ Clan auflösen")
                    .lore(
                            "&c&lACHTUNG!",
                            "&7Dies kann nicht rückgängig",
                            "&7gemacht werden!",
                            "",
                            "&cKlicke zum Auflösen"
                    )
                    .build(), () -> new ConfirmGUI(plugin, player,
                    "Clan auflösen?",
                    () -> {
                        if (plugin.getConfigManager().isBroadcastClanDisbanded()) {
                            plugin.getMessageManager().broadcastExcept("broadcast.clan-disbanded", player,
                                    MessageManager.of("clan", clan.getColoredName()));
                        }

                        plugin.getClanManager().disbandClan(clan);
                        plugin.getMessageManager().send(player, "clan.disbanded",
                                MessageManager.of("clan", clan.getColoredName()));
                        player.closeInventory();
                    },
                    () -> new ClanSettingsGUI(plugin, player, clan, adminView).open()
            ).open());
        } else if (member != null) {
            long cdSec = plugin.getConfigManager().getLeaveCooldownSeconds();
            String cdLine = cdSec > 0
                    ? "&7Danach gilt eine Abklingzeit von &e" + MessageManager.formatTime(cdSec) + "&7,"
                    : "&7Danach kannst du wieder einem";
            setItem(40, new ItemBuilder(Material.IRON_DOOR)
                    .name("&c&l➤ Clan verlassen")
                    .lore(
                            "&7Du verlässt den Clan &e" + clan.getName() + "&7.",
                            cdLine,
                            "&7bevor du einem Clan beitreten",
                            "&7oder einen erstellen kannst.",
                            "",
                            "&cKlicke zum Verlassen"
                    )
                    .build(), () -> new ConfirmGUI(plugin, player,
                    "Clan wirklich verlassen?",
                    () -> {
                        player.closeInventory();
                        player.performCommand("clan leave");
                    },
                    () -> new ClanSettingsGUI(plugin, player, clan, adminView).open()
            ).open());
        }

        // REIHE 5 (Slot 49): ZURÜCK / SCHLIESSEN (Zentriert)
        if (adminView) {
            addCloseButton(49);
        } else {
            addBackButton(49, () -> new ClanMainGUI(plugin, player, clan).open());
        }

        fillEmpty(Material.BLACK_STAINED_GLASS_PANE);
    }

    private static String formatJoinType(Clan.JoinType type) {
        return switch (type) {
            case OPEN -> "Offen";
            case APPLY -> "Bewerbung";
            case INVITE -> "Nur Einladung";
        };
    }
}
