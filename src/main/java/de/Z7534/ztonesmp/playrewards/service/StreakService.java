package de.Z7534.ztonesmp.playrewards.service;

import de.Z7534.ztonesmp.playrewards.PlayReward;
import de.Z7534.ztonesmp.playrewards.model.PlayerData;
import de.Z7534.ztonesmp.playrewards.util.MessageUtil;
import de.Z7534.ztonesmp.playrewards.util.TimeUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

public class StreakService {

    private final PlayReward plugin;
    private LocalDate lastCheckDate = TimeUtil.getTodayInBerlin();

    public StreakService(PlayReward plugin) {
        this.plugin = plugin;
    }

    public void handlePlayerLogin(Player player) {
        PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
        if (data == null) return;

        LocalDate today = TimeUtil.getTodayInBerlin();
        LocalDate currentWeekStart = TimeUtil.getCurrentWeekStartMonday(today);
        LocalDate lastLogin = data.getLastStreakDate();

        boolean modified = false;
        if (data.getLastDailyDate() == null || !data.getLastDailyDate().equals(today)) {
            data.setLastDailyDate(today);
            data.getClaimedDailyTiers().clear();
            data.setDailyPlaytimeSeconds(0L);
            modified = true;
        }

        if (data.getLastRankWeekStart() == null || !data.getLastRankWeekStart().equals(currentWeekStart)) {
            data.setLastRankWeekStart(currentWeekStart);
            data.getClaimedRankTiers().clear();
            modified = true;
        }

        if (lastLogin == null) {
            data.setCurrentStreak(1);
            data.setLastStreakDate(today);
            data.setStreakClaimedToday(false);
            plugin.getDatabaseManager().savePlayerDataAsync(data);
            return;
        }

        long daysBetween = ChronoUnit.DAYS.between(lastLogin, today);
        if (daysBetween == 0) {
            if (modified) {
                plugin.getDatabaseManager().savePlayerDataAsync(data);
            }
            return;
        }

        if (daysBetween == 1) {
            data.setStreakClaimedToday(false);
            data.setLastStreakDate(today);
            data.setCurrentStreak(data.getCurrentStreak() + 1);
        } else if (daysBetween == 2) {
            if (player.hasPermission("playrewards.streak.saver") && data.getProtectionPointsLeft() > 0) {
                data.setProtectionPointsLeft(data.getProtectionPointsLeft() - 1);
                data.setLastStreakDate(today);
                data.setStreakClaimedToday(false);
                data.setCurrentStreak(data.getCurrentStreak() + 1);

                MessageUtil.sendMessage(player, plugin.getPrefix(),
                        "<green>🛡 Dein <yellow>Streak-Saver</yellow> hat deine Serie von <gold>" +
                        data.getCurrentStreak() + " Tagen</gold> gerettet! (Verbleibende Schutzpunkte: " +
                        data.getProtectionPointsLeft() + ")");
            } else {
                data.setCurrentStreak(1);
                data.setLastStreakDate(today);
                data.setStreakClaimedToday(false);
                data.getClaimedStreakMilestones().clear();

                MessageUtil.sendMessage(player, plugin.getPrefix(),
                        "<red>Deine Streak wurde zurückgesetzt, da du mehr als einen Tag abwesend warst. Starte jetzt bei Tag 1!");
            }
        } else {
            data.setCurrentStreak(1);
            data.setLastStreakDate(today);
            data.setStreakClaimedToday(false);
            data.getClaimedStreakMilestones().clear();
        }
        plugin.getDatabaseManager().savePlayerDataAsync(data);
    }

    public void checkMidnightResets() {
        LocalDate today = TimeUtil.getTodayInBerlin();
        if (!today.equals(lastCheckDate)) {
            lastCheckDate = today;
            long now = System.currentTimeMillis();

            for (PlayerData data : plugin.getDatabaseManager().getAllCachedData().values()) {
                long sessionSec = Math.max(0L, (now - data.getSessionStartTime()) / 1000L);
                long activeSec = Math.max(0L, sessionSec - data.getTotalAfkSecondsInSession());
                data.addLocalPlaytimeSeconds(activeSec);
                data.setLastDailyDate(today);
                data.getClaimedDailyTiers().clear();
                data.setDailyPlaytimeSeconds(0L);
                data.setStreakClaimedToday(false);
                data.resetSessionStartTime();
                plugin.getDatabaseManager().savePlayerDataAsync(data);
            }

            if (TimeUtil.isMondayToday()) {
                int maxPoints = plugin.getConfig().getInt("streak_saver.max_protection_points", 2);
                LocalDate currentWeekStart = TimeUtil.getCurrentWeekStartMonday(today);
                for (PlayerData data : plugin.getDatabaseManager().getAllCachedData().values()) {
                    data.setProtectionPointsLeft(maxPoints);
                    data.setLastRankWeekStart(currentWeekStart);
                    data.getClaimedRankTiers().clear();
                    plugin.getDatabaseManager().savePlayerDataAsync(data);
                }
                plugin.getLogger().info("Wöchentlicher Streak-Saver & Rang-Belohnungs-Reset durchgeführt (Montag 00:00 Uhr).");
            }
        }
    }

    public boolean resetStreak(UUID uuid) {
        PlayerData data = plugin.getDatabaseManager().getCachedData(uuid);
        if (data != null) {
            data.setCurrentStreak(0);
            data.setLastStreakDate(null);
            data.setStreakClaimedToday(false);
            data.getClaimedStreakMilestones().clear();
            plugin.getDatabaseManager().savePlayerDataAsync(data);
            return true;
        }
        return false;
    }

    public boolean resetRankRewards(UUID uuid) {
        PlayerData data = plugin.getDatabaseManager().getCachedData(uuid);
        if (data != null) {
            data.setLastRankWeekStart(TimeUtil.getCurrentWeekStartMonday());
            data.getClaimedRankTiers().clear();
            plugin.getDatabaseManager().savePlayerDataAsync(data);
            return true;
        }
        return false;
    }
}
