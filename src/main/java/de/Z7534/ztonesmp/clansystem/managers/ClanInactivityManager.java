package de.Z7534.ztonesmp.clansystem.managers;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanMember;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 100% Folia-26.2-native Ueberwachung der Clan-Inaktivitaet (GlobalRegionScheduler):
 * Erst wenn WIRKLICH ALLE Mitglieder eines Clans laenger als {@code inactivity-cleanup.days}
 * (Standard: 40 Tage) nicht online waren, wird der Clan automatisch aufgeloest – ausser er
 * ist per {@code /clanadmin inactivity exempt <clan>} geschuetzt.
 * Sobald sich ein Mitglied einloggt, wird der Timer sofort zurueckgesetzt.
 */
public class ClanInactivityManager {

    public static final long MILLIS_PER_DAY = 86_400_000L;
    private static final long MIN_PLAUSIBLE_EPOCH_MS = 1_577_836_800_000L; // 2020-01-01

    private final ZtoneSMP plugin;
    private ScheduledTask task;

    public record ClanActivityStatus(boolean anyOnline, long mostRecentLastSeen,
                                     long offlineDays, String mostRecentMemberName) {
    }

    public record InactiveClanCandidate(Clan clan, long offlineDays, String lastActiveMemberName, int memberCount) {
    }

    public record CleanupResult(int deletedClans) {
    }

    public ClanInactivityManager(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        if (!plugin.getConfigManager().isClansystemEnabled()
                || !plugin.getConfigManager().isClanInactivityCleanupEnabled()) {
            return;
        }
        long intervalTicks = plugin.getConfigManager().getClanInactivityCheckIntervalMinutes() * 60L * 20L;
        this.task = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, t -> runAutoCleanup(), intervalTicks, intervalTicks);
    }

    public void stop() {
        if (task != null && !task.isCancelled()) {
            task.cancel();
            task = null;
        }
    }

    public void touchMemberActivity(Player player) {
        if (player == null || plugin.getClanManager() == null) {
            return;
        }
        Clan clan = plugin.getClanManager().getClanByPlayer(player);
        if (clan == null) {
            return;
        }
        ClanMember member = clan.getMember(player.getUniqueId());
        if (member == null) {
            return;
        }
        long now = System.currentTimeMillis();
        member.setLastSeen(now);
        plugin.getDatabaseManager().updateMemberLastSeen(player.getUniqueId(), now);
    }

    public void touchAllOnlineMembers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            touchMemberActivity(player);
        }
    }

    public void resetClanActivity(Clan clan) {
        if (clan == null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (ClanMember member : clan.getMembers().values()) {
            member.setLastSeen(now);
            plugin.getDatabaseManager().updateMemberLastSeen(member.getUuid(), now);
        }
    }

    public long resolveEffectiveMemberLastSeen(ClanMember member) {
        long now = System.currentTimeMillis();
        if (member.isOnline()) {
            if (now - member.getLastSeen() > 60_000L) {
                member.setLastSeen(now);
                plugin.getDatabaseManager().updateMemberLastSeen(member.getUuid(), now);
            }
            return now;
        }
        long stored = normalizeEpochMillis(member.getLastSeen());
        OfflinePlayer offline = Bukkit.getOfflinePlayer(member.getUuid());
        long bukkitLastSeen = normalizeEpochMillis(offline.getLastSeen());
        long bukkitLastPlayed = normalizeEpochMillis(offline.getLastPlayed());

        long best = Math.max(stored, Math.max(bukkitLastSeen, bukkitLastPlayed));
        if (best < MIN_PLAUSIBLE_EPOCH_MS) {
            // Unbekannter oder ungueltiger Altdatensatz: sicher ab jetzt zaehlen, niemals blind loeschen
            member.setLastSeen(now);
            plugin.getDatabaseManager().updateMemberLastSeen(member.getUuid(), now);
            return now;
        }
        if (best != member.getLastSeen()) {
            member.setLastSeen(best);
            plugin.getDatabaseManager().updateMemberLastSeen(member.getUuid(), best);
        }
        return best;
    }

    private static long normalizeEpochMillis(long raw) {
        if (raw <= 0L) {
            return 0L;
        }
        if (raw < 10_000_000_000L) {
            return raw * 1000L;
        }
        return raw;
    }

    public ClanActivityStatus evaluateClanActivity(Clan clan) {
        long now = System.currentTimeMillis();
        if (clan.getMembers().isEmpty()) {
            long ref = clan.getCreatedAt() > 0L ? clan.getCreatedAt() : now;
            long diffDays = Math.max(0L, now - ref) / MILLIS_PER_DAY;
            return new ClanActivityStatus(false, ref, diffDays, "-");
        }

        long maxLastSeen = 0L;
        String latestMemberName = "-";
        for (ClanMember member : clan.getMembers().values()) {
            if (member.isOnline()) {
                return new ClanActivityStatus(true, now, 0L, member.getName());
            }
            long seen = resolveEffectiveMemberLastSeen(member);
            if (seen > maxLastSeen) {
                maxLastSeen = seen;
                latestMemberName = member.getName();
            }
        }
        long diffDays = Math.max(0L, now - maxLastSeen) / MILLIS_PER_DAY;
        return new ClanActivityStatus(false, maxLastSeen, diffDays, latestMemberName);
    }

    public List<InactiveClanCandidate> findInactiveClans(int thresholdDays) {
        int safeDays = Math.max(1, thresholdDays);
        long thresholdMillis = safeDays * MILLIS_PER_DAY;
        long now = System.currentTimeMillis();

        List<InactiveClanCandidate> candidates = new ArrayList<>();
        for (Clan clan : plugin.getClanManager().getAllClans()) {
            if (clan.isInactivityExempt()) {
                continue;
            }
            ClanActivityStatus status = evaluateClanActivity(clan);
            if (status.anyOnline()) {
                continue;
            }
            if ((now - status.mostRecentLastSeen()) >= thresholdMillis) {
                candidates.add(new InactiveClanCandidate(
                        clan,
                        status.offlineDays(),
                        status.mostRecentMemberName(),
                        clan.getMemberCount()
                ));
            }
        }
        candidates.sort(Comparator.comparingLong(InactiveClanCandidate::offlineDays).reversed());
        return candidates;
    }

    public List<Clan> getExemptClans() {
        List<Clan> result = new ArrayList<>();
        for (Clan clan : plugin.getClanManager().getAllClans()) {
            if (clan.isInactivityExempt()) {
                result.add(clan);
            }
        }
        result.sort(Comparator.comparing(Clan::getName, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    public CleanupResult cleanupInactiveClans(int thresholdDays, String initiatorName) {
        List<InactiveClanCandidate> candidates = findInactiveClans(thresholdDays);
        int deleted = 0;
        for (InactiveClanCandidate candidate : candidates) {
            Clan clan = candidate.clan();
            if (plugin.getClanManager().getClan(clan.getId()) == null) {
                continue;
            }
            String clanName = clan.getName();
            plugin.getClanManager().disbandClan(clan);
            deleted++;
            plugin.getLogger().info("[Clan-Inactivity] Clan '" + clanName + "' (" + candidate.memberCount()
                    + " Mitglieder, zuletzt aktiv: " + candidate.lastActiveMemberName()
                    + " vor " + candidate.offlineDays() + " Tagen) wurde von " + initiatorName + " entfernt.");
        }
        return new CleanupResult(deleted);
    }

    public void runAutoCleanup() {
        if (!plugin.getConfigManager().isClanInactivityCleanupEnabled()) {
            return;
        }
        int days = plugin.getConfigManager().getClanInactivityCleanupDays();
        CleanupResult result = cleanupInactiveClans(days, "InactivityCleanup");
        if (result.deletedClans() > 0) {
            plugin.getLogger().info("[Clan-Inactivity] Auto-Cleanup abgeschlossen: "
                    + result.deletedClans() + " inaktive(r) Clan(s) (alle Mitglieder >" + days + " Tage offline) entfernt.");
        }
    }
}
