package de.Z7534.ztonesmp.clansystem.managers;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.utils.ColorUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class ChatInputManager {

    private final ZtoneSMP plugin;
    private final Map<UUID, Consumer<String>> pending = new ConcurrentHashMap<>();

    public ChatInputManager(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    public void request(Player player, String prompt, Consumer<String> onInput) {
        if (Bukkit.isOwnedByCurrentRegion(player)) {
            player.closeInventory();
        } else {
            player.getScheduler().run(plugin, task -> player.closeInventory(), null);
        }
        pending.put(player.getUniqueId(), onInput);

        player.sendMessage(ColorUtils.colorize("&8&m--------------------------------"));
        player.sendMessage(ColorUtils.colorize(de.Z7534.ztonesmp.util.SmallCapsUtil.toSmallCaps("&e" + prompt)));
        player.sendMessage(ColorUtils.colorize(de.Z7534.ztonesmp.util.SmallCapsUtil.toSmallCaps("&7Schreibe &c'abbrechen' &7in den Chat, um abzubrechen.")));
        player.sendMessage(ColorUtils.colorize("&8&m--------------------------------"));
    }

    public boolean hasPending(UUID uuid) {
        return pending.containsKey(uuid);
    }

    public boolean handleInput(Player player, String message) {
        Consumer<String> callback = pending.remove(player.getUniqueId());
        if (callback == null) {
            return false;
        }

        if (message.equalsIgnoreCase("abbrechen") || message.equalsIgnoreCase("cancel")) {
            player.sendMessage(ColorUtils.colorize(plugin.getMessageManager().getPrefix()
                    + de.Z7534.ztonesmp.util.SmallCapsUtil.toSmallCaps("&cEingabe abgebrochen.")));
            return true;
        }

        player.getScheduler().run(plugin, task -> {
            if (player.isOnline()) {
                callback.accept(message);
            }
        }, null);
        return true;
    }

    public void cancel(UUID uuid) {
        pending.remove(uuid);
    }
}
