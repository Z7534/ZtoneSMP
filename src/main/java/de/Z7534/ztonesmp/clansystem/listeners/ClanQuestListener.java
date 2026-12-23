package de.Z7534.ztonesmp.clansystem.listeners;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress.QuestType;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;

public class ClanQuestListener implements Listener {

    private final ZtoneSMP plugin;

    public ClanQuestListener(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        var questMgr = plugin.getClanQuestManager();
        if (questMgr == null) {
            return;
        }

        questMgr.recordProgress(player, QuestType.BREAK_BLOCKS, 1L);

        Material mat = event.getBlock().getType();
        if (isOre(mat)) {
            questMgr.recordProgress(player, QuestType.MINE_ORES, 1L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof Player) {
            return;
        }
        Player killer = entity.getKiller();
        if (killer == null || killer.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        var questMgr = plugin.getClanQuestManager();
        if (questMgr != null) {
            questMgr.recordProgress(killer, QuestType.KILL_MOBS, 1L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) {
            return;
        }
        var questMgr = plugin.getClanQuestManager();
        if (questMgr != null) {
            questMgr.recordProgress(event.getPlayer(), QuestType.FISH_ITEMS, 1L);
        }
    }

    private static boolean isOre(Material mat) {
        String name = mat.name();
        return name.endsWith("_ORE") || mat == Material.ANCIENT_DEBRIS;
    }
}
