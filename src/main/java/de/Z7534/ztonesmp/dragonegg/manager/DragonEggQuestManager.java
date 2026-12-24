package de.Z7534.ztonesmp.dragonegg.manager;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.dragonegg.config.DragonEggConfig;
import de.Z7534.ztonesmp.util.SmallCapsUtil;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DragonEggQuestManager {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final long TICK_SECONDS = 10L;

    public static final class QuestProgress {
        public final UUID uuid;
        public volatile String lastKnownName;
        public volatile long cycleStartMillis;
        public volatile long extraCycleMillis;
        public volatile long lastSeenWithEggMillis;
        public volatile long playtimeSeconds;
        public volatile int blocksBroken;
        public volatile int mobsKilled;
        public volatile boolean completed;
        public volatile boolean currentlyHolding;
        public volatile ItemStack lastEggSnapshot;

        public QuestProgress(UUID uuid, String lastKnownName, long now) {
            this.uuid = uuid;
            this.lastKnownName = lastKnownName != null ? lastKnownName : "Unbekannt";
            this.cycleStartMillis = now;
            this.lastSeenWithEggMillis = now;
        }
    }

    private final ZtoneSMP plugin;
    private final DragonEggConfig config;
    private final DragonEggManager eggManager;
    private final DragonEggBypassManager bypassManager;

    private final File dataFile;
    private final Map<UUID, QuestProgress> progressMap = new ConcurrentHashMap<>();
    private final Map<UUID, Long> questExemptUntil = new ConcurrentHashMap<>();
    private final Map<UUID, String> exemptNames = new ConcurrentHashMap<>();
    private final List<ItemStack> vaultItems = Collections.synchronizedList(new ArrayList<>());
    private final Set<UUID> pendingRemovals = ConcurrentHashMap.newKeySet();

    private ScheduledTask tickTask;
    private volatile boolean dirty = false;
    private int saveTickCounter = 0;

    public DragonEggQuestManager(ZtoneSMP plugin, DragonEggConfig config, DragonEggManager eggManager,
                                 DragonEggBypassManager bypassManager) {
        this.plugin = plugin;
        this.config = config;
        this.eggManager = eggManager;
        this.bypassManager = bypassManager;
        this.dataFile = new File(plugin.getDataFolder(), "dragonegg/quest-data.yml");
    }

    public synchronized void start() {
        load();
        stopTaskOnly();
        this.tickTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(
                plugin, task -> tick(), TICK_SECONDS * 20L, TICK_SECONDS * 20L);
    }

    public synchronized void stop() {
        stopTaskOnly();
        saveNow();
    }

    private void stopTaskOnly() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
    }

    public boolean isAdmin(Player player) {
        return player != null && (player.isOp() || player.hasPermission("*") || player.hasPermission("dragonegg.admin"));
    }

    public QuestProgress getOrCreateProgress(Player player) {
        long now = System.currentTimeMillis();
        QuestProgress p = progressMap.computeIfAbsent(player.getUniqueId(), id -> {
            dirty = true;
            return new QuestProgress(id, player.getName(), now);
        });
        p.lastKnownName = player.getName();
        return p;
    }

    public List<ItemStack> getVaultSnapshot() {
        synchronized (vaultItems) {
            List<ItemStack> copy = new ArrayList<>(vaultItems.size());
            for (ItemStack item : vaultItems) {
                if (item != null && !item.getType().isAir()) {
                    copy.add(item.clone());
                }
            }
            return copy;
        }
    }

    public boolean isVaultEmpty() {
        synchronized (vaultItems) {
            return vaultItems.isEmpty();
        }
    }

    public ItemStack takeFromVault(int index) {
        synchronized (vaultItems) {
            if (index < 0 || index >= vaultItems.size()) {
                return null;
            }
            ItemStack taken = vaultItems.remove(index);
            dirty = true;
            saveAsync();
            return taken;
        }
    }

    public String findCurrentHolderName() {
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!bypassManager.isActive(online) && eggManager.isGlowing(online)) {
                return online.getName();
            }
        }
        for (QuestProgress p : progressMap.values()) {
            if (p.currentlyHolding && p.lastKnownName != null && !p.lastKnownName.isBlank()) {
                Player online = Bukkit.getPlayer(p.uuid);
                return online != null ? online.getName() : p.lastKnownName + " (Offline)";
            }
        }
        return null;
    }

    public long getRemainingCycleMillis(QuestProgress p) {
        long cycleMs = config.getQuestCycleDays() * 86_400_000L + Math.max(0L, p.extraCycleMillis);
        return Math.max(0L, (p.cycleStartMillis + cycleMs) - System.currentTimeMillis());
    }

    public QuestProgress getProgress(UUID uuid) {
        return progressMap.get(uuid);
    }

    public int getVaultCount() {
        synchronized (vaultItems) {
            return vaultItems.size();
        }
    }

    public Collection<QuestProgress> getAllProgress() {
        return Collections.unmodifiableCollection(progressMap.values());
    }

    public Set<UUID> getPendingRemovals() {
        return Collections.unmodifiableSet(pendingRemovals);
    }

    public boolean isQuestExempt(UUID uuid) {
        if (uuid == null) return false;
        Player online = Bukkit.getPlayer(uuid);
        if (online != null && bypassManager.isActive(online)) {
            return true;
        }
        Long until = questExemptUntil.get(uuid);
        if (until == null) return false;
        if (until == Long.MAX_VALUE) return true;
        if (until > System.currentTimeMillis()) return true;
        questExemptUntil.remove(uuid);
        exemptNames.remove(uuid);
        dirty = true;
        return false;
    }

    public boolean isBypassActive(Player player) {
        return player != null && bypassManager.isActive(player);
    }

    public long getQuestExemptUntil(UUID uuid) {
        if (uuid == null) return 0L;
        Long until = questExemptUntil.get(uuid);
        if (until == null) return 0L;
        if (until == Long.MAX_VALUE) return Long.MAX_VALUE;
        if (until <= System.currentTimeMillis()) {
            questExemptUntil.remove(uuid);
            exemptNames.remove(uuid);
            dirty = true;
            return 0L;
        }
        return until;
    }

    public String getExemptName(UUID uuid) {
        String name = exemptNames.get(uuid);
        if (name != null && !name.isBlank()) return name;
        QuestProgress p = progressMap.get(uuid);
        if (p != null && p.lastKnownName != null) return p.lastKnownName;
        var off = Bukkit.getOfflinePlayer(uuid);
        return off.getName() != null ? off.getName() : uuid.toString().substring(0, 8);
    }

    public Map<UUID, Long> getActiveQuestExemptions() {
        long now = System.currentTimeMillis();
        Map<UUID, Long> active = new LinkedHashMap<>();
        for (Map.Entry<UUID, Long> entry : questExemptUntil.entrySet()) {
            long until = entry.getValue();
            if (until == Long.MAX_VALUE || until > now) {
                active.put(entry.getKey(), until);
            }
        }
        return active;
    }

    public void setQuestExemptDays(UUID uuid, String name, int days) {
        if (uuid == null) return;
        if (days <= 0) {
            removeQuestExempt(uuid);
            return;
        }
        long until = System.currentTimeMillis() + (days * 86_400_000L);
        questExemptUntil.put(uuid, until);
        if (name != null && !name.isBlank()) {
            exemptNames.put(uuid, name);
        }
        dirty = true;
        saveAsync();
    }

    public void setQuestExemptPermanent(UUID uuid, String name) {
        if (uuid == null) return;
        questExemptUntil.put(uuid, Long.MAX_VALUE);
        if (name != null && !name.isBlank()) {
            exemptNames.put(uuid, name);
        }
        dirty = true;
        saveAsync();
    }

    public boolean removeQuestExempt(UUID uuid) {
        if (uuid == null) return false;
        boolean removed = questExemptUntil.remove(uuid) != null;
        exemptNames.remove(uuid);
        if (removed) {
            dirty = true;
            saveAsync();
        }
        return removed;
    }

    public QuestProgress getOrCreateProgressByUuid(UUID uuid, String name) {
        long now = System.currentTimeMillis();
        QuestProgress p = progressMap.computeIfAbsent(uuid, id -> {
            dirty = true;
            return new QuestProgress(id, name, now);
        });
        if (name != null && !name.isBlank()) {
            p.lastKnownName = name;
        }
        return p;
    }

    public void completeQuest(UUID uuid, String name) {
        QuestProgress p = getOrCreateProgressByUuid(uuid, name);
        p.completed = true;
        dirty = true;
        saveAsync();
    }

    public void resetQuest(UUID uuid, String name) {
        long now = System.currentTimeMillis();
        QuestProgress p = getOrCreateProgressByUuid(uuid, name);
        p.cycleStartMillis = now;
        p.extraCycleMillis = 0L;
        p.lastSeenWithEggMillis = now;
        p.playtimeSeconds = 0L;
        p.blocksBroken = 0;
        p.mobsKilled = 0;
        p.completed = false;
        dirty = true;
        saveAsync();
    }

    public long extendQuestCycle(UUID uuid, String name, int days) {
        QuestProgress p = getOrCreateProgressByUuid(uuid, name);
        p.extraCycleMillis = Math.max(0L, p.extraCycleMillis) + (days * 86_400_000L);
        dirty = true;
        saveAsync();
        return getRemainingCycleMillis(p);
    }

    public void confiscateManual(UUID uuid, String name, String adminName, java.util.function.Consumer<Boolean> callback) {
        Player online = Bukkit.getPlayer(uuid);
        String reason = "Manuell durch " + adminName;
        if (online != null && online.isOnline()) {
            online.getScheduler().run(plugin, task -> {
                if (!online.isOnline()) {
                    callback.accept(false);
                    return;
                }
                List<ItemStack> removed = removeAllEggsFromInventory(online);
                if (removed.isEmpty()) {
                    callback.accept(false);
                    return;
                }
                vaultItems.addAll(removed);
                progressMap.remove(uuid);
                eggManager.scheduleUpdatePlayer(online);
                dirty = true;
                saveAsync();
                online.sendMessage(config.getMessage("egg-confiscated-online"));
                notifyOnlineAdmins(online.getName() + " – " + reason);
                callback.accept(true);
            }, () -> callback.accept(false));
            return;
        }

        QuestProgress p = progressMap.get(uuid);
        if (p == null) {
            callback.accept(false);
            return;
        }
        confiscateOffline(p, reason);
        callback.accept(true);
    }

    public QuestProgress findProgressByName(String name) {
        if (name == null || name.isBlank()) return null;
        for (QuestProgress p : progressMap.values()) {
            if (p.lastKnownName != null && p.lastKnownName.equalsIgnoreCase(name)) {
                return p;
            }
        }
        return null;
    }

    public UUID findExemptUuidByName(String name) {
        if (name == null || name.isBlank()) return null;
        for (Map.Entry<UUID, String> e : exemptNames.entrySet()) {
            if (e.getValue() != null && e.getValue().equalsIgnoreCase(name)) {
                return e.getKey();
            }
        }
        return null;
    }

    public boolean isAllGoalsMet(QuestProgress p) {
        long targetPlaytimeSec = config.getQuestPlaytimeHours() * 3600L;
        return p.playtimeSeconds >= targetPlaytimeSec
                && p.blocksBroken >= config.getQuestBlocksBroken()
                && p.mobsKilled >= config.getQuestMobsKilled();
    }

    public void recordBlockBreak(Player player) {
        if (!config.isQuestEnabled() || player == null || bypassManager.isActive(player)) return;
        if (!eggManager.checkHoldsEgg(player)) return;
        QuestProgress p = getOrCreateProgress(player);
        if (p.completed) return;
        p.blocksBroken++;
        p.currentlyHolding = true;
        p.lastSeenWithEggMillis = System.currentTimeMillis();
        dirty = true;
        checkCompletion(player, p);
    }

    public void recordMobKill(Player player) {
        if (!config.isQuestEnabled() || player == null || bypassManager.isActive(player)) return;
        if (!eggManager.checkHoldsEgg(player)) return;
        QuestProgress p = getOrCreateProgress(player);
        if (p.completed) return;
        p.mobsKilled++;
        p.currentlyHolding = true;
        p.lastSeenWithEggMillis = System.currentTimeMillis();
        dirty = true;
        checkCompletion(player, p);
    }

    public void handleJoin(Player player) {
        if (player == null) return;
        UUID uuid = player.getUniqueId();

        if (pendingRemovals.remove(uuid)) {
            player.getScheduler().run(plugin, task -> {
                if (player.isOnline()) {
                    removeEggFromInventory(player);
                    player.sendMessage(config.getMessage("egg-confiscated-offline"));
                }
            }, null);
            dirty = true;
            saveAsync();
        }

        if (isAdmin(player) && !isVaultEmpty()) {
            player.getScheduler().runDelayed(plugin, task -> {
                if (player.isOnline() && !isVaultEmpty()) {
                    sendAdminVaultJoinMessage(player);
                }
            }, null, 40L);
        }
    }

    public void handleQuit(Player player) {
        if (!config.isQuestEnabled() || player == null) return;
        QuestProgress p = progressMap.get(player.getUniqueId());
        if (bypassManager.isActive(player)) {
            if (p != null && p.currentlyHolding) {
                p.currentlyHolding = false;
                dirty = true;
            }
            return;
        }

        boolean holds = eggManager.checkHoldsEgg(player);
        if (holds) {
            p = getOrCreateProgress(player);
            p.currentlyHolding = true;
            p.lastSeenWithEggMillis = System.currentTimeMillis();
            ItemStack snap = findExactEggInInventory(player);
            if (snap != null) {
                p.lastEggSnapshot = snap.clone();
            }
            dirty = true;
            saveAsync();
        } else if (p != null) {
            p.currentlyHolding = false;
            dirty = true;
        }
    }

    private void tick() {
        if (!config.isQuestEnabled()) return;
        long now = System.currentTimeMillis();
        long cycleMs = config.getQuestCycleDays() * 86_400_000L;
        long offlineMaxMs = config.getQuestOfflineMaxDays() * 86_400_000L;

        // 1. Online-Spieler auf ihrem jeweiligen Entity-Thread prüfen
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (bypassManager.isActive(online)) {
                continue;
            }
            online.getScheduler().run(plugin, task -> {
                if (!online.isOnline() || bypassManager.isActive(online)) return;
                boolean holds = eggManager.checkHoldsEgg(online);
                if (holds) {
                    QuestProgress p = getOrCreateProgress(online);
                    p.currentlyHolding = true;
                    p.lastSeenWithEggMillis = System.currentTimeMillis();
                    ItemStack snap = findExactEggInInventory(online);
                    if (snap != null) {
                        p.lastEggSnapshot = snap.clone();
                    }
                    if (!p.completed) {
                        p.playtimeSeconds += TICK_SECONDS;
                        checkCompletion(online, p);
                    }
                    dirty = true;
                } else {
                    QuestProgress existing = progressMap.get(online.getUniqueId());
                    if (existing != null && existing.currentlyHolding) {
                        existing.currentlyHolding = false;
                        dirty = true;
                    }
                }
            }, null);
        }

        // 2. Fristen & Offline-Limit prüfen
        for (UUID uuid : new ArrayList<>(progressMap.keySet())) {
            QuestProgress p = progressMap.get(uuid);
            if (p == null) continue;

            Player online = Bukkit.getPlayer(uuid);
            if (isQuestExempt(uuid)) {
                // Während Bypass oder Quest-Urlaub pausieren Zyklus- & Offline-Timer
                p.cycleStartMillis += TICK_SECONDS * 1000L;
                p.lastSeenWithEggMillis = now;
                dirty = true;
                continue;
            }

            if (online == null && p.currentlyHolding) {
                if (now - p.lastSeenWithEggMillis >= offlineMaxMs) {
                    confiscateOffline(p, config.getQuestOfflineMaxDays() + " Tage offline");
                    continue;
                }
            }

            long effectiveCycleMs = cycleMs + Math.max(0L, p.extraCycleMillis);
            if (now - p.cycleStartMillis >= effectiveCycleMs) {
                if (p.completed) {
                    if (p.currentlyHolding) {
                        p.cycleStartMillis = now;
                        p.extraCycleMillis = 0L;
                        p.playtimeSeconds = 0;
                        p.blocksBroken = 0;
                        p.mobsKilled = 0;
                        p.completed = false;
                        dirty = true;
                        if (online != null && online.isOnline()) {
                            online.getScheduler().run(plugin, t -> {
                                if (online.isOnline()) online.sendMessage(config.getMessage("quest-cycle-reset"));
                            }, null);
                        }
                    } else {
                        progressMap.remove(uuid);
                        dirty = true;
                    }
                } else {
                    if (online != null && online.isOnline()) {
                        online.getScheduler().run(plugin, t -> {
                            if (!online.isOnline() || isQuestExempt(uuid)) return;
                            if (progressMap.get(uuid) != p || p.completed) return;
                            if (eggManager.checkHoldsEgg(online)) {
                                confiscateOnline(online, p, "Wochen-Quest nicht erfüllt");
                            } else {
                                progressMap.remove(uuid, p);
                                dirty = true;
                            }
                        }, null);
                    } else if (p.currentlyHolding) {
                        confiscateOffline(p, "Wochen-Quest nicht erfüllt");
                    } else {
                        progressMap.remove(uuid);
                        dirty = true;
                    }
                }
            }
        }

        if (dirty && ++saveTickCounter >= 6) {
            saveTickCounter = 0;
            saveAsync();
        }
    }

    private void checkCompletion(Player player, QuestProgress p) {
        if (!p.completed && isAllGoalsMet(p)) {
            p.completed = true;
            dirty = true;
            saveAsync();
            player.sendMessage(config.getMessage("quest-completed"));
        }
    }

    private void confiscateOnline(Player player, QuestProgress p, String reason) {
        List<ItemStack> removed = removeAllEggsFromInventory(player);
        if (removed.isEmpty()) {
            removed.add(p.lastEggSnapshot != null ? p.lastEggSnapshot.clone() : new ItemStack(Material.DRAGON_EGG));
        }
        vaultItems.addAll(removed);
        progressMap.remove(player.getUniqueId());
        eggManager.scheduleUpdatePlayer(player);
        dirty = true;
        saveAsync();

        player.sendMessage(config.getMessage("egg-confiscated-online"));
        notifyOnlineAdmins(p.lastKnownName + " – " + reason);
    }

    private void confiscateOffline(QuestProgress p, String reason) {
        ItemStack snapshot = p.lastEggSnapshot != null
                ? p.lastEggSnapshot.clone()
                : new ItemStack(Material.DRAGON_EGG);
        vaultItems.add(snapshot);
        pendingRemovals.add(p.uuid);
        progressMap.remove(p.uuid);
        dirty = true;
        saveAsync();

        notifyOnlineAdmins(p.lastKnownName + " – " + reason);
    }

    private void notifyOnlineAdmins(String reason) {
        String raw = config.getRawMessage("vault-admin-notify",
                "<prefix> <yellow>Ein Drachenei wurde eingezogen ({reason}) und liegt im Admin-Vault!</yellow> <green><bold>[Vault öffnen]</bold></green>");
        raw = raw.replace("<prefix>", config.getPrefix());
        Component msg = de.Z7534.ztonesmp.util.Text.line(raw, Map.of("reason", reason))
                .clickEvent(ClickEvent.runCommand("/dragonegg vault"));
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (isAdmin(p)) {
                p.sendMessage(msg);
            }
        }
    }

    private void sendAdminVaultJoinMessage(Player admin) {
        int count;
        synchronized (vaultItems) {
            count = vaultItems.size();
        }
        String raw = config.getRawMessage("vault-admin-join",
                "<prefix> <yellow>Es liegt noch <white>{count}</white> eingezogenes Drachenei im Admin-Vault!</yellow> <green><bold>[Vault öffnen]</bold></green>");
        raw = raw.replace("<prefix>", config.getPrefix());
        Component msg = de.Z7534.ztonesmp.util.Text.line(raw, Map.of("count", String.valueOf(count)))
                .clickEvent(ClickEvent.runCommand("/dragonegg vault"));
        admin.sendMessage(msg);
    }

    public ItemStack findExactEggInInventory(Player player) {
        if (player == null) return null;
        try {
            ItemStack cursor = player.getItemOnCursor();
            ItemStack found = extractMatchingEgg(cursor);
            if (found != null) return found;
        } catch (Throwable ignored) {}
        ItemStack off = player.getInventory().getItemInOffHand();
        ItemStack found = extractMatchingEgg(off);
        if (found != null) return found;

        for (ItemStack item : player.getInventory().getContents()) {
            found = extractMatchingEgg(item);
            if (found != null) return found;
        }
        return null;
    }

    private ItemStack extractMatchingEgg(ItemStack item) {
        if (item == null || item.getType().isAir()) return null;
        if (item.getType() == Material.DRAGON_EGG) {
            return item.clone();
        }
        if (item.hasItemMeta()) {
            if (item.getItemMeta() instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof org.bukkit.block.ShulkerBox box) {
                for (ItemStack inner : box.getInventory().getContents()) {
                    ItemStack f = extractMatchingEgg(inner);
                    if (f != null) return f;
                }
            }
            if (item.getItemMeta() instanceof BundleMeta bm) {
                for (ItemStack inner : bm.getItems()) {
                    ItemStack f = extractMatchingEgg(inner);
                    if (f != null) return f;
                }
            }
        }
        return null;
    }

    public ItemStack removeEggFromInventory(Player player) {
        List<ItemStack> all = removeAllEggsFromInventory(player);
        return all.isEmpty() ? null : all.get(0);
    }

    public List<ItemStack> removeAllEggsFromInventory(Player player) {
        List<ItemStack> removed = new ArrayList<>();
        if (player == null) return removed;

        try {
            ItemStack cursor = player.getItemOnCursor();
            if (cursor != null && !cursor.getType().isAir() && eggManager.isOrContainsEgg(cursor)) {
                if (cursor.getType() == Material.DRAGON_EGG) {
                    removed.add(cursor.clone());
                    player.setItemOnCursor(null);
                } else {
                    List<ItemStack> extracted = removeEggsFromContainerItem(cursor);
                    if (!extracted.isEmpty()) {
                        removed.addAll(extracted);
                        player.setItemOnCursor(cursor);
                    }
                }
            }
        } catch (Throwable ignored) {}

        org.bukkit.inventory.PlayerInventory inv = player.getInventory();
        ItemStack off = inv.getItemInOffHand();
        if (off != null && !off.getType().isAir() && eggManager.isOrContainsEgg(off)) {
            if (off.getType() == Material.DRAGON_EGG) {
                removed.add(off.clone());
                inv.setItemInOffHand(null);
            } else {
                List<ItemStack> extracted = removeEggsFromContainerItem(off);
                if (!extracted.isEmpty()) {
                    removed.addAll(extracted);
                    inv.setItemInOffHand(off);
                }
            }
        }

        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item == null || item.getType().isAir() || !eggManager.isOrContainsEgg(item)) {
                continue;
            }
            if (item.getType() == Material.DRAGON_EGG) {
                removed.add(item.clone());
                inv.setItem(i, null);
            } else {
                List<ItemStack> extracted = removeEggsFromContainerItem(item);
                if (!extracted.isEmpty()) {
                    removed.addAll(extracted);
                    inv.setItem(i, item);
                }
            }
        }
        return removed;
    }

    private List<ItemStack> removeEggsFromContainerItem(ItemStack container) {
        List<ItemStack> removed = new ArrayList<>();
        if (container == null || !container.hasItemMeta()) return removed;
        if (container.getItemMeta() instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof org.bukkit.block.ShulkerBox box) {
            Inventory boxInv = box.getInventory();
            boolean modified = false;
            for (int i = 0; i < boxInv.getSize(); i++) {
                ItemStack inner = boxInv.getItem(i);
                if (inner != null && !inner.getType().isAir() && eggManager.isOrContainsEgg(inner)) {
                    if (inner.getType() == Material.DRAGON_EGG) {
                        removed.add(inner.clone());
                        boxInv.setItem(i, null);
                        modified = true;
                    } else {
                        List<ItemStack> sub = removeEggsFromContainerItem(inner);
                        if (!sub.isEmpty()) {
                            removed.addAll(sub);
                            boxInv.setItem(i, inner);
                            modified = true;
                        }
                    }
                }
            }
            if (modified) {
                bsm.setBlockState(box);
                container.setItemMeta(bsm);
            }
        } else if (container.getItemMeta() instanceof BundleMeta bm) {
            List<ItemStack> remaining = new ArrayList<>();
            boolean modified = false;
            for (ItemStack inner : bm.getItems()) {
                if (inner == null || inner.getType().isAir()) continue;
                if (eggManager.isOrContainsEgg(inner)) {
                    if (inner.getType() == Material.DRAGON_EGG) {
                        removed.add(inner.clone());
                        modified = true;
                    } else {
                        List<ItemStack> sub = removeEggsFromContainerItem(inner);
                        if (!sub.isEmpty()) {
                            removed.addAll(sub);
                            modified = true;
                        }
                        remaining.add(inner);
                    }
                } else {
                    remaining.add(inner);
                }
            }
            if (modified) {
                bm.setItems(remaining);
                container.setItemMeta(bm);
            }
        }
        return removed;
    }

    public void load() {
        progressMap.clear();
        questExemptUntil.clear();
        exemptNames.clear();
        vaultItems.clear();
        pendingRemovals.clear();
        if (!dataFile.isFile()) return;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection progSec = yaml.getConfigurationSection("progress");
        if (progSec != null) {
            for (String key : progSec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    ConfigurationSection s = progSec.getConfigurationSection(key);
                    if (s == null) continue;
                    QuestProgress p = new QuestProgress(uuid, s.getString("name", "Unbekannt"),
                            s.getLong("cycle-start", System.currentTimeMillis()));
                    p.extraCycleMillis = Math.max(0L, s.getLong("extra-cycle-millis", 0L));
                    p.lastSeenWithEggMillis = s.getLong("last-seen", System.currentTimeMillis());
                    p.playtimeSeconds = s.getLong("playtime-seconds", 0L);
                    p.blocksBroken = s.getInt("blocks-broken", 0);
                    p.mobsKilled = s.getInt("mobs-killed", 0);
                    p.completed = s.getBoolean("completed", false);
                    p.currentlyHolding = s.getBoolean("currently-holding", false);
                    p.lastEggSnapshot = s.getItemStack("egg-snapshot");
                    progressMap.put(uuid, p);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        ConfigurationSection exemptSec = yaml.getConfigurationSection("quest-exempt");
        if (exemptSec != null) {
            long now = System.currentTimeMillis();
            for (String key : exemptSec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    ConfigurationSection s = exemptSec.getConfigurationSection(key);
                    if (s != null) {
                        long until = s.getLong("until", 0L);
                        if (until == Long.MAX_VALUE || until > now) {
                            questExemptUntil.put(uuid, until);
                            String name = s.getString("name");
                            if (name != null && !name.isBlank()) {
                                exemptNames.put(uuid, name);
                            }
                        }
                    } else {
                        long until = exemptSec.getLong(key, 0L);
                        if (until == Long.MAX_VALUE || until > now) {
                            questExemptUntil.put(uuid, until);
                        }
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        ConfigurationSection vaultSec = yaml.getConfigurationSection("vault");
        if (vaultSec != null) {
            for (String key : vaultSec.getKeys(false)) {
                ItemStack item = vaultSec.getItemStack(key);
                if (item != null && !item.getType().isAir()) {
                    vaultItems.add(item);
                }
            }
        }

        for (String raw : yaml.getStringList("pending-removals")) {
            try {
                pendingRemovals.add(UUID.fromString(raw));
            } catch (IllegalArgumentException ignored) {
            }
        }
        dirty = false;
    }

    public void saveAsync() {
        if (!plugin.isEnabled()) {
            saveNow();
            return;
        }
        Bukkit.getAsyncScheduler().runNow(plugin, task -> saveNow());
    }

    public synchronized void saveNow() {
        File parent = dataFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        YamlConfiguration yaml = new YamlConfiguration();

        for (QuestProgress p : progressMap.values()) {
            String base = "progress." + p.uuid;
            yaml.set(base + ".name", p.lastKnownName);
            yaml.set(base + ".cycle-start", p.cycleStartMillis);
            yaml.set(base + ".extra-cycle-millis", p.extraCycleMillis);
            yaml.set(base + ".last-seen", p.lastSeenWithEggMillis);
            yaml.set(base + ".playtime-seconds", p.playtimeSeconds);
            yaml.set(base + ".blocks-broken", p.blocksBroken);
            yaml.set(base + ".mobs-killed", p.mobsKilled);
            yaml.set(base + ".completed", p.completed);
            yaml.set(base + ".currently-holding", p.currentlyHolding);
            if (p.lastEggSnapshot != null) {
                yaml.set(base + ".egg-snapshot", p.lastEggSnapshot);
            }
        }

        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Long> entry : questExemptUntil.entrySet()) {
            long until = entry.getValue();
            if (until != Long.MAX_VALUE && until <= now) continue;
            String base = "quest-exempt." + entry.getKey();
            yaml.set(base + ".until", until);
            String name = exemptNames.get(entry.getKey());
            if (name != null && !name.isBlank()) {
                yaml.set(base + ".name", name);
            }
        }

        synchronized (vaultItems) {
            for (int i = 0; i < vaultItems.size(); i++) {
                yaml.set("vault." + i, vaultItems.get(i));
            }
        }

        List<String> pendingList = new ArrayList<>();
        for (UUID u : pendingRemovals) {
            pendingList.add(u.toString());
        }
        yaml.set("pending-removals", pendingList);

        try {
            yaml.save(dataFile);
            dirty = false;
        } catch (IOException e) {
            plugin.getLogger().warning("Konnte dragonegg/quest-data.yml nicht speichern: " + e.getMessage());
        }
    }
}
