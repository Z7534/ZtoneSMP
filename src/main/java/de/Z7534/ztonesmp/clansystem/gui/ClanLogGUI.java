package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanActivityLog;
import de.Z7534.ztonesmp.clansystem.models.ClanActivityLog.Category;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class ClanLogGUI extends AbstractGUI {

    private static final int ITEMS_PER_PAGE = 36;
    private static final SimpleDateFormat DATE_FMT = new SimpleDateFormat("dd.MM.yyyy HH:mm");

    private final Clan clan;
    private final Category filter;
    private final int page;

    public ClanLogGUI(ZtoneSMP plugin, Player player, Clan clan) {
        this(plugin, player, clan, null, 0);
    }

    public ClanLogGUI(ZtoneSMP plugin, Player player, Clan clan, Category filter, int page) {
        super(plugin, player, "&b&lAktivitäts-Log &8(" + (filter == null ? "Alle" : filter.getDisplayName()) + ")", 54);
        this.clan = clan;
        this.filter = filter;
        this.page = Math.max(0, page);
    }

    @Override
    public void setup() {
        List<ClanActivityLog> logs = plugin.getActivityLogManager() != null
                ? plugin.getActivityLogManager().getLogs(clan.getId(), filter)
                : List.of();

        int maxPages = Math.max(1, (int) Math.ceil((double) logs.size() / ITEMS_PER_PAGE));
        int currentPage = Math.min(page, maxPages - 1);

        int start = currentPage * ITEMS_PER_PAGE;
        int end = Math.min(start + ITEMS_PER_PAGE, logs.size());

        if (logs.isEmpty()) {
            setItem(22, new ItemBuilder(Material.BARRIER)
                    .name("&cKeine Einträge vorhanden")
                    .lore("&7Für diesen Filter gibt es", "&7noch keine Log-Einträge.")
                    .build());
        } else {
            for (int i = start; i < end; i++) {
                ClanActivityLog entry = logs.get(i);
                int slot = i - start;
                setItem(slot, buildLogItem(entry));
            }
        }

        for (int s = 36; s < 54; s++) {
            setItem(s, new ItemBuilder(Material.BLACK_STAINED_GLASS_PANE).name(" ").build());
        }

        addBackButton(45, () -> new ClanMainGUI(plugin, player, clan).open());

        if (currentPage > 0) {
            setItem(47, new ItemBuilder(Material.ARROW)
                    .name("&e◀ Vorherige Seite")
                    .lore("&7Seite " + currentPage + " / " + maxPages)
                    .build(), () -> new ClanLogGUI(plugin, player, clan, filter, currentPage - 1).open());
        }

        String filterName = filter == null ? "&fAlle" : "&b" + filter.getDisplayName();
        setItem(49, new ItemBuilder(Material.HOPPER)
                .name("&e&lFilter: " + filterName)
                .lore(
                        "&7Einträge: &f" + logs.size(),
                        "&7Seite: &e" + (currentPage + 1) + "&8/&e" + maxPages,
                        "",
                        "&a▶ &7Klicke zum Wechseln",
                        "&8Alle → Truhe → Mitglieder → Kasse → Quests"
                )
                .glow()
                .build(), () -> new ClanLogGUI(plugin, player, clan, nextFilter(filter), 0).open());

        if (currentPage + 1 < maxPages) {
            setItem(51, new ItemBuilder(Material.ARROW)
                    .name("&eNächste Seite ▶")
                    .lore("&7Seite " + (currentPage + 2) + " / " + maxPages)
                    .build(), () -> new ClanLogGUI(plugin, player, clan, filter, currentPage + 1).open());
        }

        addCloseButton(53);
    }

    private org.bukkit.inventory.ItemStack buildLogItem(ClanActivityLog entry) {
        Material icon;
        String color;
        switch (entry.getCategory()) {
            case CHEST -> {
                icon = "CHEST_TAKE".equals(entry.getAction()) ? Material.RED_DYE : Material.CHEST;
                color = "CHEST_TAKE".equals(entry.getAction()) ? "&c" : "&a";
            }
            case MEMBER -> {
                icon = Material.PLAYER_HEAD;
                color = "&e";
            }
            case BANK -> {
                icon = Material.GOLD_INGOT;
                color = "&6";
            }
            case QUEST -> {
                icon = Material.NETHER_STAR;
                color = "&b";
            }
            default -> {
                icon = Material.PAPER;
                color = "&7";
            }
        }

        String actionLabel = switch (entry.getAction()) {
            case "CHEST_ADD" -> "Truhe: Eingelagert";
            case "CHEST_TAKE" -> "Truhe: Entnommen";
            case "MEMBER_JOIN" -> "Mitglied beigetreten";
            case "MEMBER_LEAVE" -> "Mitglied verlassen";
            case "MEMBER_KICK" -> "Mitglied gekickt";
            case "LEADER_TRANSFER" -> "Leitung übertragen";
            case "BANK_DEPOSIT" -> "Kasse: Eingezahlt";
            case "BANK_WITHDRAW" -> "Kasse: Ausgezahlt";
            case "QUEST_COMPLETE" -> "Quest abgeschlossen";
            case "ALLY_ADD" -> "Allianz geschlossen";
            case "ALLY_REMOVE" -> "Allianz beendet";
            default -> entry.getAction();
        };

        List<String> lore = new ArrayList<>();
        lore.add("&7Spieler: &f" + entry.getActorName());
        lore.add("&7Kategorie: &e" + entry.getCategory().getDisplayName());
        lore.add("&7Zeit: &8" + DATE_FMT.format(new Date(entry.getTimestamp())));
        if (entry.getDetails() != null && !entry.getDetails().isBlank()) {
            lore.add("");
            for (String line : wrapLine(entry.getDetails(), 38)) {
                lore.add("&7" + line);
            }
        }

        return new ItemBuilder(icon)
                .name(color + "&l" + actionLabel)
                .lore(lore)
                .hideFlags()
                .build();
    }

    private static Category nextFilter(Category current) {
        if (current == null) return Category.CHEST;
        return switch (current) {
            case CHEST -> Category.MEMBER;
            case MEMBER -> Category.BANK;
            case BANK -> Category.QUEST;
            case QUEST -> null;
            default -> null;
        };
    }

    private static List<String> wrapLine(String text, int maxLen) {
        List<String> lines = new ArrayList<>();
        String[] words = text.split("\\s+");
        StringBuilder current = new StringBuilder();
        for (String w : words) {
            if (current.length() + w.length() + 1 > maxLen && current.length() > 0) {
                lines.add(current.toString());
                current.setLength(0);
            }
            if (current.length() > 0) current.append(' ');
            current.append(w);
        }
        if (current.length() > 0) lines.add(current.toString());
        return lines;
    }
}
