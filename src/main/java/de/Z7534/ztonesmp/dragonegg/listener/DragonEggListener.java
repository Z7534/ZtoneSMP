package de.Z7534.ztonesmp.dragonegg.listener;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.dragonegg.config.DragonEggConfig;
import de.Z7534.ztonesmp.dragonegg.gui.DragonEggQuestGui;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggBypassManager;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggManager;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggQuestManager;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BundleMeta;

import java.util.Map;

public class DragonEggListener implements Listener {

    private final ZtoneSMP plugin;
    private final DragonEggConfig config;
    private final DragonEggManager manager;
    private final DragonEggBypassManager bypassManager;
    private final DragonEggQuestManager questManager;

    public DragonEggListener(ZtoneSMP plugin, DragonEggConfig config, DragonEggManager manager,
                             DragonEggBypassManager bypassManager, DragonEggQuestManager questManager) {
        this.plugin = plugin;
        this.config = config;
        this.manager = manager;
        this.bypassManager = bypassManager;
        this.questManager = questManager;
    }

    private void scheduleCheck(Player player) {
        if (player == null || !plugin.isEnabled()) return;
        player.getScheduler().run(plugin, task -> {
            if (player.isOnline()) {
                manager.updatePlayer(player);
            }
        }, null);
    }

    private boolean isBundle(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        if (item.getType().name().endsWith("BUNDLE")) return true;
        return item.hasItemMeta() && item.getItemMeta() instanceof BundleMeta;
    }

    private final java.util.Map<java.util.UUID, Long> lastStoreWarning = new java.util.concurrent.ConcurrentHashMap<>();

    private void sendCannotStore(Player player) {
        long now = System.currentTimeMillis();
        Long last = lastStoreWarning.get(player.getUniqueId());
        if (last != null && now - last < 250L) return;
        lastStoreWarning.put(player.getUniqueId(), now);
        player.sendMessage(config.getMessage("cannot-store"));
    }

    private boolean isBlockedBlockContainer(Material type) {
        if (type.name().endsWith("_SHELF")) {
            return true;
        }
        return switch (type) {
            case DECORATED_POT, CHISELED_BOOKSHELF, CAMPFIRE, SOUL_CAMPFIRE,
                    COMPOSTER, JUKEBOX, LECTERN, FLOWER_POT, RESPAWN_ANCHOR -> true;
            default -> false;
        };
    }

    private boolean isBlockedEntityContainer(Entity entity) {
        return entity instanceof ItemFrame
                || entity instanceof ArmorStand
                || entity instanceof Allay
                || entity instanceof ChestedHorse
                || entity instanceof ChestBoat
                || entity instanceof org.bukkit.entity.minecart.StorageMinecart
                || entity instanceof org.bukkit.entity.minecart.HopperMinecart
                || entity instanceof Fox
                || entity instanceof Dolphin;
    }

    // ==================== QUEST & VAULT GUI ====================

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuestOrVaultGuiClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        InventoryHolder holder = event.getView().getTopInventory().getHolder(false);
        if (holder instanceof DragonEggQuestGui.QuestHolder) {
            event.setCancelled(true);
            return;
        }
        if (holder instanceof DragonEggQuestGui.VaultHolder) {
            event.setCancelled(true);
            if (!questManager.isAdmin(player)) {
                return;
            }
            int rawSlot = event.getRawSlot();
            if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
                return;
            }
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType().isAir()) {
                return;
            }
            ItemStack taken = questManager.takeFromVault(rawSlot);
            if (taken == null) {
                DragonEggQuestGui.openVaultGui(player, questManager);
                return;
            }
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(taken);
            if (!overflow.isEmpty()) {
                for (ItemStack drop : overflow.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), drop);
                }
            }
            player.sendMessage(config.getMessage("vault-taken"));
            if (questManager.isVaultEmpty()) {
                player.closeInventory();
            } else {
                DragonEggQuestGui.openVaultGui(player, questManager);
            }
            scheduleCheck(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuestOrVaultGuiDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder(false);
        if (holder instanceof DragonEggQuestGui.QuestHolder || holder instanceof DragonEggQuestGui.VaultHolder) {
            event.setCancelled(true);
        }
    }

    // ==================== QUEST-FORTSCHRITT ====================

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreakQuest(BlockBreakEvent event) {
        questManager.recordBlockBreak(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeathQuest(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity instanceof Mob)) return;
        Player killer = entity.getKiller();
        if (killer != null) {
            if (org.bukkit.Bukkit.isOwnedByCurrentRegion(killer)) {
                questManager.recordMobKill(killer);
            } else if (plugin.isEnabled()) {
                killer.getScheduler().run(plugin, task -> {
                    if (killer.isOnline()) {
                        questManager.recordMobKill(killer);
                    }
                }, null);
            }
        }
    }

    // ==================== CONTAINER-SPERRE ====================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClickProtect(InventoryClickEvent event) {
        if (!config.isBlockContainers()) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (bypassManager.isActive(player)) return;

        Inventory topInv = event.getView().getTopInventory();
        InventoryHolder topHolder = topInv.getHolder(false);
        if (topHolder instanceof DragonEggQuestGui.QuestHolder || topHolder instanceof DragonEggQuestGui.VaultHolder) {
            return;
        }
        int topSize = topInv.getSize();
        int rawSlot = event.getRawSlot();
        boolean clickedTop = rawSlot >= 0 && rawSlot < topSize;
        boolean isExternalTop = topInv.getType() != InventoryType.CRAFTING;

        ItemStack cursor = event.getCursor();
        ItemStack current = event.getCurrentItem();

        // 1. Bundle-Interaktion im eigenen Inventar (Ei in Bundle oder Bundle auf Ei)
        if ((isBundle(cursor) && manager.isOrContainsEgg(current))
                || (manager.isOrContainsEgg(cursor) && isBundle(current))) {
            event.setCancelled(true);
            player.sendMessage(config.getMessage("cannot-store"));
            return;
        }

        // 2. Shift-Click aus Spieler-Inventar in externen Container (oder 2x2 Crafting)
        if (event.isShiftClick() && !clickedTop && isExternalTop) {
            if (manager.isOrContainsEgg(current)) {
                event.setCancelled(true);
                player.sendMessage(config.getMessage("cannot-store"));
                return;
            }
        }

        // 3. Direkter Klick in Top-Inventar (externer Container ODER 2x2 Crafting-Grid im Spielerinventar)
        if (clickedTop) {
            // 3a. Cursor enthält Drachenei -> Hineinlegen/Tauschen blockieren
            if (manager.isOrContainsEgg(cursor)) {
                event.setCancelled(true);
                player.sendMessage(config.getMessage("cannot-store"));
                return;
            }

            // 3b. Nummerntaste (1-9) -> Hotbar-Slot in Top-Inventar verschieben
            if (event.getClick() == ClickType.NUMBER_KEY) {
                int hotbarButton = event.getHotbarButton();
                if (hotbarButton >= 0 && hotbarButton < 9) {
                    ItemStack hotbarItem = player.getInventory().getItem(hotbarButton);
                    if (manager.isOrContainsEgg(hotbarItem)) {
                        event.setCancelled(true);
                        player.sendMessage(config.getMessage("cannot-store"));
                        return;
                    }
                }
            }

            // 3c. Offhand-Taste (F) -> Offhand-Item in Top-Inventar verschieben
            if (event.getClick() == ClickType.SWAP_OFFHAND) {
                ItemStack offhand = player.getInventory().getItemInOffHand();
                if (manager.isOrContainsEgg(offhand)) {
                    event.setCancelled(true);
                    player.sendMessage(config.getMessage("cannot-store"));
                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryDragProtect(InventoryDragEvent event) {
        if (!config.isBlockContainers()) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (bypassManager.isActive(player)) return;

        Inventory topInv = event.getView().getTopInventory();
        InventoryHolder topHolder = topInv.getHolder(false);
        if (topHolder instanceof DragonEggQuestGui.QuestHolder || topHolder instanceof DragonEggQuestGui.VaultHolder) {
            return;
        }

        if (!manager.isOrContainsEgg(event.getOldCursor())) {
            return;
        }

        int topSize = topInv.getSize();
        for (int slot : event.getRawSlots()) {
            if (slot < topSize) {
                event.setCancelled(true);
                player.sendMessage(config.getMessage("cannot-store"));
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryMoveItem(InventoryMoveItemEvent event) {
        if (!config.isBlockContainers()) return;
        if (manager.isOrContainsEgg(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryPickupItem(InventoryPickupItemEvent event) {
        if (!config.isBlockContainers()) return;
        if (manager.isOrContainsEgg(event.getItem().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMobPickupEgg(EntityPickupItemEvent event) {
        if (!config.isBlockContainers()) return;
        if (event.getEntity() instanceof Player) return;
        if (manager.isOrContainsEgg(event.getItem().getItemStack())) {
            event.setCancelled(true);
        }
    }

    // ==================== ENTITY- & SPEZIALBLOCK-SPERRE ====================
    // (Normales Platzieren als Block & Droppen sind ausdrücklich ERLAUBT!)

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (!config.isBlockContainers()) return;
        Player player = event.getPlayer();
        if (bypassManager.isActive(player)) return;
        if (!isBlockedEntityContainer(event.getRightClicked())) return;

        ItemStack used = event.getHand() == EquipmentSlot.OFF_HAND
                ? player.getInventory().getItemInOffHand()
                : player.getInventory().getItemInMainHand();

        if (manager.isOrContainsEgg(used)) {
            event.setCancelled(true);
            sendCannotStore(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        if (!config.isBlockContainers()) return;
        Player player = event.getPlayer();
        if (bypassManager.isActive(player)) return;
        if (!isBlockedEntityContainer(event.getRightClicked())) return;

        ItemStack used = event.getHand() == EquipmentSlot.OFF_HAND
                ? player.getInventory().getItemInOffHand()
                : player.getInventory().getItemInMainHand();

        if (manager.isOrContainsEgg(used)) {
            event.setCancelled(true);
            sendCannotStore(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractSpecialBlock(PlayerInteractEvent event) {
        if (!config.isBlockContainers()) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block clicked = event.getClickedBlock();
        if (clicked == null || !isBlockedBlockContainer(clicked.getType())) return;

        Player player = event.getPlayer();
        if (bypassManager.isActive(player)) return;

        ItemStack used = event.getHand() == EquipmentSlot.OFF_HAND
                ? player.getInventory().getItemInOffHand()
                : player.getInventory().getItemInMainHand();

        if (manager.isOrContainsEgg(used)) {
            event.setCancelled(true);
            player.sendMessage(config.getMessage("cannot-store"));
        }
    }

    // ==================== GLOW-TRACKING ====================

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (bypassManager.handleJoin(player)) {
            player.sendMessage(config.getMessage("bypass-auto-join"));
        }
        questManager.handleJoin(player);
        scheduleCheck(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        lastStoreWarning.remove(player.getUniqueId());
        questManager.handleQuit(player);
        bypassManager.reset(player.getUniqueId());
        manager.onQuit(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        scheduleCheck(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        scheduleCheck(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            scheduleCheck(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        scheduleCheck(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            scheduleCheck(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            scheduleCheck(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            scheduleCheck(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        scheduleCheck(event.getPlayer());
    }
}
