package de.Z7534.ztonesmp.util;

import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class SessionBypass {

    private final String permission;
    private final String autoJoinPermission;

    private final Set<UUID> active = ConcurrentHashMap.newKeySet();
    private final Set<UUID> explicit = ConcurrentHashMap.newKeySet();

    public SessionBypass(String permission, String autoJoinPermission) {
        this.permission = permission;
        this.autoJoinPermission = autoJoinPermission;
    }

    public String getPermission() {
        return permission;
    }

    public String getAutoJoinPermission() {
        return autoJoinPermission;
    }

    public boolean isActive(Player player) {
        if (player == null) return false;
        UUID uuid = player.getUniqueId();
        if (!active.contains(uuid)) {
            return false;
        }
        if (explicit.contains(uuid)) {
            return true;
        }
        if (!player.hasPermission(permission)) {
            active.remove(uuid);
            return false;
        }
        return true;
    }

    public void setActive(UUID uuid, boolean value) {
        if (value) {
            active.add(uuid);
        } else {
            active.remove(uuid);
            explicit.remove(uuid);
        }
    }

    public void setExplicitActive(UUID uuid, boolean value) {
        if (value) {
            active.add(uuid);
            explicit.add(uuid);
        } else {
            active.remove(uuid);
            explicit.remove(uuid);
        }
    }

    public boolean toggle(Player player) {
        UUID uuid = player.getUniqueId();
        if (active.remove(uuid)) {
            explicit.remove(uuid);
            return false;
        }
        active.add(uuid);
        return true;
    }

    public boolean handleJoin(Player player) {
        reset(player.getUniqueId());
        if (autoJoinPermission != null && player.hasPermission(autoJoinPermission)) {
            active.add(player.getUniqueId());
            return true;
        }
        return false;
    }

    public void reset(UUID uuid) {
        active.remove(uuid);
        explicit.remove(uuid);
    }

    public void clear() {
        active.clear();
        explicit.clear();
    }
}
