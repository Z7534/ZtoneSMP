package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.MessageManager;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanRank;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

public class ClanApplicationActionsGUI extends AbstractGUI {

    private final Clan clan;
    private final UUID applicantUuid;
    private final String applicantName;
    private final boolean adminView;

    public ClanApplicationActionsGUI(ZtoneSMP plugin, Player player, Clan clan, UUID applicantUuid, String applicantName) {
        this(plugin, player, clan, applicantUuid, applicantName, false);
    }

    public ClanApplicationActionsGUI(ZtoneSMP plugin, Player player, Clan clan, UUID applicantUuid, String applicantName, boolean adminView) {
        super(plugin, player, "&8&l✦ &e" + applicantName, 27);
        this.clan = clan;
        this.applicantUuid = applicantUuid;
        this.applicantName = applicantName;
        this.adminView = adminView;
    }

    @Override
    public void setup() {
        fillFancyBorder();

        OfflinePlayer applicant = Bukkit.getOfflinePlayer(applicantUuid);
        int maxMembers = plugin.getConfigManager().getMaxMembers();
        boolean canAccept = clan.getMemberCount() < maxMembers;

        setItem(4, new ItemBuilder(Material.PLAYER_HEAD)
                .skullOwner(applicantUuid)
                .name("&e" + applicantName)
                .lore("&7Status: " + (applicant.isOnline() ? "&aOnline" : "&cOffline"))
                .build());

        setItem(11, new ItemBuilder(canAccept ? Material.LIME_DYE : Material.GRAY_DYE)
                .name(canAccept ? "&a&l✔ Annehmen" : "&7&l✘ Annehmen")
                .lore(canAccept ? List.of(
                        "&a▶ &7Klicke zum Annehmen"
                ) : List.of(
                        "&cDer Clan ist voll!",
                        "&7(" + clan.getMemberCount() + "/" + maxMembers + " Mitglieder)"
                ))
                .build(), () -> {
            if (!canAccept) {
                return;
            }
            accept();
        });

        setItem(15, new ItemBuilder(Material.BARRIER)
                .name("&c&l✘ Ablehnen")
                .lore("&a▶ &7Klicke zum Ablehnen")
                .build(), this::decline);

        addBackButton(22, () -> new ClanApplicationsGUI(plugin, player, clan, adminView).open());

        fillEmpty(Material.BLACK_STAINED_GLASS_PANE);
    }

    private void accept() {
        Player applicantPlayer = Bukkit.getPlayer(applicantUuid);

        if (applicantPlayer == null) {
            plugin.getMessageManager().send(player, "general.player-not-found",
                    MessageManager.of("player", applicantName));
            new ClanApplicationsGUI(plugin, player, clan, adminView).open();
            return;
        }

        if (plugin.getClanManager().isInClan(applicantPlayer)) {
            clan.removeApplication(applicantUuid);
            plugin.getMessageManager().send(player, "clan.target-already-in-clan");
            new ClanApplicationsGUI(plugin, player, clan, adminView).open();
            return;
        }

        if (!applicantPlayer.hasPermission("clansystem.bypass.cooldown")) {
            long remaining = plugin.getClanManager().getLeaveCooldownRemainingSeconds(applicantPlayer.getUniqueId());
            if (remaining > 0L) {
                plugin.getMessageManager().send(player, "clan.target-join-cooldown",
                        MessageManager.of("player", applicantName, "time", MessageManager.formatTime(remaining)));
                new ClanApplicationsGUI(plugin, player, clan, adminView).open();
                return;
            }
        }

        int maxMembers = plugin.getConfigManager().getMaxMembers();
        if (clan.getMemberCount() >= maxMembers) {
            plugin.getMessageManager().send(player, "clan.clan-full",
                    MessageManager.of("count", String.valueOf(clan.getMemberCount()), "max", String.valueOf(maxMembers)));
            new ClanApplicationsGUI(plugin, player, clan, adminView).open();
            return;
        }

        clan.removeApplication(applicantUuid);

        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logMember(clan.getId(), player.getUniqueId(), player.getName(),
                    "APP_ACCEPT", player.getName() + " hat die Bewerbung von " + applicantName + " angenommen");
        }

        ClanRank lowestRank = clan.getLowestRank();
        plugin.getClanManager().addMember(clan, applicantPlayer, lowestRank);

        plugin.getMessageManager().send(applicantPlayer, "clan.application-accepted");

        clan.broadcastMessage(plugin.getMessageManager().get("clan.member-joined",
                MessageManager.of("player", applicantName)), applicantUuid);

        if (plugin.getConfigManager().isBroadcastMemberJoined()) {
            plugin.getMessageManager().broadcast("broadcast.member-joined",
                    MessageManager.of("player", applicantName, "clan", clan.getColoredName()));
        }

        new ClanApplicationsGUI(plugin, player, clan, adminView).open();
    }

    private void decline() {
        clan.removeApplication(applicantUuid);

        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logMember(clan.getId(), player.getUniqueId(), player.getName(),
                    "APP_DENY", player.getName() + " hat die Bewerbung von " + applicantName + " abgelehnt");
        }

        Player applicantPlayer = Bukkit.getPlayer(applicantUuid);
        if (applicantPlayer != null) {
            plugin.getMessageManager().send(applicantPlayer, "clan.application-denied");
        }

        plugin.getMessageManager().send(player, "clan.application-denied-confirm",
                MessageManager.of("player", applicantName));

        new ClanApplicationsGUI(plugin, player, clan, adminView).open();
    }
}
