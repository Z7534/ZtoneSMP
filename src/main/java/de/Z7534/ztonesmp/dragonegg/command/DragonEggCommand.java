package de.Z7534.ztonesmp.dragonegg.command;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.dragonegg.config.DragonEggConfig;
import de.Z7534.ztonesmp.dragonegg.gui.DragonEggQuestGui;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggBypassManager;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggManager;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggQuestManager;
import de.Z7534.ztonesmp.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class DragonEggCommand implements CommandExecutor, TabCompleter {

    private final ZtoneSMP plugin;
    private final DragonEggConfig config;
    private final DragonEggManager manager;
    private final DragonEggBypassManager bypassManager;
    private final DragonEggQuestManager questManager;

    public DragonEggCommand(ZtoneSMP plugin, DragonEggConfig config, DragonEggManager manager,
                            DragonEggBypassManager bypassManager, DragonEggQuestManager questManager) {
        this.plugin = plugin;
        this.config = config;
        this.manager = manager;
        this.bypassManager = bypassManager;
        this.questManager = questManager;
    }

    private boolean isAdmin(CommandSender sender) {
        return sender.hasPermission("dragonegg.admin") || sender.isOp() || sender.hasPermission("*");
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "bypass" -> handleBypass(sender, args);
            case "vault" -> handleVault(sender);
            case "quest" -> handleQuestAdmin(sender, args);
            case "info" -> handleInfo(sender, args);
            case "list" -> handleList(sender);
            case "confiscate" -> handleConfiscate(sender, args);
            case "reload" -> {
                if (!isAdmin(sender)) {
                    sender.sendMessage(config.getMessage("no-permission"));
                    return true;
                }
                config.load();
                manager.scanAllOnlinePlayers();
                sender.sendMessage(config.getMessage("reloaded"));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void handleQuestAdmin(CommandSender sender, String[] args) {
        if (!isAdmin(sender)) {
            sender.sendMessage(config.getMessage("no-permission"));
            return;
        }
        if (args.length < 3) {
            sendQuestHelp(sender);
            return;
        }

        String action = args[1].toLowerCase(Locale.ROOT);
        ResolvedPlayer target = resolvePlayer(args[2]);
        if (target == null) {
            sender.sendMessage(Text.line(config.getPrefix() + " <red>Spieler <yellow>" + args[2] + "</yellow> wurde nicht gefunden!</red>"));
            return;
        }

        switch (action) {
            case "exempt" -> {
                if (args.length < 4) {
                    sender.sendMessage(Text.line(config.getPrefix() + " <gray>Verwendung: <yellow>/dragonegg quest exempt <spieler> <tage|perm|off></yellow></gray>"));
                    return;
                }
                String value = args[3].toLowerCase(Locale.ROOT);
                if (value.equals("off") || value.equals("remove") || value.equals("0")) {
                    boolean removed = questManager.removeQuestExempt(target.uuid);
                    if (removed) {
                        sender.sendMessage(Text.line(config.getPrefix() + " <green>Quest-Befreiung für <yellow>" + target.name + "</yellow> wurde aufgehoben.</green>"));
                        if (target.online != null) {
                            target.online.sendMessage(Text.line(config.getPrefix() + " <yellow>Deine DragonEgg-Quest-Befreiung wurde aufgehoben.</yellow>"));
                        }
                    } else {
                        sender.sendMessage(Text.line(config.getPrefix() + " <gray><yellow>" + target.name + "</yellow> hatte keine aktive Quest-Befreiung.</gray>"));
                    }
                    return;
                }
                if (value.equals("perm") || value.equals("permanent")) {
                    questManager.setQuestExemptPermanent(target.uuid, target.name);
                    sender.sendMessage(Text.line(config.getPrefix() + " <green><yellow>" + target.name + "</yellow> ist nun <aqua>dauerhaft</aqua> von DragonEgg-Quests & Offline-Einzug befreit.</green>"));
                    if (target.online != null) {
                        target.online.sendMessage(Text.line(config.getPrefix() + " <green>Du wurdest <aqua>dauerhaft</aqua> von den DragonEgg-Quests befreit!</green>"));
                    }
                    return;
                }
                int days;
                try {
                    days = Integer.parseInt(value);
                } catch (NumberFormatException e) {
                    sender.sendMessage(Text.line(config.getPrefix() + " <red>Ungültige Angabe! Nutze eine Tageszahl (z. B. 7), <yellow>perm</yellow> oder <yellow>off</yellow>.</red>"));
                    return;
                }
                if (days < 1 || days > 365) {
                    sender.sendMessage(Text.line(config.getPrefix() + " <red>Bitte gib zwischen <white>1</white> und <white>365</white> Tagen an.</red>"));
                    return;
                }
                questManager.setQuestExemptDays(target.uuid, target.name, days);
                sender.sendMessage(Text.line(config.getPrefix() + " <green><yellow>" + target.name + "</yellow> ist für <white>" + days + " Tage</white> von DragonEgg-Quests & Offline-Einzug befreit.</green>"));
                if (target.online != null) {
                    target.online.sendMessage(Text.line(config.getPrefix() + " <green>Du wurdest für <white>" + days + " Tage</white> von den DragonEgg-Quests befreit!</green>"));
                }
            }
            case "complete" -> {
                questManager.completeQuest(target.uuid, target.name);
                sender.sendMessage(Text.line(config.getPrefix() + " <green>Wochen-Quest für <yellow>" + target.name + "</yellow> als <white>erfüllt</white> markiert.</green>"));
                if (target.online != null) {
                    target.online.sendMessage(config.getMessage("quest-completed"));
                }
            }
            case "reset" -> {
                questManager.resetQuest(target.uuid, target.name);
                sender.sendMessage(Text.line(config.getPrefix() + " <green>Wochen-Quest & Timer für <yellow>" + target.name + "</yellow> zurückgesetzt.</green>"));
                if (target.online != null) {
                    target.online.sendMessage(config.getMessage("quest-cycle-reset"));
                }
            }
            case "extend" -> {
                if (args.length < 4) {
                    sender.sendMessage(Text.line(config.getPrefix() + " <gray>Verwendung: <yellow>/dragonegg quest extend <spieler> <tage></yellow></gray>"));
                    return;
                }
                int days;
                try {
                    days = Integer.parseInt(args[3]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(Text.line(config.getPrefix() + " <red>Bitte gib eine gültige Tageszahl an.</red>"));
                    return;
                }
                if (days < 1 || days > 365) {
                    sender.sendMessage(Text.line(config.getPrefix() + " <red>Bitte gib zwischen <white>1</white> und <white>365</white> Tagen an.</red>"));
                    return;
                }
                long remaining = questManager.extendQuestCycle(target.uuid, target.name, days);
                String remStr = formatDuration(remaining);
                sender.sendMessage(Text.line(config.getPrefix() + " <green>Wochenfrist für <yellow>" + target.name + "</yellow> um <white>" + days + " Tage</white> verlängert (Restzeit: <white>" + remStr + "</white>).</green>"));
                if (target.online != null) {
                    target.online.sendMessage(Text.line(config.getPrefix() + " <green>Deine DragonEgg-Quest-Frist wurde um <white>" + days + " Tage</white> verlängert (Restzeit: <white>" + remStr + "</white>).</green>"));
                }
            }
            default -> sendQuestHelp(sender);
        }
    }

    private void handleInfo(CommandSender sender, String[] args) {
        if (!isAdmin(sender)) {
            sender.sendMessage(config.getMessage("no-permission"));
            return;
        }
        ResolvedPlayer target;
        if (args.length >= 2) {
            target = resolvePlayer(args[1]);
            if (target == null) {
                sender.sendMessage(Text.line(config.getPrefix() + " <red>Spieler <yellow>" + args[1] + "</yellow> wurde nicht gefunden!</red>"));
                return;
            }
        } else if (sender instanceof Player p) {
            target = new ResolvedPlayer(p.getUniqueId(), p.getName(), p);
        } else {
            sender.sendMessage(Text.line(config.getPrefix() + " <red>Verwendung: /dragonegg info <spieler></red>"));
            return;
        }

        boolean online = target.online != null && target.online.isOnline();
        boolean bypassed = online && bypassManager.isActive(target.online);
        DragonEggQuestManager.QuestProgress p = questManager.getProgress(target.uuid);
        boolean holding = online ? manager.holdsEgg(target.online) : (p != null && p.currentlyHolding);
        long exemptUntil = questManager.getQuestExemptUntil(target.uuid);

        sender.sendMessage(Text.line(config.getPrefix() + " <light_purple><bold>Status von " + target.name + "</bold></light_purple> <dark_gray>(" + (online ? "<green>Online" : "<gray>Offline") + "<dark_gray>)"));
        sender.sendMessage(Text.line(" <dark_gray>» <gray>Trägt Drachenei: " + (holding ? "<green>Ja" : "<red>Nein")));
        sender.sendMessage(Text.line(" <dark_gray>» <gray>Admin-Bypass: " + (bypassed ? "<aqua>Aktiv" : "<gray>Aus")));

        String exemptText;
        if (exemptUntil == Long.MAX_VALUE) {
            exemptText = "<aqua>Dauerhaft befreit</aqua>";
        } else if (exemptUntil > 0L) {
            exemptText = "<aqua>Noch " + formatDuration(exemptUntil - System.currentTimeMillis()) + "</aqua>";
        } else {
            exemptText = "<gray>Keine</gray>";
        }
        sender.sendMessage(Text.line(" <dark_gray>» <gray>Quest-Urlaub: " + exemptText));

        if (p != null) {
            String questState = p.completed ? "<green>✔ Erfüllt</green>" : "<yellow>Offen</yellow>";
            String remaining = formatDuration(questManager.getRemainingCycleMillis(p));
            long h = p.playtimeSeconds / 3600L;
            long m = (p.playtimeSeconds % 3600L) / 60L;
            sender.sendMessage(Text.line(" <dark_gray>» <gray>Wochen-Quest: " + questState + " <dark_gray>| <gray>Restzeit: <white>" + remaining + "</white>"));
            sender.sendMessage(Text.line(" <dark_gray>» <gray>Fortschritt: <aqua>" + h + "h " + m + "m/" + config.getQuestPlaytimeHours() + "h</aqua> <dark_gray>| <gold>"
                    + p.blocksBroken + "/" + config.getQuestBlocksBroken() + " Blöcke</gold> <dark_gray>| <red>"
                    + p.mobsKilled + "/" + config.getQuestMobsKilled() + " Mobs</red>"));
        } else {
            sender.sendMessage(Text.line(" <dark_gray>» <gray>Wochen-Quest: <dark_gray>Kein Eintrag vorhanden</dark_gray>"));
        }
    }

    private void handleList(CommandSender sender) {
        if (!isAdmin(sender)) {
            sender.sendMessage(config.getMessage("no-permission"));
            return;
        }

        int vaultCount = questManager.getVaultCount();
        Component header = Text.line(config.getPrefix() + " <light_purple><bold>DragonEgg-Übersicht</bold></light_purple> <dark_gray>| <gray>Vault: <white>" + vaultCount + "</white>");
        if (vaultCount > 0 && sender instanceof Player) {
            header = header.append(Text.line(" <green><bold>[Vault öffnen]</bold></green>").clickEvent(ClickEvent.runCommand("/dragonegg vault")));
        }
        sender.sendMessage(header);

        List<DragonEggQuestManager.QuestProgress> holders = new ArrayList<>();
        for (DragonEggQuestManager.QuestProgress p : questManager.getAllProgress()) {
            Player online = Bukkit.getPlayer(p.uuid);
            if (p.currentlyHolding || (online != null && manager.holdsEgg(online))) {
                holders.add(p);
            }
        }
        if (holders.isEmpty()) {
            sender.sendMessage(Text.line(" <dark_gray>» <gray>Aktuelle Träger: <dark_gray>Keine erfasst</dark_gray>"));
        } else {
            sender.sendMessage(Text.line(" <dark_gray>» <gray>Aktuelle Träger (<white>" + holders.size() + "</white>):"));
            for (DragonEggQuestManager.QuestProgress p : holders) {
                Player online = Bukkit.getPlayer(p.uuid);
                String statusTag = online != null ? "<green>Online</green>" : "<gray>Offline</gray>";
                String qTag = questManager.isQuestExempt(p.uuid) ? "<aqua>Befreit</aqua>"
                        : (p.completed ? "<green>✔</green>" : "<yellow>" + formatDuration(questManager.getRemainingCycleMillis(p)) + "</yellow>");
                sender.sendMessage(Text.line("   <dark_gray>• <yellow>" + p.lastKnownName + "</yellow> <dark_gray>(" + statusTag + "<dark_gray>) – Quest: " + qTag));
            }
        }

        Map<UUID, Long> exemptions = questManager.getActiveQuestExemptions();
        if (!exemptions.isEmpty()) {
            long now = System.currentTimeMillis();
            sender.sendMessage(Text.line(" <dark_gray>» <gray>Quest-Befreiungen (<white>" + exemptions.size() + "</white>):"));
            for (Map.Entry<UUID, Long> e : exemptions.entrySet()) {
                String name = questManager.getExemptName(e.getKey());
                String dur = e.getValue() == Long.MAX_VALUE ? "Dauerhaft" : formatDuration(e.getValue() - now);
                sender.sendMessage(Text.line("   <dark_gray>• <yellow>" + name + "</yellow> <dark_gray>– <aqua>" + dur + "</aqua>"));
            }
        }

        int pending = questManager.getPendingRemovals().size();
        if (pending > 0) {
            sender.sendMessage(Text.line(" <dark_gray>» <gray>Ausstehende Offline-Entfernungen: <yellow>" + pending + "</yellow>"));
        }
    }

    private void handleConfiscate(CommandSender sender, String[] args) {
        if (!isAdmin(sender)) {
            sender.sendMessage(config.getMessage("no-permission"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Text.line(config.getPrefix() + " <gray>Verwendung: <yellow>/dragonegg confiscate <spieler></yellow></gray>"));
            return;
        }
        ResolvedPlayer target = resolvePlayer(args[1]);
        if (target == null) {
            sender.sendMessage(Text.line(config.getPrefix() + " <red>Spieler <yellow>" + args[1] + "</yellow> wurde nicht gefunden!</red>"));
            return;
        }

        questManager.confiscateManual(target.uuid, target.name, sender.getName(), ok -> {
            if (ok) {
                sender.sendMessage(Text.line(config.getPrefix() + " <green>Drachenei von <yellow>" + target.name + "</yellow> wurde eingezogen und in den Admin-Vault gelegt.</green>"));
            } else {
                sender.sendMessage(Text.line(config.getPrefix() + " <red><yellow>" + target.name + "</yellow> trägt aktuell kein erfasstes Drachenei!</red>"));
            }
        });
    }

    private void handleBypass(CommandSender sender, String[] args) {
        if (args.length >= 3) {
            if (!sender.hasPermission(DragonEggBypassManager.PERMISSION_OTHER)) {
                sender.sendMessage(config.getMessage("no-permission"));
                return;
            }
            Boolean enable = parseToggleState(args[1].toLowerCase(Locale.ROOT));
            if (enable == null) {
                sender.sendMessage(config.getMessage("bypass-usage"));
                return;
            }
            Player target = Bukkit.getPlayer(args[2]);
            if (target == null) {
                sender.sendMessage(config.getMessage("player-not-found", Map.of("player", args[2])));
                return;
            }
            bypassManager.setExplicitActive(target.getUniqueId(), enable);
            manager.scheduleUpdatePlayer(target);
            sender.sendMessage(config.getMessage(enable ? "bypass-enabled-other" : "bypass-disabled-other",
                    Map.of("player", target.getName())));
            target.sendMessage(config.getMessage(enable ? "bypass-enabled" : "bypass-disabled"));
            return;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(config.getMessage("bypass-usage"));
            return;
        }

        if (!player.hasPermission(DragonEggBypassManager.PERMISSION)) {
            player.sendMessage(config.getMessage("no-permission"));
            return;
        }

        boolean enable;
        if (args.length == 2) {
            Boolean state = parseToggleState(args[1].toLowerCase(Locale.ROOT));
            if (state == null) {
                Player target = Bukkit.getPlayer(args[1]);
                if (target != null && player.hasPermission(DragonEggBypassManager.PERMISSION_OTHER)) {
                    boolean newToggled = !bypassManager.isActive(target);
                    bypassManager.setExplicitActive(target.getUniqueId(), newToggled);
                    manager.scheduleUpdatePlayer(target);
                    player.sendMessage(config.getMessage(newToggled ? "bypass-enabled-other" : "bypass-disabled-other",
                            Map.of("player", target.getName())));
                    target.sendMessage(config.getMessage(newToggled ? "bypass-enabled" : "bypass-disabled"));
                    return;
                }
                player.sendMessage(config.getMessage("bypass-usage"));
                return;
            }
            enable = state;
            bypassManager.setActive(player.getUniqueId(), enable);
        } else {
            enable = bypassManager.toggle(player);
        }

        manager.scheduleUpdatePlayer(player);
        player.sendMessage(config.getMessage(enable ? "bypass-enabled" : "bypass-disabled"));
    }

    private Boolean parseToggleState(String s) {
        return switch (s) {
            case "on" -> true;
            case "off" -> false;
            default -> null;
        };
    }

    private void handleVault(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(config.getMessage("only-players"));
            return;
        }
        if (!questManager.isAdmin(player)) {
            player.sendMessage(config.getMessage("no-permission"));
            return;
        }
        if (questManager.isVaultEmpty()) {
            String holder = questManager.findCurrentHolderName();
            if (holder != null) {
                player.sendMessage(config.getMessage("vault-empty-holder", Map.of("player", holder)));
            } else {
                player.sendMessage(config.getMessage("vault-empty"));
            }
            return;
        }
        DragonEggQuestGui.openVaultGui(player, questManager);
    }

    private record ResolvedPlayer(UUID uuid, String name, @Nullable Player online) {}

    private @Nullable ResolvedPlayer resolvePlayer(String input) {
        Player online = Bukkit.getPlayerExact(input);
        if (online == null) online = Bukkit.getPlayer(input);
        if (online != null) {
            return new ResolvedPlayer(online.getUniqueId(), online.getName(), online);
        }
        DragonEggQuestManager.QuestProgress p = questManager.findProgressByName(input);
        if (p != null) {
            return new ResolvedPlayer(p.uuid, p.lastKnownName, null);
        }
        UUID exemptUuid = questManager.findExemptUuidByName(input);
        if (exemptUuid != null) {
            return new ResolvedPlayer(exemptUuid, questManager.getExemptName(exemptUuid), null);
        }
        OfflinePlayer off = Bukkit.getOfflinePlayerIfCached(input);
        if (off != null && off.getUniqueId() != null) {
            return new ResolvedPlayer(off.getUniqueId(), off.getName() != null ? off.getName() : input, null);
        }
        return null;
    }

    private static String formatDuration(long millis) {
        long totalMin = Math.max(0L, millis / 60_000L);
        long days = totalMin / 1440L;
        long hours = (totalMin % 1440L) / 60L;
        long mins = totalMin % 60L;
        if (days > 0) return days + "T " + hours + "h";
        if (hours > 0) return hours + "h " + mins + "m";
        return mins + "m";
    }

    private void sendQuestHelp(CommandSender sender) {
        sender.sendMessage(Text.line(config.getPrefix() + " <gray>Verwendung: <yellow>/dragonegg quest <exempt|complete|reset|extend> <spieler> [wert]</yellow></gray>"));
    }

    private void sendHelp(CommandSender sender) {
        if (isAdmin(sender)) {
            sender.sendMessage(Text.line(config.getPrefix() + " <gray>Verwendung: <yellow>/dragonegg <bypass|vault|info|list|confiscate|quest|reload></yellow></gray>"));
        } else if (sender.hasPermission(DragonEggBypassManager.PERMISSION)) {
            sender.sendMessage(config.getMessage("bypass-usage"));
        } else {
            sender.sendMessage(config.getMessage("no-permission"));
        }
    }

    private List<String> suggestPlayers(String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        Set<String> names = new LinkedHashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            names.add(p.getName());
        }
        for (DragonEggQuestManager.QuestProgress p : questManager.getAllProgress()) {
            if (p.lastKnownName != null) names.add(p.lastKnownName);
        }
        for (UUID id : questManager.getActiveQuestExemptions().keySet()) {
            names.add(questManager.getExemptName(id));
        }
        List<String> out = new ArrayList<>();
        for (String n : names) {
            if (n.toLowerCase(Locale.ROOT).startsWith(lower)) out.add(n);
        }
        return out;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> result = new ArrayList<>();
        if (args.length == 1) {
            List<String> sub = new ArrayList<>();
            if (sender.hasPermission(DragonEggBypassManager.PERMISSION)) {
                sub.add("bypass");
            }
            if (isAdmin(sender)) {
                sub.addAll(List.of("vault", "info", "list", "confiscate", "quest", "reload"));
            }
            String p = args[0].toLowerCase(Locale.ROOT);
            for (String s : sub) {
                if (s.startsWith(p)) result.add(s);
            }
            return result;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            String p = args[1].toLowerCase(Locale.ROOT);
            if ((sub.equals("info") || sub.equals("confiscate")) && isAdmin(sender)) {
                return suggestPlayers(args[1]);
            }
            if (sub.equals("quest") && isAdmin(sender)) {
                for (String s : List.of("exempt", "complete", "reset", "extend")) {
                    if (s.startsWith(p)) result.add(s);
                }
                return result;
            }
            if (sub.equals("bypass")) {
                if (sender.hasPermission(DragonEggBypassManager.PERMISSION)) {
                    for (String s : List.of("on", "off")) {
                        if (s.startsWith(p)) result.add(s);
                    }
                }
                if (sender.hasPermission(DragonEggBypassManager.PERMISSION_OTHER)) {
                    for (Player pl : Bukkit.getOnlinePlayers()) {
                        if (pl.getName().toLowerCase(Locale.ROOT).startsWith(p)) result.add(pl.getName());
                    }
                }
                return result;
            }
        }

        if (args.length == 3) {
            if (sub.equals("bypass") && sender.hasPermission(DragonEggBypassManager.PERMISSION_OTHER)) {
                String p = args[2].toLowerCase(Locale.ROOT);
                for (Player pl : Bukkit.getOnlinePlayers()) {
                    if (pl.getName().toLowerCase(Locale.ROOT).startsWith(p)) result.add(pl.getName());
                }
                return result;
            }
            if (sub.equals("quest") && isAdmin(sender)) {
                return suggestPlayers(args[2]);
            }
        }

        if (args.length == 4 && sub.equals("quest") && isAdmin(sender)) {
            String action = args[1].toLowerCase(Locale.ROOT);
            String p = args[3].toLowerCase(Locale.ROOT);
            List<String> opts = action.equals("exempt")
                    ? List.of("3", "7", "14", "30", "perm", "off")
                    : (action.equals("extend") ? List.of("1", "3", "7", "14") : List.of());
            for (String s : opts) {
                if (s.startsWith(p)) result.add(s);
            }
            return result;
        }

        return List.of();
    }
}
