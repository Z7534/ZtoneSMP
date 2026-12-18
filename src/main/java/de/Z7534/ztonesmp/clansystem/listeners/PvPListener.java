package de.Z7534.ztonesmp.clansystem.listeners;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.ConfigManager;
import de.Z7534.ztonesmp.clansystem.managers.MessageManager;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.projectiles.ProjectileSource;

public class PvPListener implements Listener {

    private final ZtoneSMP plugin;

    public PvPListener(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }

        Player attacker = resolveAttacker(event);
        if (attacker == null || attacker.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }

        Clan victimClan = plugin.getClanManager().getClanByPlayer(victim);
        Clan attackerClan = plugin.getClanManager().getClanByPlayer(attacker);

        if (victimClan == null || attackerClan == null) {
            return;
        }

        ConfigManager config = plugin.getConfigManager();

        if (victimClan.getId() == attackerClan.getId() && config.isDisableFriendlyFire()) {
            event.setCancelled(true);
            return;
        }

        if (config.isDisableAllyFire() && attackerClan.isAlliedWith(victimClan.getId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        ConfigManager config = plugin.getConfigManager();
        if (!config.isCountKills()) {
            return;
        }

        Player victim = event.getEntity();
        Player killer = victim.getKiller();

        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }

        Clan killerClan = plugin.getClanManager().getClanByPlayer(killer);
        if (killerClan == null) {
            return;
        }

        Clan victimClan = plugin.getClanManager().getClanByPlayer(victim);
        if (victimClan == null) {
            if (!config.isCountClanlessKills()) {
                return;
            }
        } else {
            if (killerClan.getId() == victimClan.getId()) {
                return;
            }
            if (config.isDisableAllyFire() && killerClan.isAlliedWith(victimClan.getId())) {
                return;
            }
        }

        plugin.getClanManager().addKillsToClan(killerClan, 1);

        plugin.getMessageManager().send(killer, "pvp.kill-counted", MessageManager.of(
                "kills", String.valueOf(killerClan.getKills()),
                "target", victim.getName()
        ));
    }

    private Player resolveAttacker(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return player;
        }

        if (event.getDamager() instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            if (shooter instanceof Player player) {
                return player;
            }
        }

        return null;
    }
}
