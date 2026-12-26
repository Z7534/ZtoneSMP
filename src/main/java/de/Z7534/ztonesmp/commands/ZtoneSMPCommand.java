package de.Z7534.ztonesmp.commands;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.ConfigManager;
import de.Z7534.ztonesmp.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class ZtoneSMPCommand implements CommandExecutor, TabCompleter {

    private final ZtoneSMP plugin;
    private static final String PREFIX = "<gradient:#00C9FF:#92FE9D><bold>ZtoneSMP</bold></gradient> <dark_gray>»</dark_gray>";

    public ZtoneSMPCommand(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("ztonesmp.admin")) {
            sender.sendMessage(Text.line(PREFIX + " <red>Dazu hast du keine Berechtigung!</red>"));
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            long start = System.currentTimeMillis();
            plugin.reload();
            long took = System.currentTimeMillis() - start;
            sender.sendMessage(Text.line(PREFIX + " <green>Alle Konfigurationen und Module wurden erfolgreich neu geladen! <dark_gray>(<yellow>" + took + "ms</yellow>)</dark_gray></green>"));
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("backup")) {
            if (plugin.getDatabaseBackupManager() == null) {
                sender.sendMessage(Text.line(PREFIX + " <red>Kein Datenbank-Backup-Manager aktiv!</red>"));
                return true;
            }
            sender.sendMessage(Text.line(PREFIX + " <yellow>Datenbank-Backup wird asynchron erstellt...</yellow>"));
            Bukkit.getAsyncScheduler().runNow(plugin, task -> {
                plugin.getDatabaseBackupManager().createBackup();
                sender.sendMessage(Text.line(PREFIX + " <green>Datenbank-Backup wurde erfolgreich im Ordner <white>plugins/ZtoneSMP/backups/</white> erstellt!</green>"));
            });
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("status")) {
            sendStatus(sender);
            return true;
        }

        sender.sendMessage(Text.line(PREFIX + " <gray>Verwendung: <yellow>/ztonesmp reload</yellow>, <yellow>/ztonesmp backup</yellow> oder <yellow>/ztonesmp status</yellow></gray>"));
        return true;
    }

    private void sendStatus(CommandSender sender) {
        ConfigManager cfg = plugin.getConfigManager();
        sender.sendMessage(Text.line(PREFIX + " <aqua>System-Status <dark_gray>(<white>v" + plugin.getDescription().getVersion() + " · Folia</white>)</dark_gray></aqua>"));

        List<String> activeMods = new ArrayList<>();
        List<String> inactiveMods = new ArrayList<>();
        if (cfg != null) {
            addMod(activeMods, inactiveMods, "Clansystem", cfg.isClansystemEnabled());
            addMod(activeMods, inactiveMods, "ClearLag", cfg.isClearlagEnabled());
            addMod(activeMods, inactiveMods, "Deathchest", cfg.isDeathchestEnabled());
            addMod(activeMods, inactiveMods, "DragonEgg", cfg.isDragoneggEnabled());
            addMod(activeMods, inactiveMods, "ItemStacker", cfg.isItemstackerEnabled());
            addMod(activeMods, inactiveMods, "PlayRewards", cfg.isPlayrewardsEnabled());
        }
        sender.sendMessage(Text.line(" <gray>Module aktiv (<green>" + activeMods.size() + "</green>): <white>" + (activeMods.isEmpty() ? "-" : String.join(", ", activeMods)) + "</white></gray>"));
        if (!inactiveMods.isEmpty()) {
            sender.sendMessage(Text.line(" <gray>Module aus (<red>" + inactiveMods.size() + "</red>): <dark_gray>" + String.join(", ", inactiveMods) + "</dark_gray></gray>"));
        }

        String dbType = cfg != null && cfg.getStorageType() != null ? cfg.getStorageType().name() : "UNBEKANNT";
        String poolInfo = formatHikari(plugin.getDatabaseManager() != null ? plugin.getDatabaseManager().getDataSource() : null);
        sender.sendMessage(Text.line(" <gray>Datenbank: <white>" + dbType + "</white> <dark_gray>| Pool: " + poolInfo + "</dark_gray></gray>"));

        sender.sendMessage(Text.line(" <gray>Letztes Backup: " + formatLatestBackup(new File(plugin.getDataFolder(), "backups")) + "</gray>"));

        List<String> hooks = new ArrayList<>();
        for (String h : new String[]{"StonesitSMP", "StonemuteSMP", "Vault", "ProtocolLib", "PlaceholderAPI", "floodgate", "Multiverse-Core"}) {
            if (Bukkit.getPluginManager().isPluginEnabled(h)) {
                hooks.add(h);
            }
        }
        sender.sendMessage(Text.line(" <gray>Hooks: <green>" + (hooks.isEmpty() ? "Keine" : String.join(", ", hooks)) + "</green></gray>"));
    }

    private static void addMod(List<String> active, List<String> inactive, String name, boolean enabled) {
        if (enabled) active.add(name);
        else inactive.add(name);
    }

    private static String formatHikari(HikariDataSource ds) {
        if (ds == null || ds.isClosed()) {
            return "<red>offline</red>";
        }
        HikariPoolMXBean mx = ds.getHikariPoolMXBean();
        if (mx == null) {
            return "<green>aktiv</green>";
        }
        return "<green>" + mx.getActiveConnections() + " aktiv</green>, <white>" + mx.getIdleConnections()
                + " frei</white>, <gray>" + mx.getTotalConnections() + " gesamt</gray>"
                + (mx.getThreadsAwaitingConnection() > 0 ? ", <red>" + mx.getThreadsAwaitingConnection() + " wartend</red>" : "");
    }

    private static String formatLatestBackup(File backupDir) {
        if (!backupDir.exists() || !backupDir.isDirectory()) {
            return "<yellow>Kein Backup-Ordner vorhanden</yellow>";
        }
        File[] files = backupDir.listFiles(File::isFile);
        if (files == null || files.length == 0) {
            return "<yellow>Noch kein Backup erstellt</yellow>";
        }
        File latest = files[0];
        for (File f : files) {
            if (f.lastModified() > latest.lastModified()) {
                latest = f;
            }
        }
        String date = new SimpleDateFormat("dd.MM.yyyy HH:mm").format(new Date(latest.lastModified()));
        String size = String.format("%.2f MB", latest.length() / (1024.0 * 1024.0));
        return "<white>" + latest.getName() + "</white> <dark_gray>(" + date + ", " + size + ")</dark_gray>";
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("ztonesmp.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            List<String> sub = List.of("reload", "backup", "status");
            List<String> result = new ArrayList<>();
            for (String s : sub) {
                if (s.toLowerCase().startsWith(args[0].toLowerCase())) {
                    result.add(s);
                }
            }
            return result;
        }
        return List.of();
    }
}
