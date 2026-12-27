package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.EconomyManager;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanMember;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class ClanInfoGUI extends AbstractGUI {

    private final Clan clan;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd.MM.yyyy HH:mm");

    public ClanInfoGUI(ZtoneSMP plugin, Player player, Clan clan) {
        super(plugin, player,
                plugin.getMessageManager().getRawWithPlaceholders("gui.info",
                        de.Z7534.ztonesmp.clansystem.managers.MessageManager.of("clan", clan.getColoredName())), 45);
        this.clan = clan;
    }

    @Override
    public void setup() {
        fillFancyBorder();

        int maxMembers = plugin.getConfigManager().getMaxMembers();

        ClanMember leader = clan.getMember(clan.getLeaderUuid());
        String leaderName = leader != null ? leader.getName() : "Unbekannt";

        EconomyManager eco = plugin.getEconomyManager();
        String formattedBalance = eco != null ? eco.format(clan.getBalance()) : (clan.getBalance() + " $");

        setItem(13, new ItemBuilder(de.Z7534.ztonesmp.clansystem.utils.ClanIcons.fromName(clan.getIcon()))
                .name("&6&l✧ " + clan.getName() + " &6&l✧")
                .lore(
                        "&7Suffix: &r" + (clan.getSuffix().isEmpty() ? "&8Keiner" : clan.getColoredSuffix()),
                        "",
                        "&7Anführer: &e★ " + leaderName,
                        "&7Clangeld: &e" + formattedBalance,
                        "&7Gegründet: &e" + dateFormat.format(new Date(clan.getCreatedAt())),
                        "",
                        "&7Beitritt: &e" + getJoinTypeName(clan.getJoinType())
                )
                .glow()
                .build());

        List<String> killsLore = new ArrayList<>();
        killsLore.add("&7Gesamte Clan-Kills: &c&l" + clan.getKills());
        killsLore.add("");
        killsLore.add("&8Kills bleiben auch bei");
        killsLore.add("&8Austritt eines Mitglieds erhalten.");

        setItem(20, new ItemBuilder(Material.NETHERITE_SWORD)
                .name("&c&l⚔ Clan-Kills")
                .lore(killsLore)
                .hideFlags()
                .glow()
                .build());

        List<String> memberLore = new ArrayList<>();
        memberLore.add("&7Anzahl: &e" + clan.getMemberCount() + "&8/&e" + maxMembers);
        memberLore.add("&7Online: &a" + clan.getOnlineMembers().size());
        memberLore.add("");
        memberLore.add("&7Top-Mitglieder:");

        List<ClanMember> sortedMembers = new ArrayList<>(clan.getMembers().values());
        sortedMembers.sort((a, b) -> {
            int aPriority = a.getRank() != null ? a.getRank().getPriority() : 0;
            int bPriority = b.getRank() != null ? b.getRank().getPriority() : 0;
            return Integer.compare(bPriority, aPriority);
        });

        int shown = 0;
        for (ClanMember member : sortedMembers) {
            if (shown >= 5) break;
            String rankName = member.getDisplayRankName();
            memberLore.add("&8- &e" + member.getName() + " &8(&7" + rankName + "&8)");
            shown++;
        }

        setItem(22, new ItemBuilder(Material.PAPER)
                .name("&e&l➤ Mitglieder")
                .lore(memberLore)
                .build());

        List<String> diplomacyLore = new ArrayList<>();
        diplomacyLore.add("&7Allianzen: &e" + clan.getAllies().size());
        diplomacyLore.add("&7Clan-PvP: " + (clan.isClanPvpEnabled() ? "&cAktiv" : "&aAus"));
        diplomacyLore.add("&7Allianz-PvP: " + (clan.isAllyPvpEnabled() ? "&eAktiv" : "&aAus"));

        if (!clan.getAllies().isEmpty()) {
            diplomacyLore.add("");
            diplomacyLore.add("&7Verbündete:");
            int allyCount = 0;
            for (int allyId : clan.getAllies()) {
                if (allyCount >= 3) {
                    diplomacyLore.add("&8... und mehr");
                    break;
                }
                Clan ally = plugin.getClanManager().getClan(allyId);
                if (ally != null) {
                    diplomacyLore.add("&8- &a" + ally.getName());
                    allyCount++;
                }
            }
        }

        setItem(24, new ItemBuilder(Material.GOLDEN_SWORD)
                .name("&e&l✦ Allianzen")
                .lore(diplomacyLore)
                .hideFlags()
                .build());

        Clan playerClan = plugin.getClanManager().getClanByPlayer(player);
        if (playerClan == null) {
            if (clan.getJoinType() == Clan.JoinType.OPEN) {
                setItem(31, new ItemBuilder(Material.LIME_DYE)
                        .name("&a&l✔ Clan beitreten")
                        .lore(
                                "&7Dieser Clan nimmt",
                                "&7offene Beitritte an.",
                                "",
                                "&a▶ &7Klicke zum Beitreten"
                        )
                        .glow()
                        .build(), () -> {
                    player.closeInventory();
                    player.performCommand("clan join " + clan.getName());
                });
            } else if (clan.getJoinType() == Clan.JoinType.APPLY) {
                setItem(31, new ItemBuilder(Material.YELLOW_DYE)
                        .name("&e&l✉ Bewerben")
                        .lore(
                                "&7Dieser Clan nimmt",
                                "&7Bewerbungen an.",
                                "",
                                "&a▶ &7Klicke zum Bewerben"
                        )
                        .glow()
                        .build(), () -> {
                    player.closeInventory();
                    player.performCommand("clan apply " + clan.getName());
                });
            } else {
                setItem(31, new ItemBuilder(Material.RED_DYE)
                        .name("&c&l✖ Nur auf Einladung")
                        .lore(
                                "&7Dieser Clan nimmt nur",
                                "&7Spieler auf Einladung an."
                        )
                        .build());
            }
        }

        addBackButton(40, () -> new ClanListGUI(plugin, player).open());

        fillEmpty(Material.BLACK_STAINED_GLASS_PANE);
    }

    private String getJoinTypeName(Clan.JoinType type) {
        return switch (type) {
            case OPEN -> "Offen";
            case APPLY -> "Bewerbung";
            case INVITE -> "Nur Einladung";
        };
    }
}
