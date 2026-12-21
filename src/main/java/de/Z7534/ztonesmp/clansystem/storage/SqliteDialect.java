package de.Z7534.ztonesmp.clansystem.storage;

import com.zaxxer.hikari.HikariConfig;
import de.Z7534.ztonesmp.clansystem.managers.ConfigManager;

import java.io.File;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class SqliteDialect implements SqlDialect {

    @Override
    public StorageType type() {
        return StorageType.SQLITE;
    }

    @Override
    public void configureDataSource(HikariConfig hikariConfig, ConfigManager config, File dataFolder) {
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }

        String rawName = config.getDbFile();
        if (rawName == null || rawName.isBlank()) {
            rawName = "clans.db";
        }

        File targetFile;
        if (new File(rawName).isAbsolute()) {
            targetFile = new File(rawName);
        } else {
            targetFile = new File(dataFolder, rawName);
        }

        if (targetFile.getParentFile() != null && !targetFile.getParentFile().exists()) {
            targetFile.getParentFile().mkdirs();
        }

        hikariConfig.setDriverClassName("org.sqlite.JDBC");
        hikariConfig.setJdbcUrl("jdbc:sqlite:" + targetFile.getAbsolutePath());
        hikariConfig.setMaximumPoolSize(5);
        hikariConfig.setConnectionTimeout(15000);
        hikariConfig.setMaxLifetime(0);
        hikariConfig.setConnectionInitSql("PRAGMA foreign_keys = ON; PRAGMA busy_timeout = 10000;");
    }

    @Override
    public void afterConnect(Connection connection) throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("PRAGMA journal_mode = WAL");
            stmt.execute("PRAGMA busy_timeout = 5000");
        }
    }

    @Override
    public String autoIncrementPrimaryKey() {
        return "INTEGER PRIMARY KEY AUTOINCREMENT";
    }

    @Override
    public boolean hasColumn(Connection connection, String table, String column) throws SQLException {
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (rs.getString("name").equalsIgnoreCase(column)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public String upsert(String insertSql, String[] conflictColumns, String[] updateColumns) {
        StringBuilder sb = new StringBuilder(insertSql);
        sb.append(" ON CONFLICT(").append(String.join(", ", conflictColumns)).append(") DO UPDATE SET ");
        for (int i = 0; i < updateColumns.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(updateColumns[i]).append(" = excluded.").append(updateColumns[i]);
        }
        return sb.toString();
    }
}
