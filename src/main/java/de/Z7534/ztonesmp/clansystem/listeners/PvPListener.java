package de.Z7534.ztonesmp.clansystem.listeners;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.ConfigManager;
import de.Z7534.ztonesmp.clansystem.managers.MessageManager;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.projectiles.ProjectileSource;

import java.util.ArrayList;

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

        if (isFriendlyFireBlocked(attacker, victim)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionSplash(PotionSplashEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player attacker)) {
            return;
        }
        boolean hasHarmful = false;
        for (PotionEffect effect : event.getPotion().getEffects()) {
            if (isHarmfulPotion(effect.getType())) {
                hasHarmful = true;
                break;
            }
        }
        if (!hasHarmful) {
            return;
        }
        for (LivingEntity entity : event.getAffectedEntities()) {
            if (entity instanceof Player victim && !victim.getUniqueId().equals(attacker.getUniqueId())) {
                if (event.getIntensity(victim) > 0.0 && isFriendlyFireBlocked(attacker, victim)) {
                    event.setIntensity(victim, 0.0);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAreaCloud(AreaEffectCloudApplyEvent event) {
        if (!(event.getEntity().getSource() instanceof Player attacker)) {
            return;
        }
        boolean hasHarmful = false;
        for (PotionEffect effect : event.getEntity().getCustomEffects()) {
            if (isHarmfulPotion(effect.getType())) {
                hasHarmful = true;
                break;
            }
        }
        if (!hasHarmful && event.getEntity().getBasePotionType() != null) {
            for (PotionEffect effect : event.getEntity().getBasePotionType().getPotionEffects()) {
                if (isHarmfulPotion(effect.getType())) {
                    hasHarmful = true;
                    break;
                }
            }
        }
        if (!hasHarmful) {
            return;
        }
        for (LivingEntity entity : new ArrayList<>(event.getAffectedEntities())) {
            if (entity instanceof Player victim && !victim.getUniqueId().equals(attacker.getUniqueId())) {
                if (isFriendlyFireBlocked(attacker, victim)) {
                    event.getAffectedEntities().remove(victim);
                }
            }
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
            if (killerClan.isAlliedWith(victimClan.getId())) {
                return;
            }
        }

        plugin.getClanManager().addKillsToClan(killerClan, 1);

        plugin.getMessageManager().send(killer, "pvp.kill-counted", MessageManager.of(
                "kills", String.valueOf(killerClan.getKills()),
                "target", victim.getName()
        ));
    }

    private boolean isFriendlyFireBlocked(Player attacker, Player victim) {
        Clan victimClan = plugin.getClanManager().getClanByPlayer(victim);
        Clan attackerClan = plugin.getClanManager().getClanByPlayer(attacker);
        if (victimClan == null || attackerClan == null) {
            return false;
        }
        ConfigManager config = plugin.getConfigManager();
        if (victimClan.getId() == attackerClan.getId()) {
            return Clan.shouldBlockClanFriendlyFire(config.isDisableFriendlyFire(), victimClan);
        }
        return Clan.shouldBlockAllyFriendlyFire(config.isDisableAllyFire(), attackerClan, victimClan);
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

        if (event.getDamager() instanceof AreaEffectCloud cloud && cloud.getSource() instanceof Player player) {
            return player;
        }

        if (event.getDamager() instanceof Firework firework && firework.getShooter() instanceof Player player) {
            return player;
        }

        return null;
    }

    private static boolean isHarmfulPotion(PotionEffectType type) {
        if (type == null) return false;
        return type == PotionEffectType.INSTANT_DAMAGE
                || type == PotionEffectType.POISON
                || type == PotionEffectType.SLOWNESS
                || type == PotionEffectType.WEAKNESS
                || type == PotionEffectType.WITHER
                || type == PotionEffectType.BLINDNESS
                || type == PotionEffectType.MINING_FATIGUE
                || type == PotionEffectType.LEVITATION
                || type == PotionEffectType.NAUSEA
                || type == PotionEffectType.DARKNESS
                || type == PotionEffectType.WIND_CHARGED
                || type == PotionEffectType.INFESTED
                || type == PotionEffectType.OOZING
                || type == PotionEffectType.WEAVING;
    }
}
