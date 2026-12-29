package de.Z7534.ztonesmp.playrewards.hook;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Prüft ausschließlich die direkte LuckPerms-Gruppenzugehörigkeit eines Spielers
 * (ohne Gruppen-Hierarchie / Vererbung).
 */
public class LuckPermsHook {

    public boolean isAvailable() {
        if (!Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            return false;
        }
        try {
            return LuckPermsApiBridge.isProviderReady();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Prüft, ob der Spieler die angegebene LuckPerms-Gruppe direkt besitzt
     * (entweder als Primary Group oder als direkt zugewiesene, aktive, nicht abgelaufene
     * und im aktuellen Kontext gültige InheritanceNode).
     * Geerbte Gruppen über Parent-Gruppen werden bewusst NICHT berücksichtigt!
     */
    public boolean hasExactDirectGroup(Player player, String requiredGroup) {
        if (player == null || requiredGroup == null || requiredGroup.isBlank()) {
            return false;
        }
        if (!isAvailable()) {
            return false;
        }
        try {
            return LuckPermsApiBridge.hasExactDirectGroup(player, requiredGroup);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Reine Logik-Prüfung ohne Vererbungshierarchie (für Unit-Tests).
     */
    public static boolean matchesDirectGroup(String requiredGroup, String primaryGroup, Collection<String> activeDirectGroups) {
        if (requiredGroup == null || requiredGroup.isBlank()) {
            return false;
        }
        String target = requiredGroup.trim();
        if (primaryGroup != null && primaryGroup.trim().equalsIgnoreCase(target)) {
            return true;
        }
        if (activeDirectGroups != null) {
            for (String group : activeDirectGroups) {
                if (group != null && group.trim().equalsIgnoreCase(target)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static final class LuckPermsApiBridge {
        private static boolean isProviderReady() {
            return net.luckperms.api.LuckPermsProvider.get() != null;
        }

        private static boolean hasExactDirectGroup(Player player, String requiredGroup) {
            net.luckperms.api.LuckPerms lp = net.luckperms.api.LuckPermsProvider.get();
            net.luckperms.api.model.user.User user = lp.getPlayerAdapter(Player.class).getUser(player);
            if (user == null) {
                return false;
            }

            String primaryGroup = user.getPrimaryGroup();
            net.luckperms.api.context.ImmutableContextSet activeContexts = lp.getContextManager().getContext(player);

            List<String> directGroups = new ArrayList<>();
            for (net.luckperms.api.node.types.InheritanceNode node : user.getNodes(net.luckperms.api.node.NodeType.INHERITANCE)) {
                if (!node.getValue() || node.hasExpired()) {
                    continue;
                }
                if (!node.getContexts().isSatisfiedBy(activeContexts)) {
                    continue;
                }
                directGroups.add(node.getGroupName());
            }

            return matchesDirectGroup(requiredGroup, primaryGroup, directGroups);
        }
    }
}
