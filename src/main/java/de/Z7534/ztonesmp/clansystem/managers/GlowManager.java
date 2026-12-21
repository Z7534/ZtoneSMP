package de.Z7534.ztonesmp.clansystem.managers;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanMember;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class GlowManager {

    private final ZtoneSMP plugin;
    private final boolean packetFilteringAvailable;
    private GlowPacketHook packetHook;
    private ScheduledTask enforceTask;

    private final Map<Integer, Player> entityIdToPlayer = new ConcurrentHashMap<>();
    private final Set<UUID> clanGlowingPlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> externalGlowingPlayers = ConcurrentHashMap.newKeySet();

    public GlowManager(ZtoneSMP plugin) {
        this.plugin = plugin;

        boolean protocolLibPresent = Bukkit.getPluginManager().getPlugin("ProtocolLib") != null
                && Bukkit.getPluginManager().isPluginEnabled("ProtocolLib");

        boolean hookRegistered = false;
        if (protocolLibPresent) {
            try {
                this.packetHook = new GlowPacketHook(plugin, this);
                hookRegistered = true;
                plugin.getLogger().info("ProtocolLib gefunden - Clan-Glow ist nur fuer das eigene Team sichtbar.");
            } catch (Throwable t) {
                plugin.getLogger().fine("Konnte den ProtocolLib-Hook fuer teambasierten Glow nicht laden: " + t);
            }
        } else {
            plugin.getLogger().warning("ProtocolLib nicht gefunden - Clan-Glow-Effekt bleibt deaktiviert!");
        }
        this.packetFilteringAvailable = hookRegistered;

        for (Player player : Bukkit.getOnlinePlayers()) {
            entityIdToPlayer.put(player.getEntityId(), player);
        }

        this.enforceTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, task -> enforceAll(), 100L, 100L);
    }

    public boolean isPacketFilteringAvailable() {
        return packetFilteringAvailable;
    }

    public void setupAll() {
        for (Clan clan : plugin.getClanManager().getAllClans()) {
            refresh(clan);
        }
    }

    public void shutdown() {
        if (enforceTask != null) {
            enforceTask.cancel();
            enforceTask = null;
        }
        if (packetHook != null) {
            packetHook.unregister();
            packetHook = null;
        }
        for (UUID uuid : clanGlowingPlayers) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                try {
                    if (Bukkit.isOwnedByCurrentRegion(player)) {
                        if (!hasAnyExternalGlow(player)) {
                            player.setGlowing(false);
                        }
                    } else if (plugin.isEnabled()) {
                        player.getScheduler().run(plugin, task -> {
                            if (player.isOnline() && !hasAnyExternalGlow(player)) {
                                player.setGlowing(false);
                            }
                        }, null);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        clanGlowingPlayers.clear();
        externalGlowingPlayers.clear();
        entityIdToPlayer.clear();
    }

    public Player getPlayerByEntityId(int entityId) {
        Player player = entityIdToPlayer.get(entityId);
        if (player != null) {
            if (player.isOnline() && player.getEntityId() == entityId) {
                return player;
            }
            entityIdToPlayer.remove(entityId, player);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getEntityId() == entityId) {
                entityIdToPlayer.put(entityId, p);
                return p;
            }
        }
        return null;
    }

    public void onJoin(Player player) {
        if (player != null) {
            entityIdToPlayer.put(player.getEntityId(), player);
        }
    }

    public void onQuit(Player player) {
        if (player != null) {
            entityIdToPlayer.remove(player.getEntityId());
            clanGlowingPlayers.remove(player.getUniqueId());
            externalGlowingPlayers.remove(player.getUniqueId());
        }
    }

    public boolean isClanGlowActive(Player player) {
        if (player == null || !packetFilteringAvailable) return false;
        Clan clan = plugin.getClanManager().getClanByPlayer(player);
        return clan != null && clan.isGlowEnabled();
    }

    /**
     * Thread-safe check (also safe from ProtocolLib Netty threads on Folia).
     */
    public boolean isExternalGlowActive(Player player) {
        if (player == null || !player.isOnline()) return false;
        if (plugin.isDragonEggGlowing(player)) {
            return true;
        }
        if (Bukkit.isOwnedByCurrentRegion(player)) {
            boolean active = hasExternalPotionGlow(player);
            if (active) {
                externalGlowingPlayers.add(player.getUniqueId());
            } else {
                externalGlowingPlayers.remove(player.getUniqueId());
            }
            return active;
        }
        return externalGlowingPlayers.contains(player.getUniqueId());
    }

    private boolean hasExternalPotionGlow(Player player) {
        return player.hasPotionEffect(PotionEffectType.GLOWING);
    }

    private boolean hasAnyExternalGlow(Player player) {
        return hasExternalPotionGlow(player) || plugin.isDragonEggGlowing(player);
    }

    public void disband(Clan clan) {
        if (clan == null) return;
        for (ClanMember member : clan.getMembers().values()) {
            Player p = Bukkit.getPlayer(member.getUuid());
            if (p != null && p.isOnline()) {
                removeFromPlayer(p);
            }
        }
    }

    public void applyToPlayer(Player player) {
        if (player == null || !player.isOnline()) return;
        entityIdToPlayer.put(player.getEntityId(), player);

        if (Bukkit.isOwnedByCurrentRegion(player)) {
            applyToPlayerOnEntityThread(player);
        } else {
            player.getScheduler().run(plugin, task -> applyToPlayerOnEntityThread(player), null);
        }
    }

    private void applyToPlayerOnEntityThread(Player player) {
        if (player == null || !player.isOnline()) return;
        entityIdToPlayer.put(player.getEntityId(), player);

        boolean potionGlow = hasExternalPotionGlow(player);
        if (potionGlow) {
            externalGlowingPlayers.add(player.getUniqueId());
        } else {
            externalGlowingPlayers.remove(player.getUniqueId());
        }
        boolean externalGlow = potionGlow || plugin.isDragonEggGlowing(player);

        boolean shouldGlow = isClanGlowActive(player);
        if (shouldGlow) {
            clanGlowingPlayers.add(player.getUniqueId());
            if (!player.isGlowing()) {
                player.setGlowing(true);
            }
        } else {
            clanGlowingPlayers.remove(player.getUniqueId());
            if (!externalGlow && player.isGlowing()) {
                player.setGlowing(false);
            }
        }
    }

    public void removeFromPlayer(Player player) {
        if (player == null) return;
        clanGlowingPlayers.remove(player.getUniqueId());
        if (!player.isOnline()) return;

        if (Bukkit.isOwnedByCurrentRegion(player)) {
            removeFromPlayerOnEntityThread(player);
        } else {
            player.getScheduler().run(plugin, task -> removeFromPlayerOnEntityThread(player), null);
        }
    }

    private void removeFromPlayerOnEntityThread(Player player) {
        if (player == null || !player.isOnline()) return;
        boolean externalGlow = hasAnyExternalGlow(player);
        if (!externalGlow && player.isGlowing()) {
            player.setGlowing(false);
        }
    }

    public void refreshVisibilityForNewMember(Clan clan, Player player) {
        refresh(clan);
    }

    public void refreshVisibilityForLeavingMember(Clan clan, Player player) {
        removeFromPlayer(player);
        refresh(clan);
    }

    private void enforceAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            applyToPlayer(player);
        }
    }

    public void refresh(Clan clan) {
        if (clan == null) return;
        for (ClanMember member : clan.getMembers().values()) {
            Player player = Bukkit.getPlayer(member.getUuid());
            if (player != null && player.isOnline()) {
                applyToPlayer(player);
            }
        }
    }
}
