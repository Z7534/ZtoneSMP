package de.Z7534.ztonesmp.clansystem.listeners;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.gui.AbstractGUI;
import de.Z7534.ztonesmp.clansystem.gui.ClanChestGUI;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public class PlayerListener implements Listener {

    private final ZtoneSMP plugin;

    public PlayerListener(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        plugin.getDatabaseManager().clearExpiredCooldowns();
        if (plugin.getClanInactivityManager() != null) {
            plugin.getClanInactivityManager().touchMemberActivity(player);
        }

        if (plugin.getGlowManager() != null) {
            plugin.getGlowManager().onJoin(player);
            player.getScheduler().runDelayed(plugin, task -> {
                if (player.isOnline()) {
                    plugin.getGlowManager().applyToPlayer(player);
                }
            }, null, 2L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();

        if (plugin.getClanInactivityManager() != null) {
            plugin.getClanInactivityManager().touchMemberActivity(player);
        }

        if (plugin.getGlowManager() != null) {
            plugin.getGlowManager().onQuit(player);
        }

        ChatListener.clearToggles(player.getUniqueId());
        plugin.getChatInputManager().cancel(player.getUniqueId());

        AbstractGUI.removeOpenGui(player);
        ClanChestGUI.removeOpenChest(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();

        if (plugin.getGlowManager() != null) {
            plugin.getGlowManager().onJoin(player);
            player.getScheduler().runDelayed(plugin, task -> {
                if (player.isOnline()) {
                    plugin.getGlowManager().applyToPlayer(player);
                }
            }, null, 2L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();

        if (plugin.getGlowManager() != null) {
            player.getScheduler().runDelayed(plugin, task -> {
                if (player.isOnline()) {
                    plugin.getGlowManager().applyToPlayer(player);
                }
            }, null, 2L);
        }
    }
}
