package de.Z7534.ztonesmp.dragonegg.manager;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.dragonegg.config.DragonEggConfig;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DragonEggManager {

    private final ZtoneSMP plugin;
    private final DragonEggConfig config;
    private final DragonEggBypassManager bypassManager;

    private final Set<UUID> eggHolders = ConcurrentHashMap.newKeySet();
    private final Set<UUID> activeGlowingHolders = ConcurrentHashMap.newKeySet();
    private ScheduledTask scanTask;

    public DragonEggManager(ZtoneSMP plugin, DragonEggConfig config, DragonEggBypassManager bypassManager) {
        this.plugin = plugin;
        this.config = config;
        this.bypassManager = bypassManager;
    }

    public void start() {
        stop();
        this.scanTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(
                plugin,
                task -> scanAllOnlinePlayers(),
                20L,
                20L
        );
    }

    public void stop() {
        if (scanTask != null) {
            try {
                scanTask.cancel();
            } catch (Throwable ignored) {
            }
            scanTask = null;
        }
        for (UUID uuid : eggHolders) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) {
                Runnable clearGlow = () -> {
                    if (p.isOnline() && !hasOtherGlowActive(p)) {
                        p.setGlowing(false);
                    }
                };
                if (Bukkit.isOwnedByCurrentRegion(p) || !plugin.isEnabled()) {
                    try {
                        clearGlow.run();
                    } catch (Throwable ignored) {
                    }
                } else {
                    p.getScheduler().run(plugin, t -> clearGlow.run(), null);
                }
            }
        }
        eggHolders.clear();
        activeGlowingHolders.clear();
    }

    public void scanAllOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            scheduleUpdatePlayer(player);
        }
    }

    public void scheduleUpdatePlayer(Player player) {
        if (player == null || !player.isOnline()) return;
        if (Bukkit.isOwnedByCurrentRegion(player)) {
            updatePlayer(player);
        } else if (plugin.isEnabled()) {
            player.getScheduler().run(plugin, task -> {
                if (player.isOnline()) {
                    updatePlayer(player);
                }
            }, null);
        }
    }

    public boolean checkHoldsEgg(Player player) {
        if (player == null || !player.isOnline()) return false;

        try {
            if (isOrContainsEgg(player.getItemOnCursor())) {
                return true;
            }
        } catch (Throwable ignored) {
        }

        try {
            if (player.getOpenInventory() != null && isOrContainsEgg(player.getOpenInventory().getCursor())) {
                return true;
            }
        } catch (Throwable ignored) {
        }

        try {
            if (isOrContainsEgg(player.getInventory().getItemInMainHand())) {
                return true;
            }
        } catch (Throwable ignored) {
        }

        try {
            if (isOrContainsEgg(player.getInventory().getItemInOffHand())) {
                return true;
            }
        } catch (Throwable ignored) {
        }

        try {
            for (ItemStack item : player.getInventory().getContents()) {
                if (isOrContainsEgg(item)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }

        return false;
    }

    public boolean isOrContainsEgg(ItemStack item) {
        if (item == null || item.isEmpty()) return false;

        Material type = item.getType();
        if (type == Material.DRAGON_EGG) {
            return config.isDragonEgg(item);
        }

        if (!isContainerMaterial(type)) {
            return false;
        }

        if (!item.hasItemMeta()) {
            return false;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta instanceof BlockStateMeta bsm && bsm.hasBlockState()) {
            BlockState state = bsm.getBlockState();
            if (state instanceof Container container) {
                for (ItemStack content : container.getInventory().getContents()) {
                    if (isOrContainsEgg(content)) {
                        return true;
                    }
                }
            }
        } else if (meta instanceof BundleMeta bundleMeta) {
            for (ItemStack content : bundleMeta.getItems()) {
                if (isOrContainsEgg(content)) {
                    return true;
                }
            }
        }

        return false;
    }

    public static boolean isContainerMaterial(Material type) {
        if (type == null || type.isAir()) return false;
        return isContainerMaterialName(type.name());
    }

    public static boolean isContainerMaterialName(String name) {
        if (name == null || name.isEmpty() || "AIR".equals(name)) return false;
        if (name.endsWith("SHULKER_BOX") || name.endsWith("BUNDLE")) return true;
        return switch (name) {
            case "CHEST", "TRAPPED_CHEST", "BARREL", "DISPENSER", "DROPPER", "HOPPER" -> true;
            default -> false;
        };
    }

    public void updatePlayer(Player player) {
        if (player == null || !player.isOnline()) return;

        boolean holdsEgg = checkHoldsEgg(player);
        UUID uuid = player.getUniqueId();
        boolean wasHolder = eggHolders.contains(uuid);
        boolean wasEggGlowing = activeGlowingHolders.contains(uuid);

        if (holdsEgg) {
            if (!wasHolder) {
                eggHolders.add(uuid);
                player.sendMessage(config.getMessage("egg-obtained"));
            }

            boolean bypassed = bypassManager.isActive(player);

            if (!bypassed) {
                activeGlowingHolders.add(uuid);
                if (!player.isGlowing()) {
                    player.setGlowing(true);
                } else if (!wasEggGlowing) {
                    // War bereits wegen Clan-Glow am Leuchten -> Metadata-Refresh, damit alle Spieler den DragonEgg-Glow sehen
                    player.setGlowing(false);
                    player.setGlowing(true);
                }
            } else {
                activeGlowingHolders.remove(uuid);
                boolean clanGlow = plugin.getGlowManager() != null && plugin.getGlowManager().isClanGlowActive(player);
                boolean potionGlow = player.hasPotionEffect(PotionEffectType.GLOWING);
                if (!clanGlow && !potionGlow) {
                    if (player.isGlowing()) {
                        player.setGlowing(false);
                    }
                } else if (wasEggGlowing && clanGlow && !potionGlow) {
                    player.setGlowing(false);
                    player.setGlowing(true);
                }
            }
        } else {
            activeGlowingHolders.remove(uuid);
            if (wasHolder) {
                eggHolders.remove(uuid);
                player.sendMessage(config.getMessage("egg-lost"));

                boolean clanGlow = plugin.getGlowManager() != null && plugin.getGlowManager().isClanGlowActive(player);
                boolean potionGlow = player.hasPotionEffect(PotionEffectType.GLOWING);
                if (!clanGlow && !potionGlow) {
                    if (player.isGlowing()) {
                        player.setGlowing(false);
                    }
                } else if (clanGlow && !potionGlow) {
                    // Metadata-Refresh erzwingen, damit Nicht-Clan-Mitglieder den beendeten DragonEgg-Glow sofort verlieren
                    player.setGlowing(false);
                    player.setGlowing(true);
                }
            }
        }
    }

    public void onQuit(Player player) {
        if (player == null) return;
        eggHolders.remove(player.getUniqueId());
        activeGlowingHolders.remove(player.getUniqueId());
        if (Bukkit.isOwnedByCurrentRegion(player) && !hasOtherGlowActive(player)) {
            player.setGlowing(false);
        }
    }

    private boolean hasOtherGlowActive(Player player) {
        if (player.hasPotionEffect(PotionEffectType.GLOWING)) {
            return true;
        }
        return plugin.getGlowManager() != null && plugin.getGlowManager().isClanGlowActive(player);
    }

    public boolean holdsEgg(UUID uuid) {
        return eggHolders.contains(uuid);
    }

    public boolean holdsEgg(Player player) {
        return player != null && eggHolders.contains(player.getUniqueId());
    }

    public boolean isGlowing(Player player) {
        if (player == null) return false;
        if (!eggHolders.contains(player.getUniqueId())) return false;
        return !bypassManager.isActive(player);
    }

    public boolean hasAnyGlowing() {
        for (UUID uuid : eggHolders) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && isGlowing(p)) {
                return true;
            }
        }
        return false;
    }

    public Set<UUID> getEggHolders() {
        return Collections.unmodifiableSet(eggHolders);
    }
}
