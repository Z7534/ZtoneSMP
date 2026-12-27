package de.Z7534.ztonesmp.clearlag.manager;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clearlag.config.ClearLagConfig;
import de.Z7534.ztonesmp.util.SmallCapsUtil;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

public class ClearLagManager {

    private final ZtoneSMP plugin;
    private final ClearLagConfig config;

    private volatile int remainingSeconds;
    private ScheduledTask task;

    public ClearLagManager(ZtoneSMP plugin, ClearLagConfig config) {
        this.plugin = plugin;
        this.config = config;
        this.remainingSeconds = Math.max(1, config.getIntervalSeconds());
    }

    public void start() {
        stop();
        this.remainingSeconds = Math.max(1, config.getIntervalSeconds());
        if (!config.isAutoClearEnabled()) {
            return;
        }
        this.task = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, scheduledTask -> tick(), 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            try {
                task.cancel();
            } catch (Throwable ignored) {
            }
            task = null;
        }
    }

    private void tick() {
        if (!config.isAutoClearEnabled()) {
            stop();
            return;
        }
        remainingSeconds--;

        if (remainingSeconds == config.getWarning5mSeconds()) {
            Bukkit.broadcast(config.getMessage("warning-5m"));
        } else if (remainingSeconds == config.getWarning1mSeconds()) {
            Bukkit.broadcast(config.getMessage("warning-1m"));
        } else if (remainingSeconds <= 0) {
            remainingSeconds = Math.max(1, config.getIntervalSeconds());
            clearGroundItemsAsync(cleared ->
                    Bukkit.broadcast(config.getMessage("cleared", Map.of("count", String.valueOf(cleared))))
            );
        }
    }

    public void clearGroundItemsAsync(IntConsumer onComplete) {
        Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
            int minAge = config.getMinItemAgeTicks();
            List<ChunkRef> chunksToScan = new ArrayList<>();

            for (World world : Bukkit.getWorlds()) {
                for (Chunk chunk : world.getLoadedChunks()) {
                    chunksToScan.add(new ChunkRef(world, chunk.getX(), chunk.getZ()));
                }
            }

            if (chunksToScan.isEmpty()) {
                if (onComplete != null) {
                    onComplete.accept(0);
                }
                return;
            }

            AtomicInteger clearedCount = new AtomicInteger(0);
            AtomicInteger remainingChunks = new AtomicInteger(chunksToScan.size());

            for (ChunkRef ref : chunksToScan) {
                Bukkit.getRegionScheduler().execute(plugin, ref.world, ref.x, ref.z, () -> {
                    try {
                        if (ref.world.isChunkLoaded(ref.x, ref.z)) {
                            Chunk chunk = ref.world.getChunkAt(ref.x, ref.z);
                            for (Entity entity : chunk.getEntities()) {
                                if (entity instanceof Item item && item.isValid()) {
                                    if (item.getTicksLived() < minAge) {
                                        continue;
                                    }
                                    if (isProtectedItem(item)) {
                                        continue;
                                    }
                                    item.remove();
                                    clearedCount.incrementAndGet();
                                }
                            }
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        if (remainingChunks.decrementAndGet() == 0 && onComplete != null) {
                            onComplete.accept(clearedCount.get());
                        }
                    }
                });
            }
        });
    }

    private record ChunkRef(World world, int x, int z) {}

    public static boolean isProtectedItem(Item item) {
        if (item == null || !item.isValid()) {
            return true;
        }
        if (!item.canPlayerPickup() || item.getPickupDelay() >= 32000) {
            return true;
        }
        return item.getItemStack().getType() == Material.DRAGON_EGG;
    }

    public void resetTimer() {
        this.remainingSeconds = Math.max(1, config.getIntervalSeconds());
    }

    public void syncWithConfig() {
        int interval = Math.max(1, config.getIntervalSeconds());
        if (!config.isAutoClearEnabled()) {
            stop();
            this.remainingSeconds = interval;
            return;
        }
        if (this.remainingSeconds > interval || this.remainingSeconds <= 0) {
            this.remainingSeconds = interval;
        }
        if (this.task == null) {
            this.task = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, scheduledTask -> tick(), 20L, 20L);
        }
    }

    public boolean isAutoClearEnabled() {
        return config.isAutoClearEnabled();
    }

    public int getRemainingSeconds() {
        if (!config.isAutoClearEnabled()) {
            return 0;
        }
        return Math.max(0, remainingSeconds);
    }

    public String getCountdownSmallCaps() {
        if (!config.isAutoClearEnabled()) {
            return SmallCapsUtil.toSmallCaps("Deaktiviert");
        }
        int sec = getRemainingSeconds();
        int mins = sec / 60;
        int secs = sec % 60;
        String raw = String.format("%02dm %02ds", mins, secs);
        return SmallCapsUtil.toSmallCaps(raw);
    }

    public String getCountdownDigital() {
        if (!config.isAutoClearEnabled()) {
            return "--:--";
        }
        int sec = getRemainingSeconds();
        int mins = sec / 60;
        int secs = sec % 60;
        return String.format("%02d:%02d", mins, secs);
    }
}
