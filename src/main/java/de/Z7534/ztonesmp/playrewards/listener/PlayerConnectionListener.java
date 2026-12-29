package de.Z7534.ztonesmp.playrewards.listener;

import de.Z7534.ztonesmp.playrewards.PlayReward;
import de.Z7534.ztonesmp.playrewards.model.PlayerData;
import de.Z7534.ztonesmp.playrewards.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerConnectionListener implements Listener {

    private final PlayReward plugin;

    public PlayerConnectionListener(PlayReward plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        plugin.getDatabaseManager().loadPlayerDataAsync(player.getUniqueId()).thenAccept(data -> {
            player.getScheduler().run(plugin.getPlugin(), task -> {
                if (!player.isOnline()) return;

                data.resetSessionStartTime();
                data.setLastActiveTime(System.currentTimeMillis());

                plugin.getStreakService().handlePlayerLogin(player);

                plugin.getPlaytimeService().getActivePlaytimeSeconds(player.getUniqueId());

                scheduleJoinReminder(player);
            }, null);
        });
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        java.util.UUID uuid = player.getUniqueId();
        PlayerData data = plugin.getDatabaseManager().getCachedData(uuid);

        if (plugin.getPlaytimeService() != null) {
            plugin.getPlaytimeService().clearCache(uuid);
        }
        if (plugin.getRewardClaimService() != null) {
            plugin.getRewardClaimService().clearCooldown(uuid);
        }

        if (data != null) {
            long sessionSec = (System.currentTimeMillis() - data.getSessionStartTime()) / 1000L;
            long activeSec = Math.max(0, sessionSec - data.getTotalAfkSecondsInSession());
            data.addLocalPlaytimeSeconds(activeSec);
            data.addDailyPlaytimeSeconds(activeSec);

            plugin.getDatabaseManager().savePlayerDataAsync(data).whenComplete((v, err) -> {
                if (Bukkit.getPlayer(uuid) == null) {
                    plugin.getDatabaseManager().uncacheData(uuid);
                }
            });
        }
    }

    private void scheduleJoinReminder(Player player) {
        if (!plugin.getConfig().getBoolean("join_reminder.enabled", true)) {
            return;
        }

        long delayTicks = Math.max(1L, plugin.getConfig().getLong("join_reminder.delay_ticks", 40));
        player.getScheduler().runDelayed(plugin.getPlugin(), task -> {
            if (!player.isOnline()) return;

            PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
            if (data == null) return;

            int availableDaily = plugin.getRewardClaimService().getAvailableDailyRewardsCount(player.getUniqueId());
            int availableRank = plugin.getRewardClaimService().getAvailableRankRewardsCount(player.getUniqueId());
            boolean streakAvailable = !data.isStreakClaimedToday();

            if (availableDaily > 0 || availableRank > 0 || streakAvailable) {
                String type = plugin.getConfig().getString("join_reminder.type", "ACTIONBAR");
                String dailyMsg = plugin.getConfig().getString("join_reminder.message_daily", "<gold>★ ᴅᴜ ʜᴀꜱᴛ ʜᴇᴜᴛᴇ ɴᴏᴄʜ ᴜɴʙᴇᴀɴꜱᴘʀᴜᴄʜᴛᴇ <yellow>ᴛᴀɢᴇꜱ-ʙᴇʟᴏʜɴᴜɴɢᴇɴ</yellow>! <gray>(/ᴘʟᴀʏʀᴇᴡᴀʀᴅꜱ)");
                String streakMsg = plugin.getConfig().getString("join_reminder.message_streak", "<green>🔥 ᴅᴇɪɴᴇ ᴛäɢʟɪᴄʜᴇ <yellow>ꜱᴛʀᴇᴀᴋ</yellow> ɪꜱᴛ ʙᴇʀᴇɪᴛ ᴢᴜᴍ ᴀʙʜᴏʟᴇɴ! <gray>(/ᴘʟᴀʏʀᴇᴡᴀʀᴅꜱ)");
                String rankMsg = plugin.getConfig().getString("join_reminder.message_rank", "<light_purple>♛ ᴅᴇɪɴᴇ ᴡöᴄʜᴇɴᴛʟɪᴄʜᴇ <yellow>ʀᴀɴɢ-ʙᴇʟᴏʜɴᴜɴɢ</yellow> ɪꜱᴛ ʙᴇʀᴇɪᴛ ᴢᴜᴍ ᴀʙʜᴏʟᴇɴ! <gray>(/ᴘʟᴀʏʀᴇᴡᴀʀᴅꜱ)");

                String finalMsg = (availableRank > 0) ? rankMsg : ((availableDaily > 0) ? dailyMsg : streakMsg);

                if ("ACTIONBAR".equalsIgnoreCase(type) || "BOTH".equalsIgnoreCase(type)) {
                    MessageUtil.sendActionBar(player, finalMsg);
                }
                if ("CHAT".equalsIgnoreCase(type) || "BOTH".equalsIgnoreCase(type)) {
                    MessageUtil.sendMessage(player, plugin.getPrefix(), finalMsg);
                }
            }
        }, null, delayTicks);
    }
}
