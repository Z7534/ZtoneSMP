package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.ClanQuestManager;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ClanQuestsGUI extends AbstractGUI {

    private static final int[] QUEST_SLOTS = {11, 13, 15};

    private final Clan clan;

    public ClanQuestsGUI(ZtoneSMP plugin, Player player, Clan clan) {
        super(plugin, player, "&6&lClan-Quests &8(" + clan.getName() + ")", 27);
        this.clan = clan;
    }

    @Override
    public void setup() {
        fillFancyBorder();

        ClanQuestManager qm = plugin.getClanQuestManager();
        if (qm == null || !plugin.getConfigManager().isQuestsEnabled()) {
            setItem(13, new ItemBuilder(Material.BARRIER)
                    .name("&c&lClan-Quests deaktiviert")
                    .lore("&7Wöchentliche Clan-Quests sind", "&7aktuell nicht aktiviert.")
                    .build());
            addBackButton(18, () -> new ClanMainGUI(plugin, player, clan).open());
            addCloseButton(22);
            fillEmpty(Material.BLACK_STAINED_GLASS_PANE);
            return;
        }

        List<ClanQuestProgress> quests = qm.getQuestsForClan(clan.getId());
        int completedCount = qm.getCompletedCountThisWeek(clan.getId());
        double discount = qm.getTaxDiscountPercent(clan.getId());
        String remaining = ClanQuestManager.formatRemainingWeekTime();

        double rewardMoney = plugin.getConfigManager().getQuestRewardMoney();
        String moneyFormatted = plugin.getEconomyManager() != null
                ? plugin.getEconomyManager().format(rewardMoney)
                : String.format(Locale.GERMANY, "%,.0f $", rewardMoney);

        setItem(4, new ItemBuilder(Material.NETHER_STAR)
                .name("&6&l✧ Wöchentliche Clan-Quests ✧")
                .lore(
                        "&7Woche: &e" + ClanQuestManager.computeCurrentWeekKey(),
                        "&7Reset in: &b" + remaining,
                        "",
                        "&7Abgeschlossen: &a" + completedCount + "&8/&a" + quests.size(),
                        "&7Aktiver Steuer-Rabatt: &b-" + (int) Math.round(discount) + "%",
                        "",
                        "&8Alle Clan-Mitglieder zählen gemeinsam!"
                )
                .glow()
                .build());

        for (int i = 0; i < Math.min(QUEST_SLOTS.length, quests.size()); i++) {
            ClanQuestProgress q = quests.get(i);
            long progress = q.getProgress();
            long target = q.getTarget();
            boolean done = q.isCompleted();
            int percent = (int) Math.min(100L, Math.round((progress * 100.0) / target));
            String bar = ItemBuilder.progressBar(progress, target, 20, done ? "&a" : "&e", "&8");

            List<String> lore = new ArrayList<>();
            lore.add("&7" + q.getType().getDescription());
            lore.add("");
            lore.add(bar + " &f" + percent + "%");
            lore.add("&7Fortschritt: " + (done ? "&a" : "&e") + progress + " &8/ &7" + target);
            lore.add("");
            lore.add("&6Belohnungen:");
            if (rewardMoney > 0 && plugin.getConfigManager().isClankasseEnabled()) {
                lore.add(" &8• &a+" + moneyFormatted + " Clankasse");
            }
            double perQuestDiscount = plugin.getConfigManager().getQuestTaxDiscountPerQuest();
            if (perQuestDiscount > 0) {
                lore.add(" &8• &b-" + (int) Math.round(perQuestDiscount) + "% Clan-Steuern (nächster Einzug)");
            }
            lore.add("");
            lore.add(done ? "&a✔ Abgeschlossen!" : "&e⏳ In Bearbeitung");

            setItem(QUEST_SLOTS[i], new ItemBuilder(done ? Material.LIME_DYE : q.getType().getIcon())
                    .name((done ? "&a&l✔ " : "&e&l➤ ") + q.getType().getDisplayName())
                    .lore(lore)
                    .hideFlags()
                    .glow(done)
                    .build());
        }

        addBackButton(18, () -> new ClanMainGUI(plugin, player, clan).open());
        addCloseButton(22);
        fillEmpty(Material.BLACK_STAINED_GLASS_PANE);
    }
}
