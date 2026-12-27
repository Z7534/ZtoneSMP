package de.Z7534.ztonesmp.itemstacker.manager;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.itemstacker.config.ItemStackerConfig;
import de.Z7534.ztonesmp.util.MaterialNameUtil;
import de.Z7534.ztonesmp.util.SmallCapsUtil;
import de.Z7534.ztonesmp.util.Text;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.text.NumberFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public class ItemStackerManager {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final int NO_PICKUP_DELAY_THRESHOLD = 32000;

    private final ZtoneSMP plugin;
    private final ItemStackerConfig config;
    private final NamespacedKey amountKey;
    private final ThreadLocal<Boolean> spawningRemainder = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private final Set<ChunkKey> activeItemChunks = ConcurrentHashMap.newKeySet();

    private ScheduledTask mergeTask;

    public record Stats(int entityCount, long totalItems) {}
    public record MergeResult(int mergedEntities, int activeEntities) {}
    private record ChunkRef(World world, int x, int z) {}
    private record ChunkKey(UUID worldUid, int x, int z) {}

    public ItemStackerManager(ZtoneSMP plugin, ItemStackerConfig config) {
        this.plugin = plugin;
        this.config = config;
        this.amountKey = new NamespacedKey(plugin, "itemstacker_amount");
    }

    public void start() {
        stop();
        int interval = config.getMergeIntervalTicks();
        if (interval > 0) {
            this.mergeTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(
                    plugin,
                    scheduledTask -> mergeActiveChunksAsync(),
                    interval,
                    interval
            );
        }
    }

    public void stop() {
        if (mergeTask != null) {
            try {
                mergeTask.cancel();
            } catch (Throwable ignored) {
            }
            mergeTask = null;
        }
        activeItemChunks.clear();
    }

    public void trackChunk(Item item) {
        if (item == null || item.getWorld() == null) return;
        org.bukkit.Location loc = item.getLocation();
        trackChunk(item.getWorld(), loc.getBlockX() >> 4, loc.getBlockZ() >> 4);
    }

    public void trackChunk(World world, int chunkX, int chunkZ) {
        if (world == null || config.isWorldDisabled(world.getName())) return;
        activeItemChunks.add(new ChunkKey(world.getUID(), chunkX, chunkZ));
    }

    public void untrackChunk(World world, int chunkX, int chunkZ) {
        if (world == null) return;
        activeItemChunks.remove(new ChunkKey(world.getUID(), chunkX, chunkZ));
    }

    public void mergeActiveChunksAsync() {
        if (activeItemChunks.isEmpty()) {
            return;
        }
        double radius = config.getMergeRadius();
        double radiusSq = radius * radius;
        List<ChunkKey> snapshot = new ArrayList<>(activeItemChunks);

        for (ChunkKey key : snapshot) {
            World world = Bukkit.getWorld(key.worldUid());
            if (world == null || config.isWorldDisabled(world.getName()) || !world.isChunkLoaded(key.x(), key.z())) {
                activeItemChunks.remove(key);
                continue;
            }
            Bukkit.getRegionScheduler().execute(plugin, world, key.x(), key.z(), () -> {
                try {
                    if (!world.isChunkLoaded(key.x(), key.z())) {
                        activeItemChunks.remove(key);
                        return;
                    }
                    Chunk chunk = world.getChunkAt(key.x(), key.z());
                    List<Item> chunkItems = new ArrayList<>();
                    for (Entity entity : chunk.getEntities()) {
                        if (entity instanceof Item item && isStackableEntity(item)) {
                            chunkItems.add(item);
                        }
                    }
                    if (chunkItems.isEmpty()) {
                        activeItemChunks.remove(key);
                        return;
                    }

                    for (Item target : chunkItems) {
                        if (!target.isValid() || target.isDead()) continue;
                        if (!config.isUnlimited() && getStackedAmount(target) >= config.getMaxStackSize()) {
                            continue;
                        }
                        List<Entity> nearby = target.getNearbyEntities(radius, radius, radius);
                        for (Entity otherEntity : nearby) {
                            if (!(otherEntity instanceof Item other)) continue;
                            if (other == target || !other.isValid() || other.isDead()) continue;
                            if (!Bukkit.isOwnedByCurrentRegion(other)) continue;
                            if (target.getLocation().distanceSquared(other.getLocation()) > radiusSq) continue;
                            if (!canStackTogether(target, other)) continue;

                            mergeInto(target, other);
                            if (!config.isUnlimited() && getStackedAmount(target) >= config.getMaxStackSize()) {
                                break;
                            }
                        }
                    }

                    boolean anyAlive = false;
                    for (Item it : chunkItems) {
                        if (it.isValid() && !it.isDead()) {
                            anyAlive = true;
                            updateDisplay(it);
                        }
                    }
                    if (!anyAlive) {
                        activeItemChunks.remove(key);
                    }
                } catch (Throwable ignored) {
                }
            });
        }
    }

    public boolean isSpawningRemainder() {
        return Boolean.TRUE.equals(spawningRemainder.get());
    }

    public void runWithRemainderGuard(Runnable action) {
        spawningRemainder.set(Boolean.TRUE);
        try {
            action.run();
        } finally {
            spawningRemainder.set(Boolean.FALSE);
        }
    }

    public boolean isStackableEntity(Item item) {
        if (item == null || !item.isValid() || item.isDead()) {
            return false;
        }
        if (config.isWorldDisabled(item.getWorld().getName())) {
            return false;
        }
        if (!item.canPlayerPickup() || item.getPickupDelay() >= NO_PICKUP_DELAY_THRESHOLD) {
            return false;
        }
        ItemStack stack = item.getItemStack();
        if (stack == null || stack.getType() == Material.AIR || stack.getAmount() <= 0) {
            return false;
        }
        return !config.isBlacklisted(stack.getType());
    }

    public boolean canStackTogether(Item target, Item source) {
        if (target == null || source == null || target == source) {
            return false;
        }
        if (target.getUniqueId().equals(source.getUniqueId())) {
            return false;
        }
        if (!Bukkit.isOwnedByCurrentRegion(target) || !Bukkit.isOwnedByCurrentRegion(source)) {
            return false;
        }
        if (!isStackableEntity(target) || !isStackableEntity(source)) {
            return false;
        }
        if (!Objects.equals(target.getOwner(), source.getOwner())) {
            return false;
        }
        if (!target.getItemStack().isSimilar(source.getItemStack())) {
            return false;
        }
        if (!config.isUnlimited()) {
            int targetAmount = getStackedAmount(target);
            return targetAmount < config.getMaxStackSize();
        }
        return getStackedAmount(target) < Integer.MAX_VALUE;
    }

    public boolean hasStackedTag(Item item) {
        if (item == null) return false;
        return item.getPersistentDataContainer().has(amountKey, PersistentDataType.INTEGER);
    }

    public int getStackedAmount(Item item) {
        if (item == null) return 0;
        Integer stored = item.getPersistentDataContainer().get(amountKey, PersistentDataType.INTEGER);
        int vanilla = item.getItemStack() != null ? item.getItemStack().getAmount() : 0;
        if (stored != null && stored > 0) {
            return stored;
        }
        return Math.max(0, vanilla);
    }

    public void setStackedAmount(Item item, int totalAmount) {
        if (item == null || !item.isValid() || item.isDead()) {
            return;
        }
        if (totalAmount <= 0) {
            item.remove();
            return;
        }

        ItemStack stack = item.getItemStack();
        if (stack == null || stack.getType() == Material.AIR) {
            item.remove();
            return;
        }

        int maxVanilla = Math.max(1, stack.getMaxStackSize());
        int safeVanillaAmount = Math.min(totalAmount, maxVanilla);
        if (stack.getAmount() != safeVanillaAmount) {
            stack.setAmount(safeVanillaAmount);
            item.setItemStack(stack);
        }

        PersistentDataContainer pdc = item.getPersistentDataContainer();
        if (totalAmount > 1) {
            pdc.set(amountKey, PersistentDataType.INTEGER, totalAmount);
        } else {
            pdc.remove(amountKey);
        }

        updateDisplay(item, totalAmount);
    }

    public void clearStackedData(Item item) {
        if (item == null) return;
        item.getPersistentDataContainer().remove(amountKey);
        item.customName(null);
        item.setCustomNameVisible(false);
    }

    public void updateDisplay(Item item) {
        if (item == null || !item.isValid() || item.isDead()) return;
        updateDisplay(item, getStackedAmount(item));
    }

    public void updateDisplay(Item item, int amount) {
        if (item == null || !item.isValid() || item.isDead()) return;
        if (!config.isDisplayEnabled() || amount < config.getDisplayMinAmount()) {
            if (hasStackedTag(item) || item.isCustomNameVisible()) {
                item.customName(null);
                item.setCustomNameVisible(false);
            }
            return;
        }

        String itemName = resolveItemDisplayName(item.getItemStack());
        Component display = formatDisplay(config.getDisplayFormat(), amount, itemName, config.isDisplaySmallCaps());
        item.customName(display);
        item.setCustomNameVisible(true);
    }

    /**
     * Resets the vanilla item despawn timer (5 min / server despawn rate) back to tick 1
     * on the owning Folia region thread without affecting items with unlimited lifetime
     * or disabled aging.
     *
     * @return true if the despawn timer was reset.
     */
    public static boolean resetDespawnTimer(Item item) {
        if (item == null || !item.isValid() || item.isDead()) {
            return false;
        }
        if (Bukkit.getServer() != null && !Bukkit.isOwnedByCurrentRegion(item)) {
            return false;
        }
        try {
            if (item.isUnlimitedLifetime() || !item.willAge()) {
                return false;
            }
            item.setTicksLived(1);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Merges source into target (must be called on the owning region thread of both entities).
     *
     * @return true if source was completely consumed (and removed).
     */
    public boolean mergeInto(Item target, Item source) {
        if (!canStackTogether(target, source)) {
            return false;
        }

        int targetAmount = getStackedAmount(target);
        int sourceAmount = getStackedAmount(source);
        if (sourceAmount <= 0) {
            source.remove();
            return true;
        }

        int maxCap = config.isUnlimited() ? Integer.MAX_VALUE : config.getMaxStackSize();
        long available = (long) maxCap - (long) targetAmount;
        if (available <= 0) {
            return false;
        }

        int toMove = (int) Math.min((long) sourceAmount, available);
        int newTargetAmount = targetAmount + toMove;
        int remainingSource = sourceAmount - toMove;

        setStackedAmount(target, newTargetAmount);
        if (config.isResetDespawnTimerOnMerge()) {
            resetDespawnTimer(target);
        }

        if (remainingSource <= 0) {
            source.remove();
            return true;
        } else {
            setStackedAmount(source, remainingSource);
            return false;
        }
    }

    /**
     * Attempts to merge a newly spawned item into any nearby compatible item on the current region thread.
     */
    public boolean tryMergeSpawned(Item spawned) {
        if (!isStackableEntity(spawned)) {
            return false;
        }
        double radius = config.getMergeRadius();
        List<Entity> nearby = spawned.getNearbyEntities(radius, radius, radius);
        for (Entity entity : nearby) {
            if (!(entity instanceof Item candidate)) continue;
            if (!canStackTogether(candidate, spawned)) continue;

            boolean consumed = mergeInto(candidate, spawned);
            if (consumed) {
                return true;
            }
        }
        int current = getStackedAmount(spawned);
        if (current >= config.getDisplayMinAmount()) {
            setStackedAmount(spawned, current);
        }
        return false;
    }

    public void mergeAllWorldsAsync(Consumer<MergeResult> onComplete) {
        Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
            List<ChunkRef> chunks = collectLoadedChunks();
            if (chunks.isEmpty()) {
                if (onComplete != null) {
                    onComplete.accept(new MergeResult(0, 0));
                }
                return;
            }

            double radius = config.getMergeRadius();
            double radiusSq = radius * radius;
            AtomicInteger mergedCount = new AtomicInteger(0);
            AtomicInteger activeCount = new AtomicInteger(0);
            AtomicInteger remaining = new AtomicInteger(chunks.size());

            for (ChunkRef ref : chunks) {
                Bukkit.getRegionScheduler().execute(plugin, ref.world, ref.x, ref.z, () -> {
                    try {
                        if (ref.world.isChunkLoaded(ref.x, ref.z)) {
                            Chunk chunk = ref.world.getChunkAt(ref.x, ref.z);
                            List<Item> chunkItems = new ArrayList<>();
                            for (Entity entity : chunk.getEntities()) {
                                if (entity instanceof Item item && isStackableEntity(item)) {
                                    chunkItems.add(item);
                                }
                            }

                            for (Item target : chunkItems) {
                                if (!target.isValid() || target.isDead()) continue;
                                if (!config.isUnlimited() && getStackedAmount(target) >= config.getMaxStackSize()) {
                                    continue;
                                }

                                List<Entity> nearby = target.getNearbyEntities(radius, radius, radius);
                                for (Entity otherEntity : nearby) {
                                    if (!(otherEntity instanceof Item other)) continue;
                                    if (other == target || !other.isValid() || other.isDead()) continue;
                                    if (!Bukkit.isOwnedByCurrentRegion(other)) continue;
                                    if (target.getLocation().distanceSquared(other.getLocation()) > radiusSq) continue;
                                    if (!canStackTogether(target, other)) continue;

                                    if (mergeInto(target, other)) {
                                        mergedCount.incrementAndGet();
                                    }
                                    if (!config.isUnlimited() && getStackedAmount(target) >= config.getMaxStackSize()) {
                                        break;
                                    }
                                }
                            }

                            for (Item it : chunkItems) {
                                if (it.isValid() && !it.isDead()) {
                                    activeCount.incrementAndGet();
                                    updateDisplay(it);
                                }
                            }
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        if (remaining.decrementAndGet() == 0 && onComplete != null) {
                            onComplete.accept(new MergeResult(mergedCount.get(), activeCount.get()));
                        }
                    }
                });
            }
        });
    }

    public void refreshAllDisplaysAsync() {
        Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
            List<ChunkRef> chunks = collectLoadedChunks();
            for (ChunkRef ref : chunks) {
                Bukkit.getRegionScheduler().execute(plugin, ref.world, ref.x, ref.z, () -> {
                    try {
                        if (ref.world.isChunkLoaded(ref.x, ref.z)) {
                            Chunk chunk = ref.world.getChunkAt(ref.x, ref.z);
                            for (Entity entity : chunk.getEntities()) {
                                if (entity instanceof Item item && item.isValid() && !item.isDead()
                                        && (hasStackedTag(item) || isStackableEntity(item))) {
                                    updateDisplay(item);
                                }
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                });
            }
        });
    }

    public void collectStatsAsync(Consumer<Stats> onComplete) {
        Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
            List<ChunkRef> chunks = collectLoadedChunks();
            if (chunks.isEmpty()) {
                if (onComplete != null) {
                    onComplete.accept(new Stats(0, 0));
                }
                return;
            }

            AtomicInteger entityCount = new AtomicInteger(0);
            AtomicLong totalItems = new AtomicLong(0);
            AtomicInteger remaining = new AtomicInteger(chunks.size());

            for (ChunkRef ref : chunks) {
                Bukkit.getRegionScheduler().execute(plugin, ref.world, ref.x, ref.z, () -> {
                    try {
                        if (ref.world.isChunkLoaded(ref.x, ref.z)) {
                            Chunk chunk = ref.world.getChunkAt(ref.x, ref.z);
                            for (Entity entity : chunk.getEntities()) {
                                if (entity instanceof Item item && item.isValid() && !item.isDead() && isStackableEntity(item)) {
                                    entityCount.incrementAndGet();
                                    totalItems.addAndGet(getStackedAmount(item));
                                }
                            }
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        if (remaining.decrementAndGet() == 0 && onComplete != null) {
                            onComplete.accept(new Stats(entityCount.get(), totalItems.get()));
                        }
                    }
                });
            }
        });
    }

    private List<ChunkRef> collectLoadedChunks() {
        List<ChunkRef> chunks = new ArrayList<>();
        for (World world : Bukkit.getWorlds()) {
            if (config.isWorldDisabled(world.getName())) continue;
            for (Chunk chunk : world.getLoadedChunks()) {
                chunks.add(new ChunkRef(world, chunk.getX(), chunk.getZ()));
            }
        }
        return chunks;
    }

    public static int calculateInventorySpace(ItemStack[] contents, ItemStack template) {
        if (contents == null || template == null || template.getType() == Material.AIR) {
            return 0;
        }
        int maxStack = Math.max(1, template.getMaxStackSize());
        long space = 0;
        for (ItemStack slot : contents) {
            if (slot == null || slot.getType() == Material.AIR) {
                space += maxStack;
            } else if (slot.isSimilar(template) && slot.getAmount() < maxStack) {
                space += (maxStack - slot.getAmount());
            }
            if (space >= Integer.MAX_VALUE) {
                return Integer.MAX_VALUE;
            }
        }
        return (int) space;
    }

    public static int addItemsToInventory(Inventory inventory, ItemStack template, int amountToAdd) {
        if (inventory == null || template == null || amountToAdd <= 0) {
            return 0;
        }
        int maxStack = Math.max(1, template.getMaxStackSize());
        int remaining = amountToAdd;
        int leftoverTotal = 0;

        while (remaining > 0) {
            int batch = Math.min(remaining, maxStack);
            ItemStack give = template.clone();
            give.setAmount(batch);
            Map<Integer, ItemStack> overflow = inventory.addItem(give);
            if (!overflow.isEmpty()) {
                for (ItemStack left : overflow.values()) {
                    if (left != null) {
                        leftoverTotal += left.getAmount();
                    }
                }
                leftoverTotal += (remaining - batch);
                break;
            }
            remaining -= batch;
        }
        return amountToAdd - leftoverTotal;
    }

    public static String resolveItemDisplayName(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR) {
            return "Item";
        }
        if (stack.hasItemMeta()) {
            ItemMeta meta = stack.getItemMeta();
            if (meta != null) {
                if (meta.hasDisplayName() && meta.displayName() != null) {
                    String plain = PLAIN.serialize(meta.displayName()).trim();
                    if (!plain.isEmpty()) return plain;
                }
                if (meta.hasItemName()) {
                    String plain = PLAIN.serialize(meta.itemName()).trim();
                    if (!plain.isEmpty()) return plain;
                }
            }
        }
        return MaterialNameUtil.prettify(stack.getType());
    }

    public static String formatAmount(int amount) {
        return NumberFormat.getIntegerInstance(Locale.GERMANY).format(amount);
    }

    public static Component formatDisplay(String format, int amount, String itemName, boolean smallCaps) {
        String formattedAmount = formatAmount(amount);
        String nameValue = smallCaps ? SmallCapsUtil.toSmallCaps(itemName) : itemName;
        String raw = format != null ? format : "<gold><bold>{amount}x</bold></gold> <white>{item}</white>";
        if (smallCaps) {
            return Text.line(raw, Map.of("amount", formattedAmount, "item", nameValue));
        }
        String replaced = raw
                .replace("{amount}", Text.escape(formattedAmount))
                .replace("{item}", Text.escape(nameValue));
        return Text.noItalic(MM.deserialize(replaced));
    }
}
