package de.Z7534.ztonesmp.clansystem.managers;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanActivityLog;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Verwaltet das Clan-Aktivitaets- und Truhen-Log (Folia-thread-safe In-Memory-Cache + DB).
 */
public class ClanActivityLogManager {

    private static final int MAX_CACHED_PER_CLAN = 200;

    private final ZtoneSMP plugin;
    private final Map<Integer, Deque<ClanActivityLog>> cache = new ConcurrentHashMap<>();

    public ClanActivityLogManager(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    public void log(int clanId, UUID actorUuid, String actorName,
                    ClanActivityLog.Category category, String action, String details) {
        if (!plugin.getConfigManager().isActivityLogEnabled()) {
            return;
        }
        long now = System.currentTimeMillis();
        ClanActivityLog entry = new ClanActivityLog(0, clanId, actorUuid, actorName, category, action, details, now);

        int maxEntries = Math.max(MAX_CACHED_PER_CLAN, plugin.getConfigManager().getActivityLogMaxEntries());
        Deque<ClanActivityLog> deque = cache.get(clanId);
        if (deque != null) {
            synchronized (deque) {
                deque.addFirst(entry);
                while (deque.size() > maxEntries) {
                    deque.removeLast();
                }
            }
        }

        plugin.getDatabaseManager().insertActivityLog(entry, plugin.getConfigManager().getActivityLogMaxEntries());
    }

    public void logMember(int clanId, UUID actorUuid, String actorName, String action, String details) {
        log(clanId, actorUuid, actorName, ClanActivityLog.Category.MEMBER, action, details);
    }

    public void logSettings(int clanId, UUID actorUuid, String actorName, String action, String details) {
        log(clanId, actorUuid, actorName, ClanActivityLog.Category.SETTINGS, action, details);
    }

    public void logRank(int clanId, UUID actorUuid, String actorName, String action, String details) {
        log(clanId, actorUuid, actorName, ClanActivityLog.Category.RANKS, action, details);
    }

    public void logDiplomacy(int clanId, UUID actorUuid, String actorName, String action, String details) {
        log(clanId, actorUuid, actorName, ClanActivityLog.Category.DIPLOMACY, action, details);
    }

    public void logLocation(int clanId, UUID actorUuid, String actorName, String action, String details) {
        log(clanId, actorUuid, actorName, ClanActivityLog.Category.LOCATIONS, action, details);
    }

    public void logBank(int clanId, UUID actorUuid, String actorName, String action, String details) {
        log(clanId, actorUuid, actorName, ClanActivityLog.Category.BANK, action, details);
    }

    public void logQuest(int clanId, UUID actorUuid, String actorName, String action, String details) {
        log(clanId, actorUuid, actorName, ClanActivityLog.Category.QUEST, action, details);
    }

    public void logOther(int clanId, UUID actorUuid, String actorName, String action, String details) {
        log(clanId, actorUuid, actorName, ClanActivityLog.Category.OTHER, action, details);
    }

    public void logChestDiff(Clan clan, Player actor, ItemStack[] before, ItemStack[] after) {
        if (clan == null || actor == null || !plugin.getConfigManager().isActivityLogEnabled()) {
            return;
        }
        Map<Material, Integer> beforeCounts = countByMaterial(before);
        Map<Material, Integer> afterCounts = countByMaterial(after);

        Set<Material> allMaterials = new LinkedHashSet<>();
        allMaterials.addAll(beforeCounts.keySet());
        allMaterials.addAll(afterCounts.keySet());

        List<String> added = new ArrayList<>();
        List<String> removed = new ArrayList<>();

        for (Material mat : allMaterials) {
            int diff = afterCounts.getOrDefault(mat, 0) - beforeCounts.getOrDefault(mat, 0);
            if (diff > 0) {
                added.add("+" + diff + " " + formatMaterialName(mat));
            } else if (diff < 0) {
                removed.add(diff + " " + formatMaterialName(mat));
            }
        }

        if (!added.isEmpty()) {
            log(clan.getId(), actor.getUniqueId(), actor.getName(),
                    ClanActivityLog.Category.CHEST, "CHEST_ADD", summarizeItems(added));
        }
        if (!removed.isEmpty()) {
            log(clan.getId(), actor.getUniqueId(), actor.getName(),
                    ClanActivityLog.Category.CHEST, "CHEST_TAKE", summarizeItems(removed));
        }
    }

    public List<ClanActivityLog> getLogs(int clanId, ClanActivityLog.Category filter) {
        int maxEntries = Math.max(MAX_CACHED_PER_CLAN, plugin.getConfigManager().getActivityLogMaxEntries());
        Deque<ClanActivityLog> deque = cache.computeIfAbsent(clanId, id -> {
            List<ClanActivityLog> loaded = plugin.getDatabaseManager().loadActivityLogs(id, maxEntries);
            return new ArrayDeque<>(loaded);
        });

        List<ClanActivityLog> result = new ArrayList<>();
        synchronized (deque) {
            for (ClanActivityLog entry : deque) {
                if (filter == null || entry.getCategory() == filter) {
                    result.add(entry);
                }
            }
        }
        return result;
    }

    public void evictClan(int clanId) {
        cache.remove(clanId);
    }

    private static Map<Material, Integer> countByMaterial(ItemStack[] items) {
        Map<Material, Integer> counts = new LinkedHashMap<>();
        if (items == null) return counts;
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir() || item.getAmount() <= 0) continue;
            counts.merge(item.getType(), item.getAmount(), Integer::sum);
        }
        return counts;
    }

    private static String summarizeItems(List<String> parts) {
        if (parts.size() <= 4) {
            return String.join(", ", parts);
        }
        return String.join(", ", parts.subList(0, 4)) + " (+" + (parts.size() - 4) + " weitere)";
    }

    private static String formatMaterialName(Material mat) {
        String raw = mat.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        StringBuilder sb = new StringBuilder(raw.length());
        boolean cap = true;
        for (char c : raw.toCharArray()) {
            if (c == ' ') {
                sb.append(c);
                cap = true;
            } else if (cap) {
                sb.append(Character.toUpperCase(c));
                cap = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
