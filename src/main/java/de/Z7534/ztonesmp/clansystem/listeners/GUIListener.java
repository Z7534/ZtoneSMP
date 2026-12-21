package de.Z7534.ztonesmp.clansystem.listeners;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.gui.AbstractGUI;
import de.Z7534.ztonesmp.clansystem.gui.ClanChestGUI;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

public class GUIListener implements Listener {

    private final ZtoneSMP plugin;

    public GUIListener(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        InventoryHolder holder = event.getInventory().getHolder(false);

        if (holder instanceof AbstractGUI gui) {
            gui.handleClick(event);
            return;
        }

        if (holder instanceof ClanChestGUI holderChest) {
            ClanChestGUI chestGui = ClanChestGUI.getOpenChest(player);
            if (chestGui != null) {
                chestGui.handleClick(event);
            } else {
                holderChest.handleClick(event);
            }
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        InventoryHolder holder = event.getInventory().getHolder(false);

        if (holder instanceof AbstractGUI) {
            event.setCancelled(true);
            return;
        }

        if (holder instanceof ClanChestGUI holderChest) {
            ClanChestGUI chestGui = ClanChestGUI.getOpenChest(player);
            if (chestGui != null) {
                chestGui.handleDrag(event);
            } else {
                holderChest.handleDrag(event);
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }

        InventoryHolder holder = event.getInventory().getHolder(false);

        if (holder instanceof AbstractGUI) {
            AbstractGUI.removeOpenGui(player);
            return;
        }

        if (holder instanceof ClanChestGUI holderChest) {
            ClanChestGUI chestGui = ClanChestGUI.getOpenChest(player);
            if (chestGui != null) {
                chestGui.handleClose(event);
            } else {
                holderChest.handleClose(event);
            }
        }
    }
}
