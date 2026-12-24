package de.Z7534.ztonesmp.dragonegg.gui;

import de.Z7534.ztonesmp.dragonegg.config.DragonEggConfig;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggQuestManager;
import de.Z7534.ztonesmp.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class DragonEggQuestGui {

    public static final class QuestHolder implements InventoryHolder {
        private Inventory inv;

        @Override
        public @NotNull Inventory getInventory() {
            return inv;
        }
    }

    public static final class VaultHolder implements InventoryHolder {
        private Inventory inv;

        @Override
        public @NotNull Inventory getInventory() {
            return inv;
        }
    }

    private DragonEggQuestGui() {
    }

    public static void openQuestGui(Player player, DragonEggConfig config, DragonEggQuestManager questManager) {
        DragonEggQuestManager.QuestProgress p = questManager.getOrCreateProgress(player);
        QuestHolder holder = new QuestHolder();
        Inventory inv = Bukkit.createInventory(holder, 27,
                Text.line("<gradient:#DDA0DD:#BA55D3><bold>ᴅʀᴀɢᴏɴᴇɢɢ-ǫᴜᴇꜱᴛ</bold></gradient>"));
        holder.inv = inv;

        ItemStack filler = createPane(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < 27; i++) {
            inv.setItem(i, filler);
        }

        String remaining = formatDuration(questManager.getRemainingCycleMillis(p));
        boolean bypassed = questManager.isBypassActive(player);
        long exemptUntil = questManager.getQuestExemptUntil(player.getUniqueId());
        java.util.List<Component> statusLore = new java.util.ArrayList<>();
        if (bypassed) {
            statusLore.add(Text.line("<gray>Status: <aqua>✔ Bypass aktiv (pausiert)</aqua>"));
        } else if (exemptUntil > 0L) {
            String exemptStr = exemptUntil == Long.MAX_VALUE
                    ? "Dauerhaft"
                    : formatDuration(exemptUntil - System.currentTimeMillis());
            statusLore.add(Text.line("<gray>Status: <aqua>✔ Befreit (" + exemptStr + ")</aqua>"));
        } else {
            String statusLine = p.completed ? "<green>✔ Erfüllt</green>" : "<yellow>Aktiv</yellow>";
            statusLore.add(Text.line("<gray>Status: " + statusLine));
        }
        statusLore.add(Text.line("<gray>Restzeit: <white>" + remaining + "</white>"));
        inv.setItem(4, createItem(
                Material.DRAGON_EGG,
                "<light_purple><bold>Wochen-Status</bold></light_purple>",
                statusLore
        ));

        long targetSec = config.getQuestPlaytimeHours() * 3600L;
        long curSec = Math.min(p.playtimeSeconds, targetSec);
        boolean timeDone = curSec >= targetSec;
        inv.setItem(11, createItem(
                Material.CLOCK,
                "<aqua><bold>Spielzeit</bold></aqua>",
                List.of(
                        Text.line("<gray>" + formatHoursMin(curSec) + " <dark_gray>/</dark_gray> <white>" + config.getQuestPlaytimeHours() + "h</white>"),
                        Text.line(timeDone ? "<green>✔ Erfüllt</green>" : progressBar(curSec, targetSec))
                )
        ));

        int targetBlocks = config.getQuestBlocksBroken();
        int curBlocks = Math.min(p.blocksBroken, targetBlocks);
        boolean blocksDone = curBlocks >= targetBlocks;
        inv.setItem(13, createItem(
                Material.DIAMOND_PICKAXE,
                "<gold><bold>Blöcke abbauen</bold></gold>",
                List.of(
                        Text.line("<gray>" + curBlocks + " <dark_gray>/</dark_gray> <white>" + targetBlocks + "</white>"),
                        Text.line(blocksDone ? "<green>✔ Erfüllt</green>" : progressBar(curBlocks, targetBlocks))
                )
        ));

        int targetMobs = config.getQuestMobsKilled();
        int curMobs = Math.min(p.mobsKilled, targetMobs);
        boolean mobsDone = curMobs >= targetMobs;
        inv.setItem(15, createItem(
                Material.IRON_SWORD,
                "<red><bold>Mobs besiegen</bold></red>",
                List.of(
                        Text.line("<gray>" + curMobs + " <dark_gray>/</dark_gray> <white>" + targetMobs + "</white>"),
                        Text.line(mobsDone ? "<green>✔ Erfüllt</green>" : progressBar(curMobs, targetMobs))
                )
        ));

        player.openInventory(inv);
    }

    public static void openVaultGui(Player admin, DragonEggQuestManager questManager) {
        VaultHolder holder = new VaultHolder();
        Inventory inv = Bukkit.createInventory(holder, 27,
                Text.line("<gradient:#DDA0DD:#BA55D3><bold>ᴅʀᴀɢᴏɴᴇɢɢ-ᴠᴀᴜʟᴛ</bold></gradient>"));
        holder.inv = inv;

        List<ItemStack> items = questManager.getVaultSnapshot();
        for (int i = 0; i < Math.min(items.size(), 27); i++) {
            inv.setItem(i, items.get(i));
        }
        admin.openInventory(inv);
    }

    private static ItemStack createPane(Material mat) {
        ItemStack pane = new ItemStack(mat);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty());
            pane.setItemMeta(meta);
        }
        return pane;
    }

    private static ItemStack createItem(Material mat, String name, List<Component> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Text.line(name));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static String progressBar(long current, long target) {
        int pct = target <= 0 ? 100 : (int) Math.min(100, Math.round((current * 100.0) / target));
        int filled = pct / 10;
        StringBuilder sb = new StringBuilder("<dark_gray>[<green>");
        for (int i = 0; i < filled; i++) sb.append('█');
        sb.append("<gray>");
        for (int i = filled; i < 10; i++) sb.append('░');
        sb.append("<dark_gray>] <white>").append(pct).append("%</white>");
        return sb.toString();
    }

    private static String formatDuration(long millis) {
        long totalMin = Math.max(0L, millis / 60_000L);
        long days = totalMin / 1440L;
        long hours = (totalMin % 1440L) / 60L;
        long mins = totalMin % 60L;
        if (days > 0) return days + "T " + hours + "h";
        if (hours > 0) return hours + "h " + mins + "m";
        return mins + "m";
    }

    private static String formatHoursMin(long seconds) {
        long h = seconds / 3600L;
        long m = (seconds % 3600L) / 60L;
        return h + "h " + m + "m";
    }
}
