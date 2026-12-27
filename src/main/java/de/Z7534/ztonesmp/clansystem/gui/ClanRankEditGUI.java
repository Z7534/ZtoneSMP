package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.ClanManager;
import de.Z7534.ztonesmp.clansystem.managers.MessageManager;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanMember;
import de.Z7534.ztonesmp.clansystem.models.ClanRank;
import de.Z7534.ztonesmp.clansystem.models.Permission;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public class ClanRankEditGUI extends AbstractGUI {

    private static final int MAX_RANK_PRIORITY = 999;

    private final Clan clan;
    private final ClanRank rank;
    private final boolean adminView;

    public ClanRankEditGUI(ZtoneSMP plugin, Player player, Clan clan, ClanRank rank) {
        this(plugin, player, clan, rank, false);
    }

    public ClanRankEditGUI(ZtoneSMP plugin, Player player, Clan clan, ClanRank rank, boolean adminView) {
        super(plugin, player,
                plugin.getMessageManager().getRawWithPlaceholders("gui.rank-edit",
                        MessageManager.of("rank", rank.getName())), 54);
        this.clan = clan;
        this.rank = rank;
        this.adminView = adminView;
    }

    private boolean canEditRank() {
        if (adminView || clan.isLeader(player.getUniqueId())) {
            return true;
        }
        ClanMember editor = clan.getMember(player.getUniqueId());
        if (editor == null || !editor.hasPermission(Permission.RANK_MANAGE)) {
            return false;
        }
        ClanRank editorRank = editor.getRank();
        return editorRank != null && editorRank.getPriority() > rank.getPriority();
    }

    private boolean canTogglePermission(Permission permission) {
        if (adminView || clan.isLeader(player.getUniqueId())) {
            return true;
        }
        if (permission == Permission.DISBAND) {
            return false;
        }
        ClanMember editor = clan.getMember(player.getUniqueId());
        return editor != null && editor.hasPermission(permission) && canEditRank();
    }

    @Override
    public void setup() {
        fillFancyBorder();

        boolean editable = canEditRank();

        setItem(4, new ItemBuilder(Material.NAME_TAG)
                .name("&6&l✦ " + rank.getName())
                .lore(
                        "&7Priorität: &e" + rank.getPriority(),
                        "",
                        editable ? "&a▶ &7Klicke, um den Namen zu ändern" : "&c✖ Keine Berechtigung für diesen Rang"
                )
                .glow()
                .build(), () -> {
            if (!canEditRank()) {
                plugin.getMessageManager().send(player, "rank.cannot-change-higher");
                return;
            }
            String oldName = rank.getName();
            plugin.getChatInputManager().request(player,
                    "Bitte gib den neuen Namen für den Rang '" + oldName + "' im Chat ein:",
                    input -> {
                        if (!canEditRank()) {
                            plugin.getMessageManager().send(player, "rank.cannot-change-higher");
                            return;
                        }
                        String newName = input.trim().replace(" ", "_");
                        if (newName.isEmpty() || newName.length() > 32 || newName.contains("&") || newName.contains("§")) {
                            plugin.getMessageManager().send(player, "clan.name-invalid");
                            new ClanRankEditGUI(plugin, player, clan, rank, adminView).open();
                            return;
                        }
                        ClanManager.RankRenameResult result =
                                plugin.getClanManager().renameRank(clan, rank, newName);
                        if (result == ClanManager.RankRenameResult.NAME_TAKEN) {
                            plugin.getMessageManager().send(player, "rank.name-taken",
                                    MessageManager.of("rank", newName));
                        } else {
                            if (plugin.getActivityLogManager() != null) {
                                plugin.getActivityLogManager().logRank(clan.getId(), player.getUniqueId(), player.getName(),
                                        "RANK_RENAME", "Rang umbenannt: '" + oldName + "' → '" + newName + "'");
                            }
                            plugin.getMessageManager().send(player, "rank.rank-renamed",
                                    MessageManager.of("rank", newName));
                        }
                        new ClanRankEditGUI(plugin, player, clan, rank, adminView).open();
                    });
        });

        int slot = 10;
        for (Permission perm : Permission.values()) {

            while (slot % 9 == 0 || slot % 9 == 8) {
                slot++;
            }
            if (slot >= 44) break;

            boolean hasPerm = rank.hasPermission(perm);
            Material material = hasPerm ? Material.LIME_DYE : Material.GRAY_DYE;

            final Permission permission = perm;
            setItem(slot, new ItemBuilder(material)
                    .name((hasPerm ? "&a" : "&c") + perm.getDisplayName())
                    .lore(
                            "&7Status: " + (hasPerm ? "&aAktiv" : "&cInaktiv"),
                            "",
                            canTogglePermission(permission) ? "&eKlicke zum Umschalten" : "&c✖ Gesperrt"
                    )
                    .build(), () -> {
                if (!canTogglePermission(permission)) {
                    plugin.getMessageManager().send(player, "general.no-permission");
                    return;
                }
                rank.togglePermission(permission);
                plugin.getDatabaseManager().updateRank(rank);
                if (plugin.getActivityLogManager() != null) {
                    boolean nowActive = rank.hasPermission(permission);
                    plugin.getActivityLogManager().logRank(clan.getId(), player.getUniqueId(), player.getName(),
                            "RANK_PERMISSION", "Rang '" + rank.getName() + "': Recht '" + permission.getDisplayName() + "' " + (nowActive ? "aktiviert" : "deaktiviert"));
                }
                refresh();
                player.updateInventory();
            });

            slot++;
        }

        setItem(47, new ItemBuilder(Material.ARROW)
                .name("&aPriorität erhöhen")
                .lore("&7Aktuelle Priorität: &e" + rank.getPriority())
                .build(), () -> {
            if (!canEditRank()) {
                plugin.getMessageManager().send(player, "rank.cannot-change-higher");
                return;
            }
            int maxAllowed = MAX_RANK_PRIORITY;
            if (!adminView && !clan.isLeader(player.getUniqueId())) {
                ClanMember editor = clan.getMember(player.getUniqueId());
                if (editor == null || editor.getRank() == null) return;
                maxAllowed = Math.max(0, editor.getRank().getPriority() - 1);
            }
            int nextPriority = Math.min(maxAllowed, rank.getPriority() + 10);
            if (nextPriority <= rank.getPriority()) {
                plugin.getMessageManager().send(player, "rank.cannot-set-higher");
                return;
            }
            int oldPriority = rank.getPriority();
            rank.setPriority(nextPriority);
            plugin.getDatabaseManager().updateRank(rank);
            if (plugin.getActivityLogManager() != null) {
                plugin.getActivityLogManager().logRank(clan.getId(), player.getUniqueId(), player.getName(),
                        "RANK_PRIORITY", "Rang '" + rank.getName() + "': Priorität " + oldPriority + " → " + nextPriority);
            }
            refresh();
            player.updateInventory();
        });

        setItem(51, new ItemBuilder(Material.ARROW)
                .name("&cPriorität verringern")
                .lore("&7Aktuelle Priorität: &e" + rank.getPriority())
                .build(), () -> {
            if (!canEditRank()) {
                plugin.getMessageManager().send(player, "rank.cannot-change-higher");
                return;
            }
            if (rank.getPriority() > 0) {
                int oldPriority = rank.getPriority();
                int nextPriority = Math.max(0, oldPriority - 10);
                rank.setPriority(nextPriority);
                plugin.getDatabaseManager().updateRank(rank);
                if (plugin.getActivityLogManager() != null) {
                    plugin.getActivityLogManager().logRank(clan.getId(), player.getUniqueId(), player.getName(),
                            "RANK_PRIORITY", "Rang '" + rank.getName() + "': Priorität " + oldPriority + " → " + nextPriority);
                }
                refresh();
                player.updateInventory();
            }
        });

        addBackButton(49, () -> new ClanRankGUI(plugin, player, clan, adminView).open());

        fillEmpty(Material.BLACK_STAINED_GLASS_PANE);
    }
}
