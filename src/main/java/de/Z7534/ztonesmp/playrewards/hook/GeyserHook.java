package de.Z7534.ztonesmp.playrewards.hook;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.geysermc.floodgate.api.FloodgateApi;

import java.util.UUID;

public class GeyserHook {

    private final boolean floodgateInstalled;

    public GeyserHook() {
        this.floodgateInstalled = Bukkit.getPluginManager().isPluginEnabled("floodgate");
    }

    public boolean isBedrockPlayer(Player player) {
        if (player == null) return false;
        return isBedrockPlayer(player.getUniqueId());
    }

    public boolean isBedrockPlayer(UUID uuid) {
        if (uuid == null) return false;
        if (floodgateInstalled) {
            try {
                return FloodgateApi.getInstance().isFloodgatePlayer(uuid);
            } catch (Throwable ignored) {}
        }
        return uuid.getMostSignificantBits() == 0L;
    }
}
