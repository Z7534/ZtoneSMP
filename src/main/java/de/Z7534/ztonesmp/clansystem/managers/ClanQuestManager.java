package de.Z7534.ztonesmp.clansystem.managers;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanBankTransaction;
import de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress;
import de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress.QuestType;
import de.Z7534.ztonesmp.clansystem.utils.ColorUtils;
import de.Z7534.ztonesmp.util.SmallCapsUtil;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 100% Folia-26.2-native Verwaltung woechentlicher Clan-Quests
 * (GlobalRegionScheduler + EntityScheduler, Belohnungen: Kassen-Bonus & Steuer-Rabatt).
 */
public class ClanQuestManager {

    private final ZtoneSMP plugin;
    private final Map<Integer, List<ClanQuestProgress>> clanQuests = new ConcurrentHashMap<>();
    private volatile String activeWeekKey;
    private ScheduledTask tickTask;

    public ClanQuestManager(ZtoneSMP plugin) {
        this.plugin = plugin;
        this.activeWeekKey = computeCurrentWeekKey();
    }

    public void start() {
        stop();
        if (!plugin.getConfigManager().isClansystemEnabled() || !plugin.getConfigManager().isQuestsEnabled()) {
            return;
        }
        this.activeWeekKey = computeCurrentWeekKey();
        this.tickTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, t -> tickMinute(), 1200L, 1200L);
    }

    public void stop() {
        if (tickTask != null && !tickTask.isCancelled()) {
            tickTask.cancel();
            tickTask = null;
        }
        saveAllDirtySync();
    }

    public static String computeCurrentWeekKey() {
        LocalDate today = LocalDate.now(ZoneId.systemDefault());
        int weekYear = today.get(IsoFields.WEEK_BASED_YEAR);
        int weekNum = today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        return String.format(Locale.ROOT, "%04d-W%02d", weekYear, weekNum);
    }

    public static String formatRemainingWeekTime() {
        LocalDate today = LocalDate.now(ZoneId.systemDefault());
        LocalDate nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        long targetMs = nextMonday.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long diffSec = Math.max(0L, (targetMs - System.currentTimeMillis()) / 1000L);
        long days = diffSec / 86400L;
        long hours = (diffSec % 86400L) / 3600L;
        return days + "d " + hours + "h";
    }

    public List<ClanQuestProgress> getQuestsForClan(int clanId) {
        ensureCurrentWeek();
        return clanQuests.computeIfAbsent(clanId, id -> loadOrGenerateQuests(id, activeWeekKey));
    }

    public int getCompletedCountThisWeek(int clanId) {
        int count = 0;
        for (ClanQuestProgress q : getQuestsForClan(clanId)) {
            if (q.isCompleted()) {
                count++;
            }
        }
        return count;
    }

    public double getTaxDiscountPercent(int clanId) {
        if (!plugin.getConfigManager().isQuestsEnabled()) {
            return 0.0;
        }
        int completed = getCompletedCountThisWeek(clanId);
        double perQuest = plugin.getConfigManager().getQuestTaxDiscountPerQuest();
        double maxDiscount = plugin.getConfigManager().getQuestMaxTaxDiscount();
        return Math.min(maxDiscount, completed * perQuest);
    }

    public void recordProgress(Player player, QuestType type, long amount) {
        if (player == null || amount <= 0L || !plugin.getConfigManager().isQuestsEnabled()) {
            return;
        }
        Clan clan = plugin.getClanManager().getClanByPlayer(player);
        if (clan == null) {
            return;
        }
        recordProgress(clan, player, type, amount);
    }

    public void recordProgress(Clan clan, Player actor, QuestType type, long amount) {
        if (clan == null || amount <= 0L || !plugin.getConfigManager().isQuestsEnabled()) {
            return;
        }
        List<ClanQuestProgress> quests = getQuestsForClan(clan.getId());
        for (ClanQuestProgress quest : quests) {
            if (quest.getType() != type || quest.isCompleted()) {
                continue;
            }
            if (quest.addProgress(amount)) {
                plugin.getDatabaseManager().saveQuestProgress(quest);
                quest.setDirty(false);
                grantRewards(clan, actor, quest);
            }
        }
    }

    private void grantRewards(Clan clan, Player actor, ClanQuestProgress quest) {
        ConfigManager cfg = plugin.getConfigManager();
        double rewardMoney = cfg.getQuestRewardMoney();
        double discountPercent = getTaxDiscountPercent(clan.getId());

        if (rewardMoney > 0.0 && cfg.isClankasseEnabled()) {
            synchronized (clan) {
                clan.setBalance(clan.getBalance() + rewardMoney);
            }
            plugin.getDatabaseManager().updateClan(clan);
            ClanBankTransaction tx = new ClanBankTransaction(
                    clan.getId(),
                    actor != null ? actor.getUniqueId() : null,
                    "Clan-Quest (" + quest.getType().getDisplayName() + ")",
                    ClanBankTransaction.Type.DEPOSIT,
                    rewardMoney,
                    System.currentTimeMillis()
            );
            plugin.getDatabaseManager().logBankTransaction(tx);
        }

        String moneyStr = plugin.getEconomyManager() != null
                ? plugin.getEconomyManager().format(rewardMoney)
                : String.format(Locale.GERMANY, "%,.0f $", rewardMoney);

        if (plugin.getActivityLogManager() != null) {
            plugin.getActivityLogManager().logQuest(
                    clan.getId(),
                    actor != null ? actor.getUniqueId() : null,
                    actor != null ? actor.getName() : "Clan",
                    "QUEST_COMPLETE",
                    quest.getType().getDisplayName()
                            + (rewardMoney > 0 && cfg.isClankasseEnabled() ? " (+" + moneyStr + ")" : "")
            );
        }

        String prefix = plugin.getMessageManager().getPrefix();
        Component colored = ColorUtils.colorize(prefix + SmallCapsUtil.toSmallCaps(
                "&aWochen-Quest abgeschlossen: &e" + quest.getType().getDisplayName()
                        + (rewardMoney > 0 && cfg.isClankasseEnabled() ? " &8| &a+" + moneyStr : "")
                        + (discountPercent > 0 ? " &8| &b-" + (int) Math.round(discountPercent) + "% Steuern" : "")
        ));

        for (var member : clan.getOnlineMembers()) {
            Player p = member.getPlayer();
            if (p != null && p.isOnline()) {
                p.sendMessage(colored);
                p.getScheduler().run(plugin, task -> {
                    if (p.isOnline()) {
                        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
                    }
                }, null);
            }
        }
    }

    private void tickMinute() {
        ensureCurrentWeek();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!plugin.getClanManager().isInClan(player)) {
                continue;
            }
            player.getScheduler().run(plugin, task -> {
                if (player.isOnline() && player.getGameMode() != GameMode.SPECTATOR) {
                    recordProgress(player, QuestType.PLAYTIME_MINUTES, 1L);
                }
            }, null);
        }

        for (List<ClanQuestProgress> list : clanQuests.values()) {
            for (ClanQuestProgress q : list) {
                if (q.isDirty()) {
                    q.setDirty(false);
                    plugin.getDatabaseManager().saveQuestProgress(q);
                }
            }
        }
    }

    private void ensureCurrentWeek() {
        String current = computeCurrentWeekKey();
        if (!current.equals(this.activeWeekKey)) {
            saveAllDirtySync();
            this.activeWeekKey = current;
            this.clanQuests.clear();
        }
    }

    private List<ClanQuestProgress> loadOrGenerateQuests(int clanId, String weekKey) {
        List<ClanQuestProgress> loaded = plugin.getDatabaseManager().loadQuestProgress(clanId, weekKey);
        if (!loaded.isEmpty()) {
            return loaded;
        }

        List<QuestType> pool = new ArrayList<>(Arrays.asList(QuestType.values()));
        long seed = Objects.hash(weekKey, clanId);
        Collections.shuffle(pool, new Random(seed));

        List<ClanQuestProgress> generated = new ArrayList<>(3);
        int count = Math.min(3, pool.size());
        for (int i = 0; i < count; i++) {
            QuestType type = pool.get(i);
            long target = plugin.getConfigManager().getQuestTarget(type);
            ClanQuestProgress progress = new ClanQuestProgress(clanId, weekKey, type, target, 0L, false, 0L);
            generated.add(progress);
            plugin.getDatabaseManager().saveQuestProgress(progress);
        }
        return generated;
    }

    public void saveAllDirtySync() {
        for (List<ClanQuestProgress> list : clanQuests.values()) {
            for (ClanQuestProgress q : list) {
                if (q.isDirty()) {
                    q.setDirty(false);
                    plugin.getDatabaseManager().saveQuestProgressSync(q);
                }
            }
        }
    }

    public void evictClan(int clanId) {
        clanQuests.remove(clanId);
    }
}
