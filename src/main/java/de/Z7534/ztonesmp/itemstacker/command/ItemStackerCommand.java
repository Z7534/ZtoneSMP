package de.Z7534.ztonesmp.itemstacker.command;

import de.Z7534.ztonesmp.itemstacker.config.ItemStackerConfig;
import de.Z7534.ztonesmp.itemstacker.manager.ItemStackerManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ItemStackerCommand implements CommandExecutor, TabCompleter {

    private final ItemStackerManager manager;
    private final ItemStackerConfig config;

    public ItemStackerCommand(ItemStackerManager manager, ItemStackerConfig config) {
        this.manager = manager;
        this.config = config;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("itemstacker.admin")) {
            sender.sendMessage(config.getMessage("no-permission"));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(config.getMessage("usage"));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "merge" -> {
                manager.mergeAllWorldsAsync(result -> sender.sendMessage(config.getMessage("merged-now", Map.of(
                        "merged", String.valueOf(result.mergedEntities()),
                        "stacks", String.valueOf(result.activeEntities())
                ))));
                return true;
            }
            case "status" -> {
                String limitStr = config.isUnlimited() ? "Unbegrenzt" : String.valueOf(config.getMaxStackSize());
                manager.collectStatsAsync(stats -> sender.sendMessage(config.getMessage("status", Map.of(
                        "radius", String.valueOf(config.getMergeRadius()),
                        "limit", limitStr,
                        "entities", String.valueOf(stats.entityCount()),
                        "total", String.valueOf(stats.totalItems())
                ))));
                return true;
            }
            case "reload" -> {
                config.load();
                manager.start();
                manager.refreshAllDisplaysAsync();
                sender.sendMessage(config.getMessage("reloaded"));
                return true;
            }
            default -> {
                sender.sendMessage(config.getMessage("usage"));
                return true;
            }
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("itemstacker.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> result = new ArrayList<>();
            for (String s : List.of("merge", "status", "reload")) {
                if (s.startsWith(prefix)) {
                    result.add(s);
                }
            }
            return result;
        }
        return List.of();
    }
}
