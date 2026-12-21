package de.Z7534.ztonesmp.clansystem.managers;

import de.Z7534.ztonesmp.ZtoneSMP;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TeleportManager implements Listener {

    private static final class PendingTeleport {
        private final Location startLocation;
        private final boolean cancelOnMove;
        private final Runnable onCancelled;
        private volatile ScheduledTask task;

        private PendingTeleport(Location startLocation, boolean cancelOnMove, Runnable onCancelled) {
            this.startLocation = startLocation;
            this.cancelOnMove = cancelOnMove;
            this.onCancelled = onCancelled;
        }
    }

    private final ZtoneSMP plugin;
    private final Map<UUID, PendingTeleport> pending = new ConcurrentHashMap<>();

    public TeleportManager(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    public void startWarmup(Player player, int warmupSeconds, boolean cancelOnMove, Runnable onComplete, Runnable onCancelled) {
        UUID uuid = player.getUniqueId();

        PendingTeleport previous = pending.remove(uuid);
        if (previous != null && previous.task != null) {
            previous.task.cancel();
        }

        if (warmupSeconds <= 0) {
            onComplete.run();
            return;
        }

        PendingTeleport entry = new PendingTeleport(player.getLocation().clone(), cancelOnMove, onCancelled);
        pending.put(uuid, entry);

        long delayTicks = Math.max(1L, warmupSeconds * 20L);
        ScheduledTask scheduled = player.getScheduler().runDelayed(plugin, task -> {
            if (!pending.remove(uuid, entry)) {
                return;
            }
            if (player.isOnline()) {
                onComplete.run();
            }
        }, () -> pending.remove(uuid, entry), delayTicks);

        entry.task = scheduled;
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) return;

        if (pending.isEmpty()) {
            return;
        }
        UUID uuid = event.getPlayer().getUniqueId();
        PendingTeleport p = pending.get(uuid);
        if (p == null || !p.cancelOnMove) {
            return;
        }

        Location to = event.getTo();
        if (to == null) {
            return;
        }
        Location start = p.startLocation;

        if (to.getBlockX() != start.getBlockX()
                || to.getBlockY() != start.getBlockY()
                || to.getBlockZ() != start.getBlockZ()) {
            if (pending.remove(uuid, p)) {
                if (p.task != null) {
                    p.task.cancel();
                }
                if (p.onCancelled != null) {
                    p.onCancelled.run();
                }
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        PendingTeleport removed = pending.remove(event.getPlayer().getUniqueId());
        if (removed != null && removed.task != null) {
            removed.task.cancel();
        }
    }
}
