package de.Z7534.ztonesmp.deathchest.manager;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.util.Text;
import de.Z7534.ztonesmp.deathchest.config.DeathChestConfig;
import de.Z7534.ztonesmp.deathchest.model.DeathChestData;
import de.Z7534.ztonesmp.deathchest.model.DeathChestHolder;
import de.Z7534.ztonesmp.deathchest.model.SavedBlockState;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DeathChestManager {

    public record BlockPos(UUID worldUid, int x, int y, int z) {
        public static BlockPos from(Location loc) {
            return new BlockPos(loc.getWorld().getUID(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
        }

        public static BlockPos from(Block block) {
            return new BlockPos(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        }
    }

    private final ZtoneSMP plugin;
    private final DeathChestConfig config;

    private final Map<UUID, DeathChestData> chestsById = new ConcurrentHashMap<>();
    private final Map<BlockPos, DeathChestData> chestsByPos = new ConcurrentHashMap<>();
    private final Set<UUID> closingPlayers = ConcurrentHashMap.newKeySet();
    private final Object fileSaveLock = new Object();

    private ScheduledTask updateTask;

    public DeathChestManager(ZtoneSMP plugin, DeathChestConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public void start() {
        stop();
        updateTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, task -> tick(), 20L, 20L);
    }

    public void stop() {
        if (updateTask != null) {
            try {
                updateTask.cancel();
            } catch (Throwable ignored) {}
            updateTask = null;
        }
    }

    private void tick() {
        for (DeathChestData chest : new ArrayList<>(chestsById.values())) {
            Location loc = chest.getPrimaryLocation();
            if (loc == null || loc.getWorld() == null) {
                if (chest.isExpired()) {
                    removeDeathChest(chest, true);
                }
                continue;
            }

            Bukkit.getRegionScheduler().execute(plugin, loc, () -> {
                if (!chestsById.containsKey(chest.getId())) {
                    return;
                }
                if (chest.isExpired()) {
                    removeDeathChest(chest, true);
                    Player victim = Bukkit.getPlayer(chest.getVictimUuid());
                    if (victim != null && victim.isOnline()) {
                        victim.sendMessage(config.getMessage("chest-despawned"));
                    }
                    return;
                }

                Inventory inv = chest.getInventory();
                if (inv == null || isInventoryEmpty(inv)) {
                    removeDeathChest(chest, true);
                    return;
                }

                updateHologram(chest);
            });
        }
    }

    public void onChunkLoad(Chunk chunk) {
        if (chunk == null) return;
        World world = chunk.getWorld();
        int cx = chunk.getX();
        int cz = chunk.getZ();

        for (Entity entity : chunk.getEntities()) {
            if (entity instanceof TextDisplay td) {
                boolean isDc = td.getScoreboardTags().contains("ztone_deathchest");
                if (!isDc) {
                    for (String tag : td.getScoreboardTags()) {
                        if (tag.startsWith("dc_")) {
                            isDc = true;
                            break;
                        }
                    }
                }
                if (isDc) {
                    boolean active = false;
                    for (DeathChestData chest : chestsById.values()) {
                        if (entity.getUniqueId().equals(chest.getTextDisplayUuid())) {
                            active = true;
                            break;
                        }
                    }
                    if (!active) {
                        td.remove();
                    }
                }
            }
        }

        for (DeathChestData chest : chestsById.values()) {
            Location loc = chest.getPrimaryLocation();
            if (loc != null && world.equals(loc.getWorld())
                    && (loc.getBlockX() >> 4) == cx && (loc.getBlockZ() >> 4) == cz) {
                updateHologram(chest);
            }
        }
    }

    public void cleanOrphanHolograms() {
        if (!plugin.isEnabled()) return;
        Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
            for (World world : Bukkit.getWorlds()) {
                for (Chunk chunk : world.getLoadedChunks()) {
                    final int cx = chunk.getX();
                    final int cz = chunk.getZ();
                    Bukkit.getRegionScheduler().execute(plugin, world, cx, cz, () -> {
                        if (!world.isChunkLoaded(cx, cz)) return;
                        for (Entity entity : world.getChunkAt(cx, cz).getEntities()) {
                            if (entity instanceof TextDisplay td) {
                                boolean isDc = td.getScoreboardTags().contains("ztone_deathchest");
                                if (!isDc) {
                                    for (String tag : td.getScoreboardTags()) {
                                        if (tag.startsWith("dc_")) {
                                            isDc = true;
                                            break;
                                        }
                                    }
                                }
                                if (isDc && !isActiveDisplay(td)) {
                                    td.remove();
                                }
                            }
                        }
                    });
                }
            }
        });
    }

    public DeathChestData createDeathChest(Player victim, Player killer, List<ItemStack> items) {
        UUID killerUuid = killer != null ? killer.getUniqueId() : null;
        String killerName = killer != null ? killer.getName() : null;
        return createDeathChest(victim.getUniqueId(), victim.getName(), victim.getLocation(), killerUuid, killerName, items);
    }

    public DeathChestData createDeathChest(Player victim, UUID killerUuid, String killerName, List<ItemStack> items) {
        return createDeathChest(victim.getUniqueId(), victim.getName(), victim.getLocation(), killerUuid, killerName, items);
    }

    public DeathChestData createDeathChest(UUID victimUuid, String victimName, Location deathLoc, UUID killerUuid, String killerName, List<ItemStack> items) {
        if (items == null || items.isEmpty() || deathLoc == null || config.isWorldDisabled(deathLoc.getWorld())) {
            return null;
        }

        Location[] placement = findSafePlacement(deathLoc);
        if (placement == null) {
            return null;
        }

        Location loc1 = placement[0];
        Location loc2 = placement[1];
        Block b1 = loc1.getBlock();
        Block b2 = loc2.getBlock();

        SavedBlockState state1 = new SavedBlockState(b1);
        SavedBlockState state2 = new SavedBlockState(b2);

        BlockFace facing = BlockFace.NORTH;
        if (b2.getX() > b1.getX()) {
            facing = BlockFace.NORTH;
        } else if (b2.getZ() > b1.getZ()) {
            facing = BlockFace.EAST;
        } else if (b2.getX() < b1.getX()) {
            facing = BlockFace.SOUTH;
        } else if (b2.getZ() < b1.getZ()) {
            facing = BlockFace.WEST;
        }

        boolean w1 = b1.getType() == Material.WATER || (b1.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged());
        boolean w2 = b2.getType() == Material.WATER || (b2.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged());

        b1.setType(Material.CHEST, false);
        b2.setType(Material.CHEST, false);

        org.bukkit.block.data.type.Chest data1 = (org.bukkit.block.data.type.Chest) Bukkit.createBlockData(Material.CHEST);
        data1.setFacing(facing);
        data1.setType(org.bukkit.block.data.type.Chest.Type.LEFT);
        if (w1) data1.setWaterlogged(true);
        b1.setBlockData(data1, false);

        org.bukkit.block.data.type.Chest data2 = (org.bukkit.block.data.type.Chest) Bukkit.createBlockData(Material.CHEST);
        data2.setFacing(facing);
        data2.setType(org.bukkit.block.data.type.Chest.Type.RIGHT);
        if (w2) data2.setWaterlogged(true);
        b2.setBlockData(data2, false);

        try {
            if (b1.getState() instanceof InventoryHolder h) {
                h.getInventory().clear();
            }
            if (b2.getState() instanceof InventoryHolder h) {
                h.getInventory().clear();
            }
        } catch (Throwable ignored) {}

        DeathChestHolder holder = new DeathChestHolder();
        Inventory deathInv = Bukkit.createInventory(holder, 54, Text.line("&4Todeskiste &8» &c{victim}", Map.of("victim", victimName)));
        holder.setInventory(deathInv);
        for (ItemStack item : items) {
            if (item != null && !item.getType().isAir()) {
                Map<Integer, ItemStack> overflow = deathInv.addItem(item);
                for (ItemStack rem : overflow.values()) {
                    b1.getWorld().dropItemNaturally(deathLoc, rem);
                }
            }
        }

        DeathChestData chestData = new DeathChestData(
                UUID.randomUUID(),
                victimUuid,
                victimName,
                killerUuid,
                killerName,
                loc1,
                loc2,
                System.currentTimeMillis(),
                config.getKillerLockSeconds(),
                config.getTotalDespawnSeconds(),
                null,
                state1,
                state2,
                deathInv
        );
        holder.setChestData(chestData);

        double midX = (b1.getX() + b2.getX()) / 2.0 + 0.5;
        double midY = Math.max(b1.getY(), b2.getY()) + 1.35;
        double midZ = (b1.getZ() + b2.getZ()) / 2.0 + 0.5;
        Location holoLoc = new Location(b1.getWorld(), midX, midY, midZ);

        cleanNearbyHolograms(holoLoc);
        TextDisplay display = b1.getWorld().spawn(holoLoc, TextDisplay.class, d -> {
            applyDisplaySettings(d, chestData);
        });
        chestData.setTextDisplayUuid(display.getUniqueId());

        World world = b1.getWorld();
        world.playSound(holoLoc, Sound.ENTITY_WITHER_SPAWN, 0.45f, 1.3f);
        world.playSound(holoLoc, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.7f, 0.85f);

        double radius = 1.3;
        int particleCount = 20;
        for (int i = 0; i < particleCount; i++) {
            double angle = 2 * Math.PI * i / particleCount;
            double px = midX + radius * Math.cos(angle);
            double pz = midZ + radius * Math.sin(angle);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, px, b1.getY() + 0.1, pz, 1, 0, 0, 0, 0.01);
        }
        world.spawnParticle(Particle.SMOKE, midX, b1.getY() + 0.5, midZ, 12, 0.5, 0.3, 0.5, 0.02);

        chestsById.put(chestData.getId(), chestData);
        chestsByPos.put(BlockPos.from(loc1), chestData);
        chestsByPos.put(BlockPos.from(loc2), chestData);

        saveActiveChests();

        Player onlineVictim = Bukkit.getPlayer(victimUuid);
        if (onlineVictim != null && onlineVictim.isOnline()) {
            onlineVictim.sendMessage(config.getMessage("chest-created", Map.of(
                    "x", String.valueOf(b1.getX()),
                    "y", String.valueOf(b1.getY()),
                    "z", String.valueOf(b1.getZ())
            )));
        }

        return chestData;
    }

    private void applyDisplaySettings(TextDisplay d, DeathChestData chest) {
        d.setBillboard(Display.Billboard.CENTER);
        d.setAlignment(TextDisplay.TextAlignment.CENTER);
        d.setShadowed(true);
        d.setDefaultBackground(false);
        d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
        d.setBrightness(new Display.Brightness(15, 15));
        d.setTextOpacity((byte) -1);
        d.setPersistent(false);
        d.addScoreboardTag("ztone_deathchest");
        d.addScoreboardTag("dc_" + chest.getId());
        d.text(buildHologramText(chest));
    }

    private boolean isActiveDisplay(TextDisplay td) {
        UUID tdUuid = td.getUniqueId();
        for (DeathChestData chest : chestsById.values()) {
            if (tdUuid.equals(chest.getTextDisplayUuid())) {
                return true;
            }
            if (td.getScoreboardTags().contains("dc_" + chest.getId())) {
                return true;
            }
        }
        return false;
    }

    private void cleanNearbyHolograms(Location loc) {
        if (loc == null || loc.getWorld() == null) return;
        try {
            for (Entity e : loc.getWorld().getNearbyEntities(loc, 2.0, 2.0, 2.0)) {
                if (e instanceof TextDisplay td && td.getScoreboardTags().contains("ztone_deathchest") && !isActiveDisplay(td)) {
                    td.remove();
                }
            }
        } catch (Throwable ignored) {}
    }

    public void removeDeathChest(DeathChestData chest, boolean restoreBlocks) {
        removeDeathChest(chest, restoreBlocks, null);
    }

    public void removeDeathChest(DeathChestData chest, boolean restoreBlocks, UUID skipViewerUuid) {
        if (chest == null) return;

        if (chestsById.remove(chest.getId()) == null) {
            return;
        }

        chestsByPos.remove(BlockPos.from(chest.getPrimaryLocation()));
        chestsByPos.remove(BlockPos.from(chest.getSecondaryLocation()));

        Inventory inv = chest.getInventory();
        if (inv != null) {
            for (HumanEntity viewer : new ArrayList<>(inv.getViewers())) {
                if (skipViewerUuid != null && viewer.getUniqueId().equals(skipViewerUuid)) {
                    continue;
                }
                Runnable closeAction = () -> {
                    if (closingPlayers.add(viewer.getUniqueId())) {
                        try {
                            viewer.closeInventory();
                        } catch (Throwable ignored) {
                        } finally {
                            closingPlayers.remove(viewer.getUniqueId());
                        }
                    }
                };
                if (Bukkit.isOwnedByCurrentRegion(viewer) || !plugin.isEnabled()) {
                    closeAction.run();
                } else {
                    viewer.getScheduler().run(plugin, t -> closeAction.run(), null);
                }
            }
            inv.clear();
        }

        Location loc1 = chest.getPrimaryLocation();
        Location loc2 = chest.getSecondaryLocation();
        World world = chest.getWorld();

        if (world != null && loc1 != null) {
            Runnable regionCleanup = () -> {
                boolean wasLoaded = loc1.isChunkLoaded();
                if (!wasLoaded) {
                    try {
                        loc1.getChunk().load();
                    } catch (Throwable ignored) {}
                }

                try {
                    if (loc1.getBlock().getState() instanceof InventoryHolder h) {
                        h.getInventory().clear();
                    }
                } catch (Throwable ignored) {}
                try {
                    if (loc2 != null && loc2.getBlock().getState() instanceof InventoryHolder h) {
                        h.getInventory().clear();
                    }
                } catch (Throwable ignored) {}

                double midX = (loc1.getX() + (loc2 != null ? loc2.getX() : loc1.getX())) / 2.0 + 0.5;
                double midY = Math.max(loc1.getY(), (loc2 != null ? loc2.getY() : loc1.getY())) + 1.35;
                double midZ = (loc1.getZ() + (loc2 != null ? loc2.getZ() : loc1.getZ())) / 2.0 + 0.5;
                Location holoLoc = new Location(world, midX, midY, midZ);
                cleanNearbyHolograms(holoLoc);

                world.playSound(holoLoc, Sound.BLOCK_CHEST_CLOSE, 0.7f, 1.0f);
                world.playSound(holoLoc, Sound.ENTITY_CHICKEN_EGG, 0.7f, 0.6f);
                world.spawnParticle(Particle.POOF, midX, midY, midZ, 20, 0.4, 0.4, 0.4, 0.04);
                world.spawnParticle(Particle.SMOKE, midX, midY, midZ, 12, 0.3, 0.3, 0.3, 0.02);

                if (restoreBlocks) {
                    if (chest.getOriginalState1() != null) chest.getOriginalState1().restore();
                    if (chest.getOriginalState2() != null) chest.getOriginalState2().restore();
                }
            };

            if (Bukkit.isOwnedByCurrentRegion(loc1) || !plugin.isEnabled()) {
                regionCleanup.run();
            } else {
                Bukkit.getRegionScheduler().execute(plugin, loc1, regionCleanup);
            }
        }
    }

    public int clearAll() {
        List<DeathChestData> all = new ArrayList<>(chestsById.values());
        int count = all.size();
        for (DeathChestData chest : all) {
            removeDeathChest(chest, true);
        }
        chestsById.clear();
        chestsByPos.clear();

        removeAllHolograms();

        File file = new File(plugin.getDataFolder(), "deathchest/chests.yml");
        synchronized (fileSaveLock) {
            if (file.exists()) {
                file.delete();
            }
        }
        return count;
    }

    public void removeAllHolograms() {
        for (DeathChestData chest : chestsById.values()) {
            Location loc1 = chest.getPrimaryLocation();
            Location loc2 = chest.getSecondaryLocation();
            World world = chest.getWorld();
            if (world == null || loc1 == null) continue;
            double midX = (loc1.getX() + (loc2 != null ? loc2.getX() : loc1.getX())) / 2.0 + 0.5;
            double midY = Math.max(loc1.getY(), (loc2 != null ? loc2.getY() : loc1.getY())) + 1.35;
            double midZ = (loc1.getZ() + (loc2 != null ? loc2.getZ() : loc1.getZ())) / 2.0 + 0.5;
            Location holoLoc = new Location(world, midX, midY, midZ);
            if (Bukkit.isOwnedByCurrentRegion(holoLoc) || !plugin.isEnabled()) {
                cleanNearbyHolograms(holoLoc);
            } else {
                Bukkit.getRegionScheduler().execute(plugin, holoLoc, () -> cleanNearbyHolograms(holoLoc));
            }
        }
        if (plugin.isEnabled()) {
            Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
                for (World world : Bukkit.getWorlds()) {
                    for (Chunk chunk : world.getLoadedChunks()) {
                        final int cx = chunk.getX();
                        final int cz = chunk.getZ();
                        Bukkit.getRegionScheduler().execute(plugin, world, cx, cz, () -> {
                            if (!world.isChunkLoaded(cx, cz)) return;
                            for (Entity entity : world.getChunkAt(cx, cz).getEntities()) {
                                if (entity instanceof TextDisplay td && td.getScoreboardTags().contains("ztone_deathchest")) {
                                    td.remove();
                                }
                            }
                        });
                    }
                }
            });
        }
    }

    private void updateHologram(DeathChestData chest) {
        if (chest.getWorld() == null || chest.getPrimaryLocation() == null) return;
        Location loc1 = chest.getPrimaryLocation();
        Location loc2 = chest.getSecondaryLocation();
        double midX = (loc1.getX() + (loc2 != null ? loc2.getX() : loc1.getX())) / 2.0 + 0.5;
        double midY = Math.max(loc1.getY(), (loc2 != null ? loc2.getY() : loc1.getY())) + 1.35;
        double midZ = (loc1.getZ() + (loc2 != null ? loc2.getZ() : loc1.getZ())) / 2.0 + 0.5;
        Location holoLoc = new Location(chest.getWorld(), midX, midY, midZ);

        if (!holoLoc.isChunkLoaded()) {
            return;
        }

        TextDisplay foundDisplay = null;
        if (chest.getTextDisplayUuid() != null) {
            for (Entity e : chest.getWorld().getNearbyEntities(holoLoc, 2.0, 2.0, 2.0)) {
                if (e instanceof TextDisplay td && td.getUniqueId().equals(chest.getTextDisplayUuid()) && td.isValid()) {
                    foundDisplay = td;
                    break;
                }
            }
        }
        if (foundDisplay != null) {
            foundDisplay.setAlignment(TextDisplay.TextAlignment.CENTER);
            foundDisplay.setBillboard(Display.Billboard.CENTER);
            foundDisplay.setShadowed(true);
            foundDisplay.setDefaultBackground(false);
            foundDisplay.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            foundDisplay.setBrightness(new Display.Brightness(15, 15));
            foundDisplay.text(buildHologramText(chest));
        } else {
            cleanNearbyHolograms(holoLoc);
            TextDisplay display = chest.getWorld().spawn(holoLoc, TextDisplay.class, d -> {
                applyDisplaySettings(d, chest);
            });
            chest.setTextDisplayUuid(display.getUniqueId());
        }
    }

    public Component buildHologramText(DeathChestData chest) {
        Component line1 = Text.line(config.getHologramLine1(), Map.of("victim", chest.getVictimName()));

        Component line2;
        if (chest.isKillerLocked()) {
            line2 = Text.line(config.getHologramLine2Locked(), Map.of(
                    "killer", chest.getKillerName() != null ? chest.getKillerName() : "Killer",
                    "seconds", String.valueOf(chest.getRemainingKillerLockSeconds())));
        } else {
            line2 = Text.line(config.getHologramLine2Unlocked());
        }

        long despawnSec = chest.getRemainingDespawnSeconds();
        long mins = despawnSec / 60;
        long secs = despawnSec % 60;
        Component line3 = Text.line(config.getHologramLine3(), Map.of(
                "minutes", String.valueOf(mins),
                "seconds", String.format("%02d", secs)));

        return line1.append(Component.newline()).append(line2).append(Component.newline()).append(line3);
    }

    public Location[] findSafePlacement(Location deathLoc) {
        World world = deathLoc.getWorld();
        if (world == null) return null;

        int minHeight = world.getMinHeight();
        int maxHeight = world.getMaxHeight();

        int startY = deathLoc.getBlockY();
        if (startY < minHeight) {
            int targetY = Math.max(minHeight + 1, -63);
            int highestSolid = -9999;
            for (int y = minHeight; y < Math.min(targetY + 40, maxHeight); y++) {
                Block b = world.getBlockAt(deathLoc.getBlockX(), y, deathLoc.getBlockZ());
                if (b.getType().isSolid()) {
                    highestSolid = y;
                }
            }
            if (highestSolid != -9999) {
                startY = highestSolid + 1;
            } else {
                startY = targetY;
            }
        } else if (startY >= maxHeight - 1) {
            startY = maxHeight - 2;
        }

        Location center = new Location(world, deathLoc.getBlockX(), startY, deathLoc.getBlockZ());
        BlockFace[] faces = new BlockFace[]{BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST, BlockFace.NORTH};

        for (int r = 0; r <= 8; r++) {
            for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3, 4, -4}) {
                int y = startY + dy;
                if (y < minHeight || y >= maxHeight) continue;

                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;

                        Block b1 = world.getBlockAt(center.getBlockX() + dx, y, center.getBlockZ() + dz);
                        if (!Bukkit.isOwnedByCurrentRegion(b1.getLocation()) || !isReplaceable(b1)) continue;
                        for (BlockFace face : faces) {
                            Block b2 = b1.getRelative(face);
                            if (Bukkit.isOwnedByCurrentRegion(b2.getLocation()) && isReplaceable(b2)) {
                                return new Location[]{b1.getLocation(), b2.getLocation()};
                            }
                        }
                    }
                }
            }
        }

        Block fallback1 = center.getBlock();
        Block fallback2 = fallback1.getRelative(BlockFace.EAST);
        if (!Bukkit.isOwnedByCurrentRegion(fallback2.getLocation())) {
            fallback2 = fallback1.getRelative(BlockFace.WEST);
        }
        if (fallback1.getType() == Material.BEDROCK || fallback2.getType() == Material.BEDROCK
                || isDeathChest(fallback1) || isDeathChest(fallback2)) {
            int safeY = Math.min(maxHeight - 2, Math.max(minHeight + 2, startY + 2));
            fallback1 = world.getBlockAt(center.getBlockX(), safeY, center.getBlockZ());
            fallback2 = fallback1.getRelative(BlockFace.EAST);
            if (!Bukkit.isOwnedByCurrentRegion(fallback2.getLocation())) {
                fallback2 = fallback1.getRelative(BlockFace.WEST);
            }
        }
        return new Location[]{fallback1.getLocation(), fallback2.getLocation()};
    }

    private boolean isReplaceable(Block b) {
        if (b == null || isDeathChest(b)) return false;
        Material m = b.getType();
        if (m == Material.BEDROCK) return false;
        if (m.isAir() || m == Material.WATER) return true;
        if (b.isPassable() && m != Material.LAVA) return true;
        return false;
    }

    public boolean isInventoryEmpty(Inventory inv) {
        if (inv == null) return true;
        for (ItemStack item : inv.getContents()) {
            if (item != null && !item.getType().isAir()) {
                return false;
            }
        }
        return true;
    }

    public DeathChestData getDeathChestAt(Block block) {
        if (block == null) return null;
        return chestsByPos.get(BlockPos.from(block));
    }

    public DeathChestData getDeathChestAt(Location loc) {
        if (loc == null) return null;
        return chestsByPos.get(BlockPos.from(loc));
    }

    public boolean isDeathChest(Block block) {
        return getDeathChestAt(block) != null;
    }

    public boolean isKillerLockedFor(Block block, Player player) {
        DeathChestData data = getDeathChestAt(block);
        if (data == null) return false;
        return data.isKillerLockedFor(player);
    }

    public DeathChestData getDeathChestByInventory(Inventory inv) {
        if (inv == null) return null;
        InventoryHolder holder = inv.getHolder(false);
        if (holder instanceof DeathChestHolder dcHolder) {
            return dcHolder.getChestData();
        }
        for (DeathChestData data : chestsById.values()) {
            if (data.getInventory() == inv) {
                return data;
            }
        }
        if (holder instanceof DoubleChest dc) {
            if (dc.getLeftSide(false) instanceof Chest c) {
                DeathChestData data = getDeathChestAt(c.getBlock());
                if (data != null) return data;
            }
            if (dc.getRightSide(false) instanceof Chest c) {
                DeathChestData data = getDeathChestAt(c.getBlock());
                if (data != null) return data;
            }
        } else if (holder instanceof Chest c) {
            DeathChestData data = getDeathChestAt(c.getBlock());
            if (data != null) return data;
        }
        return null;
    }

    public void saveActiveChests() {
        saveActiveChests(false);
    }

    public void saveActiveChests(boolean closeViewers) {
        if (closeViewers) {
            for (DeathChestData chest : chestsById.values()) {
                Inventory inv = chest.getInventory();
                if (inv != null && !inv.getViewers().isEmpty()) {
                    for (org.bukkit.entity.HumanEntity viewer : new ArrayList<>(inv.getViewers())) {
                        Runnable closeAction = () -> {
                            if (closingPlayers.add(viewer.getUniqueId())) {
                                try {
                                    viewer.closeInventory();
                                } catch (Throwable ignored) {
                                } finally {
                                    closingPlayers.remove(viewer.getUniqueId());
                                }
                            }
                        };
                        if (Bukkit.isOwnedByCurrentRegion(viewer) || !plugin.isEnabled()) {
                            closeAction.run();
                        } else {
                            viewer.getScheduler().run(plugin, t -> closeAction.run(), null);
                        }
                    }
                }
            }
        }

        if (!config.isPersistenceEnabled()) {
            return;
        }

        File folder = new File(plugin.getDataFolder(), "deathchest");
        File file = new File(folder, "chests.yml");

        if (chestsById.isEmpty()) {
            Runnable deleteAction = () -> {
                synchronized (fileSaveLock) {
                    if (file.exists()) file.delete();
                }
            };
            if (!closeViewers && plugin.isEnabled()) {
                Bukkit.getAsyncScheduler().runNow(plugin, t -> deleteAction.run());
            } else {
                deleteAction.run();
            }
            return;
        }

        YamlConfiguration yaml = new YamlConfiguration();
        int index = 0;
        for (DeathChestData chest : chestsById.values()) {
            Inventory inv = chest.getInventory();
            if (inv == null || isInventoryEmpty(inv)) {
                continue;
            }

            String path = "chests." + index + ".";
            yaml.set(path + "id", chest.getId().toString());
            yaml.set(path + "victim-uuid", chest.getVictimUuid().toString());
            yaml.set(path + "victim-name", chest.getVictimName());
            yaml.set(path + "killer-uuid", chest.getKillerUuid() != null ? chest.getKillerUuid().toString() : null);
            yaml.set(path + "killer-name", chest.getKillerName());
            yaml.set(path + "world", chest.getWorld().getName());
            yaml.set(path + "x1", chest.getPrimaryLocation().getBlockX());
            yaml.set(path + "y1", chest.getPrimaryLocation().getBlockY());
            yaml.set(path + "z1", chest.getPrimaryLocation().getBlockZ());
            yaml.set(path + "x2", chest.getSecondaryLocation().getBlockX());
            yaml.set(path + "y2", chest.getSecondaryLocation().getBlockY());
            yaml.set(path + "z2", chest.getSecondaryLocation().getBlockZ());
            yaml.set(path + "created-at", chest.getCreatedAtMillis());
            yaml.set(path + "killer-lock-seconds", chest.getKillerLockSeconds());
            yaml.set(path + "total-despawn-seconds", chest.getTotalDespawnSeconds());

            SavedBlockState s1 = chest.getOriginalState1();
            if (s1 != null) {
                yaml.set(path + "s1.blockdata", s1.getBlockDataString());
                yaml.set(path + "s1.tiletype", s1.getTileType());
                yaml.set(path + "s1.extradata", s1.getExtraData());
            }

            SavedBlockState s2 = chest.getOriginalState2();
            if (s2 != null) {
                yaml.set(path + "s2.blockdata", s2.getBlockDataString());
                yaml.set(path + "s2.tiletype", s2.getTileType());
                yaml.set(path + "s2.extradata", s2.getExtraData());
            }

            List<ItemStack> nonAir = new ArrayList<>();
            for (ItemStack it : inv.getContents()) {
                if (it != null && !it.getType().isAir()) {
                    nonAir.add(it.clone());
                }
            }
            yaml.set(path + "items", nonAir);
            index++;
        }

        Runnable writeAction = () -> {
            synchronized (fileSaveLock) {
                if (!folder.exists()) folder.mkdirs();
                try {
                    yaml.save(file);
                } catch (IOException e) {
                    plugin.getLogger().warning("Konnte Deathchests nicht speichern: " + e.getMessage());
                }
            }
        };

        if (!closeViewers && plugin.isEnabled()) {
            Bukkit.getAsyncScheduler().runNow(plugin, t -> writeAction.run());
        } else {
            writeAction.run();
        }
    }

    public void loadActiveChests() {
        if (!config.isPersistenceEnabled()) {
            return;
        }
        File file = new File(plugin.getDataFolder(), "deathchest/chests.yml");
        if (!file.exists()) return;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("chests");
        if (section == null) {
            file.delete();
            return;
        }

        for (String key : section.getKeys(false)) {
            String path = "chests." + key + ".";
            try {
                UUID id = UUID.fromString(yaml.getString(path + "id"));
                UUID victimUuid = UUID.fromString(yaml.getString(path + "victim-uuid"));
                String victimName = yaml.getString(path + "victim-name");
                String killerUuidStr = yaml.getString(path + "killer-uuid");
                UUID killerUuid = killerUuidStr != null ? UUID.fromString(killerUuidStr) : null;
                String killerName = yaml.getString(path + "killer-name");

                String worldName = yaml.getString(path + "world");
                World world = Bukkit.getWorld(worldName);
                if (world == null) continue;

                int x1 = yaml.getInt(path + "x1");
                int y1 = yaml.getInt(path + "y1");
                int z1 = yaml.getInt(path + "z1");
                int x2 = yaml.getInt(path + "x2");
                int y2 = yaml.getInt(path + "y2");
                int z2 = yaml.getInt(path + "z2");

                Location loc1 = new Location(world, x1, y1, z1);
                Location loc2 = new Location(world, x2, y2, z2);

                long createdAt = yaml.getLong(path + "created-at");
                int killerLockSec = yaml.getInt(path + "killer-lock-seconds", config.getKillerLockSeconds());
                int totalDespawnSec = yaml.getInt(path + "total-despawn-seconds", config.getTotalDespawnSeconds());

                SavedBlockState s1 = new SavedBlockState(worldName, x1, y1, z1,
                        yaml.getString(path + "s1.blockdata"), yaml.getString(path + "s1.tiletype"), yaml.getString(path + "s1.extradata"));
                SavedBlockState s2 = new SavedBlockState(worldName, x2, y2, z2,
                        yaml.getString(path + "s2.blockdata"), yaml.getString(path + "s2.tiletype"), yaml.getString(path + "s2.extradata"));

                DeathChestHolder holder = new DeathChestHolder();
                Inventory deathInv = Bukkit.createInventory(holder, 54, Text.line("&4Todeskiste &8» &c{victim}", Map.of("victim", victimName)));
                holder.setInventory(deathInv);
                List<?> rawItems = yaml.getList(path + "items");
                if (rawItems != null) {
                    for (Object obj : rawItems) {
                        if (obj instanceof ItemStack is && !is.getType().isAir()) {
                            deathInv.addItem(is);
                        }
                    }
                }

                DeathChestData chestData = new DeathChestData(id, victimUuid, victimName, killerUuid, killerName,
                        loc1, loc2, createdAt, killerLockSec, totalDespawnSec, null, s1, s2, deathInv);
                holder.setChestData(chestData);

                if (chestData.isExpired() || isInventoryEmpty(deathInv)) {
                    Bukkit.getRegionScheduler().execute(plugin, loc1, () -> {
                        s1.restore();
                        s2.restore();
                    });
                    continue;
                }

                chestsById.put(id, chestData);
                chestsByPos.put(BlockPos.from(loc1), chestData);
                chestsByPos.put(BlockPos.from(loc2), chestData);

                Bukkit.getRegionScheduler().execute(plugin, loc1, () -> {
                    if (loc1.isChunkLoaded()) {
                        Block b1 = loc1.getBlock();
                        Block b2 = loc2.getBlock();
                        if (b1.getType() != Material.CHEST) b1.setType(Material.CHEST, false);
                        if (b2.getType() != Material.CHEST) b2.setType(Material.CHEST, false);
                        if (b1.getState() instanceof InventoryHolder h) h.getInventory().clear();
                        if (b2.getState() instanceof InventoryHolder h) h.getInventory().clear();
                    }
                    updateHologram(chestData);
                });
            } catch (Exception e) {
                plugin.getLogger().warning("Fehler beim Laden einer Deathchest: " + e.getMessage());
            }
        }

        cleanOrphanHolograms();
        saveActiveChests();
    }

    public Map<UUID, DeathChestData> getChestsById() { return chestsById; }
    public boolean isPlayerClosing(UUID uuid) {
        return uuid != null && closingPlayers.contains(uuid);
    }

    public DeathChestConfig getConfig() { return config; }
}
