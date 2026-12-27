package de.Z7534.ztonesmp.clansystem.managers;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.*;
import de.Z7534.ztonesmp.clansystem.storage.MariaDbDialect;
import de.Z7534.ztonesmp.clansystem.storage.SqlDialect;
import de.Z7534.ztonesmp.clansystem.storage.SqliteDialect;
import de.Z7534.ztonesmp.clansystem.storage.StorageType;
import de.Z7534.ztonesmp.clansystem.utils.ItemSerializer;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.Date;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class DatabaseManager {

    private final ZtoneSMP plugin;
    private HikariDataSource dataSource;
    private String tablePrefix;
    private SqlDialect dialect;
    private ExecutorService dbExecutor;
    private ScheduledTask backupTask;

    public DatabaseManager(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    public boolean connect() {
        ConfigManager config = plugin.getConfigManager();
        tablePrefix = config.getDbTablePrefix();
        dialect = createDialect(config.getStorageType());

        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }

            HikariConfig hikariConfig = new HikariConfig();
            dialect.configureDataSource(hikariConfig, config, plugin.getDataFolder());
            dataSource = new HikariDataSource(hikariConfig);
            dbExecutor = createExecutor();

            try (Connection conn = dataSource.getConnection()) {
                dialect.afterConnect(conn);
            }

            plugin.getLogger().info("Datenbankverbindung hergestellt! (" + dialect.type() + ")");
            return true;

        } catch (Exception e) {
            plugin.getLogger().severe("Fehler beim Verbinden zur Datenbank: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    private ExecutorService createExecutor() {
        AtomicInteger counter = new AtomicInteger(1);
        ThreadFactory threadFactory = runnable -> {
            Thread thread = new Thread(runnable, "ZtoneSMP-DB-" + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        };
        return Executors.newCachedThreadPool(threadFactory);
    }

    private SqlDialect createDialect(StorageType storageType) {
        if (storageType == StorageType.MARIADB) {
            return new MariaDbDialect();
        }
        return new SqliteDialect();
    }

    public void disconnect() {
        stopBackupTask();
        if (dbExecutor != null && !dbExecutor.isShutdown()) {
            dbExecutor.shutdown();
            try {
                if (!dbExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    dbExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                dbExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            plugin.getLogger().info("Datenbankverbindung geschlossen.");
        }
    }

    public HikariDataSource getDataSource() {
        return dataSource;
    }

    public ZtoneSMP getPlugin() {
        return plugin;
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public void createTables() {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "clans (" +
                            "id " + dialect.autoIncrementPrimaryKey() + "," +
                            "name VARCHAR(32) UNIQUE NOT NULL," +
                            "suffix VARCHAR(32) DEFAULT ''," +
                            "kills INT DEFAULT 0," +
                            "leader_uuid VARCHAR(36) NOT NULL," +
                            "created_at BIGINT NOT NULL," +
                            "join_type VARCHAR(16) DEFAULT 'INVITE'," +
                            "icon VARCHAR(64) DEFAULT 'SHIELD'," +
                            "glow_enabled INTEGER DEFAULT 0," +
                            "glow_color VARCHAR(32) DEFAULT 'WHITE'," +
                            "name_color VARCHAR(8) DEFAULT '&f'," +
                            "name_strikethrough INTEGER DEFAULT 0," +
                            "gradient_enabled INTEGER DEFAULT 0," +
                            "gradient_color_start VARCHAR(9) DEFAULT '#FF0000'," +
                            "gradient_color_end VARCHAR(9) DEFAULT '#0000FF'," +
                            "balance DOUBLE DEFAULT 0.0" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "members (" +
                            "clan_id INT NOT NULL," +
                            "player_uuid VARCHAR(36) NOT NULL," +
                            "rank_id INT NOT NULL," +
                            "joined_at BIGINT NOT NULL," +
                            "PRIMARY KEY (player_uuid)," +
                            "FOREIGN KEY (clan_id) REFERENCES " + tablePrefix + "clans(id) ON DELETE CASCADE" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "ranks (" +
                            "id " + dialect.autoIncrementPrimaryKey() + "," +
                            "clan_id INT NOT NULL," +
                            "name VARCHAR(32) NOT NULL," +
                            "priority INT DEFAULT 0," +
                            "permissions TEXT," +
                            "FOREIGN KEY (clan_id) REFERENCES " + tablePrefix + "clans(id) ON DELETE CASCADE" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "homes (" +
                            "id " + dialect.autoIncrementPrimaryKey() + "," +
                            "clan_id INT NOT NULL," +
                            "name VARCHAR(32) NOT NULL," +
                            "world VARCHAR(64) NOT NULL," +
                            "x DOUBLE NOT NULL," +
                            "y DOUBLE NOT NULL," +
                            "z DOUBLE NOT NULL," +
                            "yaw FLOAT NOT NULL," +
                            "pitch FLOAT NOT NULL," +
                            "UNIQUE (clan_id, name)," +
                            "FOREIGN KEY (clan_id) REFERENCES " + tablePrefix + "clans(id) ON DELETE CASCADE" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "warps (" +
                            "id " + dialect.autoIncrementPrimaryKey() + "," +
                            "clan_id INT NOT NULL," +
                            "name VARCHAR(32) NOT NULL," +
                            "world VARCHAR(64) NOT NULL," +
                            "x DOUBLE NOT NULL," +
                            "y DOUBLE NOT NULL," +
                            "z DOUBLE NOT NULL," +
                            "yaw FLOAT NOT NULL," +
                            "pitch FLOAT NOT NULL," +
                            "visible_to_allies INTEGER DEFAULT 0," +
                            "UNIQUE (clan_id, name)," +
                            "FOREIGN KEY (clan_id) REFERENCES " + tablePrefix + "clans(id) ON DELETE CASCADE" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "chests (" +
                            "clan_id INT PRIMARY KEY," +
                            "contents TEXT," +
                            "FOREIGN KEY (clan_id) REFERENCES " + tablePrefix + "clans(id) ON DELETE CASCADE" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "chest_logs (" +
                            "id " + dialect.autoIncrementPrimaryKey() + "," +
                            "clan_id INT NOT NULL," +
                            "player_uuid VARCHAR(36) NOT NULL," +
                            "action VARCHAR(16) NOT NULL," +
                            "item_data TEXT," +
                            "timestamp BIGINT NOT NULL," +
                            "FOREIGN KEY (clan_id) REFERENCES " + tablePrefix + "clans(id) ON DELETE CASCADE" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "activity_logs (" +
                            "id " + dialect.autoIncrementPrimaryKey() + "," +
                            "clan_id INT NOT NULL," +
                            "actor_uuid VARCHAR(36)," +
                            "actor_name VARCHAR(64) NOT NULL," +
                            "category VARCHAR(24) NOT NULL," +
                            "action VARCHAR(32) NOT NULL," +
                            "details TEXT," +
                            "timestamp BIGINT NOT NULL," +
                            "FOREIGN KEY (clan_id) REFERENCES " + tablePrefix + "clans(id) ON DELETE CASCADE" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "weekly_quests (" +
                            "clan_id INT NOT NULL," +
                            "week_key VARCHAR(16) NOT NULL," +
                            "quest_type VARCHAR(32) NOT NULL," +
                            "target BIGINT NOT NULL," +
                            "progress BIGINT NOT NULL DEFAULT 0," +
                            "completed INTEGER NOT NULL DEFAULT 0," +
                            "completed_at BIGINT NOT NULL DEFAULT 0," +
                            "PRIMARY KEY (clan_id, week_key, quest_type)," +
                            "FOREIGN KEY (clan_id) REFERENCES " + tablePrefix + "clans(id) ON DELETE CASCADE" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "alliances (" +
                            "clan_id_a INT NOT NULL," +
                            "clan_id_b INT NOT NULL," +
                            "created_at BIGINT NOT NULL," +
                            "PRIMARY KEY (clan_id_a, clan_id_b)," +
                            "FOREIGN KEY (clan_id_a) REFERENCES " + tablePrefix + "clans(id) ON DELETE CASCADE," +
                            "FOREIGN KEY (clan_id_b) REFERENCES " + tablePrefix + "clans(id) ON DELETE CASCADE" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "cooldowns (" +
                            "player_uuid VARCHAR(36) NOT NULL," +
                            "cooldown_type VARCHAR(32) NOT NULL," +
                            "expires_at BIGINT NOT NULL," +
                            "PRIMARY KEY (player_uuid, cooldown_type)" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "bank_transactions (" +
                            "id " + dialect.autoIncrementPrimaryKey() + "," +
                            "clan_id INT NOT NULL," +
                            "player_uuid VARCHAR(36) NOT NULL," +
                            "player_name VARCHAR(32) NOT NULL," +
                            "action VARCHAR(16) NOT NULL," +
                            "amount DOUBLE NOT NULL," +
                            "timestamp BIGINT NOT NULL," +
                            "FOREIGN KEY (clan_id) REFERENCES " + tablePrefix + "clans(id) ON DELETE CASCADE" +
                            ")"
            );

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS " + tablePrefix + "metadata (" +
                            "meta_key VARCHAR(64) PRIMARY KEY," +
                            "meta_value TEXT" +
                            ")"
            );

            ensureColumn(conn, tablePrefix + "clans", "kills", "INT DEFAULT 0");
            ensureColumn(conn, tablePrefix + "clans", "icon", "VARCHAR(64) DEFAULT 'SHIELD'");
            ensureColumn(conn, tablePrefix + "clans", "glow_enabled", "INTEGER DEFAULT 0");
            ensureColumn(conn, tablePrefix + "clans", "glow_color", "VARCHAR(32) DEFAULT 'WHITE'");
            ensureColumn(conn, tablePrefix + "clans", "name_color", "VARCHAR(8) DEFAULT '&f'");
            ensureColumn(conn, tablePrefix + "clans", "name_strikethrough", "INTEGER DEFAULT 0");
            ensureColumn(conn, tablePrefix + "clans", "gradient_enabled", "INTEGER DEFAULT 0");
            ensureColumn(conn, tablePrefix + "clans", "gradient_color_start", "VARCHAR(9) DEFAULT '#FF0000'");
            ensureColumn(conn, tablePrefix + "clans", "gradient_color_end", "VARCHAR(9) DEFAULT '#0000FF'");
            ensureColumn(conn, tablePrefix + "clans", "balance", "DOUBLE DEFAULT 0.0");
            ensureColumn(conn, tablePrefix + "clans", "clan_pvp_enabled", "INTEGER DEFAULT 0");
            ensureColumn(conn, tablePrefix + "clans", "ally_pvp_enabled", "INTEGER DEFAULT 0");
            ensureColumn(conn, tablePrefix + "clans", "inactivity_exempt", "INTEGER DEFAULT 0");
            ensureColumn(conn, tablePrefix + "members", "last_seen", "BIGINT DEFAULT 0");

            plugin.getLogger().info("Datenbanktabellen erstellt/überprüft.");

        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Erstellen der Tabellen: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void ensureColumn(Connection conn, String table, String column, String definition) {
        try {
            if (!dialect.hasColumn(conn, table, column)) {
                try (Statement stmt = conn.createStatement()) {
                    stmt.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
                }
                plugin.getLogger().info("Spalte '" + column + "' zu Tabelle '" + table + "' hinzugefügt.");
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Konnte Spalte '" + column + "' nicht zu '" + table + "' hinzufügen: " + e.getMessage());
        }
    }

    public CompletableFuture<Integer> createClan(Clan clan) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "INSERT INTO " + tablePrefix + "clans (name, suffix, kills, leader_uuid, created_at, join_type, icon, glow_enabled, glow_color, name_color, name_strikethrough, gradient_enabled, gradient_color_start, gradient_color_end, balance, clan_pvp_enabled, ally_pvp_enabled) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setString(1, clan.getName());
                ps.setString(2, clan.getSuffix());
                ps.setInt(3, clan.getKills());
                ps.setString(4, clan.getLeaderUuid().toString());
                ps.setLong(5, clan.getCreatedAt());
                ps.setString(6, clan.getJoinType().name());
                ps.setString(7, clan.getIcon());
                ps.setInt(8, clan.isGlowEnabled() ? 1 : 0);
                ps.setString(9, clan.getGlowColor());
                ps.setString(10, clan.getNameColor());
                ps.setInt(11, clan.isNameStrikethrough() ? 1 : 0);
                ps.setInt(12, clan.isGradientEnabled() ? 1 : 0);
                ps.setString(13, clan.getGradientColorStart());
                ps.setString(14, clan.getGradientColorEnd());
                ps.setDouble(15, clan.getBalance());
                ps.setInt(16, clan.isClanPvpEnabled() ? 1 : 0);
                ps.setInt(17, clan.isAllyPvpEnabled() ? 1 : 0);

                ps.executeUpdate();

                ResultSet rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    return rs.getInt(1);
                }

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Erstellen des Clans: " + e.getMessage());
                e.printStackTrace();
            }
            return -1;
        }, dbExecutor);
    }

    public CompletableFuture<Void> updateClan(Clan clan) {
        return CompletableFuture.runAsync(() -> {
            String sql = "UPDATE " + tablePrefix + "clans SET name = ?, suffix = ?, kills = ?, leader_uuid = ?, join_type = ?, icon = ?, glow_enabled = ?, glow_color = ?, name_color = ?, name_strikethrough = ?, gradient_enabled = ?, gradient_color_start = ?, gradient_color_end = ?, balance = ?, clan_pvp_enabled = ?, ally_pvp_enabled = ?, inactivity_exempt = ? WHERE id = ?";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, clan.getName());
                ps.setString(2, clan.getSuffix());
                ps.setInt(3, clan.getKills());
                ps.setString(4, clan.getLeaderUuid().toString());
                ps.setString(5, clan.getJoinType().name());
                ps.setString(6, clan.getIcon());
                ps.setInt(7, clan.isGlowEnabled() ? 1 : 0);
                ps.setString(8, clan.getGlowColor());
                ps.setString(9, clan.getNameColor());
                ps.setInt(10, clan.isNameStrikethrough() ? 1 : 0);
                ps.setInt(11, clan.isGradientEnabled() ? 1 : 0);
                ps.setString(12, clan.getGradientColorStart());
                ps.setString(13, clan.getGradientColorEnd());
                ps.setDouble(14, clan.getBalance());
                ps.setInt(15, clan.isClanPvpEnabled() ? 1 : 0);
                ps.setInt(16, clan.isAllyPvpEnabled() ? 1 : 0);
                ps.setInt(17, clan.isInactivityExempt() ? 1 : 0);
                ps.setInt(18, clan.getId());

                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Aktualisieren des Clans: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> deleteClan(int clanId) {
        return CompletableFuture.runAsync(() -> {
            String sql = "DELETE FROM " + tablePrefix + "clans WHERE id = ?";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, clanId);
                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Löschen des Clans: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public List<Clan> loadAllClans() {
        List<Clan> clans = new ArrayList<>();
        String sql = "SELECT * FROM " + tablePrefix + "clans";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Clan clan = new Clan(
                        rs.getInt("id"),
                        rs.getString("name"),
                        UUID.fromString(rs.getString("leader_uuid"))
                );
                clan.setSuffix(rs.getString("suffix"));
                clan.setKills(rs.getInt("kills"));
                clan.setBalance(rs.getDouble("balance"));
                clan.setCreatedAt(rs.getLong("created_at"));
                clan.setIcon(rs.getString("icon"));
                clan.setGlowEnabled(rs.getInt("glow_enabled") == 1);
                clan.setGlowColor(rs.getString("glow_color"));
                clan.setNameColor(rs.getString("name_color"));
                clan.setNameStrikethrough(rs.getInt("name_strikethrough") == 1);
                clan.setGradientEnabled(rs.getInt("gradient_enabled") == 1);
                clan.setGradientColorStart(rs.getString("gradient_color_start"));
                clan.setGradientColorEnd(rs.getString("gradient_color_end"));
                try {
                    clan.setJoinType(Clan.JoinType.valueOf(rs.getString("join_type")));
                } catch (Exception e) {
                    clan.setJoinType(Clan.JoinType.INVITE);
                }
                try {
                    clan.setClanPvpEnabled(rs.getInt("clan_pvp_enabled") == 1);
                } catch (Exception ignored) {}
                try {
                    clan.setAllyPvpEnabled(rs.getInt("ally_pvp_enabled") == 1);
                } catch (Exception ignored) {}
                try {
                    clan.setInactivityExempt(rs.getInt("inactivity_exempt") == 1);
                } catch (Exception ignored) {}

                loadRanksForClan(conn, clan);
                loadMembersForClan(conn, clan);
                loadHomesForClan(conn, clan);
                loadWarpsForClan(conn, clan);
                loadChestForClan(conn, clan);
                loadAlliancesForClan(conn, clan);

                clans.add(clan);
            }

        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Laden der Clans: " + e.getMessage());
            e.printStackTrace();
        }

        return clans;
    }

    private void loadRanksForClan(Connection conn, Clan clan) throws SQLException {
        String sql = "SELECT * FROM " + tablePrefix + "ranks WHERE clan_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clan.getId());
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                ClanRank rank = new ClanRank(
                        rs.getInt("id"),
                        rs.getInt("clan_id"),
                        rs.getString("name"),
                        rs.getInt("priority")
                );
                rank.permissionsFromString(rs.getString("permissions"));
                clan.addRank(rank);
            }
        }
    }

    private void loadMembersForClan(Connection conn, Clan clan) throws SQLException {
        String sql = "SELECT * FROM " + tablePrefix + "members WHERE clan_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clan.getId());
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                long lastSeenVal = 0L;
                try {
                    lastSeenVal = rs.getLong("last_seen");
                } catch (SQLException ignored) {}
                ClanMember member = new ClanMember(
                        UUID.fromString(rs.getString("player_uuid")),
                        rs.getInt("clan_id"),
                        rs.getInt("rank_id"),
                        rs.getLong("joined_at"),
                        lastSeenVal
                );

                ClanRank rank = clan.getRank(member.getRankId());
                member.setRank(rank);
                member.setLeader(clan.isLeader(member.getUuid()));

                clan.addMember(member);
            }
        }
    }

    private void loadHomesForClan(Connection conn, Clan clan) throws SQLException {
        String sql = "SELECT * FROM " + tablePrefix + "homes WHERE clan_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clan.getId());
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                ClanHome home = new ClanHome(
                        rs.getInt("id"),
                        rs.getInt("clan_id"),
                        rs.getString("name"),
                        rs.getString("world"),
                        rs.getDouble("x"),
                        rs.getDouble("y"),
                        rs.getDouble("z"),
                        rs.getFloat("yaw"),
                        rs.getFloat("pitch")
                );
                clan.addHome(home);
            }
        }
    }

    private void loadWarpsForClan(Connection conn, Clan clan) throws SQLException {
        String sql = "SELECT * FROM " + tablePrefix + "warps WHERE clan_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clan.getId());
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                ClanWarp warp = new ClanWarp(
                        rs.getInt("id"),
                        rs.getInt("clan_id"),
                        rs.getString("name"),
                        rs.getString("world"),
                        rs.getDouble("x"),
                        rs.getDouble("y"),
                        rs.getDouble("z"),
                        rs.getFloat("yaw"),
                        rs.getFloat("pitch"),
                        rs.getBoolean("visible_to_allies")
                );
                clan.addWarp(warp);
            }
        }
    }

    private void loadChestForClan(Connection conn, Clan clan) throws SQLException {
        String sql = "SELECT contents FROM " + tablePrefix + "chests WHERE clan_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clan.getId());
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                String contents = rs.getString("contents");
                if (contents != null && !contents.isEmpty()) {
                    ItemStack[] items = ItemSerializer.deserialize(contents);
                    clan.setChestContents(items);
                }
            }
        }

        int expectedSize = plugin.getConfigManager().getChestSize();
        if (clan.getChestSize() < expectedSize) {
            clan.resizeChest(expectedSize);
        }
    }

    private void loadAlliancesForClan(Connection conn, Clan clan) throws SQLException {
        String sql = "SELECT clan_id_a, clan_id_b FROM " + tablePrefix + "alliances WHERE clan_id_a = ? OR clan_id_b = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clan.getId());
            ps.setInt(2, clan.getId());
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                int idA = rs.getInt("clan_id_a");
                int idB = rs.getInt("clan_id_b");
                int allyId = (idA == clan.getId()) ? idB : idA;
                clan.addAlly(allyId);
            }
        }
    }

    public CompletableFuture<Integer> createRank(ClanRank rank) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "INSERT INTO " + tablePrefix + "ranks (clan_id, name, priority, permissions) VALUES (?, ?, ?, ?)";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setInt(1, rank.getClanId());
                ps.setString(2, rank.getName());
                ps.setInt(3, rank.getPriority());
                ps.setString(4, rank.permissionsToString());

                ps.executeUpdate();

                ResultSet rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    return rs.getInt(1);
                }

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Erstellen des Rangs: " + e.getMessage());
                e.printStackTrace();
            }
            return -1;
        }, dbExecutor);
    }

    public CompletableFuture<Void> updateRank(ClanRank rank) {
        return CompletableFuture.runAsync(() -> {
            String sql = "UPDATE " + tablePrefix + "ranks SET name = ?, priority = ?, permissions = ? WHERE id = ?";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, rank.getName());
                ps.setInt(2, rank.getPriority());
                ps.setString(3, rank.permissionsToString());
                ps.setInt(4, rank.getId());

                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Aktualisieren des Rangs: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> deleteRank(int rankId) {
        return CompletableFuture.runAsync(() -> {
            String sql = "DELETE FROM " + tablePrefix + "ranks WHERE id = ?";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, rankId);
                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Löschen des Rangs: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> addMember(ClanMember member) {
        return CompletableFuture.runAsync(() -> {
            String sql = "INSERT INTO " + tablePrefix + "members (clan_id, player_uuid, rank_id, joined_at, last_seen) VALUES (?, ?, ?, ?, ?)";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, member.getClanId());
                ps.setString(2, member.getUuid().toString());
                ps.setInt(3, member.getRankId());
                ps.setLong(4, member.getJoinedAt());
                ps.setLong(5, member.getLastSeen() > 0L ? member.getLastSeen() : System.currentTimeMillis());

                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Hinzufügen des Mitglieds: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> updateMemberLastSeen(UUID playerUuid, long lastSeen) {
        return CompletableFuture.runAsync(() -> {
            String sql = "UPDATE " + tablePrefix + "members SET last_seen = ? WHERE player_uuid = ?";
            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, lastSeen);
                ps.setString(2, playerUuid.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().warning("Fehler beim Aktualisieren von last_seen: " + e.getMessage());
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> updateMember(ClanMember member) {
        return CompletableFuture.runAsync(() -> {
            String sql = "UPDATE " + tablePrefix + "members SET rank_id = ? WHERE player_uuid = ?";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, member.getRankId());
                ps.setString(2, member.getUuid().toString());

                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Aktualisieren des Mitglieds: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> removeMember(UUID uuid) {
        return CompletableFuture.runAsync(() -> {
            String sql = "DELETE FROM " + tablePrefix + "members WHERE player_uuid = ?";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, uuid.toString());
                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Entfernen des Mitglieds: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Integer> saveHome(ClanHome home) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = dialect.upsert(
                    "INSERT INTO " + tablePrefix + "homes (clan_id, name, world, x, y, z, yaw, pitch) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[]{"clan_id", "name"},
                    new String[]{"world", "x", "y", "z", "yaw", "pitch"});

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setInt(1, home.getClanId());
                ps.setString(2, home.getName());
                ps.setString(3, home.getWorldName());
                ps.setDouble(4, home.getX());
                ps.setDouble(5, home.getY());
                ps.setDouble(6, home.getZ());
                ps.setFloat(7, home.getYaw());
                ps.setFloat(8, home.getPitch());

                ps.executeUpdate();

                ResultSet rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    return rs.getInt(1);
                }

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Speichern des Homes: " + e.getMessage());
                e.printStackTrace();
            }
            return home.getId();
        }, dbExecutor);
    }

    public CompletableFuture<Void> deleteHome(int clanId, String name) {
        return CompletableFuture.runAsync(() -> {
            String sql = "DELETE FROM " + tablePrefix + "homes WHERE clan_id = ? AND name = ?";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, clanId);
                ps.setString(2, name);
                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Löschen des Homes: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Integer> saveWarp(ClanWarp warp) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = dialect.upsert(
                    "INSERT INTO " + tablePrefix + "warps (clan_id, name, world, x, y, z, yaw, pitch, visible_to_allies) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[]{"clan_id", "name"},
                    new String[]{"world", "x", "y", "z", "yaw", "pitch", "visible_to_allies"});

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setInt(1, warp.getClanId());
                ps.setString(2, warp.getName());
                ps.setString(3, warp.getWorldName());
                ps.setDouble(4, warp.getX());
                ps.setDouble(5, warp.getY());
                ps.setDouble(6, warp.getZ());
                ps.setFloat(7, warp.getYaw());
                ps.setFloat(8, warp.getPitch());
                ps.setBoolean(9, warp.isVisibleToAllies());

                ps.executeUpdate();

                ResultSet rs = ps.getGeneratedKeys();
                if (rs.next()) {
                    return rs.getInt(1);
                }

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Speichern des Warps: " + e.getMessage());
                e.printStackTrace();
            }
            return warp.getId();
        }, dbExecutor);
    }

    public CompletableFuture<Void> deleteWarp(int clanId, String name) {
        return CompletableFuture.runAsync(() -> {
            String sql = "DELETE FROM " + tablePrefix + "warps WHERE clan_id = ? AND name = ?";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, clanId);
                ps.setString(2, name);
                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Löschen des Warps: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> saveChest(int clanId, ItemStack[] contents) {
        if (contents == null) {
            return CompletableFuture.completedFuture(null);
        }
        String serialized = ItemSerializer.serialize(contents);
        if (serialized == null || serialized.isEmpty()) {
            boolean hasItems = false;
            for (ItemStack is : contents) {
                if (is != null && !is.getType().isAir()) {
                    hasItems = true;
                    break;
                }
            }
            if (hasItems) {
                plugin.getLogger().severe("WARNUNG: Truheninhalt von Clan " + clanId + " konnte nicht serialisiert werden! Speichern abgebrochen.");
                return CompletableFuture.completedFuture(null);
            }
        }
        return CompletableFuture.runAsync(() -> {
            String sql = dialect.upsert(
                    "INSERT INTO " + tablePrefix + "chests (clan_id, contents) VALUES (?, ?)",
                    new String[]{"clan_id"},
                    new String[]{"contents"});

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, clanId);
                ps.setString(2, serialized);

                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Speichern der Truhe: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public void saveChestSync(int clanId, ItemStack[] contents) {
        if (contents == null) return;
        String serialized = ItemSerializer.serialize(contents);
        if (serialized == null || serialized.isEmpty()) {
            for (ItemStack is : contents) {
                if (is != null && !is.getType().isAir()) {
                    plugin.getLogger().severe("WARNUNG: Truheninhalt von Clan " + clanId + " konnte nicht serialisiert werden! Synchrones Speichern abgebrochen.");
                    return;
                }
            }
        }
        String sql = dialect.upsert(
                "INSERT INTO " + tablePrefix + "chests (clan_id, contents) VALUES (?, ?)",
                new String[]{"clan_id"},
                new String[]{"contents"});

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, clanId);
            ps.setString(2, serialized);

            ps.executeUpdate();

        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim synchronen Speichern der Truhe: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public CompletableFuture<Void> logChestAction(int clanId, UUID playerUuid, String action, ItemStack item) {
        final String serializedItem = item != null ? ItemSerializer.serializeItem(item) : null;
        return CompletableFuture.runAsync(() -> {
            String sql = "INSERT INTO " + tablePrefix + "chest_logs (clan_id, player_uuid, action, item_data, timestamp) VALUES (?, ?, ?, ?, ?)";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, clanId);
                ps.setString(2, playerUuid.toString());
                ps.setString(3, action);
                ps.setString(4, serializedItem);
                ps.setLong(5, System.currentTimeMillis());

                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Loggen der Chest-Aktion: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> createAlliance(int clanIdA, int clanIdB) {
        return CompletableFuture.runAsync(() -> {
            int first = Math.min(clanIdA, clanIdB);
            int second = Math.max(clanIdA, clanIdB);

            String sql = dialect.upsert(
                    "INSERT INTO " + tablePrefix + "alliances (clan_id_a, clan_id_b, created_at) VALUES (?, ?, ?)",
                    new String[]{"clan_id_a", "clan_id_b"},
                    new String[]{"created_at"});

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, first);
                ps.setInt(2, second);
                ps.setLong(3, System.currentTimeMillis());

                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Erstellen der Allianz: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> deleteAlliance(int clanIdA, int clanIdB) {
        return CompletableFuture.runAsync(() -> {
            String sql = "DELETE FROM " + tablePrefix + "alliances WHERE (clan_id_a = ? AND clan_id_b = ?) OR (clan_id_a = ? AND clan_id_b = ?)";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, clanIdA);
                ps.setInt(2, clanIdB);
                ps.setInt(3, clanIdB);
                ps.setInt(4, clanIdA);

                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Löschen der Allianz: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> setCooldown(UUID uuid, String type, long expiresAt) {
        return CompletableFuture.runAsync(() -> {
            String sql = dialect.upsert(
                    "INSERT INTO " + tablePrefix + "cooldowns (player_uuid, cooldown_type, expires_at) VALUES (?, ?, ?)",
                    new String[]{"player_uuid", "cooldown_type"},
                    new String[]{"expires_at"});

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, uuid.toString());
                ps.setString(2, type);
                ps.setLong(3, expiresAt);

                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Setzen des Cooldowns: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public long getCooldown(UUID uuid, String type) {
        String sql = "SELECT expires_at FROM " + tablePrefix + "cooldowns WHERE player_uuid = ? AND cooldown_type = ?";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, uuid.toString());
            ps.setString(2, type);

            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getLong("expires_at");
            }

        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Abrufen des Cooldowns: " + e.getMessage());
            e.printStackTrace();
        }

        return 0;
    }

    public CompletableFuture<Void> clearCooldown(UUID uuid, String type) {
        return CompletableFuture.runAsync(() -> {
            String sql = "DELETE FROM " + tablePrefix + "cooldowns WHERE player_uuid = ? AND cooldown_type = ?";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, uuid.toString());
                ps.setString(2, type);
                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Löschen des Cooldowns: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> clearExpiredCooldowns() {
        return CompletableFuture.runAsync(() -> {
            String sql = "DELETE FROM " + tablePrefix + "cooldowns WHERE expires_at < ?";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setLong(1, System.currentTimeMillis());
                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Löschen abgelaufener Cooldowns: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> logBankTransaction(ClanBankTransaction tx) {
        return logBankTransaction(tx.getClanId(), tx.getPlayerUuid(), tx.getPlayerName(), tx.getType(), tx.getAmount());
    }

    public CompletableFuture<Void> logBankTransaction(int clanId, UUID playerUuid, String playerName, ClanBankTransaction.Type type, double amount) {
        if (plugin.getActivityLogManager() != null
                && (playerName == null || !playerName.startsWith("Clan-Quest"))) {
            String amountStr = plugin.getEconomyManager() != null
                    ? plugin.getEconomyManager().format(Math.abs(amount))
                    : String.format(java.util.Locale.GERMANY, "%,.2f $", Math.abs(amount));
            String actor = playerName != null ? playerName : "System";
            switch (type) {
                case DEPOSIT -> plugin.getActivityLogManager().logBank(clanId, playerUuid, actor, "BANK_DEPOSIT", "+" + amountStr);
                case WITHDRAW -> plugin.getActivityLogManager().logBank(clanId, playerUuid, actor, "BANK_WITHDRAW", "-" + amountStr);
                case TAX -> plugin.getActivityLogManager().logBank(clanId, playerUuid, "Steuern", "BANK_TAX", "Steuerabbuchung: -" + amountStr);
                case ADMIN_SET -> plugin.getActivityLogManager().logBank(clanId, playerUuid, actor, "BANK_ADMIN", "Admin setzte Kasse auf " + (amount < 0 ? "-" : "") + amountStr);
                case ADMIN_GIVE -> plugin.getActivityLogManager().logBank(clanId, playerUuid, actor, "BANK_ADMIN", "Admin fügte +" + amountStr + " hinzu");
                case ADMIN_TAKE -> plugin.getActivityLogManager().logBank(clanId, playerUuid, actor, "BANK_ADMIN", "Admin zog -" + amountStr + " ab");
            }
        }
        return CompletableFuture.runAsync(() -> {
            String sql = "INSERT INTO " + tablePrefix + "bank_transactions (clan_id, player_uuid, player_name, action, amount, timestamp) VALUES (?, ?, ?, ?, ?, ?)";

            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, clanId);
                ps.setString(2, (playerUuid != null ? playerUuid : new UUID(0L, 0L)).toString());
                ps.setString(3, playerName != null ? playerName : "Unbekannt");
                ps.setString(4, type.name());
                ps.setDouble(5, amount);
                ps.setLong(6, System.currentTimeMillis());

                ps.executeUpdate();

            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Loggen der Bank-Transaktion: " + e.getMessage());
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public List<ClanBankTransaction> loadBankTransactions(int clanId, int limit) {
        List<ClanBankTransaction> list = new ArrayList<>();
        String sql = "SELECT * FROM " + tablePrefix + "bank_transactions WHERE clan_id = ? ORDER BY timestamp DESC LIMIT ?";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, clanId);
            ps.setInt(2, limit);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String uuidStr = rs.getString("player_uuid");
                    UUID uuid = null;
                    if (uuidStr != null && !uuidStr.isEmpty()) {
                        try {
                            uuid = UUID.fromString(uuidStr);
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    ClanBankTransaction.Type txType;
                    try {
                        txType = ClanBankTransaction.Type.valueOf(rs.getString("action"));
                    } catch (IllegalArgumentException | NullPointerException ex) {
                        continue;
                    }
                    ClanBankTransaction tx = new ClanBankTransaction(
                            rs.getInt("id"),
                            rs.getInt("clan_id"),
                            uuid,
                            rs.getString("player_name"),
                            txType,
                            rs.getDouble("amount"),
                            rs.getLong("timestamp")
                    );
                    list.add(tx);
                }
            }

        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Laden der Bank-Transaktionen: " + e.getMessage());
            e.printStackTrace();
        }

        return list;
    }

    public String getTablePrefix() {
        return tablePrefix;
    }

    public SqlDialect getDialect() {
        return dialect;
    }

    public void startBackupTask() {
        stopBackupTask();
        backupTask = Bukkit.getAsyncScheduler().runAtFixedRate(plugin, task -> performBackup(), 5L, 5L, TimeUnit.MINUTES);
        plugin.getLogger().info("Automatischer 5-Minuten Datenbank-Backup-Task gestartet.");
    }

    public void stopBackupTask() {
        if (backupTask != null) {
            backupTask.cancel();
            backupTask = null;
        }
    }

    public void performBackup() {
        try {
            if (dialect == null || dialect.type() != StorageType.SQLITE || dataSource == null || dataSource.isClosed()) {
                return;
            }
            File pluginDir = plugin.getDataFolder();
            File backupsDir = new File(pluginDir, "backups");
            if (!backupsDir.exists()) {
                backupsDir.mkdirs();
            }

            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");
            String timestamp = sdf.format(new Date());
            File runDir = new File(backupsDir, "backup_" + timestamp);
            if (!runDir.exists()) {
                runDir.mkdirs();
            }

            try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
                stmt.execute("PRAGMA wal_checkpoint(PASSIVE)");
                File clanBackup = new File(runDir, "clans.db");
                String escapedPath = clanBackup.getAbsolutePath().replace("\\", "/").replace("'", "''");
                stmt.execute("VACUUM INTO '" + escapedPath + "'");
            } catch (Exception e) {
                plugin.getLogger().warning("VACUUM INTO fehlgeschlagen, erstelle Datei-Backup: " + e.getMessage());
                copyDbWithWal(new File(pluginDir, plugin.getConfigManager().getDbFile()), new File(runDir, "clans.db"));
            }

            pruneBackups(backupsDir, 50);
            plugin.getLogger().info("Automatisches Datenbank-Backup erstellt: backups/" + runDir.getName());
        } catch (Throwable t) {
            plugin.getLogger().warning("Fehler beim automatischen Datenbank-Backup: " + t.getMessage());
        }
    }

    private void copyDbWithWal(File source, File target) {
        if (!source.exists() || source.length() == 0) return;
        try {
            if (target.getParentFile() != null) target.getParentFile().mkdirs();
            Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            File wal = new File(source.getAbsolutePath() + "-wal");
            if (wal.exists()) {
                Files.copy(wal.toPath(), new File(target.getAbsolutePath() + "-wal").toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            File shm = new File(source.getAbsolutePath() + "-shm");
            if (shm.exists()) {
                Files.copy(shm.toPath(), new File(target.getAbsolutePath() + "-shm").toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception ignored) {
        }
    }

    private void pruneBackups(File backupsDir, int maxKeep) {
        File[] dirs = backupsDir.listFiles(f -> f.isDirectory() && f.getName().startsWith("backup_"));
        if (dirs != null && dirs.length > maxKeep) {
            Arrays.sort(dirs, Comparator.comparing(File::getName));
            int toDelete = dirs.length - maxKeep;
            for (int i = 0; i < toDelete; i++) {
                deleteDirRecursively(dirs[i]);
            }
        }
    }

    private void deleteDirRecursively(File file) {
        if (file.isDirectory()) {
            File[] files = file.listFiles();
            if (files != null) {
                for (File child : files) {
                    deleteDirRecursively(child);
                }
            }
        }
        file.delete();
    }

    public String getMetadata(String key, String defaultValue) {
        String sql = "SELECT meta_value FROM " + tablePrefix + "metadata WHERE meta_key = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("meta_value");
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Fehler beim Lesen von Metadata '" + key + "': " + e.getMessage());
        }
        return defaultValue;
    }

    public void setMetadata(String key, String value) {
        CompletableFuture.runAsync(() -> {
            String sql = dialect.upsert(
                    "INSERT INTO " + tablePrefix + "metadata (meta_key, meta_value) VALUES (?, ?)",
                    new String[]{"meta_key"},
                    new String[]{"meta_value"});
            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, key);
                ps.setString(2, value);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().warning("Fehler beim Speichern von Metadata '" + key + "': " + e.getMessage());
            }
        }, dbExecutor);
    }

    public long getLastTaxRun() {
        String val = getMetadata("last_tax_run", "0");
        try {
            return Long.parseLong(val);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    public void setLastTaxRun(long timestamp) {
        setMetadata("last_tax_run", String.valueOf(timestamp));
    }

    public void insertActivityLog(ClanActivityLog entry, int maxEntriesPerClan) {
        CompletableFuture.runAsync(() -> {
            String insertSql = "INSERT INTO " + tablePrefix + "activity_logs "
                    + "(clan_id, actor_uuid, actor_name, category, action, details, timestamp) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setInt(1, entry.getClanId());
                ps.setString(2, entry.getActorUuid() != null ? entry.getActorUuid().toString() : null);
                ps.setString(3, entry.getActorName());
                ps.setString(4, entry.getCategory().name());
                ps.setString(5, entry.getAction());
                ps.setString(6, entry.getDetails());
                ps.setLong(7, entry.getTimestamp());
                ps.executeUpdate();

                if (maxEntriesPerClan > 0) {
                    String pruneSql = "DELETE FROM " + tablePrefix + "activity_logs WHERE clan_id = ? AND id NOT IN ("
                            + "SELECT id FROM (SELECT id FROM " + tablePrefix + "activity_logs WHERE clan_id = ? ORDER BY timestamp DESC, id DESC LIMIT ?) tmp)";
                    try (PreparedStatement prune = conn.prepareStatement(pruneSql)) {
                        prune.setInt(1, entry.getClanId());
                        prune.setInt(2, entry.getClanId());
                        prune.setInt(3, maxEntriesPerClan);
                        prune.executeUpdate();
                    } catch (SQLException ignored) {}
                }
            } catch (SQLException e) {
                plugin.getLogger().warning("Fehler beim Speichern von Activity-Log: " + e.getMessage());
            }
        }, dbExecutor);
    }

    public List<ClanActivityLog> loadActivityLogs(int clanId, int limit) {
        List<ClanActivityLog> result = new ArrayList<>();
        String sql = "SELECT id, clan_id, actor_uuid, actor_name, category, action, details, timestamp "
                + "FROM " + tablePrefix + "activity_logs WHERE clan_id = ? ORDER BY timestamp DESC, id DESC LIMIT ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clanId);
            ps.setInt(2, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String uuidStr = rs.getString("actor_uuid");
                    UUID actorUuid = null;
                    if (uuidStr != null && !uuidStr.isBlank()) {
                        try {
                            actorUuid = UUID.fromString(uuidStr);
                        } catch (IllegalArgumentException ignored) {}
                    }
                    result.add(new ClanActivityLog(
                            rs.getInt("id"),
                            rs.getInt("clan_id"),
                            actorUuid,
                            rs.getString("actor_name"),
                            ClanActivityLog.Category.fromString(rs.getString("category")),
                            rs.getString("action"),
                            rs.getString("details"),
                            rs.getLong("timestamp")
                    ));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Fehler beim Laden von Activity-Logs: " + e.getMessage());
        }
        return result;
    }

    public void saveQuestProgress(ClanQuestProgress quest) {
        CompletableFuture.runAsync(() -> saveQuestProgressSync(quest), dbExecutor);
    }

    public void saveQuestProgressSync(ClanQuestProgress quest) {
        String sql;
        if (dialect.type() == StorageType.SQLITE) {
            sql = "INSERT INTO " + tablePrefix + "weekly_quests "
                    + "(clan_id, week_key, quest_type, target, progress, completed, completed_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?) "
                    + "ON CONFLICT(clan_id, week_key, quest_type) DO UPDATE SET "
                    + "target = excluded.target, progress = excluded.progress, completed = excluded.completed, completed_at = excluded.completed_at";
        } else {
            sql = "INSERT INTO " + tablePrefix + "weekly_quests "
                    + "(clan_id, week_key, quest_type, target, progress, completed, completed_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE "
                    + "target = VALUES(target), progress = VALUES(progress), completed = VALUES(completed), completed_at = VALUES(completed_at)";
        }
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quest.getClanId());
            ps.setString(2, quest.getWeekKey());
            ps.setString(3, quest.getType().name());
            ps.setLong(4, quest.getTarget());
            ps.setLong(5, quest.getProgress());
            ps.setInt(6, quest.isCompleted() ? 1 : 0);
            ps.setLong(7, quest.getCompletedAt());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("Fehler beim Speichern von Clan-Quest: " + e.getMessage());
        }
    }

    public List<ClanQuestProgress> loadQuestProgress(int clanId, String weekKey) {
        List<ClanQuestProgress> result = new ArrayList<>();
        String sql = "SELECT clan_id, week_key, quest_type, target, progress, completed, completed_at "
                + "FROM " + tablePrefix + "weekly_quests WHERE clan_id = ? AND week_key = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clanId);
            ps.setString(2, weekKey);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ClanQuestProgress.QuestType type = ClanQuestProgress.QuestType.fromString(rs.getString("quest_type"));
                    if (type == null) continue;
                    result.add(new ClanQuestProgress(
                            rs.getInt("clan_id"),
                            rs.getString("week_key"),
                            type,
                            rs.getLong("target"),
                            rs.getLong("progress"),
                            rs.getInt("completed") == 1,
                            rs.getLong("completed_at")
                    ));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Fehler beim Laden von Clan-Quests: " + e.getMessage());
        }
        return result;
    }
}
