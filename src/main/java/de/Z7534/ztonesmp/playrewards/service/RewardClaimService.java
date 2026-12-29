package de.Z7534.ztonesmp.playrewards.service;

import de.Z7534.ztonesmp.playrewards.PlayReward;
import de.Z7534.ztonesmp.playrewards.model.PlayerData;
import de.Z7534.ztonesmp.playrewards.model.RewardItem;
import de.Z7534.ztonesmp.playrewards.model.RewardStatus;
import de.Z7534.ztonesmp.playrewards.util.MessageUtil;
import de.Z7534.ztonesmp.playrewards.util.TimeUtil;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class RewardClaimService {

    private final PlayReward plugin;
    private final Map<UUID, Long> lastClickTime = new ConcurrentHashMap<>();

    public RewardClaimService(PlayReward plugin) {
        this.plugin = plugin;
    }

    public void clearCooldown(UUID uuid) {
        if (uuid != null) {
            lastClickTime.remove(uuid);
        }
    }

    public boolean checkCooldown(Player player) {
        long now = System.currentTimeMillis();
        long cooldownMs = plugin.getConfig().getLong("gui.click_cooldown_ms", 500);
        Long last = lastClickTime.get(player.getUniqueId());

        if (last != null && (now - last) < cooldownMs) {
            return false;
        }
        lastClickTime.put(player.getUniqueId(), now);
        return true;
    }

    public RewardStatus getDailyStatus(Player player, RewardItem item) {
        PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
        if (data == null) return RewardStatus.LOCKED;

        if (data.getClaimedDailyTiers().contains(item.getId())) {
            return RewardStatus.CLAIMED;
        }
        long dailyPlaytime = plugin.getPlaytimeService().getDailyPlaytimeSeconds(player.getUniqueId());
        if (dailyPlaytime >= item.getRequiredPlaytimeSeconds()) {
            return RewardStatus.AVAILABLE;
        }
        return RewardStatus.LOCKED;
    }

    public RewardStatus getStreakStatus(Player player, RewardItem item) {
        PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
        if (data == null) return RewardStatus.LOCKED;

        if (data.getClaimedStreakMilestones().contains(item.getRequiredStreakDays())) {
            return RewardStatus.CLAIMED;
        }
        if (data.getCurrentStreak() >= item.getRequiredStreakDays()) {
            return RewardStatus.AVAILABLE;
        }
        return RewardStatus.LOCKED;
    }

    public RewardStatus getPlaytimeStatus(Player player, RewardItem item) {
        PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
        if (data == null) return RewardStatus.LOCKED;

        if (data.getClaimedPlaytimeTiers().contains(item.getId())) {
            return RewardStatus.CLAIMED;
        }
        long playtime = plugin.getPlaytimeService().getCachedPlaytimeSeconds(player.getUniqueId());
        if (playtime >= item.getRequiredPlaytimeSeconds()) {
            return RewardStatus.AVAILABLE;
        }
        return RewardStatus.LOCKED;
    }

    public void ensureRankWeekCurrent(PlayerData data) {
        if (data == null) return;
        java.time.LocalDate currentWeekStart = TimeUtil.getCurrentWeekStartMonday();
        if (data.getLastRankWeekStart() == null || !data.getLastRankWeekStart().equals(currentWeekStart)) {
            data.setLastRankWeekStart(currentWeekStart);
            data.getClaimedRankTiers().clear();
        }
    }

    public RewardStatus getRankStatus(Player player, RewardItem item) {
        PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
        if (data == null) return RewardStatus.LOCKED;

        ensureRankWeekCurrent(data);

        if (data.getClaimedRankTiers().contains(item.getId())) {
            return RewardStatus.CLAIMED;
        }
        if (item.hasRequiredLuckPermsGroup()
                && plugin.getLuckPermsHook() != null
                && plugin.getLuckPermsHook().hasExactDirectGroup(player, item.getRequiredLuckPermsGroup())) {
            return RewardStatus.AVAILABLE;
        }
        return RewardStatus.LOCKED;
    }

    public int getAvailableDailyRewardsCount(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null) return 0;
        int count = 0;
        for (RewardItem item : plugin.getConfigManager().getDailyConfig().getRewards().values()) {
            if (getDailyStatus(player, item) == RewardStatus.AVAILABLE) {
                count++;
            }
        }
        return count;
    }

    public int getAvailableStreakRewardsCount(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null) return 0;
        int count = 0;
        for (RewardItem item : plugin.getConfigManager().getStreakConfig().getStreakRewards().values()) {
            if (getStreakStatus(player, item) == RewardStatus.AVAILABLE) {
                count++;
            }
        }
        return count;
    }

    public int getAvailablePlaytimeRewardsCount(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null) return 0;
        int count = 0;
        for (RewardItem item : plugin.getConfigManager().getPlaytimeConfig().getPlaytimeRewards()) {
            if (getPlaytimeStatus(player, item) == RewardStatus.AVAILABLE) {
                count++;
            }
        }
        return count;
    }

    public int getAvailableRankRewardsCount(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null) return 0;
        int count = 0;
        for (RewardItem item : plugin.getConfigManager().getRankConfig().getRewards().values()) {
            if (getRankStatus(player, item) == RewardStatus.AVAILABLE) {
                count++;
            }
        }
        return count;
    }

    public int getTotalAvailableRewardsCount(UUID uuid) {
        return getAvailableDailyRewardsCount(uuid)
                + getAvailableStreakRewardsCount(uuid)
                + getAvailablePlaytimeRewardsCount(uuid)
                + getAvailableRankRewardsCount(uuid);
    }

    public boolean claimAllRewards(Player player) {
        PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
        if (data == null) {
            playLockedSound(player);
            MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Deine Spielerdaten werden noch geladen. Bitte versuche es gleich erneut!");
            return false;
        }

        List<RewardItem> availableDaily = new ArrayList<>();
        for (RewardItem item : plugin.getConfigManager().getDailyConfig().getRewards().values()) {
            if (getDailyStatus(player, item) == RewardStatus.AVAILABLE) {
                availableDaily.add(item);
            }
        }

        List<RewardItem> availableStreak = new ArrayList<>();
        for (RewardItem item : plugin.getConfigManager().getStreakConfig().getStreakRewards().values()) {
            if (getStreakStatus(player, item) == RewardStatus.AVAILABLE) {
                availableStreak.add(item);
            }
        }

        List<RewardItem> availablePlaytime = new ArrayList<>();
        for (RewardItem item : plugin.getConfigManager().getPlaytimeConfig().getPlaytimeRewards()) {
            if (getPlaytimeStatus(player, item) == RewardStatus.AVAILABLE) {
                availablePlaytime.add(item);
            }
        }

        List<RewardItem> availableRank = new ArrayList<>();
        for (RewardItem item : plugin.getConfigManager().getRankConfig().getRewards().values()) {
            if (getRankStatus(player, item) == RewardStatus.AVAILABLE) {
                availableRank.add(item);
            }
        }

        int totalAvailable = availableDaily.size() + availableStreak.size() + availablePlaytime.size() + availableRank.size();
        if (totalAvailable == 0) {
            playLockedSound(player);
            MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Du hast aktuell keine abholbereiten Belohnungen!");
            return false;
        }

        int claimedCount = 0;
        boolean blockOnFull = "BLOCK".equalsIgnoreCase(plugin.getConfig().getString("gui.full_inventory_handling", "BLOCK"));
        int freeSlots = countFreeSlots(player);
        boolean inventoryBlocked = false;

        for (RewardItem item : availableDaily) {
            if (blockOnFull && freeSlots <= 0) {
                MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Dein Inventar ist voll! Schaffe Platz, um deine Belohnung abzuholen.");
                playLockedSound(player);
                inventoryBlocked = true;
                break;
            }
            data.getClaimedDailyTiers().add(item.getId());
            executeRewardCommands(player, item);
            claimedCount++;
            freeSlots--;
        }

        if (!inventoryBlocked) {
            for (RewardItem item : availableStreak) {
                if (blockOnFull && freeSlots <= 0) {
                    MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Dein Inventar ist voll! Schaffe Platz, um deine Belohnung abzuholen.");
                    playLockedSound(player);
                    inventoryBlocked = true;
                    break;
                }
                data.getClaimedStreakMilestones().add(item.getRequiredStreakDays());
                data.setStreakClaimedToday(true);
                executeRewardCommands(player, item);
                claimedCount++;
                freeSlots--;
            }
        }

        if (!inventoryBlocked) {
            for (RewardItem item : availablePlaytime) {
                if (blockOnFull && freeSlots <= 0) {
                    MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Dein Inventar ist voll! Schaffe Platz, um deine Belohnung abzuholen.");
                    playLockedSound(player);
                    inventoryBlocked = true;
                    break;
                }
                data.getClaimedPlaytimeTiers().add(item.getId());
                executeRewardCommands(player, item);
                claimedCount++;
                freeSlots--;
            }
        }

        if (!inventoryBlocked) {
            ensureRankWeekCurrent(data);
            for (RewardItem item : availableRank) {
                if (blockOnFull && freeSlots <= 0) {
                    MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Dein Inventar ist voll! Schaffe Platz, um deine Belohnung abzuholen.");
                    playLockedSound(player);
                    break;
                }
                data.getClaimedRankTiers().add(item.getId());
                executeRewardCommands(player, item);
                claimedCount++;
                freeSlots--;
            }
        }

        if (claimedCount > 0) {
            plugin.getDatabaseManager().savePlayerDataAsync(data);
            playSuccessSound(player);
            MessageUtil.sendMessage(player, plugin.getPrefix(),
                    "<green>Du hast erfolgreich <yellow><bold>" + claimedCount + "</bold></yellow> Belohnung(en) auf einmal abgeholt!");
            return true;
        }

        return false;
    }

    public boolean claimDailyReward(Player player, RewardItem item) {
        RewardStatus status = getDailyStatus(player, item);
        if (status != RewardStatus.AVAILABLE) {
            playLockedSound(player);
            if (status == RewardStatus.CLAIMED) {
                MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Du hast diese tägliche Belohnung heute bereits abgeholt!");
            } else {
                MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Diese Belohnung ist noch gesperrt. Sammle heute mehr aktive Online-Spielzeit!");
            }
            return false;
        }

        if (!handleInventoryCheck(player)) {
            return false;
        }

        PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
        if (data != null) {
            data.getClaimedDailyTiers().add(item.getId());
            plugin.getDatabaseManager().savePlayerDataAsync(data);
        }

        executeRewardCommands(player, item);
        playSuccessSound(player);
        MessageUtil.sendMessage(player, plugin.getPrefix(), "<green>Tägliche Belohnung erfolgreich abgeholt: " + item.getName());
        return true;
    }

    public boolean claimStreakReward(Player player, RewardItem item) {
        RewardStatus status = getStreakStatus(player, item);
        if (status != RewardStatus.AVAILABLE) {
            playLockedSound(player);
            if (status == RewardStatus.CLAIMED) {
                MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Diesen Streak-Meilenstein hast du bereits eingelöst!");
            } else {
                MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Dieser Meilenstein ist noch nicht erreicht! Halte deine Serie aufrecht.");
            }
            return false;
        }

        if (!handleInventoryCheck(player)) {
            return false;
        }

        PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
        if (data != null) {
            data.getClaimedStreakMilestones().add(item.getRequiredStreakDays());
            data.setStreakClaimedToday(true);
            plugin.getDatabaseManager().savePlayerDataAsync(data);
        }

        executeRewardCommands(player, item);
        playSuccessSound(player);
        MessageUtil.sendMessage(player, plugin.getPrefix(), "<green>Streak-Meilenstein erfolgreich abgeholt: " + item.getName());
        return true;
    }

    public boolean claimPlaytimeReward(Player player, RewardItem item) {
        RewardStatus status = getPlaytimeStatus(player, item);
        if (status != RewardStatus.AVAILABLE) {
            playLockedSound(player);
            if (status == RewardStatus.CLAIMED) {
                MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Diese Spielzeit-Belohnung hast du bereits beansprucht!");
            } else {
                MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Du hast die erforderliche Spielzeit für diese Stufe noch nicht erreicht!");
            }
            return false;
        }

        if (!handleInventoryCheck(player)) {
            return false;
        }

        PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
        if (data != null) {
            data.getClaimedPlaytimeTiers().add(item.getId());
            plugin.getDatabaseManager().savePlayerDataAsync(data);
        }

        executeRewardCommands(player, item);
        playSuccessSound(player);
        MessageUtil.sendMessage(player, plugin.getPrefix(), "<green>Spielzeit-Belohnung erfolgreich freigeschaltet: " + item.getName());
        return true;
    }

    public boolean claimRankReward(Player player, RewardItem item) {
        RewardStatus status = getRankStatus(player, item);
        if (status != RewardStatus.AVAILABLE) {
            playLockedSound(player);
            if (status == RewardStatus.CLAIMED) {
                MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Du hast diese wöchentliche Rang-Belohnung diese Woche bereits abgeholt! (Reset: Montag 00:00 Uhr)");
            } else {
                String group = item.hasRequiredLuckPermsGroup() ? item.getRequiredLuckPermsGroup() : "Unbekannt";
                MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Für diese Belohnung benötigst du fest die LuckPerms-Gruppe <yellow>" + group + "</yellow>!");
            }
            return false;
        }

        if (!handleInventoryCheck(player)) {
            return false;
        }

        PlayerData data = plugin.getDatabaseManager().getCachedData(player.getUniqueId());
        if (data != null) {
            ensureRankWeekCurrent(data);
            data.getClaimedRankTiers().add(item.getId());
            plugin.getDatabaseManager().savePlayerDataAsync(data);
        }

        executeRewardCommands(player, item);
        playSuccessSound(player);
        MessageUtil.sendMessage(player, plugin.getPrefix(), "<green>Wöchentliche Rang-Belohnung erfolgreich abgeholt: " + item.getName());
        return true;
    }

    private boolean handleInventoryCheck(Player player) {
        if (player.getInventory().firstEmpty() == -1) {
            String handling = plugin.getConfig().getString("gui.full_inventory_handling", "BLOCK");
            if ("BLOCK".equalsIgnoreCase(handling)) {
                MessageUtil.sendMessage(player, plugin.getPrefix(), "<red>Dein Inventar ist voll! Schaffe Platz, um deine Belohnung abzuholen.");
                playLockedSound(player);
                return false;
            }
        }
        return true;
    }

    private void executeRewardCommands(Player player, RewardItem item) {
        for (String command : item.getCommands()) {
            String parsed = command.replace("%player%", player.getName());
            Bukkit.getGlobalRegionScheduler().execute(plugin.getPlugin(), () ->
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed)
            );
        }
    }

    public void playSuccessSound(Player player) {
        playSound(player, "gui.sounds.claim_success.sound", Sound.UI_TOAST_CHALLENGE_COMPLETE);
    }

    public void playLockedSound(Player player) {
        playSound(player, "gui.sounds.claim_locked.sound", Sound.ENTITY_VILLAGER_NO);
    }

    public void playClickSound(Player player) {
        playSound(player, "gui.sounds.click.sound", Sound.UI_BUTTON_CLICK);
    }

    private int countFreeSlots(Player player) {
        int free = 0;
        for (org.bukkit.inventory.ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack == null || stack.getType().isAir()) {
                free++;
            }
        }
        return free;
    }

    private void playSound(Player player, String configPath, Sound fallback) {
        try {
            String soundName = plugin.getConfig().getString(configPath);
            Sound sound = fallback;
            if (soundName != null && !soundName.isBlank()) {
                String lower = soundName.trim().toLowerCase(java.util.Locale.ROOT);
                Sound found = Registry.SOUNDS.get(NamespacedKey.minecraft(lower.replace('_', '.')));
                if (found == null) {
                    found = Registry.SOUNDS.get(NamespacedKey.minecraft(lower));
                }
                if (found != null) {
                    sound = found;
                }
            }
            String basePath = configPath.endsWith(".sound") ? configPath.substring(0, configPath.length() - 6) : configPath;
            float volume = (float) plugin.getConfig().getDouble(basePath + ".volume", 1.0);
            float pitch = (float) plugin.getConfig().getDouble(basePath + ".pitch", 1.0);
            player.playSound(player.getLocation(), sound, volume, pitch);
        } catch (Exception ignored) {
            player.playSound(player.getLocation(), fallback, 1.0f, 1.0f);
        }
    }
}
