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
        long cycleMs = config.getQuestCycleDays() * 86_400_000L;
        return Math.max(0L, (p.cycleStartMillis + cycleMs) - System.currentTimeMillis());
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
        if (bypassManager.isActive(player)) return;

        boolean holds = eggManager.checkHoldsEgg(player);
        QuestProgress p = progressMap.get(player.getUniqueId());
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
            if (online != null && bypassManager.isActive(online)) {
                continue;
            }

            if (online == null && p.currentlyHolding) {
                if (now - p.lastSeenWithEggMillis >= offlineMaxMs) {
                    confiscateOffline(p, config.getQuestOfflineMaxDays() + " Tage offline");
                    continue;
                }
            }

            if (now - p.cycleStartMillis >= cycleMs) {
                if (p.completed) {
                    if (p.currentlyHolding) {
                        p.cycleStartMillis = now;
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
                            if (online.isOnline() && eggManager.checkHoldsEgg(online)) {
                                confiscateOnline(online, p, "Wochen-Quest nicht erfüllt");
                            } else {
                                progressMap.remove(uuid);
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
        ItemStack removed = removeEggFromInventory(player);
        if (removed == null) {
            removed = p.lastEggSnapshot != null ? p.lastEggSnapshot.clone() : new ItemStack(Material.DRAGON_EGG);
        }
        vaultItems.add(removed);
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
        raw = raw.replace("<prefix>", config.getPrefix()).replace("{reason}", MM.escapeTags(reason));
        Component msg = MM.deserialize(SmallCapsUtil.toSmallCaps(raw))
                .decoration(TextDecoration.ITALIC, false)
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
        raw = raw.replace("<prefix>", config.getPrefix()).replace("{count}", String.valueOf(count));
        Component msg = MM.deserialize(SmallCapsUtil.toSmallCaps(raw))
                .decoration(TextDecoration.ITALIC, false)
                .clickEvent(ClickEvent.runCommand("/dragonegg vault"));
        admin.sendMessage(msg);
    }

    public ItemStack findExactEggInInventory(Player player) {
        if (player == null) return null;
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
        if (player == null) return null;
        Inventory inv = player.getInventory();
        ItemStack found = null;

        ItemStack off = player.getInventory().getItemInOffHand();
        if (off != null && !off.getType().isAir() && eggManager.isOrContainsEgg(off)) {
            if (off.getType() == Material.DRAGON_EGG) {
                found = off.clone();
                player.getInventory().setItemInOffHand(null);
            } else {
                ItemStack extracted = removeEggFromContainerItem(off);
                if (extracted != null) {
                    found = extracted;
                    player.getInventory().setItemInOffHand(off);
                }
            }
        }

        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item == null || item.getType().isAir() || !eggManager.isOrContainsEgg(item)) {
                continue;
            }
            if (item.getType() == Material.DRAGON_EGG) {
                if (found == null) found = item.clone();
                inv.setItem(i, null);
            } else {
                ItemStack extracted = removeEggFromContainerItem(item);
                if (extracted != null) {
                    if (found == null) found = extracted;
                    inv.setItem(i, item);
                }
            }
        }
        return found;
    }

    private ItemStack removeEggFromContainerItem(ItemStack container) {
        if (!container.hasItemMeta()) return null;
        if (container.getItemMeta() instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof org.bukkit.block.ShulkerBox box) {
            Inventory boxInv = box.getInventory();
            ItemStack found = null;
            for (int i = 0; i < boxInv.getSize(); i++) {
                ItemStack inner = boxInv.getItem(i);
                if (inner != null && eggManager.isOrContainsEgg(inner)) {
                    if (found == null) found = inner.clone();
                    boxInv.setItem(i, null);
                }
            }
            if (found != null) {
                bsm.setBlockState(box);
                container.setItemMeta(bsm);
                return found;
            }
        }
        if (container.getItemMeta() instanceof BundleMeta bm) {
            List<ItemStack> remaining = new ArrayList<>();
            ItemStack found = null;
            for (ItemStack inner : bm.getItems()) {
                if (inner != null && eggManager.isOrContainsEgg(inner)) {
                    if (found == null) found = inner.clone();
                } else if (inner != null) {
                    remaining.add(inner);
                }
            }
            if (found != null) {
                bm.setItems(remaining);
                container.setItemMeta(bm);
                return found;
            }
        }
        return null;
    }

    public void load() {
        progressMap.clear();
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
