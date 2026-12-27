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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 100% Folia-26.2-native Ueberwachung der Clan-Inaktivitaet (GlobalRegionScheduler):
 * Erst wenn WIRKLICH ALLE Mitglieder eines Clans laenger als {@code inactivity-cleanup.days}
 * (Standard: 40 Tage) nicht online waren, wird der Clan automatisch aufgeloest – ausser er
 * ist per {@code /clanadmin inactivity exempt <clan>} geschuetzt.
 * Befindet sich Guthaben in der Clankasse ({@code balance > 0}), wird der gesamte Betrag
 * vor der Aufloesung per Vault-Economy auf das Konto des zuletzt online gewesenen
 * Clan-Mitglieds ausgezahlt.
 * Sobald sich ein Mitglied einloggt, wird der Timer sofort zurueckgesetzt.
 */
public class ClanInactivityManager {

    public static final long MILLIS_PER_DAY = 86_400_000L;
    private static final long MIN_PLAUSIBLE_EPOCH_MS = 1_577_836_800_000L; // 2020-01-01

    private final ZtoneSMP plugin;
    private ScheduledTask task;

    public record LastActiveMember(UUID uuid, long lastSeen) {
    }

    public record ClanActivityStatus(boolean anyOnline, long mostRecentLastSeen,
                                     long offlineDays, UUID mostRecentMemberUuid,
                                     String mostRecentMemberName) {
    }

    public record InactiveClanCandidate(Clan clan, long offlineDays,
                                        UUID lastActiveMemberUuid, String lastActiveMemberName,
                                        int memberCount) {
    }

    public record CleanupResult(int deletedClans, int paidOutClans, double totalPaidOut, int skippedPayoutErrors) {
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

    /**
     * Ermittelt anhand der effektiven {@code lastSeen}-Zeitstempel das Mitglied, das zuletzt online war.
     * Bei identischem Zeitstempel wird der Clan-Leader bevorzugt; bei leerer Mitgliederliste gilt
     * {@code fallbackLeaderUuid} als Fallback.
     */
    public static LastActiveMember selectMostRecentMember(Map<UUID, Long> memberLastSeen, UUID fallbackLeaderUuid) {
        UUID bestUuid = null;
        long bestSeen = Long.MIN_VALUE;
        if (memberLastSeen != null) {
            for (Map.Entry<UUID, Long> entry : memberLastSeen.entrySet()) {
                UUID uuid = entry.getKey();
                if (uuid == null) {
                    continue;
                }
                long seen = entry.getValue() != null ? entry.getValue() : 0L;
                if (bestUuid == null || seen > bestSeen
                        || (seen == bestSeen && uuid.equals(fallbackLeaderUuid))) {
                    bestUuid = uuid;
                    bestSeen = seen;
                }
            }
        }
        if (bestUuid == null && fallbackLeaderUuid != null) {
            return new LastActiveMember(fallbackLeaderUuid, 0L);
        }
        return bestUuid != null ? new LastActiveMember(bestUuid, Math.max(0L, bestSeen)) : null;
    }

    /**
     * Berechnet den auszahlbaren Betrag aus einer Clankasse (auf 2 Nachkommastellen gerundet).
     * Negative Werte (Schulden) oder ungueltige Werte ergeben {@code 0.0}.
     */
    public static double computePayoutAmount(double rawBalance) {
        if (!Double.isFinite(rawBalance) || rawBalance <= 0.0) {
            return 0.0;
        }
        double rounded = Math.round(rawBalance * 100.0) / 100.0;
        return rounded > 0.0 ? rounded : 0.0;
    }

    private static String resolveMemberDisplayName(Clan clan, UUID uuid) {
        if (uuid == null) {
            return "-";
        }
        if (clan != null) {
            ClanMember m = clan.getMember(uuid);
            if (m != null && m.getName() != null && !m.getName().isBlank()) {
                return m.getName();
            }
        }
        OfflinePlayer op = Bukkit.getOfflinePlayer(uuid);
        return op.getName() != null ? op.getName() : uuid.toString();
    }

    public ClanActivityStatus evaluateClanActivity(Clan clan) {
        long now = System.currentTimeMillis();
        if (clan.getMembers().isEmpty()) {
            long ref = clan.getCreatedAt() > 0L ? clan.getCreatedAt() : now;
            long diffDays = Math.max(0L, now - ref) / MILLIS_PER_DAY;
            UUID fallbackUuid = clan.getLeaderUuid();
            return new ClanActivityStatus(false, ref, diffDays, fallbackUuid, resolveMemberDisplayName(clan, fallbackUuid));
        }

        Map<UUID, Long> effectiveSeen = new LinkedHashMap<>();
        for (ClanMember member : clan.getMembers().values()) {
            if (member.isOnline()) {
                return new ClanActivityStatus(true, now, 0L, member.getUuid(), member.getName());
            }
            effectiveSeen.put(member.getUuid(), resolveEffectiveMemberLastSeen(member));
        }

        LastActiveMember latest = selectMostRecentMember(effectiveSeen, clan.getLeaderUuid());
        UUID latestUuid = latest != null ? latest.uuid() : clan.getLeaderUuid();
        long maxLastSeen = latest != null ? latest.lastSeen() : 0L;
        String latestMemberName = resolveMemberDisplayName(clan, latestUuid);
        long diffDays = Math.max(0L, now - maxLastSeen) / MILLIS_PER_DAY;
        return new ClanActivityStatus(false, maxLastSeen, diffDays, latestUuid, latestMemberName);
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
                        status.mostRecentMemberUuid(),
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
        int paidOutClans = 0;
        double totalPaidOut = 0.0;
        int skippedPayoutErrors = 0;
        EconomyManager eco = plugin.getEconomyManager();

        for (InactiveClanCandidate candidate : candidates) {
            Clan clan = candidate.clan();
            if (plugin.getClanManager().getClan(clan.getId()) == null) {
                continue;
            }
            if (clan.getMembers().values().stream().anyMatch(ClanMember::isOnline)) {
                continue;
            }

            String clanName = clan.getName();
            UUID recipientUuid = candidate.lastActiveMemberUuid() != null
                    ? candidate.lastActiveMemberUuid()
                    : clan.getLeaderUuid();
            String recipientName = (candidate.lastActiveMemberName() != null && !"-".equals(candidate.lastActiveMemberName()))
                    ? candidate.lastActiveMemberName()
                    : resolveMemberDisplayName(clan, recipientUuid);

            double rawBalance;
            double payoutAmount;
            synchronized (clan) {
                rawBalance = clan.getBalance();
                payoutAmount = computePayoutAmount(rawBalance);
                if (payoutAmount > 0.0) {
                    clan.setBalance(0.0);
                }
            }

            if (payoutAmount > 0.0) {
                String formattedPayout = eco != null
                        ? eco.format(payoutAmount)
                        : String.format(Locale.GERMANY, "%,.2f $", payoutAmount);

                if (recipientUuid == null) {
                    synchronized (clan) {
                        clan.setBalance(rawBalance);
                    }
                    skippedPayoutErrors++;
                    plugin.getLogger().warning("[Clan-Inactivity] Clan '" + clanName + "' hat " + formattedPayout
                            + " in der Clankasse, aber kein Zielspieler konnte ermittelt werden – Löschung übersprungen.");
                    continue;
                }

                if (eco == null || !eco.hasEconomy()) {
                    synchronized (clan) {
                        clan.setBalance(rawBalance);
                    }
                    skippedPayoutErrors++;
                    plugin.getLogger().warning("[Clan-Inactivity] Clan '" + clanName + "' hat " + formattedPayout
                            + " in der Clankasse, aber keine Vault-Economy ist verfügbar – Löschung übersprungen, damit kein Guthaben verloren geht.");
                    continue;
                }

                OfflinePlayer recipient = Bukkit.getOfflinePlayer(recipientUuid);
                if (!eco.depositPlayer(recipient, payoutAmount)) {
                    synchronized (clan) {
                        clan.setBalance(rawBalance);
                    }
                    skippedPayoutErrors++;
                    plugin.getLogger().warning("[Clan-Inactivity] Auszahlung der Clankasse (" + formattedPayout
                            + ") von Clan '" + clanName + "' an " + recipientName + " (" + recipientUuid
                            + ") fehlgeschlagen – Löschung übersprungen.");
                    continue;
                }

                paidOutClans++;
                totalPaidOut = Math.round((totalPaidOut + payoutAmount) * 100.0) / 100.0;
                plugin.getLogger().info("[Clan-Inactivity] Clankasse (" + formattedPayout + ") von Clan '" + clanName
                        + "' wurde an den zuletzt aktiven Spieler " + recipientName + " (" + recipientUuid + ") ausgezahlt.");
            }

            plugin.getClanManager().disbandClan(clan);
            deleted++;
            String payoutNote = payoutAmount > 0.0
                    ? (", Clankasse " + (eco != null ? eco.format(payoutAmount) : String.format(Locale.GERMANY, "%,.2f $", payoutAmount))
                            + " -> " + recipientName)
                    : "";
            plugin.getLogger().info("[Clan-Inactivity] Clan '" + clanName + "' (" + candidate.memberCount()
                    + " Mitglieder, zuletzt aktiv: " + recipientName
                    + " vor " + candidate.offlineDays() + " Tagen" + payoutNote + ") wurde von " + initiatorName + " entfernt.");
        }
        return new CleanupResult(deleted, paidOutClans, totalPaidOut, skippedPayoutErrors);
    }

    public void runAutoCleanup() {
        if (!plugin.getConfigManager().isClanInactivityCleanupEnabled()) {
            return;
        }
        int days = plugin.getConfigManager().getClanInactivityCleanupDays();
        CleanupResult result = cleanupInactiveClans(days, "InactivityCleanup");
        if (result.deletedClans() > 0) {
            EconomyManager eco = plugin.getEconomyManager();
            String payoutSummary = result.totalPaidOut() > 0.0
                    ? " (ausgezahlte Clankassen: " + (eco != null ? eco.format(result.totalPaidOut()) : String.format(Locale.GERMANY, "%,.2f $", result.totalPaidOut()))
                            + " aus " + result.paidOutClans() + " Clan(s))"
                    : "";
            plugin.getLogger().info("[Clan-Inactivity] Auto-Cleanup abgeschlossen: "
                    + result.deletedClans() + " inaktive(r) Clan(s) (alle Mitglieder >" + days + " Tage offline) entfernt" + payoutSummary + ".");
        }
    }
}
