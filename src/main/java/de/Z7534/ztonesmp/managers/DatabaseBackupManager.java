package de.Z7534.ztonesmp.managers;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.ConfigManager;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.concurrent.TimeUnit;

public class DatabaseBackupManager {

    private final ZtoneSMP plugin;
    private final File backupDir;
    private ScheduledTask task;
    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");

    public DatabaseBackupManager(ZtoneSMP plugin) {
        this.plugin = plugin;
        this.backupDir = new File(plugin.getDataFolder(), "backups");
        if (!backupDir.exists()) {
            backupDir.mkdirs();
        }
    }

    public void start() {
        cancelTask();
        ConfigManager cfg = plugin.getConfigManager();
        if (cfg != null && !cfg.isBackupEnabled()) {
            plugin.getLogger().info("Automatisches Datenbank-Backup ist deaktiviert (Shutdown-Backup bleibt aktiv).");
            return;
        }

        long intervalMinutes = cfg != null ? Math.max(1, cfg.getBackupIntervalMinutes()) : 5;
        task = Bukkit.getAsyncScheduler().runAtFixedRate(
                plugin,
                scheduledTask -> createBackup(),
                intervalMinutes,
                intervalMinutes,
                TimeUnit.MINUTES
        );
        plugin.getLogger().info("Automatisches Datenbank-Backup aktiv (alle " + intervalMinutes + " Minuten). Zielordner: plugins/ZtoneSMP/backups/");
    }

    public void cancelTask() {
        if (task != null) {
            try {
                task.cancel();
            } catch (Throwable ignored) {
            }
            task = null;
        }
    }

    public void stop() {
        cancelTask();
        plugin.getLogger().info("Erstelle Shutdown-Datenbank-Backup...");
        createBackup();
    }

    public synchronized void createBackup() {
        try {
            if (!backupDir.exists()) {
                backupDir.mkdirs();
            }

            String timestamp = DATE_FORMAT.format(new Date());

            // 1. Clansystem SQLite Datenbank (nur im aktuellen Plugin-Verzeichnis)
            if (plugin.getDatabaseManager() != null && plugin.getDatabaseManager().getDataSource() != null) {
                String centralDbName = plugin.getConfigManager() != null ? plugin.getConfigManager().getDbFile() : "clans.db";
                if (centralDbName == null || centralDbName.isBlank()) {
                    centralDbName = "clans.db";
                }
                File baseFile = new File(centralDbName);
                String baseName = baseFile.getName().replace(".db", "");
                File targetBackup = new File(backupDir, baseName + "_" + timestamp + ".db");

                boolean success = false;
                try (Connection conn = plugin.getDatabaseManager().getConnection()) {
                    success = backupSqliteViaVacuum(conn, targetBackup);
                } catch (Exception ignored) {
                }

                if (!success) {
                    File srcFile = resolveDbFile(centralDbName);
                    if (srcFile != null && srcFile.exists()) {
                        copyFileWithWal(srcFile, targetBackup);
                        success = targetBackup.exists() && targetBackup.length() > 0;
                    }
                }
                if (success) {
                    plugin.getLogger().info("Datenbank-Backup erfolgreich erstellt: " + targetBackup.getName() + " (" + (targetBackup.length() / 1024) + " KB)");
                }
            }

            // 2. PlayRewards SQLite Datenbank (plugins/ZtoneSMP/playrewards/playrewards.db)
            File playRewardsDb = new File(plugin.getDataFolder(), "playrewards/playrewards.db");
            if (playRewardsDb.exists() && playRewardsDb.length() > 0) {
                File prTarget = new File(backupDir, "playrewards_" + timestamp + ".db");
                copyFileWithWal(playRewardsDb, prTarget);
                if (prTarget.exists() && prTarget.length() > 0) {
                    plugin.getLogger().info("PlayRewards-Datenbank-Backup erfolgreich erstellt: " + prTarget.getName() + " (" + (prTarget.length() / 1024) + " KB)");
                }
            }

            cleanOldBackups();
        } catch (Throwable t) {
            plugin.getLogger().warning("Fehler beim Erstellen des Datenbank-Backups: " + t.getMessage());
        }
    }

    private boolean backupSqliteViaVacuum(Connection conn, File target) {
        if (conn == null) return false;
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA wal_checkpoint(PASSIVE)");
            String path = target.getAbsolutePath().replace('\\', '/').replace("'", "''");
            st.execute("VACUUM INTO '" + path + "'");
            return target.exists() && target.length() > 0;
        } catch (Exception e) {
            return false;
        }
    }

    private File resolveDbFile(String rawName) {
        File candidate1 = new File(plugin.getDataFolder(), rawName);
        if (candidate1.exists()) return candidate1;
        File dataDir = new File(plugin.getDataFolder(), "data");
        File candidate2 = new File(dataDir, rawName);
        if (candidate2.exists()) return candidate2;
        return candidate1;
    }

    private void copyFileWithWal(File src, File dst) {
        try {
            if (dst.getParentFile() != null) dst.getParentFile().mkdirs();
            Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
            File wal = new File(src.getAbsolutePath() + "-wal");
            if (wal.exists()) {
                Files.copy(wal.toPath(), new File(dst.getAbsolutePath() + "-wal").toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            File shm = new File(src.getAbsolutePath() + "-shm");
            if (shm.exists()) {
                Files.copy(shm.toPath(), new File(dst.getAbsolutePath() + "-shm").toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ignored) {
        }
    }

    private void cleanOldBackups() {
        ConfigManager cfg = plugin.getConfigManager();
        int maxBackups = cfg != null ? Math.max(5, cfg.getBackupMaxCount()) : 50;
        File[] files = backupDir.listFiles((dir, name) -> name.endsWith(".db"));
        if (files != null && files.length > maxBackups) {
            Arrays.sort(files, Comparator.comparingLong(File::lastModified));
            int toDelete = files.length - maxBackups;
            for (int i = 0; i < toDelete; i++) {
                File old = files[i];
                old.delete();
                new File(old.getAbsolutePath() + "-wal").delete();
                new File(old.getAbsolutePath() + "-shm").delete();
            }
        }
    }
}
