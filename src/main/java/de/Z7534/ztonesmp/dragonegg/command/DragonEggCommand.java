package de.Z7534.ztonesmp.dragonegg.command;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.dragonegg.config.DragonEggConfig;
import de.Z7534.ztonesmp.dragonegg.gui.DragonEggQuestGui;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggBypassManager;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggManager;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggQuestManager;
import de.Z7534.ztonesmp.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "bypass" -> {
                handleBypass(sender, args);
                return true;
            }
            case "vault" -> {
                handleVault(sender);
                return true;
            }
            case "reload" -> {
                if (!sender.hasPermission("dragonegg.admin")) {
                    sender.sendMessage(config.getMessage("no-permission"));
                    return true;
                }
                config.load();
                manager.scanAllOnlinePlayers();
                sender.sendMessage(config.getMessage("reloaded"));
                return true;
            }
            default -> {
                sendHelp(sender);
                return true;
            }
        }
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

    private void sendHelp(CommandSender sender) {
        if (sender.hasPermission("dragonegg.admin")) {
            sender.sendMessage(Text.line(config.getPrefix() + " <gray>Verwendung: <yellow>/dragonegg <bypass|vault|reload></yellow></gray>"));
        } else if (sender.hasPermission(DragonEggBypassManager.PERMISSION)) {
            sender.sendMessage(Text.line(config.getPrefix() + " <gray>Verwendung: <yellow>/dragonegg bypass [on|off] [spieler]</yellow></gray>"));
        } else {
            sender.sendMessage(config.getMessage("no-permission"));
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> result = new ArrayList<>();
        if (args.length == 1) {
            List<String> sub = new ArrayList<>();
            if (sender.hasPermission(DragonEggBypassManager.PERMISSION)) {
                sub.add("bypass");
            }
            if (sender.isOp() || sender.hasPermission("*") || sender.hasPermission("dragonegg.admin")) {
                sub.add("vault");
            }
            if (sender.hasPermission("dragonegg.admin")) {
                sub.add("reload");
            }
            String p = args[0].toLowerCase(Locale.ROOT);
            for (String s : sub) {
                if (s.startsWith(p)) result.add(s);
            }
            return result;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("bypass")) {
            String p = args[1].toLowerCase(Locale.ROOT);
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
        if (args.length == 3 && args[0].equalsIgnoreCase("bypass")
                && sender.hasPermission(DragonEggBypassManager.PERMISSION_OTHER)) {
            String p = args[2].toLowerCase(Locale.ROOT);
            for (Player pl : Bukkit.getOnlinePlayers()) {
                if (pl.getName().toLowerCase(Locale.ROOT).startsWith(p)) result.add(pl.getName());
            }
            return result;
        }
        return List.of();
    }
}
