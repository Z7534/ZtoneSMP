package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanActivityLog;
import de.Z7534.ztonesmp.clansystem.models.ClanActivityLog.Category;
import de.Z7534.ztonesmp.clansystem.models.ClanMember;
import de.Z7534.ztonesmp.clansystem.models.Permission;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class ClanLogGUI extends AbstractGUI {

    private static final int ITEMS_PER_PAGE = 36;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    private final Clan clan;
    private final Category filter;
    private final int page;
    private final boolean adminView;

    public ClanLogGUI(ZtoneSMP plugin, Player player, Clan clan) {
        this(plugin, player, clan, null, 0, false);
    }

    public ClanLogGUI(ZtoneSMP plugin, Player player, Clan clan, boolean adminView) {
        this(plugin, player, clan, null, 0, adminView);
    }

    public ClanLogGUI(ZtoneSMP plugin, Player player, Clan clan, Category filter, int page) {
        this(plugin, player, clan, filter, page, false);
    }

    public ClanLogGUI(ZtoneSMP plugin, Player player, Clan clan, Category filter, int page, boolean adminView) {
        super(plugin, player, "&b&lAktivitäts-Log &8(" + (filter == null ? "Alle" : filter.getDisplayName()) + ")", 54);
        this.clan = clan;
        this.filter = filter;
        this.page = Math.max(0, page);
        this.adminView = adminView;
    }

    @Override
    public void setup() {
        if (!adminView && !canViewLogs()) {
            setItem(22, new ItemBuilder(Material.BARRIER)
                    .name("&cKein Zugriff")
                    .lore("&7Dein Rang hat keine Berechtigung,", "&7das Aktivitäts-Log einzusehen.")
                    .build());
            for (int s = 36; s < 54; s++) {
                setItem(s, new ItemBuilder(Material.BLACK_STAINED_GLASS_PANE).name(" ").build());
            }
            addBackButton(45, () -> new ClanMainGUI(plugin, player, clan).open());
            addCloseButton(53);
            return;
        }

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

        if (!adminView) {
            addBackButton(45, () -> new ClanMainGUI(plugin, player, clan).open());
        }

        if (currentPage > 0) {
            setItem(47, new ItemBuilder(Material.ARROW)
                    .name("&e◀ Vorherige Seite")
                    .lore("&7Seite " + currentPage + " / " + maxPages)
                    .build(), () -> new ClanLogGUI(plugin, player, clan, filter, currentPage - 1, adminView).open());
        }

        String filterName = filter == null ? "&fAlle" : "&b" + filter.getDisplayName();
        setItem(49, new ItemBuilder(Material.HOPPER)
                .name("&e&lFilter: " + filterName)
                .lore(
                        "&7Einträge: &f" + logs.size(),
                        "&7Seite: &e" + (currentPage + 1) + "&8/&e" + maxPages,
                        "",
                        "&a▶ &7Klicke zum Wechseln",
                        "&8Alle → Truhe → Mitglieder → Einstellungen",
                        "&8→ Ränge → Diplomatie → Homes/Warps",
                        "&8→ Clankasse → Quests → Sonstiges"
                )
                .glow()
                .build(), () -> new ClanLogGUI(plugin, player, clan, nextFilter(filter), 0, adminView).open());

        if (currentPage + 1 < maxPages) {
            setItem(51, new ItemBuilder(Material.ARROW)
                    .name("&eNächste Seite ▶")
                    .lore("&7Seite " + (currentPage + 2) + " / " + maxPages)
                    .build(), () -> new ClanLogGUI(plugin, player, clan, filter, currentPage + 1, adminView).open());
        }

        addCloseButton(53);
    }

    private boolean canViewLogs() {
        if (clan.isLeader(player.getUniqueId())) {
            return true;
        }
        ClanMember member = clan.getMember(player.getUniqueId());
        return member != null && member.hasPermission(Permission.VIEW_LOGS);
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
                icon = "MEMBER_KICK".equals(entry.getAction()) ? Material.BARRIER : Material.PLAYER_HEAD;
                color = "MEMBER_KICK".equals(entry.getAction()) ? "&c" : "&e";
            }
            case SETTINGS -> {
                icon = Material.COMPARATOR;
                color = "&d";
            }
            case RANKS -> {
                icon = Material.EMERALD;
                color = "&a";
            }
            case DIPLOMACY -> {
                icon = Material.GOLDEN_SWORD;
                color = "&e";
            }
            case LOCATIONS -> {
                icon = entry.getAction().startsWith("HOME_") ? Material.RED_BED : Material.ENDER_PEARL;
                color = "&5";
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
            case "CLAN_CREATE" -> "Clan gegründet";
            case "MEMBER_JOIN" -> "Mitglied beigetreten";
            case "MEMBER_LEAVE" -> "Mitglied verlassen";
            case "MEMBER_KICK" -> "Mitglied gekickt";
            case "MEMBER_INVITE" -> "Spieler eingeladen";
            case "INVITE_DENY" -> "Einladung abgelehnt";
            case "APP_SUBMIT" -> "Bewerbung eingegangen";
            case "APP_ACCEPT" -> "Bewerbung angenommen";
            case "APP_DENY" -> "Bewerbung abgelehnt";
            case "LEADER_TRANSFER" -> "Leitung übertragen";
            case "CLAN_RENAME" -> "Clan umbenannt";
            case "SETTING_COLOR" -> "Einstellung: Clan-Farbe";
            case "SETTING_STRIKETHROUGH" -> "Einstellung: Durchgestrichen";
            case "SETTING_GRADIENT" -> "Einstellung: Farbverlauf";
            case "SETTING_GRADIENT_COLOR" -> "Einstellung: Gradient-Farbe";
            case "SETTING_ICON" -> "Einstellung: Clan-Icon";
            case "SETTING_SUFFIX" -> "Einstellung: Clan-Suffix";
            case "SETTING_GLOW" -> "Einstellung: Glow-Effekt";
            case "SETTING_JOIN_TYPE" -> "Einstellung: Beitrittsart";
            case "SETTING_CLAN_PVP" -> "Einstellung: Clan-PvP";
            case "SETTING_ALLY_PVP" -> "Einstellung: Allianz-PvP";
            case "SETTING_INACTIVITY_EXEMPT" -> "Einstellung: Inaktivitäts-Schutz";
            case "RANK_CREATE" -> "Rang erstellt";
            case "RANK_DELETE" -> "Rang gelöscht";
            case "RANK_RENAME" -> "Rang umbenannt";
            case "RANK_PERMISSION" -> "Rang-Recht geändert";
            case "RANK_PRIORITY" -> "Rang-Priorität geändert";
            case "MEMBER_RANK_SET" -> "Mitglied-Rang gesetzt";
            case "MEMBER_PROMOTE" -> "Mitglied befördert";
            case "MEMBER_DEMOTE" -> "Mitglied degradiert";
            case "HOME_SET" -> "Clan-Home gesetzt";
            case "HOME_DELETE" -> "Clan-Home gelöscht";
            case "WARP_SET" -> "Clan-Warp gesetzt";
            case "WARP_DELETE" -> "Clan-Warp gelöscht";
            case "WARP_ALLY_TOGGLE" -> "Warp: Allianz-Freigabe";
            case "ALLY_INVITE" -> "Allianz angefragt";
            case "ALLY_ADD" -> "Allianz geschlossen";
            case "ALLY_DENY" -> "Allianz abgelehnt";
            case "ALLY_REMOVE" -> "Allianz aufgelöst";
            case "BANK_DEPOSIT" -> "Kasse: Eingezahlt";
            case "BANK_WITHDRAW" -> "Kasse: Ausgezahlt";
            case "BANK_TAX" -> "Kasse: Steuern abgebucht";
            case "BANK_ADMIN" -> "Kasse: Admin-Änderung";
            case "QUEST_COMPLETE" -> "Quest abgeschlossen";
            case "CLAN_PING" -> "Clan-Ping gesetzt";
            default -> entry.getAction();
        };

        List<String> lore = new ArrayList<>();
        lore.add("&7Akteur: &f" + entry.getActorName());
        lore.add("&7Kategorie: &e" + entry.getCategory().getDisplayName());
        lore.add("&7Zeit: &8" + DATE_FMT.format(Instant.ofEpochMilli(entry.getTimestamp())));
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

    public static Category nextFilter(Category current) {
        if (current == null) return Category.CHEST;
        return switch (current) {
            case CHEST -> Category.MEMBER;
            case MEMBER -> Category.SETTINGS;
            case SETTINGS -> Category.RANKS;
            case RANKS -> Category.DIPLOMACY;
            case DIPLOMACY -> Category.LOCATIONS;
            case LOCATIONS -> Category.BANK;
            case BANK -> Category.QUEST;
            case QUEST -> Category.OTHER;
            case OTHER -> null;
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
