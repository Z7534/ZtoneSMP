package de.Z7534.ztonesmp.clansystem.commands;



import de.Z7534.ztonesmp.ZtoneSMP;

import de.Z7534.ztonesmp.clansystem.gui.*;

import de.Z7534.ztonesmp.clansystem.managers.ClanManager;

import de.Z7534.ztonesmp.clansystem.managers.EconomyManager;


import de.Z7534.ztonesmp.clansystem.managers.MessageManager;

import de.Z7534.ztonesmp.clansystem.models.*;

import org.bukkit.Bukkit;

import org.bukkit.Location;

import org.bukkit.command.Command;

import org.bukkit.command.CommandExecutor;

import org.bukkit.command.CommandSender;

import org.bukkit.command.TabCompleter;

import org.bukkit.entity.Player;



import java.util.*;

import java.util.concurrent.ConcurrentHashMap;

import java.util.stream.Collectors;



public class ClanCommand implements CommandExecutor, TabCompleter {



    private static final String DEFAULT_HOME_NAME = "home";



    private final ZtoneSMP plugin;

    private final Map<UUID, Long> homeCooldowns = new ConcurrentHashMap<>();

    private final Map<UUID, Long> warpCooldowns = new ConcurrentHashMap<>();



    public ClanCommand(ZtoneSMP plugin) {

        this.plugin = plugin;

    }



    private boolean checkTeleportCooldown(Player player, Map<UUID, Long> cooldowns) {

        if (player.hasPermission("clansystem.bypass.cooldown")) {

            return true;

        }

        Long expiresAt = cooldowns.get(player.getUniqueId());

        if (expiresAt != null && expiresAt > System.currentTimeMillis()) {

            long remaining = (expiresAt - System.currentTimeMillis() + 999) / 1000;

            plugin.getMessageManager().send(player, "general.cooldown",

                    MessageManager.of("time", MessageManager.formatTime(remaining)));

            return false;

        }

        return true;

    }



    private void applyTeleportCooldown(Player player, Map<UUID, Long> cooldowns) {

        int seconds = plugin.getConfigManager().getTeleportCooldown();

        if (seconds > 0) {

            cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + seconds * 1000L);

        }

    }



    @Override

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!(sender instanceof Player player)) {

            plugin.getMessageManager().sendRaw(sender, "general.player-only");

            return true;

        }



        if (!player.hasPermission("clansystem.use")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return true;

        }



        if (args.length == 0) {



            Clan clan = plugin.getClanManager().getClanByPlayer(player);

            if (clan != null) {

                new ClanMainGUI(plugin, player, clan).open();

            } else {

                new NoClanGUI(plugin, player).open();

            }

            return true;

        }



        String subCommand = args[0].toLowerCase();

        Clan playerClan = plugin.getClanManager().getClanByPlayer(player);
        if (playerClan != null && playerClan.isInDebt()) {
            boolean allowed = false;
            if (subCommand.equals("deposit") || subCommand.equals("info")
                    || subCommand.equals("help") || subCommand.equals("list")
                    || subCommand.equals("top") || subCommand.equals("chat")
                    || subCommand.equals("ac")) {
                allowed = true;
            } else if (subCommand.equals("bank") && args.length >= 2) {
                String bankSub = args[1].toLowerCase();
                if (bankSub.equals("deposit") || bankSub.equals("info")
                        || bankSub.equals("top") || bankSub.equals("taxes")) {
                    allowed = true;
                }
            } else if (subCommand.equals("taxes")) {
                allowed = true;
            }
            if (!allowed) {
                String debtFormatted = String.format(java.util.Locale.GERMANY, "%,.2f", playerClan.getDebt());
                plugin.getMessageManager().send(player, "clan.debt-lock", MessageManager.of("debt", debtFormatted));
                return true;
            }
        }

        switch (subCommand) {

            case "create" -> handleCreate(player, args);

            case "disband" -> handleDisband(player);

            case "leave" -> handleLeave(player);

            case "kick" -> handleKick(player, args);

            case "invite" -> handleInvite(player, args);

            case "accept" -> handleAccept(player, args);

            case "deny" -> handleDeny(player, args);

            case "apply" -> handleApply(player, args);

            case "applyaccept" -> handleApplyDecision(player, args, true);

            case "applydeny" -> handleApplyDecision(player, args, false);

            case "join" -> handleJoin(player, args);

            case "sethome" -> handleSetHome(player, args);

            case "home" -> handleHome(player, args);

            case "delhome" -> handleDelHome(player, args);

            case "homes" -> handleHomes(player);

            case "setwarp" -> handleSetWarp(player, args);

            case "warp" -> handleWarp(player, args);

            case "delwarp" -> handleDelWarp(player, args);

            case "warps" -> handleWarps(player);

            case "chest" -> handleChest(player);

            case "quests", "quest", "aufgaben" -> handleQuests(player);

            case "log", "logs", "activity" -> handleLog(player);

            case "ping" -> handlePing(player, args);

            case "ally" -> handleAlly(player, args);

            case "rename" -> handleRename(player, args);


            case "rank" -> handleRank(player, args);

            case "settings" -> handleSettings(player);

            case "pvp" -> handleClanPvpToggle(player, args, false);

            case "allypvp" -> handleClanPvpToggle(player, args, true);

            case "list" -> handleList(player);

            case "top" -> handleTop(player, args.length >= 2 ? args[1] : null);

            case "deposit" -> {

                if (!plugin.getConfigManager().isClankasseEnabled()) {

                    plugin.getMessageManager().send(player, "bank.not-available");

                    return true;

                }

                handleDeposit(player, args);

            }

            case "withdraw" -> {

                if (!plugin.getConfigManager().isClankasseEnabled()) {

                    plugin.getMessageManager().send(player, "bank.not-available");

                    return true;

                }

                handleWithdraw(player, args);

            }

            case "bank" -> {

                if (!plugin.getConfigManager().isClankasseEnabled()) {

                    plugin.getMessageManager().send(player, "bank.not-available");

                    return true;

                }

                handleBank(player, args);

            }

            case "taxes" -> {
                Clan clan = plugin.getClanManager().getClanByPlayer(player);
                if (clan == null) {
                    plugin.getMessageManager().send(player, "clan.not-in-clan");
                    return true;
                }
                handleClanTaxesInfo(player, clan);
            }
            case "info" -> handleInfo(player, args);

            case "chat" -> handleChat(player, args);

            case "ac" -> handleAllyChat(player, args);

            case "suffix" -> handleSuffix(player, args);

            case "promote" -> handlePromote(player, args);

            case "transfer" -> handleTransfer(player, args);

            case "demote" -> handleDemote(player, args);

            default -> sendHelp(player);

        }



        return true;

    }



    private void handleRename(Player player, String[] args) {

        if (!player.hasPermission("clansystem.rename") && !player.hasPermission("clansystem.use")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (!clan.isLeader(player.getUniqueId()) && (member == null || !member.hasPermission(Permission.SETTINGS))) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (clan.isInDebt()) {
            plugin.getMessageManager().send(player, "clan.debt-lock", MessageManager.of("debt", String.format(java.util.Locale.GERMANY, "%,.2f", clan.getDebt())));
            return;
        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan rename <neuerName>"));

            return;

        }



        String newName = args[1];



        if (!plugin.getClanManager().isValidClanName(newName)) {

            if (newName.length() < plugin.getConfigManager().getClanNameMinLength()) {

                plugin.getMessageManager().send(player, "clan.name-too-short",

                        MessageManager.of("count", String.valueOf(plugin.getConfigManager().getClanNameMinLength())));

            } else if (newName.length() > plugin.getConfigManager().getClanNameMaxLength()) {

                plugin.getMessageManager().send(player, "clan.name-too-long",

                        MessageManager.of("count", String.valueOf(plugin.getConfigManager().getClanNameMaxLength())));

            } else {

                plugin.getMessageManager().send(player, "clan.name-invalid");

            }

            return;

        }



        if (plugin.getClanManager().clanExists(newName)) {

            plugin.getMessageManager().send(player, "clan.name-taken");

            return;

        }



        String oldName = clan.getName();

        if (plugin.getClanManager().renameClan(clan, newName)) {

            if (plugin.getActivityLogManager() != null) {
                plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                        "CLAN_RENAME", "Clan umbenannt: '" + oldName + "' → '" + newName + "'");
            }

            plugin.getMessageManager().send(player, "clan.renamed", MessageManager.of("old", oldName, "new", newName));

            clan.broadcastMessage(plugin.getMessageManager().get("clan.renamed-broadcast", MessageManager.of("player", player.getName(), "new", newName)));

        }

    }



    private void handleCreate(Player player, String[] args) {

        if (!player.hasPermission("clansystem.create")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan create <name>"));

            return;

        }



        if (plugin.getClanManager().isInClan(player)) {

            plugin.getMessageManager().send(player, "clan.already-in-clan");

            return;

        }



        if (!player.hasPermission("clansystem.bypass.cooldown")) {

            long remaining = plugin.getClanManager().getLeaveCooldownRemainingSeconds(player.getUniqueId());

            if (remaining > 0L) {

                plugin.getMessageManager().send(player, "clan.create-cooldown",

                        MessageManager.of("time", MessageManager.formatTime(remaining)));

                return;

            }

        }



        String name = args[1];



        if (!plugin.getClanManager().isValidClanName(name)) {

            if (name.length() < plugin.getConfigManager().getClanNameMinLength()) {

                plugin.getMessageManager().send(player, "clan.name-too-short",

                        MessageManager.of("count", String.valueOf(plugin.getConfigManager().getClanNameMinLength())));

            } else if (name.length() > plugin.getConfigManager().getClanNameMaxLength()) {

                plugin.getMessageManager().send(player, "clan.name-too-long",

                        MessageManager.of("count", String.valueOf(plugin.getConfigManager().getClanNameMaxLength())));

            } else {

                plugin.getMessageManager().send(player, "clan.name-invalid");

            }

            return;

        }



        if (plugin.getClanManager().clanExists(name)) {

            plugin.getMessageManager().send(player, "clan.name-taken");

            return;

        }



        Clan clan = plugin.getClanManager().createClan(name, player);

        if (clan != null) {

            plugin.getMessageManager().send(player, "clan.created",

                    MessageManager.of("clan", clan.getColoredName()));



            if (plugin.getConfigManager().isBroadcastClanCreated()) {

                plugin.getMessageManager().broadcastExcept("broadcast.clan-created", player,

                        MessageManager.of("clan", clan.getColoredName(), "player", player.getName()));

            }

        }

    }



    private void handleDisband(Player player) {

        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (!clan.isLeader(player.getUniqueId())) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        new ConfirmGUI(plugin, player, "Clan auflösen?",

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

                () -> player.closeInventory()

        ).open();

    }



    private void handleLeave(Player player) {

        if (!player.hasPermission("clansystem.leave")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (clan.isLeader(player.getUniqueId())) {

            plugin.getMessageManager().send(player, "clan.cannot-leave-leader");

            return;

        }



        String clanName = clan.getColoredName();

        plugin.getClanManager().removeMember(clan, player.getUniqueId());



        long appliedCooldownSec = plugin.getClanManager().applyLeaveCooldown(player.getUniqueId());



        plugin.getMessageManager().send(player, "clan.left",

                MessageManager.of("clan", clanName));

        if (appliedCooldownSec > 0L && !player.hasPermission("clansystem.bypass.cooldown")) {
            plugin.getMessageManager().send(player, "clan.leave-cooldown-applied",
                    MessageManager.of("time", MessageManager.formatTime(appliedCooldownSec)));
        }



        clan.broadcastMessage(plugin.getMessageManager().get("clan.member-left",

                MessageManager.of("player", player.getName())));



        if (plugin.getConfigManager().isBroadcastMemberLeft()) {

            plugin.getMessageManager().broadcast("broadcast.member-left",

                    MessageManager.of("player", player.getName(), "clan", clanName));

        }

    }



    private void handleKick(Player player, String[] args) {

        if (!player.hasPermission("clansystem.kick")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan kick <spieler>"));

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        ClanMember kicker = clan.getMember(player.getUniqueId());
        boolean isLeader = clan.isLeader(player.getUniqueId()) || (kicker != null && kicker.isLeader());

        if (!isLeader && (kicker == null || !kicker.hasPermission(Permission.KICK))) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        String targetName = args[1];

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            target = Bukkit.getPlayer(targetName);
        }

        UUID targetUuid = null;
        if (target != null) {
            targetUuid = target.getUniqueId();
        } else {
            for (ClanMember m : clan.getMembers().values()) {
                if (m.getName() != null && m.getName().equalsIgnoreCase(targetName)) {
                    targetUuid = m.getUuid();
                    break;
                }
            }
            if (targetUuid == null) {
                org.bukkit.OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(targetName);
                if (cached != null) {
                    targetUuid = cached.getUniqueId();
                }
            }
        }



        ClanMember targetMember = targetUuid != null ? clan.getMember(targetUuid) : null;

        if (targetMember == null) {

            plugin.getMessageManager().send(player, "clan.target-not-in-your-clan",

                    MessageManager.of("player", targetName));

            return;

        }



        if (targetUuid.equals(player.getUniqueId())) {

            plugin.getMessageManager().send(player, "clan.cannot-kick-self");

            return;

        }

        if (clan.isLeader(targetUuid) || targetMember.isLeader()) {

            plugin.getMessageManager().send(player, "clan.cannot-kick-leader");

            return;

        }

        if (!isLeader && targetMember.getRank() != null && kicker.getRank() != null) {

            if (targetMember.getRank().isHigherOrEqual(kicker.getRank())) {

                plugin.getMessageManager().send(player, "clan.cannot-kick-higher");

                return;

            }

        }



        plugin.getClanManager().removeMember(clan, targetUuid, false);

        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logMember(clan.getId(), player.getUniqueId(), player.getName(),
                    "MEMBER_KICK", player.getName() + " hat " + targetMember.getName() + " aus dem Clan gekickt");
        }



        plugin.getMessageManager().send(player, "clan.kicked-by",

                MessageManager.of("player", targetMember.getName(), "target", player.getName()));



        if (target != null) {

            plugin.getMessageManager().send(target, "clan.kicked",

                    MessageManager.of("clan", clan.getColoredName()));

        }



        if (plugin.getConfigManager().isBroadcastMemberKicked()) {

            plugin.getMessageManager().broadcast("broadcast.member-kicked",

                    MessageManager.of("player", targetMember.getName(), "clan", clan.getColoredName()));

        } else {

            clan.broadcastMessage(plugin.getMessageManager().get("broadcast.member-kicked",

                    MessageManager.of("player", targetMember.getName(), "clan", clan.getColoredName())),

                    player.getUniqueId());

        }

    }



    private void handleInvite(Player player, String[] args) {

        if (!player.hasPermission("clansystem.invite")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan invite <spieler>"));

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null || !member.hasPermission(Permission.INVITE)) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Player target = Bukkit.getPlayer(args[1]);

        if (target == null) {

            plugin.getMessageManager().send(player, "general.player-not-found",

                    MessageManager.of("player", args[1]));

            return;

        }



        if (plugin.getClanManager().isInClan(target)) {

            plugin.getMessageManager().send(player, "clan.target-already-in-clan");

            return;

        }

        if (!target.hasPermission("clansystem.bypass.cooldown")) {
            long remaining = plugin.getClanManager().getLeaveCooldownRemainingSeconds(target.getUniqueId());
            if (remaining > 0L) {
                plugin.getMessageManager().send(player, "clan.target-join-cooldown",
                        MessageManager.of("player", target.getName(), "time", MessageManager.formatTime(remaining)));
                return;
            }
        }



        if (clan.hasInvite(target.getUniqueId())) {

            plugin.getMessageManager().send(player, "clan.already-invited");

            return;

        }



        clan.addInvite(target.getUniqueId());

        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logMember(clan.getId(), player.getUniqueId(), player.getName(),
                    "MEMBER_INVITE", player.getName() + " hat " + target.getName() + " in den Clan eingeladen");
        }

        plugin.getMessageManager().send(player, "clan.invited",

                MessageManager.of("player", target.getName()));



        plugin.getMessageManager().send(target, "clan.invite-received",

                MessageManager.of("player", player.getName(), "clan", clan.getColoredName()));

        plugin.getMessageManager().sendClickableDecision(target,

                "/clan accept " + clan.getName(),

                "/clan deny " + clan.getName());

    }



    private void handleAccept(Player player, String[] args) {

        if (plugin.getClanManager().isInClan(player)) {

            plugin.getMessageManager().send(player, "clan.already-in-clan");

            return;

        }

        if (!player.hasPermission("clansystem.bypass.cooldown")) {
            long remaining = plugin.getClanManager().getLeaveCooldownRemainingSeconds(player.getUniqueId());
            if (remaining > 0L) {
                plugin.getMessageManager().send(player, "clan.join-cooldown",
                        MessageManager.of("time", MessageManager.formatTime(remaining)));
                return;
            }
        }



        Clan invitingClan = null;

        if (args.length >= 2) {

            Clan named = plugin.getClanManager().getClan(args[1]);

            if (named != null && named.hasInvite(player.getUniqueId())) {

                invitingClan = named;

            }

        }

        if (invitingClan == null) {

            for (Clan clan : plugin.getClanManager().getAllClans()) {

                if (clan.hasInvite(player.getUniqueId())) {

                    invitingClan = clan;

                    break;

                }

            }

        }



        if (invitingClan == null) {

            plugin.getMessageManager().send(player, "clan.no-pending-invite");

            return;

        }




        int maxMembers = plugin.getConfigManager().getMaxMembers();

        if (invitingClan.getMemberCount() >= maxMembers) {

            plugin.getMessageManager().send(player, "clan.clan-full",

                    MessageManager.of("count", String.valueOf(invitingClan.getMemberCount()),

                            "max", String.valueOf(maxMembers)));

            return;

        }



        invitingClan.removeInvite(player.getUniqueId());

        ClanRank lowestRank = invitingClan.getLowestRank();

        plugin.getClanManager().addMember(invitingClan, player, lowestRank);



        plugin.getMessageManager().send(player, "clan.joined",

                MessageManager.of("clan", invitingClan.getColoredName()));



        invitingClan.broadcastMessage(plugin.getMessageManager().get("clan.member-joined",

                MessageManager.of("player", player.getName())), player.getUniqueId());



        if (plugin.getConfigManager().isBroadcastMemberJoined()) {

            plugin.getMessageManager().broadcast("broadcast.member-joined",

                    MessageManager.of("player", player.getName(), "clan", invitingClan.getColoredName()));

        }

    }

    private void handleDeny(Player player, String[] args) {
        Clan invitingClan = null;
        if (args.length >= 2) {
            Clan named = plugin.getClanManager().getClan(args[1]);
            if (named != null && named.hasInvite(player.getUniqueId())) {
                invitingClan = named;
            }
        }
        if (invitingClan == null) {
            for (Clan clan : plugin.getClanManager().getAllClans()) {
                if (clan.hasInvite(player.getUniqueId())) {
                    invitingClan = clan;
                    break;
                }
            }
        }
        if (invitingClan == null) {
            plugin.getMessageManager().send(player, "clan.no-pending-invite");
            return;
        }
        invitingClan.removeInvite(player.getUniqueId());
        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logMember(invitingClan.getId(), player.getUniqueId(), player.getName(),
                    "INVITE_DENY", player.getName() + " hat die Clan-Einladung abgelehnt");
        }
        player.sendMessage(de.Z7534.ztonesmp.clansystem.utils.ColorUtils.colorize(
                plugin.getMessageManager().getPrefix()
                + de.Z7534.ztonesmp.util.SmallCapsUtil.toSmallCaps("&7Du hast die Einladung von &e" + invitingClan.getColoredName() + " &7abgelehnt.")));
        invitingClan.broadcastMessage(plugin.getMessageManager().getPrefix()
                + de.Z7534.ztonesmp.util.SmallCapsUtil.toSmallCaps("&c" + player.getName() + " &7hat die Clan-Einladung abgelehnt."));
    }

    private void handleApplyDecision(Player player, String[] args, boolean accept) {
        Clan clan = plugin.getClanManager().getClanByPlayer(player);
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan.not-in-clan");
            return;
        }
        ClanMember member = clan.getMember(player.getUniqueId());
        if (member == null || (!clan.isLeader(player.getUniqueId()) && !member.hasPermission(Permission.INVITE))) {
            plugin.getMessageManager().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "general.invalid-usage",
                    MessageManager.of("usage", "/clan " + (accept ? "applyaccept" : "applydeny") + " <spieler>"));
            return;
        }
        UUID targetUuid = null;
        Player exact = Bukkit.getPlayerExact(args[1]);
        if (exact != null && clan.hasApplication(exact.getUniqueId())) {
            targetUuid = exact.getUniqueId();
        } else {
            for (UUID pendingUuid : clan.getPendingApplications().keySet()) {
                org.bukkit.OfflinePlayer op = Bukkit.getOfflinePlayer(pendingUuid);
                if (op.getName() != null && op.getName().equalsIgnoreCase(args[1])) {
                    targetUuid = pendingUuid;
                    break;
                }
            }
        }
        if (targetUuid == null || !clan.hasApplication(targetUuid)) {
            plugin.getMessageManager().send(player, "clan.no-applications");
            return;
        }
        Player onlineTarget = Bukkit.getPlayer(targetUuid);

        if (!accept) {
            clan.removeApplication(targetUuid);
            if (plugin.getActivityLogManager() != null) {
                String targetDisplay = onlineTarget != null ? onlineTarget.getName() : args[1];
                plugin.getActivityLogManager().logMember(clan.getId(), player.getUniqueId(), player.getName(),
                        "APP_DENY", player.getName() + " hat die Bewerbung von " + targetDisplay + " abgelehnt");
            }
            plugin.getMessageManager().send(player, "clan.application-denied-confirm",
                    MessageManager.of("player", args[1]));
            if (onlineTarget != null) {
                plugin.getMessageManager().send(onlineTarget, "clan.application-denied");
            }
            return;
        }

        if (onlineTarget == null) {
            plugin.getMessageManager().send(player, "general.player-not-found", MessageManager.of("player", args[1]));
            return;
        }
        if (plugin.getClanManager().isInClan(onlineTarget)) {
            clan.removeApplication(targetUuid);
            plugin.getMessageManager().send(player, "clan.target-already-in-clan");
            return;
        }
        if (!onlineTarget.hasPermission("clansystem.bypass.cooldown")) {
            long remaining = plugin.getClanManager().getLeaveCooldownRemainingSeconds(onlineTarget.getUniqueId());
            if (remaining > 0L) {
                plugin.getMessageManager().send(player, "clan.target-join-cooldown",
                        MessageManager.of("player", onlineTarget.getName(), "time", MessageManager.formatTime(remaining)));
                return;
            }
        }
        int maxMembers = plugin.getConfigManager().getMaxMembers();
        if (clan.getMemberCount() >= maxMembers) {
            plugin.getMessageManager().send(player, "clan.clan-full",
                    MessageManager.of("count", String.valueOf(clan.getMemberCount()), "max", String.valueOf(maxMembers)));
            return;
        }
        clan.removeApplication(targetUuid);
        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logMember(clan.getId(), player.getUniqueId(), player.getName(),
                    "APP_ACCEPT", player.getName() + " hat die Bewerbung von " + onlineTarget.getName() + " angenommen");
        }
        ClanRank lowestRank = clan.getLowestRank();
        plugin.getClanManager().addMember(clan, onlineTarget, lowestRank);
        plugin.getMessageManager().send(onlineTarget, "clan.application-accepted");
        clan.broadcastMessage(plugin.getMessageManager().get("clan.member-joined",
                MessageManager.of("player", onlineTarget.getName())), onlineTarget.getUniqueId());
        if (plugin.getConfigManager().isBroadcastMemberJoined()) {
            plugin.getMessageManager().broadcast("broadcast.member-joined",
                    MessageManager.of("player", onlineTarget.getName(), "clan", clan.getColoredName()));
        }
    }



    private void handleApply(Player player, String[] args) {

        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan apply <clanname>"));

            return;

        }



        if (plugin.getClanManager().isInClan(player)) {

            plugin.getMessageManager().send(player, "clan.already-in-clan");

            return;

        }

        if (!player.hasPermission("clansystem.bypass.cooldown")) {
            long remaining = plugin.getClanManager().getLeaveCooldownRemainingSeconds(player.getUniqueId());
            if (remaining > 0L) {
                plugin.getMessageManager().send(player, "clan.join-cooldown",
                        MessageManager.of("time", MessageManager.formatTime(remaining)));
                return;
            }
        }



        Clan clan = plugin.getClanManager().getClan(args[1]);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-found",

                    MessageManager.of("clan", args[1]));

            return;

        }



        if (clan.getJoinType() != Clan.JoinType.APPLY) {

            plugin.getMessageManager().send(player, "clan.not-open");

            return;

        }



        if (clan.hasApplication(player.getUniqueId())) {

            plugin.getMessageManager().send(player, "clan.already-applied");

            return;

        }



        clan.addApplication(player.getUniqueId());

        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logMember(clan.getId(), player.getUniqueId(), player.getName(),
                    "APP_SUBMIT", player.getName() + " hat sich für den Clan beworben");
        }

        plugin.getMessageManager().send(player, "clan.applied",

                MessageManager.of("clan", clan.getColoredName()));



        for (ClanMember member : clan.getOnlineMembers()) {

            if (member.hasPermission(Permission.INVITE)) {

                Player memberPlayer = member.getPlayer();

                if (memberPlayer != null) {

                    plugin.getMessageManager().send(memberPlayer, "clan.application-received",

                            MessageManager.of("player", player.getName()));

                    plugin.getMessageManager().sendClickableDecision(memberPlayer,

                            "/clan applyaccept " + player.getName(),

                            "/clan applydeny " + player.getName());

                }

            }

        }

    }



    private void handleJoin(Player player, String[] args) {

        if (!player.hasPermission("clansystem.join")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan join <clanname>"));

            return;

        }



        if (plugin.getClanManager().isInClan(player)) {

            plugin.getMessageManager().send(player, "clan.already-in-clan");

            return;

        }

        if (!player.hasPermission("clansystem.bypass.cooldown")) {
            long remaining = plugin.getClanManager().getLeaveCooldownRemainingSeconds(player.getUniqueId());
            if (remaining > 0L) {
                plugin.getMessageManager().send(player, "clan.join-cooldown",
                        MessageManager.of("time", MessageManager.formatTime(remaining)));
                return;
            }
        }



        Clan clan = plugin.getClanManager().getClan(args[1]);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-found",

                    MessageManager.of("clan", args[1]));

            return;

        }



        if (clan.getJoinType() != Clan.JoinType.OPEN) {

            plugin.getMessageManager().send(player, "clan.not-open");

            return;

        }




        int maxMembers = plugin.getConfigManager().getMaxMembers();

        if (clan.getMemberCount() >= maxMembers) {

            plugin.getMessageManager().send(player, "clan.clan-full",

                    MessageManager.of("count", String.valueOf(clan.getMemberCount()),

                            "max", String.valueOf(maxMembers)));

            return;

        }



        ClanRank lowestRank = clan.getLowestRank();

        plugin.getClanManager().addMember(clan, player, lowestRank);



        plugin.getMessageManager().send(player, "clan.joined",

                MessageManager.of("clan", clan.getColoredName()));



        clan.broadcastMessage(plugin.getMessageManager().get("clan.member-joined",

                MessageManager.of("player", player.getName())), player.getUniqueId());



        if (plugin.getConfigManager().isBroadcastMemberJoined()) {

            plugin.getMessageManager().broadcast("broadcast.member-joined",

                    MessageManager.of("player", player.getName(), "clan", clan.getColoredName()));

        }

    }



    /**

     * Es gibt pro Clan immer nur genau ein Home (siehe ConfigManager#getMaxHomes).

     * Ein eigener Name ist daher unnötig - diese Methode liefert das einzige

     * vorhandene Home des Clans, falls eines gesetzt ist.

     */

    private ClanHome getPrimaryHome(Clan clan) {

        return clan.getHomes().values().stream().findFirst().orElse(null);

    }



    private void handleSetHome(Player player, String[] args) {

        if (!player.hasPermission("clansystem.home")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (clan.isInDebt()) {
            plugin.getMessageManager().send(player, "clan.debt-lock", MessageManager.of("debt", String.format(java.util.Locale.GERMANY, "%,.2f", clan.getDebt())));
            return;
        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null || !member.hasPermission(Permission.SET_HOME)) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        // Da es nur ein Home pro Clan gibt, wird ein bereits vorhandenes Home

        // einfach an die neue Position verschoben, statt nach einem Namen zu fragen.

        ClanHome existing = getPrimaryHome(clan);

        String homeName = existing != null ? existing.getName() : DEFAULT_HOME_NAME;



        ClanHome home = new ClanHome(clan.getId(), homeName, player.getLocation());

        if (existing != null) {

            home.setId(existing.getId());

        }



        clan.addHome(home);

        if (plugin.getActivityLogManager() != null) {
            Location loc = player.getLocation();
            plugin.getActivityLogManager().logLocation(clan.getId(), player.getUniqueId(), player.getName(),
                    "HOME_SET", "Clan-Home '" + homeName + "' gesetzt ("
                            + (loc.getWorld() != null ? loc.getWorld().getName() : "?") + " "
                            + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + ")");
        }

        plugin.getMessageManager().send(player, "home.set",

                MessageManager.of("name", homeName));



        plugin.getDatabaseManager().saveHome(home).thenAccept(id -> home.setId(id));

    }



    private void handleHome(Player player, String[] args) {

        if (!player.hasPermission("clansystem.home")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (clan.isInDebt()) {
            plugin.getMessageManager().send(player, "clan.debt-lock", MessageManager.of("debt", String.format(java.util.Locale.GERMANY, "%,.2f", clan.getDebt())));
            return;
        }



        ClanHome home = getPrimaryHome(clan);



        if (home == null) {

            plugin.getMessageManager().send(player, "home.not-found",

                    MessageManager.of("name", DEFAULT_HOME_NAME));

            return;

        }



        String homeName = home.getName();

        Location location = home.getLocation();

        if (location == null) {

            plugin.getMessageManager().send(player, "home.not-found",

                    MessageManager.of("name", homeName));

            return;

        }



        if (!checkTeleportCooldown(player, homeCooldowns)) {

            return;

        }



        int warmup = plugin.getConfigManager().getTeleportWarmup();

        boolean bypassWarmup = player.hasPermission("clansystem.bypass.warmup");

        boolean cancelOnMove = plugin.getConfigManager().isCancelOnMove() && !bypassWarmup;



        if (warmup > 0 && !bypassWarmup) {

            plugin.getMessageManager().send(player, "home.warmup",

                    MessageManager.of("time", String.valueOf(warmup)));

        }



        plugin.getTeleportManager().startWarmup(player, bypassWarmup ? 0 : warmup, cancelOnMove,

                () -> {

                    player.teleportAsync(location).thenAccept(success -> { if (Boolean.TRUE.equals(success)) { applyTeleportCooldown(player, homeCooldowns); plugin.getMessageManager().send(player, "home.teleported", MessageManager.of("name", homeName)); } });

                },

                () -> plugin.getMessageManager().send(player, "home.warmup-cancelled")

        );

    }



    private void handleDelHome(Player player, String[] args) {

        if (!player.hasPermission("clansystem.home")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (clan.isInDebt()) {
            plugin.getMessageManager().send(player, "clan.debt-lock", MessageManager.of("debt", String.format(java.util.Locale.GERMANY, "%,.2f", clan.getDebt())));
            return;
        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null || !member.hasPermission(Permission.DEL_HOME)) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        ClanHome home = getPrimaryHome(clan);



        if (home == null) {

            plugin.getMessageManager().send(player, "home.not-found",

                    MessageManager.of("name", DEFAULT_HOME_NAME));

            return;

        }



        String homeName = home.getName();

        clan.removeHome(homeName);

        plugin.getDatabaseManager().deleteHome(clan.getId(), homeName);

        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logLocation(clan.getId(), player.getUniqueId(), player.getName(),
                    "HOME_DELETE", "Clan-Home '" + homeName + "' gelöscht");
        }



        plugin.getMessageManager().send(player, "home.deleted",

                MessageManager.of("name", homeName));

    }



    private void handleHomes(Player player) {

        if (!player.hasPermission("clansystem.home")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (clan.isInDebt()) {
            plugin.getMessageManager().send(player, "clan.debt-lock", MessageManager.of("debt", String.format(java.util.Locale.GERMANY, "%,.2f", clan.getDebt())));
            return;
        }



        new ClanMainGUI(plugin, player, clan).open();

    }



    private void handleSetWarp(Player player, String[] args) {

        if (!player.hasPermission("clansystem.warp")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan setwarp <name>"));

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (clan.isInDebt()) {
            plugin.getMessageManager().send(player, "clan.debt-lock", MessageManager.of("debt", String.format(java.util.Locale.GERMANY, "%,.2f", clan.getDebt())));
            return;
        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null || !member.hasPermission(Permission.SET_WARP)) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        String warpName = args[1].toLowerCase();


        int maxWarps = plugin.getConfigManager().getMaxWarps();



        if (clan.getWarp(warpName) == null && clan.getWarpCount() >= maxWarps) {

            plugin.getMessageManager().send(player, "warp.limit-reached",

                    MessageManager.of("count", String.valueOf(clan.getWarpCount()),

                            "max", String.valueOf(maxWarps)));

            return;

        }



        ClanWarp warp = new ClanWarp(clan.getId(), warpName, player.getLocation(), false);



        clan.addWarp(warp);

        if (plugin.getActivityLogManager() != null) {
            Location loc = player.getLocation();
            plugin.getActivityLogManager().logLocation(clan.getId(), player.getUniqueId(), player.getName(),
                    "WARP_SET", "Clan-Warp '" + warpName + "' gesetzt ("
                            + (loc.getWorld() != null ? loc.getWorld().getName() : "?") + " "
                            + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + ")");
        }

        plugin.getMessageManager().send(player, "warp.set",

                MessageManager.of("name", warpName));



        plugin.getDatabaseManager().saveWarp(warp).thenAccept(id -> warp.setId(id));

    }



    private void handleWarp(Player player, String[] args) {

        if (!player.hasPermission("clansystem.warp")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan warp <name>"));

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (clan.isInDebt()) {
            plugin.getMessageManager().send(player, "clan.debt-lock", MessageManager.of("debt", String.format(java.util.Locale.GERMANY, "%,.2f", clan.getDebt())));
            return;
        }



        String warpName = args[1].toLowerCase();

        ClanWarp warp = clan.getWarp(warpName);



        if (warp == null) {

            for (int allyId : clan.getAllies()) {

                Clan ally = plugin.getClanManager().getClan(allyId);

                if (ally != null) {

                    ClanWarp allyWarp = ally.getWarp(warpName);

                    if (allyWarp != null && allyWarp.isVisibleToAllies()) {

                        warp = allyWarp;

                        break;

                    }

                }

            }

        }



        if (warp == null) {

            plugin.getMessageManager().send(player, "warp.not-found",

                    MessageManager.of("name", warpName));

            return;

        }



        Location location = warp.getLocation();

        if (location == null) {

            plugin.getMessageManager().send(player, "warp.not-found",

                    MessageManager.of("name", warpName));

            return;

        }



        if (!checkTeleportCooldown(player, warpCooldowns)) {

            return;

        }



        int warmup = plugin.getConfigManager().getTeleportWarmup();

        final ClanWarp finalWarp = warp;

        boolean bypassWarmup = player.hasPermission("clansystem.bypass.warmup");

        boolean cancelOnMove = plugin.getConfigManager().isCancelOnMove() && !bypassWarmup;



        if (warmup > 0 && !bypassWarmup) {

            plugin.getMessageManager().send(player, "home.warmup",

                    MessageManager.of("time", String.valueOf(warmup)));

        }



        plugin.getTeleportManager().startWarmup(player, bypassWarmup ? 0 : warmup, cancelOnMove,

                () -> {

                    Location targetLoc = finalWarp.getLocation(); if (targetLoc != null) { player.teleportAsync(targetLoc).thenAccept(success -> { if (Boolean.TRUE.equals(success)) { applyTeleportCooldown(player, warpCooldowns); plugin.getMessageManager().send(player, "warp.teleported", MessageManager.of("name", warpName)); } }); }

                },

                () -> plugin.getMessageManager().send(player, "home.warmup-cancelled")

        );

    }



    private void handleDelWarp(Player player, String[] args) {

        if (!player.hasPermission("clansystem.warp")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan delwarp <name>"));

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (clan.isInDebt()) {
            plugin.getMessageManager().send(player, "clan.debt-lock", MessageManager.of("debt", String.format(java.util.Locale.GERMANY, "%,.2f", clan.getDebt())));
            return;
        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null || !member.hasPermission(Permission.DEL_WARP)) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        String warpName = args[1].toLowerCase();

        ClanWarp warp = clan.getWarp(warpName);



        if (warp == null) {

            plugin.getMessageManager().send(player, "warp.not-found",

                    MessageManager.of("name", warpName));

            return;

        }



        clan.removeWarp(warpName);

        plugin.getDatabaseManager().deleteWarp(clan.getId(), warpName);

        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logLocation(clan.getId(), player.getUniqueId(), player.getName(),
                    "WARP_DELETE", "Clan-Warp '" + warpName + "' gelöscht");
        }



        plugin.getMessageManager().send(player, "warp.deleted",

                MessageManager.of("name", warpName));

    }



    private void handleWarps(Player player) {

        if (!player.hasPermission("clansystem.warp")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (clan.isInDebt()) {
            plugin.getMessageManager().send(player, "clan.debt-lock", MessageManager.of("debt", String.format(java.util.Locale.GERMANY, "%,.2f", clan.getDebt())));
            return;
        }



        new ClanWarpsGUI(plugin, player, clan).open();

    }



    private void handleChest(Player player) {

        if (!player.hasPermission("clansystem.chest")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (clan.isInDebt()) {
            plugin.getMessageManager().send(player, "clan.debt-lock", MessageManager.of("debt", String.format(java.util.Locale.GERMANY, "%,.2f", clan.getDebt())));
            return;
        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null || !member.hasPermission(Permission.CHEST_ACCESS)) {

            plugin.getMessageManager().send(player, "chest.no-access");

            return;

        }



        new ClanChestGUI(plugin, player, clan).open();

    }



    private void handleAlly(Player player, String[] args) {

        if (!player.hasPermission("clansystem.ally")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan ally <invite|accept|deny|remove> <clanname>"));

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null || !member.hasPermission(Permission.ALLY_MANAGE)) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        String subCommand = args[1].toLowerCase();



        switch (subCommand) {

            case "invite" -> {

                if (args.length < 3) {

                    plugin.getMessageManager().send(player, "general.invalid-usage",

                            MessageManager.of("usage", "/clan ally invite <clanname>"));

                    return;

                }



                Clan targetClan = plugin.getClanManager().getClan(args[2]);

                if (targetClan == null) {

                    plugin.getMessageManager().send(player, "clan.not-found",

                            MessageManager.of("clan", args[2]));

                    return;

                }



                if (targetClan.getId() == clan.getId()) {

                    plugin.getMessageManager().send(player, "alliance.cannot-ally-self");

                    return;

                }



                if (clan.isAlliedWith(targetClan.getId())) {

                    plugin.getMessageManager().send(player, "alliance.already-allied");

                    return;

                }



                plugin.getAllianceManager().sendAllianceRequest(clan, targetClan);

                if (plugin.getActivityLogManager() != null) {
                    plugin.getActivityLogManager().logDiplomacy(clan.getId(), player.getUniqueId(), player.getName(),
                            "ALLY_INVITE", "Allianz-Anfrage an '" + targetClan.getName() + "' gesendet");
                }

                plugin.getMessageManager().send(player, "alliance.invite-sent",

                        MessageManager.of("ally", targetClan.getColoredName()));



                for (ClanMember targetMember : targetClan.getOnlineMembers()) {

                    if (targetMember.hasPermission(Permission.ALLY_MANAGE)) {

                        Player targetPlayer = targetMember.getPlayer();

                        if (targetPlayer != null) {

                            plugin.getMessageManager().send(targetPlayer, "alliance.invite-received",

                                    MessageManager.of("clan", clan.getColoredName()));

                            plugin.getMessageManager().sendClickableDecision(targetPlayer,

                                    "/clan ally accept " + clan.getName(),

                                    "/clan ally deny " + clan.getName());

                        }

                    }

                }

            }

            case "accept" -> {

                if (args.length < 3) {

                    plugin.getMessageManager().send(player, "general.invalid-usage",

                            MessageManager.of("usage", "/clan ally accept <clanname>"));

                    return;

                }



                Clan senderClan = plugin.getClanManager().getClan(args[2]);

                if (senderClan == null) {

                    plugin.getMessageManager().send(player, "clan.not-found",

                            MessageManager.of("clan", args[2]));

                    return;

                }



                if (!plugin.getAllianceManager().hasPendingRequest(senderClan, clan)) {

                    plugin.getMessageManager().send(player, "alliance.no-pending");

                    return;

                }



                plugin.getAllianceManager().formAlliance(senderClan, clan, player.getUniqueId(), player.getName());

                plugin.getMessageManager().send(player, "alliance.formed",

                        MessageManager.of("ally", senderClan.getColoredName()));

            }

            case "deny" -> {

                if (args.length < 3) {

                    plugin.getMessageManager().send(player, "general.invalid-usage",

                            MessageManager.of("usage", "/clan ally deny <clanname>"));

                    return;

                }

                Clan senderClan = plugin.getClanManager().getClan(args[2]);

                if (senderClan == null) {

                    plugin.getMessageManager().send(player, "clan.not-found",

                            MessageManager.of("clan", args[2]));

                    return;

                }

                if (!plugin.getAllianceManager().hasPendingRequest(senderClan, clan)) {

                    plugin.getMessageManager().send(player, "alliance.no-pending");

                    return;

                }

                plugin.getAllianceManager().removePendingRequest(senderClan, clan);

                if (plugin.getActivityLogManager() != null) {
                    plugin.getActivityLogManager().logDiplomacy(clan.getId(), player.getUniqueId(), player.getName(),
                            "ALLY_DENY", "Allianz-Anfrage von '" + senderClan.getName() + "' abgelehnt");
                }

                player.sendMessage(de.Z7534.ztonesmp.clansystem.utils.ColorUtils.colorize(
                        plugin.getMessageManager().getPrefix()
                        + de.Z7534.ztonesmp.util.SmallCapsUtil.toSmallCaps("&7Ihr habt die Allianz-Anfrage von &e" + senderClan.getColoredName() + " &7abgelehnt.")));

                senderClan.broadcastMessage(plugin.getMessageManager().getPrefix()
                        + de.Z7534.ztonesmp.util.SmallCapsUtil.toSmallCaps("&cDer Clan &e" + clan.getColoredName() + " &chat eure Allianz-Anfrage abgelehnt."));

            }

            case "remove" -> {

                if (args.length < 3) {

                    plugin.getMessageManager().send(player, "general.invalid-usage",

                            MessageManager.of("usage", "/clan ally remove <clanname>"));

                    return;

                }



                Clan allyClan = plugin.getClanManager().getClan(args[2]);

                if (allyClan == null) {

                    plugin.getMessageManager().send(player, "clan.not-found",

                            MessageManager.of("clan", args[2]));

                    return;

                }



                if (!clan.isAlliedWith(allyClan.getId())) {

                    plugin.getMessageManager().send(player, "alliance.not-allied");

                    return;

                }



                plugin.getAllianceManager().breakAlliance(clan.getId(), allyClan.getId(), player.getUniqueId(), player.getName());

                plugin.getMessageManager().send(player, "alliance.broken",

                        MessageManager.of("ally", allyClan.getColoredName()));

            }

            default -> plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan ally <invite|accept|remove> <clanname>"));

        }

    }






    private void handleRank(Player player, String[] args) {

        if (!player.hasPermission("clansystem.rank")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan rank <set|create|delete|rename> ..."));

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }

        String subCommand = args[1].toLowerCase();



        switch (subCommand) {

            case "set" -> {

                if (args.length < 4) {

                    plugin.getMessageManager().send(player, "general.invalid-usage",

                            MessageManager.of("usage", "/clan rank set <spieler> <rang>"));

                    return;

                }



                boolean isLeader = clan.isLeader(player.getUniqueId()) || (member != null && member.isLeader());

                if (!isLeader && (!member.hasPermission(Permission.PROMOTE) && !member.hasPermission(Permission.DEMOTE))) {

                    plugin.getMessageManager().send(player, "general.no-permission");

                    return;

                }



                String targetName = args[2];

                String rankName = args[3];



                ClanMember targetMember = null;

                for (ClanMember m : clan.getMembers().values()) {

                    if (m.getName().equalsIgnoreCase(targetName)) {

                        targetMember = m;

                        break;

                    }

                }



                if (targetMember == null) {

                    plugin.getMessageManager().send(player, "clan.target-not-in-your-clan",

                            MessageManager.of("player", targetName));

                    return;

                }



                if (targetMember.getUuid().equals(player.getUniqueId())) {

                    plugin.getMessageManager().send(player, "rank.cannot-change-own");

                    return;

                }

                if (clan.isLeader(targetMember.getUuid()) || targetMember.isLeader()) {

                    plugin.getMessageManager().send(player, "rank.cannot-change-leader");

                    return;

                }

                if (!isLeader && targetMember.getRank() != null && member.getRank() != null) {

                    if (targetMember.getRank().isHigherOrEqual(member.getRank())) {

                        plugin.getMessageManager().send(player, "rank.cannot-change-higher");

                        return;

                    }

                }

                ClanRank newRank = clan.getRankByName(rankName);

                if (newRank == null) {

                    plugin.getMessageManager().send(player, "rank.rank-not-found",

                            MessageManager.of("rank", rankName));

                    return;

                }

                if (!isLeader && member.getRank() != null && newRank.isHigherThan(member.getRank())) {

                    plugin.getMessageManager().send(player, "rank.cannot-set-higher");

                    return;

                }



                String oldRankName = targetMember.getRank() != null ? targetMember.getRank().getName() : "Keiner";
                targetMember.setRank(newRank);

                plugin.getDatabaseManager().updateMember(targetMember);

                if (plugin.getActivityLogManager() != null) {
                    plugin.getActivityLogManager().logRank(clan.getId(), player.getUniqueId(), player.getName(),
                            "MEMBER_RANK_SET", "Rang von " + targetMember.getName() + " geändert: " + oldRankName + " → " + newRank.getName());
                }



                plugin.getMessageManager().send(player, "rank.set",

                        MessageManager.of("player", targetMember.getName(), "rank", newRank.getName()));



                Player targetPlayer = targetMember.getPlayer();

                if (targetPlayer != null) {

                    plugin.getMessageManager().send(targetPlayer, "rank.rank-changed",

                            MessageManager.of("rank", newRank.getName()));

                }

            }

            case "create" -> {

                if (args.length < 3) {

                    plugin.getMessageManager().send(player, "general.invalid-usage",

                            MessageManager.of("usage", "/clan rank create <name>"));

                    return;

                }



                if (member == null || !member.hasPermission(Permission.RANK_MANAGE)) {

                    plugin.getMessageManager().send(player, "general.no-permission");

                    return;

                }



                String newRankName = args[2];

                ClanManager.RankCreateResult createResult = plugin.getClanManager().createRank(clan, newRankName);

                if (createResult == ClanManager.RankCreateResult.ALREADY_EXISTS) {

                    plugin.getMessageManager().send(player, "rank.name-taken",

                            MessageManager.of("rank", newRankName));

                    return;

                }

                if (plugin.getActivityLogManager() != null) {
                    plugin.getActivityLogManager().logRank(clan.getId(), player.getUniqueId(), player.getName(),
                            "RANK_CREATE", "Rang '" + newRankName + "' erstellt");
                }



                plugin.getMessageManager().send(player, "rank.rank-created",

                        MessageManager.of("rank", newRankName));

            }

            case "delete" -> {

                if (args.length < 3) {

                    plugin.getMessageManager().send(player, "general.invalid-usage",

                            MessageManager.of("usage", "/clan rank delete <name>"));

                    return;

                }



                if (member == null || !member.hasPermission(Permission.RANK_MANAGE)) {

                    plugin.getMessageManager().send(player, "general.no-permission");

                    return;

                }



                String deleteRankName = args[2];

                ClanRank deleteRank = clan.getRankByName(deleteRankName);



                if (deleteRank == null) {

                    plugin.getMessageManager().send(player, "rank.rank-not-found",

                            MessageManager.of("rank", deleteRankName));

                    return;

                }



                ClanManager.RankDeleteResult result = plugin.getClanManager().deleteRank(clan, deleteRank);

                switch (result) {

                    case HAS_MEMBERS -> plugin.getMessageManager().send(player, "rank.cannot-delete-with-members");

                    case LAST_RANK -> plugin.getMessageManager().send(player, "rank.cannot-delete-default");

                    case NOT_FOUND -> plugin.getMessageManager().send(player, "rank.rank-not-found",

                            MessageManager.of("rank", deleteRankName));

                    case SUCCESS -> {
                        if (plugin.getActivityLogManager() != null) {
                            plugin.getActivityLogManager().logRank(clan.getId(), player.getUniqueId(), player.getName(),
                                    "RANK_DELETE", "Rang '" + deleteRank.getName() + "' gelöscht");
                        }
                        plugin.getMessageManager().send(player, "rank.rank-deleted",

                                MessageManager.of("rank", deleteRankName));
                    }

                }

            }

            case "rename" -> {

                if (args.length < 4) {

                    plugin.getMessageManager().send(player, "general.invalid-usage",

                            MessageManager.of("usage", "/clan rank rename <alter-name> <neuer-name>"));

                    return;

                }



                if (member == null || !member.hasPermission(Permission.RANK_MANAGE)) {

                    plugin.getMessageManager().send(player, "general.no-permission");

                    return;

                }



                String oldName = args[2];

                String newName = args[3];



                ClanRank rank = clan.getRankByName(oldName);

                if (rank == null) {

                    plugin.getMessageManager().send(player, "rank.rank-not-found",

                            MessageManager.of("rank", oldName));

                    return;

                }

                String prevRankName = rank.getName();

                ClanManager.RankRenameResult renameResult = plugin.getClanManager().renameRank(clan, rank, newName);

                if (renameResult == ClanManager.RankRenameResult.NAME_TAKEN) {

                    plugin.getMessageManager().send(player, "rank.name-taken",

                            MessageManager.of("rank", newName));

                    return;

                }

                if (plugin.getActivityLogManager() != null) {
                    plugin.getActivityLogManager().logRank(clan.getId(), player.getUniqueId(), player.getName(),
                            "RANK_RENAME", "Rang umbenannt: '" + prevRankName + "' → '" + newName + "'");
                }



                plugin.getMessageManager().send(player, "rank.rank-renamed",

                        MessageManager.of("rank", newName));

            }

            default -> {



                if (member.hasPermission(Permission.RANK_MANAGE)) {

                    new ClanRankGUI(plugin, player, clan).open();

                } else {

                    plugin.getMessageManager().send(player, "general.no-permission");

                }

            }

        }

    }



    private void handlePromote(Player player, String[] args) {

        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan promote <spieler>"));

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        ClanMember member = clan.getMember(player.getUniqueId());
        boolean isLeader = clan.isLeader(player.getUniqueId()) || (member != null && member.isLeader());

        if (!isLeader && (member == null || !member.hasPermission(Permission.PROMOTE))) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        String targetName = args[1];

        ClanMember targetMember = null;

        for (ClanMember m : clan.getMembers().values()) {

            if (m.getName().equalsIgnoreCase(targetName)) {

                targetMember = m;

                break;

            }

        }



        if (targetMember == null) {

            plugin.getMessageManager().send(player, "clan.target-not-in-your-clan",

                    MessageManager.of("player", targetName));

            return;

        }

        if (clan.isLeader(targetMember.getUuid()) || targetMember.isLeader()) {

            plugin.getMessageManager().send(player, "rank.already-highest-leader");

            return;

        }

        List<ClanRank> sortedRanks = clan.getSortedRanks();

        ClanRank currentRank = targetMember.getRank();

        ClanRank nextRank = null;



        for (int i = 0; i < sortedRanks.size() - 1; i++) {

            if (sortedRanks.get(i + 1).equals(currentRank)) {

                nextRank = sortedRanks.get(i);

                break;

            }

        }



        if (nextRank == null) {

            plugin.getMessageManager().send(player, "rank.cannot-set-higher");

            return;

        }

        if (!isLeader && member.getRank() != null && nextRank.isHigherOrEqual(member.getRank())) {

            plugin.getMessageManager().send(player, "rank.cannot-set-higher");

            return;

        }



        String oldRankName = currentRank != null ? currentRank.getName() : "Keiner";
        targetMember.setRank(nextRank);

        plugin.getDatabaseManager().updateMember(targetMember);

        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logRank(clan.getId(), player.getUniqueId(), player.getName(),
                    "MEMBER_PROMOTE", targetMember.getName() + " befördert: " + oldRankName + " → " + nextRank.getName());
        }



        plugin.getMessageManager().send(player, "rank.set",

                MessageManager.of("player", targetMember.getName(), "rank", nextRank.getName()));

        Player targetPlayer = targetMember.getPlayer();
        if (targetPlayer != null) {
            plugin.getMessageManager().send(targetPlayer, "rank.rank-changed",
                    MessageManager.of("rank", nextRank.getName()));
        }

    }



    private void handleDemote(Player player, String[] args) {

        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan demote <spieler>"));

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        ClanMember member = clan.getMember(player.getUniqueId());
        boolean isLeader = clan.isLeader(player.getUniqueId()) || (member != null && member.isLeader());

        if (!isLeader && (member == null || !member.hasPermission(Permission.DEMOTE))) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        String targetName = args[1];

        ClanMember targetMember = null;

        for (ClanMember m : clan.getMembers().values()) {

            if (m.getName().equalsIgnoreCase(targetName)) {

                targetMember = m;

                break;

            }

        }



        if (targetMember == null) {

            plugin.getMessageManager().send(player, "clan.target-not-in-your-clan",

                    MessageManager.of("player", targetName));

            return;

        }

        if (clan.isLeader(targetMember.getUuid()) || targetMember.isLeader()) {

            plugin.getMessageManager().send(player, "rank.cannot-demote-leader");

            return;

        }

        if (!isLeader && targetMember.getRank() != null && member.getRank() != null && targetMember.getRank().isHigherOrEqual(member.getRank())) {

            plugin.getMessageManager().send(player, "rank.cannot-change-higher");

            return;

        }

        List<ClanRank> sortedRanks = clan.getSortedRanks();

        ClanRank currentRank = targetMember.getRank();

        ClanRank prevRank = null;



        for (int i = 1; i < sortedRanks.size(); i++) {

            if (sortedRanks.get(i - 1).equals(currentRank)) {

                prevRank = sortedRanks.get(i);

                break;

            }

        }



        if (prevRank == null) {

            plugin.getMessageManager().send(player, "rank.cannot-change-higher");

            return;

        }



        String oldRankName = currentRank != null ? currentRank.getName() : "Keiner";
        targetMember.setRank(prevRank);

        plugin.getDatabaseManager().updateMember(targetMember);

        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logRank(clan.getId(), player.getUniqueId(), player.getName(),
                    "MEMBER_DEMOTE", targetMember.getName() + " degradiert: " + oldRankName + " → " + prevRank.getName());
        }



        plugin.getMessageManager().send(player, "rank.set",

                MessageManager.of("player", targetMember.getName(), "rank", prevRank.getName()));

        Player targetPlayer = targetMember.getPlayer();
        if (targetPlayer != null) {
            plugin.getMessageManager().send(targetPlayer, "rank.rank-changed",
                    MessageManager.of("rank", prevRank.getName()));
        }

    }



    private void handleTransfer(Player player, String[] args) {

        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan transfer <spieler>"));

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (!clan.isLeader(player.getUniqueId())) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        String targetName = args[1];

        ClanMember targetMember = null;

        for (ClanMember m : clan.getMembers().values()) {

            if (m.getName().equalsIgnoreCase(targetName)) {

                targetMember = m;

                break;

            }

        }



        if (targetMember == null) {

            plugin.getMessageManager().send(player, "clan.target-not-in-your-clan",

                    MessageManager.of("player", targetName));

            return;

        }



        if (targetMember.getUuid().equals(player.getUniqueId())) {

            plugin.getMessageManager().send(player, "rank.cannot-change-own");

            return;

        }



        boolean success = plugin.getClanManager().transferLeadership(clan, targetMember.getUuid(), player.getUniqueId(), player.getName());

        if (!success) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        plugin.getMessageManager().send(player, "clan.ownership-transferred",

                MessageManager.of("player", targetMember.getName()));



        if (targetMember.isOnline()) {

            plugin.getMessageManager().send(targetMember.getPlayer(), "clan.ownership-received",

                    MessageManager.of("clan", clan.getColoredName()));

        }

    }



    private void handleSettings(Player player) {

        if (!player.hasPermission("clansystem.settings")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null || (!member.hasPermission(Permission.SETTINGS) && !member.hasPermission(Permission.RANK_MANAGE))) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        new ClanSettingsGUI(plugin, player, clan).open();

    }



    private void handleList(Player player) {

        if (!player.hasPermission("clansystem.list")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        new ClanListGUI(plugin, player).open();

    }



    /**
     * /clan top [kills|kasse] – öffnet die Clan-Rangliste.
     * Ohne Argument bzw. mit "kills" wird nach Clan-Kills sortiert,
     * mit "kasse"/"geld"/"bank" nach dem Guthaben der Clankasse.
     */
    private void handleTop(Player player, String modeArg) {
        if (!player.hasPermission("clansystem.top") && !player.hasPermission("clansystem.use")) {
            plugin.getMessageManager().send(player, "general.no-permission");
            return;
        }
        ClanTopGUI.Mode mode = ClanTopGUI.Mode.KILLS;
        if (modeArg != null) {
            switch (modeArg.toLowerCase(java.util.Locale.ROOT)) {
                case "bank", "balance", "kasse" -> mode = ClanTopGUI.Mode.BALANCE;
                case "kills" -> mode = ClanTopGUI.Mode.KILLS;
                default -> {
                    plugin.getMessageManager().send(player, "clan.top-usage");
                    return;
                }
            }
        }
        if (mode == ClanTopGUI.Mode.BALANCE && !plugin.getConfigManager().isClankasseEnabled()) {
            plugin.getMessageManager().send(player, "bank.not-available");
            return;
        }
        new ClanTopGUI(plugin, player, mode).open();
    }

    private void handleDeposit(Player player, String[] args) {

        if (!player.hasPermission("clansystem.use")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null || (!clan.isLeader(player.getUniqueId()) && !member.hasPermission(Permission.BANK_DEPOSIT))) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan deposit <betrag>"));

            return;

        }



        EconomyManager eco = plugin.getEconomyManager();

        if (eco == null || !eco.isAvailable()) {

            plugin.getMessageManager().send(player, "bank.not-available");

            return;

        }



        Double parsed = EconomyManager.parseAmount(args[1]);
        if (parsed == null || parsed <= 0) {
            plugin.getMessageManager().send(player, "bank.invalid-amount");
            return;
        }
        double amount = parsed;



        if (!eco.hasBalance(player, amount)) {

            plugin.getMessageManager().send(player, "bank.insufficient-player-funds");

            return;

        }



        if (!eco.withdrawPlayer(player, amount)) {

            plugin.getMessageManager().send(player, "bank.error");

            return;

        }



        boolean debtCleared = clan.deposit(amount);

        plugin.getDatabaseManager().updateClan(clan);

        if (debtCleared) {

            clan.broadcastMessage(plugin.getMessageManager().get("clan.debt-cleared"));

        }

        ClanBankTransaction tx = new ClanBankTransaction(

                clan.getId(),

                player.getUniqueId(),

                player.getName(),

                ClanBankTransaction.TransactionType.DEPOSIT,

                amount,

                System.currentTimeMillis()

        );

        plugin.getDatabaseManager().logBankTransaction(tx);



        plugin.getMessageManager().send(player, "bank.deposit-success",

                MessageManager.of("amount", eco.format(amount), "balance", eco.format(clan.getBalance())));

        clan.broadcastMessage(plugin.getMessageManager().get("bank.broadcast-deposit",

                MessageManager.of("player", player.getName(), "amount", eco.format(amount))));

    }



    private void handleWithdraw(Player player, String[] args) {

        if (!player.hasPermission("clansystem.use")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (clan.isInDebt()) {

            plugin.getMessageManager().send(player, "clan.cannot-withdraw-debt");

            return;

        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null || (!clan.isLeader(player.getUniqueId()) && !member.hasPermission(Permission.BANK_WITHDRAW))) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            plugin.getMessageManager().send(player, "general.invalid-usage",

                    MessageManager.of("usage", "/clan withdraw <betrag>"));

            return;

        }



        EconomyManager eco = plugin.getEconomyManager();

        if (eco == null || !eco.isAvailable()) {

            plugin.getMessageManager().send(player, "bank.not-available");

            return;

        }



        Double parsed = EconomyManager.parseAmount(args[1]);
        if (parsed == null || parsed <= 0) {
            plugin.getMessageManager().send(player, "bank.invalid-amount");
            return;
        }
        double amount = parsed;



        if (!clan.withdraw(amount)) {

            plugin.getMessageManager().send(player, "bank.insufficient-clan-funds");

            return;

        }



        if (!eco.depositPlayer(player, amount)) {

            clan.deposit(amount);

            plugin.getMessageManager().send(player, "bank.error");

            return;

        }

        plugin.getDatabaseManager().updateClan(clan);

        ClanBankTransaction tx = new ClanBankTransaction(

                clan.getId(),

                player.getUniqueId(),

                player.getName(),

                ClanBankTransaction.TransactionType.WITHDRAW,

                amount,

                System.currentTimeMillis()

        );

        plugin.getDatabaseManager().logBankTransaction(tx);



        plugin.getMessageManager().send(player, "bank.withdraw-success",

                MessageManager.of("amount", eco.format(amount), "balance", eco.format(clan.getBalance())));

        clan.broadcastMessage(plugin.getMessageManager().get("bank.broadcast-withdraw",

                MessageManager.of("player", player.getName(), "amount", eco.format(amount))));

    }



    private void handleClanTaxesInfo(Player player, Clan clan) {
        if (!plugin.getConfigManager().isTaxesEnabled()) {
            plugin.getMessageManager().send(player, "admin.taxes-disabled");
            return;
        }

        de.Z7534.ztonesmp.clansystem.managers.EconomyManager eco = plugin.getEconomyManager();
        double baseTax = plugin.getConfigManager().getTaxesBaseTax();
        de.Z7534.ztonesmp.clansystem.managers.ConfigManager.TaxBracket bracket = plugin.getConfigManager().getMatchingTaxBracket(clan.getBalance());
        double totalTax = plugin.getConfigManager().calculateTotalTax(clan.getBalance());

        String formattedBaseTax = eco != null ? eco.format(baseTax) : (baseTax + " $");
        String formattedTotal = eco != null ? eco.format(totalTax) : (totalTax + " $");

        String bracketDesc;
        String multDesc;
        if (bracket != null) {
            String maxStr = bracket.getMax() < 0 ? "∞" : (eco != null ? eco.format(bracket.getMax()) : (bracket.getMax() + "$"));
            String minStr = eco != null ? eco.format(bracket.getMin()) : (bracket.getMin() + "$");
            bracketDesc = minStr + " - " + maxStr;
            multDesc = (Math.round(bracket.getMultiplier() * 1000.0) / 10.0) + "%";
        } else {
            bracketDesc = "Keine";
            multDesc = "0%";
        }

        long nextRun = plugin.getTaxManager() != null ? plugin.getTaxManager().getNextTaxRunTimestamp() : 0L;
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm");
        String nextRunStr = nextRun > 0 ? sdf.format(new java.util.Date(nextRun)) : "Unbekannt";

        plugin.getMessageManager().send(player, "bank.taxes-info-header");
        plugin.getMessageManager().send(player, "bank.taxes-info-base", de.Z7534.ztonesmp.clansystem.managers.MessageManager.of("base_tax", formattedBaseTax));
        plugin.getMessageManager().send(player, "bank.taxes-info-bracket", de.Z7534.ztonesmp.clansystem.managers.MessageManager.of("bracket", bracketDesc, "multiplier", multDesc));
        plugin.getMessageManager().send(player, "bank.taxes-info-total", de.Z7534.ztonesmp.clansystem.managers.MessageManager.of("tax", formattedTotal));
        plugin.getMessageManager().send(player, "bank.taxes-info-next", de.Z7534.ztonesmp.clansystem.managers.MessageManager.of("next_run", nextRunStr));

        if (plugin.getTaxManager() != null && plugin.getTaxManager().isClanInGracePeriod(clan)) {
            long remaining = plugin.getTaxManager().getRemainingGraceDays(clan);
            plugin.getMessageManager().send(player, "bank.taxes-info-grace", de.Z7534.ztonesmp.clansystem.managers.MessageManager.of("days", String.valueOf(remaining)));
        }

        plugin.getMessageManager().send(player, "bank.taxes-info-footer");
    }

    private void handleBank(Player player, String[] args) {

        if (args.length >= 2 && args[1].equalsIgnoreCase("top")) {

            handleTop(player, "bank");

            return;

        }

        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        ClanMember member = clan.getMember(player.getUniqueId());

        EconomyManager eco = plugin.getEconomyManager();

        String formattedBalance = eco != null ? eco.format(clan.getBalance()) : (clan.getBalance() + " $");



        if (args.length == 1) {

            if (member != null && (clan.isLeader(player.getUniqueId()) || member.hasPermission(Permission.BANK_VIEW_TRANSACTIONS))) {

                new ClanBankTransactionsGUI(plugin, player, clan).open();

            } else {

                plugin.getMessageManager().send(player, "bank.balance-info",

                        MessageManager.of("balance", formattedBalance));

            }

            return;

        }



        String sub = args[1].toLowerCase();

        switch (sub) {

            case "deposit" -> {

                String[] shifted = new String[args.length - 1];

                System.arraycopy(args, 1, shifted, 0, args.length - 1);

                handleDeposit(player, shifted);

            }

            case "withdraw" -> {

                String[] shifted = new String[args.length - 1];

                System.arraycopy(args, 1, shifted, 0, args.length - 1);

                handleWithdraw(player, shifted);

            }

            case "taxes" -> handleClanTaxesInfo(player, clan);

            case "transactions" -> {

                if (member != null && (clan.isLeader(player.getUniqueId()) || member.hasPermission(Permission.BANK_VIEW_TRANSACTIONS))) {

                    new ClanBankTransactionsGUI(plugin, player, clan).open();

                } else {

                    plugin.getMessageManager().send(player, "general.no-permission");

                }

            }

            default -> {

                plugin.getMessageManager().send(player, "bank.balance-info",

                        MessageManager.of("balance", formattedBalance));

            }

        }

    }



    private void handleInfo(Player player, String[] args) {

        if (!player.hasPermission("clansystem.info")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan;



        if (args.length < 2) {

            clan = plugin.getClanManager().getClanByPlayer(player);

            if (clan == null) {

                plugin.getMessageManager().send(player, "general.invalid-usage",

                        MessageManager.of("usage", "/clan info <clanname>"));

                return;

            }

        } else {

            clan = plugin.getClanManager().getClan(args[1]);

            if (clan == null) {

                plugin.getMessageManager().send(player, "clan.not-found",

                        MessageManager.of("clan", args[1]));

                return;

            }

        }



        new ClanInfoGUI(plugin, player, clan).open();

    }



    private void handleChat(Player player, String[] args) {

        if (!player.hasPermission("clansystem.chat")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (args.length > 1) {



            StringBuilder message = new StringBuilder();

            for (int i = 1; i < args.length; i++) {

                if (i > 1) message.append(" ");

                message.append(args[i]);

            }



            new de.Z7534.ztonesmp.clansystem.listeners.ChatListener(plugin).sendClanChat(player, clan, message.toString());

        } else {



            de.Z7534.ztonesmp.clansystem.listeners.ChatListener.toggleClanChat(player);

        }

    }



    private void handleAllyChat(Player player, String[] args) {

        if (!player.hasPermission("clansystem.chat")) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        if (args.length > 1) {



            StringBuilder message = new StringBuilder();

            for (int i = 1; i < args.length; i++) {

                if (i > 1) message.append(" ");

                message.append(args[i]);

            }



            new de.Z7534.ztonesmp.clansystem.listeners.ChatListener(plugin).sendAllyChat(player, clan, message.toString());

        } else {



            de.Z7534.ztonesmp.clansystem.listeners.ChatListener.toggleAllyChat(player);

        }

    }



    private void handleSuffix(Player player, String[] args) {

        Clan clan = plugin.getClanManager().getClanByPlayer(player);

        if (clan == null) {

            plugin.getMessageManager().send(player, "clan.not-in-clan");

            return;

        }



        ClanMember member = clan.getMember(player.getUniqueId());

        if (member == null || !member.hasPermission(Permission.SET_SUFFIX)) {

            plugin.getMessageManager().send(player, "general.no-permission");

            return;

        }



        if (args.length < 2) {

            String oldSuffix = de.Z7534.ztonesmp.clansystem.utils.ColorUtils.stripColors(clan.getSuffix() != null ? clan.getSuffix() : "");

            clan.setSuffix("");

            plugin.getClanManager().updateClanInDatabase(clan);

            if (plugin.getActivityLogManager() != null) {
                plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                        "SETTING_SUFFIX", "Clan-Suffix entfernt (vorher: '" + (oldSuffix.isEmpty() ? "Keiner" : oldSuffix) + "')");
            }

            plugin.getMessageManager().send(player, "suffix.removed");

            return;

        }



        StringBuilder suffixBuilder = new StringBuilder();

        for (int i = 1; i < args.length; i++) {

            if (i > 1) suffixBuilder.append(" ");

            suffixBuilder.append(args[i]);

        }

        String suffix = suffixBuilder.toString();

        if (suffix.contains("&") || suffix.contains("§") || suffix.matches(".*<[^>]+>.*")
                || !de.Z7534.ztonesmp.clansystem.utils.ColorUtils.stripColors(suffix).equals(suffix)) {
            player.sendMessage(de.Z7534.ztonesmp.util.Text.line(plugin.getMessageManager().getPrefix()
                    + "<red>Farb- oder Formatierungscodes (&, §, <...>) sind im Suffix nicht erlaubt!</red>"));
            return;
        }

        String stripped = suffix;

        if (stripped.length() > plugin.getConfigManager().getSuffixMaxLength()) {

            plugin.getMessageManager().send(player, "suffix.too-long",

                    MessageManager.of("max", String.valueOf(plugin.getConfigManager().getSuffixMaxLength())));

            return;

        }



        for (String blocked : plugin.getConfigManager().getSuffixBlacklist()) {

            if (stripped.toLowerCase().contains(blocked.toLowerCase())) {

                plugin.getMessageManager().send(player, "suffix.blacklisted");

                return;

            }

        }



        String oldSuffix = de.Z7534.ztonesmp.clansystem.utils.ColorUtils.stripColors(clan.getSuffix() != null ? clan.getSuffix() : "");

        clan.setSuffix(suffix);

        plugin.getClanManager().updateClanInDatabase(clan);

        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                    "SETTING_SUFFIX", "Clan-Suffix geändert: '" + (oldSuffix.isEmpty() ? "Keiner" : oldSuffix) + "' → '" + suffix + "'");
        }

        plugin.getMessageManager().send(player, "suffix.set",

                MessageManager.of("suffix", suffix));

    }

    private void handleQuests(Player player) {
        Clan clan = plugin.getClanManager().getClanByPlayer(player);
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan.not-in-clan");
            return;
        }
        new ClanQuestsGUI(plugin, player, clan).open();
    }

    private void handleLog(Player player) {
        Clan clan = plugin.getClanManager().getClanByPlayer(player);
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan.not-in-clan");
            return;
        }
        ClanMember member = clan.getMember(player.getUniqueId());
        if (!clan.isLeader(player.getUniqueId()) && (member == null || !member.hasPermission(Permission.VIEW_LOGS))) {
            plugin.getMessageManager().send(player, "clan.log-no-permission");
            return;
        }
        new ClanLogGUI(plugin, player, clan).open();
    }

    private void handleClanPvpToggle(Player player, String[] args, boolean allyMode) {
        if (!player.hasPermission("clansystem.settings")) {
            plugin.getMessageManager().send(player, "general.no-permission");
            return;
        }
        Clan clan = plugin.getClanManager().getClanByPlayer(player);
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan.not-in-clan");
            return;
        }
        ClanMember member = clan.getMember(player.getUniqueId());
        if (!clan.isLeader(player.getUniqueId()) && (member == null || !member.hasPermission(Permission.SETTINGS))) {
            plugin.getMessageManager().send(player, "general.no-permission");
            return;
        }
        if (clan.isInDebt()) {
            plugin.getMessageManager().send(player, "clan.debt-lock-settings");
            return;
        }

        boolean current = allyMode ? clan.isAllyPvpEnabled() : clan.isClanPvpEnabled();
        boolean next;
        if (args.length >= 2) {
            String val = args[1].toLowerCase(Locale.ROOT);
            if (val.equals("on") || val.equals("an") || val.equals("true")) {
                next = true;
            } else if (val.equals("off") || val.equals("aus") || val.equals("false")) {
                next = false;
            } else {
                plugin.getMessageManager().send(player, "general.invalid-usage",
                        MessageManager.of("usage", "/clan " + (allyMode ? "allypvp" : "pvp") + " [on|off]"));
                return;
            }
        } else {
            next = !current;
        }

        if (allyMode) {
            clan.setAllyPvpEnabled(next);
            plugin.getClanManager().updateClanInDatabase(clan);
            if (plugin.getActivityLogManager() != null) {
                plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                        "SETTING_ALLY_PVP", "Allianz-PvP " + (next ? "aktiviert" : "deaktiviert"));
            }
            plugin.getMessageManager().send(player, next ? "settings.ally-pvp-enabled" : "settings.ally-pvp-disabled");
            clan.broadcastMessage(plugin.getMessageManager().get(
                    next ? "settings.ally-pvp-broadcast-enabled" : "settings.ally-pvp-broadcast-disabled",
                    MessageManager.of("player", player.getName())), player.getUniqueId());
        } else {
            clan.setClanPvpEnabled(next);
            plugin.getClanManager().updateClanInDatabase(clan);
            if (plugin.getActivityLogManager() != null) {
                plugin.getActivityLogManager().logSettings(clan.getId(), player.getUniqueId(), player.getName(),
                        "SETTING_CLAN_PVP", "Clan-PvP " + (next ? "aktiviert" : "deaktiviert"));
            }
            plugin.getMessageManager().send(player, next ? "settings.clan-pvp-enabled" : "settings.clan-pvp-disabled");
            clan.broadcastMessage(plugin.getMessageManager().get(
                    next ? "settings.clan-pvp-broadcast-enabled" : "settings.clan-pvp-broadcast-disabled",
                    MessageManager.of("player", player.getName())), player.getUniqueId());
        }
    }

    private void handlePing(Player player, String[] args) {
        Clan clan = plugin.getClanManager().getClanByPlayer(player);
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan.not-in-clan");
            return;
        }
        String note = "";
        if (args.length >= 2) {
            note = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        }
        if (plugin.getClanPingManager() != null) {
            plugin.getClanPingManager().triggerPing(clan, player, note);
        }
    }



    private void sendHelp(Player player) {
        java.util.function.Consumer<String> send = s -> player.sendMessage(
                de.Z7534.ztonesmp.clansystem.utils.ColorUtils.colorize(de.Z7534.ztonesmp.util.SmallCapsUtil.toSmallCaps(s)));
        send.accept("&8&m----------&r &6&lClan-Hilfe &8&m----------");
        send.accept("&e/clan create <name> &8- &7Clan erstellen");
        send.accept("&e/clan join <name> &8- &7Clan beitreten");
        send.accept("&e/clan leave &8- &7Clan verlassen");
        send.accept("&e/clan invite <spieler> &8- &7Spieler einladen");
        send.accept("&e/clan kick <spieler> &8- &7Spieler kicken");
        send.accept("&e/clan home &8- &7Zum Home teleportieren");
        send.accept("&e/clan warp <name> &8- &7Zum Warp teleportieren");
        send.accept("&e/clan chest &8- &7Clan-Truhe öffnen");
        send.accept("&e/clan quests &8- &7Wöchentliche Clan-Quests anzeigen");
        send.accept("&e/clan log &8- &7Aktivitäts- & Truhen-Log öffnen");
        send.accept("&e/clan ping [notiz] &8- &7Position für deinen Clan markieren");
        send.accept("&e/clan chat [nachricht] &8- &7Clan-Chat (ohne Text: Umschalten)");
        send.accept("&e/clan ac [nachricht] &8- &7Allianz-Chat (ohne Text: Umschalten)");
        send.accept("&e/clan list &8- &7Clan-Liste anzeigen");
        send.accept("&e/clan top [kills|balance] &8- &7Top 10 Clans (Kills oder Clankasse)");
        send.accept("&e/clan deposit <betrag> &8- &7Geld in Clankasse einzahlen");
        send.accept("&e/clan withdraw <betrag> &8- &7Geld aus Clankasse abheben");
        send.accept("&e/clan bank &8- &7Clankasse öffnen");
        send.accept("&e/clan taxes &8- &7Steuerinfo anzeigen");
        send.accept("&e/clan info [clan] &8- &7Clan-Info anzeigen");
        send.accept("&e/clan settings &8- &7Einstellungen öffnen");
        send.accept("&e/clan pvp [on|off] &8- &7Clan-PvP ein-/ausschalten");
        send.accept("&e/clan allypvp [on|off] &8- &7Allianz-PvP ein-/ausschalten");
        send.accept("&e/clan transfer <spieler> &8- &7Eigentümerschaft übertragen");
        send.accept("&8&m---------------------------------");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }

        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            List<String> subCommands = new ArrayList<>(Arrays.asList(
                    "create", "rename", "disband", "leave", "kick", "invite", "accept", "deny",
                    "apply", "applyaccept", "applydeny", "join",
                    "sethome", "home", "delhome", "homes", "setwarp", "warp", "delwarp", "warps",
                    "chest", "quests", "log", "ping", "ally", "rank", "settings", "pvp", "allypvp", "list", "info", "chat", "ac", "suffix",
                    "promote", "demote", "transfer", "help", "top"
            ));
            if (plugin.getConfigManager().isClankasseEnabled()) {
                subCommands.addAll(Arrays.asList("deposit", "withdraw", "bank", "taxes"));
            }
            String input = args[0].toLowerCase();
            completions = subCommands.stream()
                    .filter(s -> s.startsWith(input))
                    .collect(Collectors.toList());
        } else if (args.length == 2) {
            String subCommand = args[0].toLowerCase();
            String input = args[1].toLowerCase();

            switch (subCommand) {
                case "kick", "promote", "demote", "transfer" -> {
                    Clan clan = plugin.getClanManager().getClanByPlayer(player);
                    if (clan != null) {
                        completions = clan.getMembers().values().stream()
                                .map(ClanMember::getName)
                                .filter(n -> n.toLowerCase().startsWith(input))
                                .collect(Collectors.toList());
                    }
                }
                case "invite" -> {
                    completions = Bukkit.getOnlinePlayers().stream()
                            .map(Player::getName)
                            .filter(n -> n.toLowerCase().startsWith(input))
                            .collect(Collectors.toList());
                }
                case "accept", "deny" -> {
                    completions = plugin.getClanManager().getAllClans().stream()
                            .filter(c -> c.hasInvite(player.getUniqueId()))
                            .map(Clan::getName)
                            .filter(n -> n.toLowerCase().startsWith(input))
                            .collect(Collectors.toList());
                }
                case "applyaccept", "applydeny" -> {
                    Clan clan = plugin.getClanManager().getClanByPlayer(player);
                    if (clan != null) {
                        completions = clan.getPendingApplications().keySet().stream()
                                .map(uuid -> Bukkit.getOfflinePlayer(uuid).getName())
                                .filter(Objects::nonNull)
                                .filter(n -> n.toLowerCase().startsWith(input))
                                .collect(Collectors.toList());
                    }
                }
                case "apply", "join", "info" -> {
                    completions = plugin.getClanManager().getAllClans().stream()
                            .map(Clan::getName)
                            .filter(n -> n.toLowerCase().startsWith(input))
                            .collect(Collectors.toList());
                }
                case "home", "delhome" -> {
                    Clan clan = plugin.getClanManager().getClanByPlayer(player);
                    if (clan != null) {
                        completions = clan.getHomes().keySet().stream()
                                .filter(n -> n.toLowerCase().startsWith(input))
                                .collect(Collectors.toList());
                    }
                }
                case "warp", "delwarp" -> {
                    Clan clan = plugin.getClanManager().getClanByPlayer(player);
                    if (clan != null) {
                        completions = clan.getWarps().keySet().stream()
                                .filter(n -> n.toLowerCase().startsWith(input))
                                .collect(Collectors.toList());
                    }
                }
                case "ally" -> {
                    completions = Arrays.asList("invite", "accept", "deny", "remove").stream()
                            .filter(s -> s.startsWith(input))
                            .collect(Collectors.toList());
                }
                case "rank" -> {
                    completions = Arrays.asList("set", "create", "delete", "rename").stream()
                            .filter(s -> s.startsWith(input))
                            .collect(Collectors.toList());
                }
                case "bank" -> {
                    List<String> bankOpts = new ArrayList<>(Arrays.asList("deposit", "withdraw", "info", "transactions", "top"));
                    if (plugin.getConfigManager().isTaxesEnabled()) {
                        bankOpts.add("taxes");
                    }
                    completions = bankOpts.stream()
                            .filter(s -> s.startsWith(input))
                            .collect(Collectors.toList());
                }
                case "pvp", "allypvp" -> {
                    completions = Arrays.asList("on", "off").stream()
                            .filter(s -> s.startsWith(input))
                            .collect(Collectors.toList());
                }
                case "top" -> {
                    List<String> modes = new ArrayList<>(List.of("kills"));
                    if (plugin.getConfigManager().isClankasseEnabled()) {
                        modes.add("balance");
                    }
                    completions = modes.stream()
                            .filter(s -> s.startsWith(input))
                            .collect(Collectors.toList());
                }
            }
        } else if (args.length == 3) {
            String subCommand = args[0].toLowerCase();
            String subArg = args[1].toLowerCase();
            String input = args[2].toLowerCase();
            Clan clan = plugin.getClanManager().getClanByPlayer(player);

            if (subCommand.equals("ally")) {
                if (clan != null && subArg.equals("remove")) {
                    completions = clan.getAllies().stream()
                            .map(id -> plugin.getClanManager().getClan(id))
                            .filter(Objects::nonNull)
                            .map(Clan::getName)
                            .filter(n -> n.toLowerCase().startsWith(input))
                            .collect(Collectors.toList());
                } else if (clan != null && (subArg.equals("accept") || subArg.equals("deny"))) {
                    completions = plugin.getClanManager().getAllClans().stream()
                            .filter(c -> plugin.getAllianceManager().hasPendingRequest(c, clan))
                            .map(Clan::getName)
                            .filter(n -> n.toLowerCase().startsWith(input))
                            .collect(Collectors.toList());
                } else if (clan != null && subArg.equals("invite")) {
                    completions = plugin.getClanManager().getAllClans().stream()
                            .filter(c -> c.getId() != clan.getId() && !clan.isAlliedWith(c.getId()))
                            .map(Clan::getName)
                            .filter(n -> n.toLowerCase().startsWith(input))
                            .collect(Collectors.toList());
                } else {
                    completions = plugin.getClanManager().getAllClans().stream()
                            .map(Clan::getName)
                            .filter(n -> n.toLowerCase().startsWith(input))
                            .collect(Collectors.toList());
                }
            } else if (subCommand.equals("rank") && subArg.equals("set")) {
                if (clan != null) {
                    completions = clan.getMembers().values().stream()
                            .map(ClanMember::getName)
                            .filter(n -> n.toLowerCase().startsWith(input))
                            .collect(Collectors.toList());
                }
            } else if (subCommand.equals("rank") && (subArg.equals("delete") || subArg.equals("rename"))) {
                if (clan != null) {
                    completions = clan.getRanks().values().stream()
                            .map(ClanRank::getName)
                            .filter(n -> n.toLowerCase().startsWith(input))
                            .collect(Collectors.toList());
                }
            }
        } else if (args.length == 4) {
            if (args[0].equalsIgnoreCase("rank") && args[1].equalsIgnoreCase("set")) {
                Clan clan = plugin.getClanManager().getClanByPlayer(player);
                if (clan != null) {
                    String input = args[3].toLowerCase();
                    completions = clan.getRanks().values().stream()
                            .map(ClanRank::getName)
                            .filter(n -> n.toLowerCase().startsWith(input))
                            .collect(Collectors.toList());
                }
            }
        }

        return completions;
    }

}

