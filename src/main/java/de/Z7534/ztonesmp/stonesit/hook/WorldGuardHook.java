package de.Z7534.ztonesmp.stonesit.hook;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.flags.registry.FlagRegistry;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class WorldGuardHook {

    public static final String FLAG_NAME = "sit";
    public static Object SIT_FLAG;

    private final boolean available;

    public WorldGuardHook() {
        boolean found;
        try {
            Class.forName("com.sk89q.worldguard.WorldGuard");
            found = true;
        } catch (ClassNotFoundException e) {
            found = false;
        }
        this.available = found;
    }

    public static void registerSitFlag() {
        try {
            Class.forName("com.sk89q.worldguard.WorldGuard");
            Bridge.registerSitFlag();
        } catch (ClassNotFoundException ignored) {
        } catch (Throwable t) {
            if (SIT_FLAG == null) {
                Bukkit.getLogger().warning("[ZtoneSMP] Fehler beim Registrieren des WorldGuard-Flags 'sit': " + t.getMessage());
            }
        }
    }

    public boolean isAvailable() {
        return available;
    }

    public boolean canSit(Location location, Player player) {
        if (!available || location == null || location.getWorld() == null) {
            return true;
        }
        try {
            return Bridge.canSit(location, player);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static final class Bridge {

        private static StateFlag sitFlag;

        private static void registerSitFlag() {
            FlagRegistry registry = WorldGuard.getInstance().getFlagRegistry();
            Flag<?> existing = registry.get(FLAG_NAME);
            if (existing instanceof StateFlag sf) {
                sitFlag = sf;
                SIT_FLAG = sf;
                return;
            }

            try {
                StateFlag flag = new StateFlag(FLAG_NAME, false);
                registry.register(flag);
                sitFlag = flag;
                SIT_FLAG = flag;
                Bukkit.getLogger().info("[ZtoneSMP] WorldGuard Custom-Flag 'sit' erfolgreich registriert (Default: DENY in Regionen)!");
            } catch (Throwable t) {
                Flag<?> fallback = registry.get(FLAG_NAME);
                if (fallback instanceof StateFlag sf) {
                    sitFlag = sf;
                    SIT_FLAG = sf;
                } else {
                    throw t;
                }
            }
        }

        private static StateFlag resolveFlag() {
            if (sitFlag != null) {
                return sitFlag;
            }
            if (SIT_FLAG instanceof StateFlag sf) {
                sitFlag = sf;
                return sf;
            }
            Flag<?> existing = WorldGuard.getInstance().getFlagRegistry().get(FLAG_NAME);
            if (existing instanceof StateFlag sf) {
                sitFlag = sf;
                SIT_FLAG = sf;
                return sf;
            }
            return null;
        }

        private static boolean canSit(Location location, Player player) {
            StateFlag flag = resolveFlag();
            if (flag == null) {
                return true;
            }
            RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
            if (container == null) {
                return true;
            }

            LocalPlayer localPlayer = null;
            if (player != null) {
                WorldGuardPlugin wgPlugin = WorldGuardPlugin.inst();
                if (wgPlugin != null) {
                    localPlayer = wgPlugin.wrapPlayer(player);
                    if (WorldGuard.getInstance().getPlatform().getSessionManager()
                            .hasBypass(localPlayer, BukkitAdapter.adapt(location.getWorld()))) {
                        return true;
                    }
                }
            }

            RegionQuery query = container.createQuery();
            ApplicableRegionSet regions = query.getApplicableRegions(BukkitAdapter.adapt(location));
            StateFlag.State state = regions.queryState(localPlayer, flag);
            if (state == StateFlag.State.ALLOW) {
                return true;
            }
            if (state == StateFlag.State.DENY) {
                return false;
            }

            for (ProtectedRegion region : regions.getRegions()) {
                if (region != null && !"__global__".equalsIgnoreCase(region.getId())) {
                    return false;
                }
            }
            return true;
        }
    }
}
