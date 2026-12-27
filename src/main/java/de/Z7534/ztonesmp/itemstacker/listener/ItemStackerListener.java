package de.Z7534.ztonesmp.itemstacker.listener;

import de.Z7534.ztonesmp.itemstacker.config.ItemStackerConfig;
import de.Z7534.ztonesmp.itemstacker.manager.ItemStackerManager;
import org.bukkit.Sound;
import org.bukkit.Statistic;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.ThreadLocalRandom;

public class ItemStackerListener implements Listener {

    private final ItemStackerManager manager;
    private final ItemStackerConfig config;

    public ItemStackerListener(ItemStackerManager manager, ItemStackerConfig config) {
        this.manager = manager;
        this.config = config;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        if (manager.isSpawningRemainder()) {
            return;
        }
        Item item = event.getEntity();
        if (item == null || item.getWorld() == null || config.isWorldDisabled(item.getWorld().getName())) {
            return;
        }
        ItemStack stack = item.getItemStack();
        if (stack != null && !config.isBlacklisted(stack.getType())) {
            manager.trackChunk(item);
        }
        if (!manager.isStackableEntity(item)) {
            return;
        }
        if (manager.tryMergeSpawned(item)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemMerge(ItemMergeEvent event) {
        Item source = event.getEntity();
        Item target = event.getTarget();

        if (!manager.isStackableEntity(target) && !manager.isStackableEntity(source)) {
            return;
        }
        if (!manager.canStackTogether(target, source)) {
            if (manager.hasStackedTag(target) || manager.hasStackedTag(source)) {
                event.setCancelled(true);
            }
            return;
        }

        event.setCancelled(true);
        manager.trackChunk(target);
        manager.mergeInto(target, source);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityPickup(EntityPickupItemEvent event) {
        Item item = event.getItem();
        if (!item.isValid() || item.isDead()) {
            return;
        }

        int total = manager.getStackedAmount(item);
        ItemStack stack = item.getItemStack();
        int vanilla = stack.getAmount();

        if (total <= vanilla && !manager.hasStackedTag(item)) {
            if (event.getRemaining() > 0 && config.isResetDespawnTimerOnPickup() && manager.isStackableEntity(item)) {
                ItemStackerManager.resetDespawnTimer(item);
            }
            return;
        }

        if (event.getEntity() instanceof Player player) {
            ItemStack template = stack.clone();
            template.setAmount(1);

            int space = ItemStackerManager.calculateInventorySpace(player.getInventory().getStorageContents(), template);
            if (space <= 0) {
                event.setCancelled(true);
                return;
            }

            int toGive = Math.min(total, space);
            event.setCancelled(true);

            int actuallyGiven = ItemStackerManager.addItemsToInventory(player.getInventory(), template, toGive);
            int remaining = total - actuallyGiven;

            if (actuallyGiven > 0) {
                player.incrementStatistic(Statistic.PICKUP, template.getType(), actuallyGiven);
                float pitch = ((ThreadLocalRandom.current().nextFloat() - ThreadLocalRandom.current().nextFloat()) * 0.7f + 1.0f) * 2.0f;
                player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.2f, pitch);
            }

            if (remaining <= 0) {
                if (actuallyGiven > 0) {
                    try {
                        player.playPickupItemAnimation(item, Math.min(actuallyGiven, Math.max(1, template.getMaxStackSize())));
                    } catch (Throwable ignored) {
                    }
                }
                item.remove();
            } else {
                // Do NOT call playPickupItemAnimation when remaining > 0:
                // ClientboundTakeItemEntityPacket destroys the entity client-side even though it stays alive server-side!
                manager.setStackedAmount(item, remaining);
                if (actuallyGiven > 0 && config.isResetDespawnTimerOnPickup()) {
                    ItemStackerManager.resetDespawnTimer(item);
                }
                item.setPickupDelay(5);
            }
            return;
        }

        // Non-player entity (Allay, Villager, Zombie, Piglin, Fox, etc.)
        if (total > vanilla) {
            int remaining = total - vanilla;
            int previousTicksLived = Math.max(1, item.getTicksLived());
            manager.clearStackedData(item);

            ItemStack remainderTemplate = stack.clone();
            remainderTemplate.setAmount(Math.min(remaining, Math.max(1, remainderTemplate.getMaxStackSize())));

            manager.runWithRemainderGuard(() -> {
                Item spawned = item.getWorld().dropItem(item.getLocation(), remainderTemplate);
                spawned.setVelocity(item.getVelocity());
                spawned.setOwner(item.getOwner());
                spawned.setThrower(item.getThrower());
                spawned.setPickupDelay(10);
                manager.setStackedAmount(spawned, remaining);
                if (!config.isResetDespawnTimerOnPickup()) {
                    try {
                        spawned.setTicksLived(previousTicksLived);
                    } catch (Throwable ignored) {
                    }
                }
            });
        } else {
            manager.clearStackedData(item);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHopperPickup(InventoryPickupItemEvent event) {
        Item item = event.getItem();
        if (!item.isValid() || item.isDead()) {
            return;
        }

        int total = manager.getStackedAmount(item);
        ItemStack stack = item.getItemStack();
        int vanilla = stack.getAmount();

        if (total <= vanilla && !manager.hasStackedTag(item)) {
            return;
        }

        Inventory inv = event.getInventory();
        ItemStack template = stack.clone();
        template.setAmount(1);

        int space = ItemStackerManager.calculateInventorySpace(inv.getStorageContents(), template);
        if (space <= 0) {
            event.setCancelled(true);
            return;
        }

        int toTransfer = Math.min(total, space);
        event.setCancelled(true);

        int transferred = ItemStackerManager.addItemsToInventory(inv, template, toTransfer);
        int remaining = total - transferred;

        if (remaining <= 0) {
            item.remove();
        } else {
            manager.setStackedAmount(item, remaining);
            if (transferred > 0 && config.isResetDespawnTimerOnPickup()) {
                ItemStackerManager.resetDespawnTimer(item);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChunkLoad(ChunkLoadEvent event) {
        if (config.isWorldDisabled(event.getWorld().getName())) {
            return;
        }
        boolean hasStackableItem = false;
        for (Entity entity : event.getChunk().getEntities()) {
            if (entity instanceof Item item) {
                if (manager.hasStackedTag(item)) {
                    manager.updateDisplay(item);
                }
                if (manager.isStackableEntity(item)) {
                    hasStackableItem = true;
                }
            }
        }
        if (hasStackableItem) {
            manager.trackChunk(event.getWorld(), event.getChunk().getX(), event.getChunk().getZ());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        manager.untrackChunk(event.getWorld(), event.getChunk().getX(), event.getChunk().getZ());
    }
}
