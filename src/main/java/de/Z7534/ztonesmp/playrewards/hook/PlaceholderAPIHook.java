package de.Z7534.ztonesmp.playrewards.hook;

import de.Z7534.ztonesmp.playrewards.PlayReward;
import de.Z7534.ztonesmp.playrewards.model.PlayerData;
import de.Z7534.ztonesmp.playrewards.util.TimeUtil;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.TimeUnit;

public class PlaceholderAPIHook extends PlaceholderExpansion {

    private final PlayReward plugin;

    public PlaceholderAPIHook(PlayReward plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "playrewards";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Z7534";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "";
        }

        PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
        long playtimeSeconds = plugin.getPlaytimeService().getCachedPlaytimeSeconds(player.getUniqueId());

        switch (params.toLowerCase()) {
            case "streak":
                return String.valueOf(data != null ? data.getCurrentStreak() : 0);

            case "streak_claimed_today":
                return (data != null && data.isStreakClaimedToday()) ? "true" : "false";

            case "playtime_seconds":
                return String.valueOf(playtimeSeconds);

            case "playtime_hours":
            case "playtime_hour":
            case "hours":
                return String.valueOf(TimeUtil.getHours(playtimeSeconds));

            case "playtime_days":
            case "days":
                return String.valueOf(TimeUnit.SECONDS.toDays(playtimeSeconds));

            case "playtime_formatted":
                return TimeUtil.formatDuration(playtimeSeconds);

            case "playtime_days_formatted":
            case "playtime_detailed":
                return TimeUtil.formatDaysAndHours(playtimeSeconds);

            case "playtime_today":
            case "playtime_today_formatted":
            case "daily_playtime_formatted":
            case "today_formatted": {
                long dailySec = plugin.getPlaytimeService().getDailyPlaytimeSeconds(player.getUniqueId());
                return TimeUtil.formatHoursAndMinutes(dailySec);
            }

            case "playtime_today_seconds":
            case "daily_playtime_seconds":
            case "today_seconds": {
                long dailySec = plugin.getPlaytimeService().getDailyPlaytimeSeconds(player.getUniqueId());
                return String.valueOf(dailySec);
            }

            case "playtime_today_hours":
            case "daily_playtime_hours":
            case "today_hours": {
                long dailySec = plugin.getPlaytimeService().getDailyPlaytimeSeconds(player.getUniqueId());
                return String.valueOf(TimeUtil.getHours(dailySec));
            }

            case "playtime_today_minutes":
            case "daily_playtime_minutes":
            case "today_minutes": {
                long dailySec = plugin.getPlaytimeService().getDailyPlaytimeSeconds(player.getUniqueId());
                return String.valueOf(TimeUnit.SECONDS.toMinutes(dailySec));
            }

            case "daily_available": {
                if (data == null) return "0";
                int availableCount = plugin.getRewardClaimService().getAvailableDailyRewardsCount(player.getUniqueId());
                return String.valueOf(availableCount);
            }

            case "rank_available": {
                if (data == null) return "0";
                int availableCount = plugin.getRewardClaimService().getAvailableRankRewardsCount(player.getUniqueId());
                return String.valueOf(availableCount);
            }

            case "next_reward_time":
                return TimeUtil.getTimeUntilMidnight();

            case "next_weekly_reset":
                return TimeUtil.getTimeUntilNextMondayMidnight();

            case "streak_saver_points":
                return String.valueOf(data != null ? data.getProtectionPointsLeft() : 0);

            default:
                return null;
        }
    }
}
