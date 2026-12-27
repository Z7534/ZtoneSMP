package de.Z7534.ztonesmp.clansystem.managers;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanMember;
import de.Z7534.ztonesmp.clansystem.utils.ColorUtils;
import de.Z7534.ztonesmp.util.SmallCapsUtil;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 100% Folia-26.2-native Verwaltung temporaerer Clan-Pings (/clan ping [Notiz])
 * via GlobalRegionScheduler + EntityScheduler pro Spieler.
 */
public class ClanPingManager {

    private static final String[] ARROWS = {"⬆", "↗", "➡", "↘", "⬇", "↙", "⬅", "↖"};

    private final ZtoneSMP plugin;
    private final Map<Integer, ClanPing> activePings = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();
    private ScheduledTask tickTask;

    public record ClanPing(int clanId, String senderName, String worldName,
                           double x, double y, double z, String note, long expiresAtMillis) {
    }

    public ClanPingManager(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        if (!plugin.getConfigManager().isClansystemEnabled() || !plugin.getConfigManager().isPingEnabled()) {
            return;
        }
        this.tickTask = Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, t -> tick(), 10L, 10L);
    }

    public void stop() {
        if (tickTask != null && !tickTask.isCancelled()) {
            tickTask.cancel();
            tickTask = null;
        }
        activePings.clear();
        cooldowns.clear();
    }

    public void triggerPing(Clan clan, Player sender, String rawNote) {
        if (clan == null || sender == null) {
            return;
        }
        ConfigManager cfg = plugin.getConfigManager();
        if (!cfg.isPingEnabled()) {
            sender.sendMessage(ColorUtils.colorize(plugin.getMessageManager().getPrefix()
                    + SmallCapsUtil.toSmallCaps("&cClan-Ping ist derzeit deaktiviert.")));
            return;
        }

        long now = System.currentTimeMillis();
        long cdMs = cfg.getPingCooldownSeconds() * 1000L;
        Long last = cooldowns.get(sender.getUniqueId());
        if (last != null && (now - last) < cdMs && !sender.hasPermission("clansystem.bypass.cooldown")) {
            long remaining = ((cdMs - (now - last)) + 999L) / 1000L;
            plugin.getMessageManager().send(sender, "general.cooldown",
                    MessageManager.of("time", MessageManager.formatTime(remaining)));
            return;
        }
        cooldowns.put(sender.getUniqueId(), now);

        Location loc = sender.getLocation();
        String note = rawNote == null ? "" : rawNote.trim();
        if (note.length() > 32) {
            note = note.substring(0, 32);
        }

        int durationSec = cfg.getPingDurationSeconds();
        ClanPing ping = new ClanPing(
                clan.getId(),
                sender.getName(),
                loc.getWorld() != null ? loc.getWorld().getName() : "world",
                loc.getBlockX() + 0.5,
                loc.getBlockY() + 0.5,
                loc.getBlockZ() + 0.5,
                note,
                now + durationSec * 1000L
        );
        activePings.put(clan.getId(), ping);

        if (plugin.getActivityLogManager() != null) {
            String noteInfo = note.isEmpty() ? "" : " (" + note + ")";
            plugin.getActivityLogManager().logOther(clan.getId(), sender.getUniqueId(), sender.getName(),
                    "CLAN_PING", "Ping bei " + ping.worldName() + " " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + noteInfo);
        }

        String prefix = plugin.getMessageManager().getPrefix();
        String notePart = note.isEmpty() ? "" : " &8(&f" + note + "&8)";
        Component chatMsg = ColorUtils.colorize(prefix + SmallCapsUtil.toSmallCaps(
                "&e" + sender.getName() + " &7hat einen Ping gesetzt: &b"
                        + ping.worldName() + " " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ()
                        + notePart + " &8(&7" + durationSec + "s&8)"
        ));

        for (ClanMember member : clan.getOnlineMembers()) {
            Player target = member.getPlayer();
            if (target != null && target.isOnline()) {
                target.sendMessage(chatMsg);
                target.getScheduler().run(plugin, task -> {
                    if (target.isOnline()) {
                        target.playSound(target.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.9f, 1.4f);
                    }
                }, null);
            }
        }
    }

    public void clearPing(int clanId) {
        activePings.remove(clanId);
    }

    private void tick() {
        if (activePings.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Map.Entry<Integer, ClanPing> entry : activePings.entrySet()) {
            ClanPing ping = entry.getValue();
            if (now >= ping.expiresAtMillis()) {
                activePings.remove(entry.getKey(), ping);
                continue;
            }
            Clan clan = plugin.getClanManager().getClan(ping.clanId());
            if (clan == null) {
                activePings.remove(entry.getKey(), ping);
                continue;
            }

            long remainingSec = Math.max(1L, (ping.expiresAtMillis() - now + 999L) / 1000L);
            World pingWorld = Bukkit.getWorld(ping.worldName());
            String notePart = ping.note().isEmpty() ? "" : " &8- &f" + ping.note();

            for (ClanMember member : clan.getOnlineMembers()) {
                Player target = member.getPlayer();
                if (target == null || !target.isOnline()) {
                    continue;
                }
                target.getScheduler().run(plugin, task -> {
                    if (!target.isOnline()) return;
                    Location pLoc = target.getLocation();
                    String actionBarRaw;
                    if (pingWorld != null && pLoc.getWorld() != null && pLoc.getWorld().equals(pingWorld)) {
                        double dx = ping.x() - pLoc.getX();
                        double dz = ping.z() - pLoc.getZ();
                        double dist = Math.hypot(dx, dz);
                        int blocks = (int) Math.round(dist);
                        String arrow = blocks <= 2 ? "●" : resolveDirectionArrow(pLoc.getYaw(), dx, dz);
                        actionBarRaw = "&6&l" + arrow + " &e" + blocks + "m &8» &7" + SmallCapsUtil.toSmallCaps("Ping von ")
                                + "&b" + ping.senderName() + notePart + " &8(&7" + remainingSec + "s&8)";

                        if (dist <= 64.0) {
                            for (int yOff = 0; yOff < 6; yOff++) {
                                target.spawnParticle(Particle.END_ROD, ping.x(), ping.y() + yOff * 0.7, ping.z(), 1, 0.05, 0.05, 0.05, 0.0);
                            }
                        }
                    } else {
                        actionBarRaw = "&6&l⚑ &b" + ping.worldName() + " &e" + (int) ping.x() + ", " + (int) ping.y() + ", " + (int) ping.z()
                                + " &8» &7" + SmallCapsUtil.toSmallCaps("Ping von ") + "&b" + ping.senderName()
                                + notePart + " &8(&7" + remainingSec + "s&8)";
                    }
                    target.sendActionBar(ColorUtils.colorize(actionBarRaw));
                }, null);
            }
        }
    }

    public static String resolveDirectionArrow(float playerYaw, double dx, double dz) {
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double relative = ((targetYaw - playerYaw) % 360.0 + 360.0) % 360.0;
        int index = (int) Math.floor((relative + 22.5) / 45.0) % 8;
        return ARROWS[index];
    }
}
