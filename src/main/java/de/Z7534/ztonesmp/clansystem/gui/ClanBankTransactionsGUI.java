package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.EconomyManager;
import de.Z7534.ztonesmp.clansystem.managers.MessageManager;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanBankTransaction;
import de.Z7534.ztonesmp.clansystem.models.ClanMember;
import de.Z7534.ztonesmp.clansystem.models.Permission;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

public class ClanBankTransactionsGUI extends AbstractGUI {

    private final Clan clan;
    private final ClanMember member;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd.MM.yyyy HH:mm");

    public ClanBankTransactionsGUI(ZtoneSMP plugin, Player player, Clan clan) {
        super(plugin, player, plugin.getMessageManager().getRaw("gui.bank-transactions"), 54);
        this.clan = clan;
        this.member = clan.getMember(player.getUniqueId());
    }

    @Override
    public void setup() {
        fillFancyBorder();

        EconomyManager eco = plugin.getEconomyManager();
        String formattedBalance = eco != null ? eco.format(clan.getBalance()) : (clan.getBalance() + " $");

        ItemBuilder header = new ItemBuilder(Material.GOLD_BLOCK)
                .name("&6&l✦ Clankasse ✦")
                .addLore("&7Aktuelles Guthaben: &e" + formattedBalance);

        if (plugin.getConfigManager().isTaxesEnabled()) {
            double estimatedTax = plugin.getConfigManager().calculateTotalTax(clan.getBalance());
            String formattedTax = eco != null ? eco.format(estimatedTax) : (estimatedTax + " $");
            boolean inGrace = plugin.getTaxManager() != null && plugin.getTaxManager().isClanInGracePeriod(clan);
            long nextRun = plugin.getTaxManager() != null ? plugin.getTaxManager().getNextTaxRunTimestamp() : 0L;
            String nextRunStr = nextRun > 0 ? new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm").format(new java.util.Date(nextRun)) : "Demnächst";

            if (inGrace) {
                long remainingDays = plugin.getTaxManager() != null ? plugin.getTaxManager().getRemainingGraceDays(clan) : 0L;
                header.addLore(
                        "&7Steuer-Status: &aSchonfrist &8(&eNoch " + remainingDays + " Tage befreit&8)",
                        "&7Voraussichtliche Steuer: &e" + formattedTax,
                        "&7Nächster Einzug: &7" + nextRunStr
                );
            } else {
                header.addLore(
                        "&7Nächste Steuer: &c" + formattedTax,
                        "&7Fälligkeit: &e" + nextRunStr
                );
            }
        }

        header.addLore(
                "",
                "&7Hier siehst du die letzten",
                "&7Transaktionen des Clans."
        );
        setItem(4, header.glow().build());

        List<ClanBankTransaction> transactions = plugin.getDatabaseManager().loadBankTransactions(clan.getId(), 21);
        if (transactions.isEmpty()) {
            setItem(22, new ItemBuilder(Material.BARRIER)
                    .name("&cKeine Transaktionen")
                    .lore("&7Es wurden noch keine Ein- oder Auszahlungen getätigt.")
                    .build());
        } else {
            int slot = 10;
            for (ClanBankTransaction tx : transactions) {
                while (slot % 9 == 0 || slot % 9 == 8) {
                    slot++;
                }
                if (slot >= 35) break;

                Material mat;
                String sign;
                String typeName;
                String authorLabel;
                switch (tx.getType()) {
                    case DEPOSIT -> {
                        mat = Material.LIME_DYE;
                        sign = "&a+";
                        typeName = "&aEinzahlung";
                        authorLabel = "&7Spieler: &f" + tx.getPlayerName();
                    }
                    case TAX -> {
                        mat = Material.ORANGE_DYE;
                        sign = "&c-";
                        typeName = "&6Steuern";
                        authorLabel = "&7Grund: &fSteuerabzug";
                    }
                    case ADMIN_GIVE -> {
                        mat = Material.LIGHT_BLUE_DYE;
                        sign = "&a+";
                        typeName = "&bAdmin-Gutschrift";
                        authorLabel = "&7Admin: &f" + tx.getPlayerName();
                    }
                    case ADMIN_TAKE -> {
                        mat = Material.MAGENTA_DYE;
                        sign = "&c-";
                        typeName = "&dAdmin-Abzug";
                        authorLabel = "&7Admin: &f" + tx.getPlayerName();
                    }
                    case ADMIN_SET -> {
                        mat = Material.YELLOW_DYE;
                        sign = "&e=";
                        typeName = "&eAdmin-Set";
                        authorLabel = "&7Admin: &f" + tx.getPlayerName();
                    }
                    default -> {
                        mat = Material.RED_DYE;
                        sign = "&c-";
                        typeName = "&cAuszahlung";
                        authorLabel = "&7Spieler: &f" + tx.getPlayerName();
                    }
                }

                String formattedAmount = eco != null ? eco.format(tx.getAmount()) : (tx.getAmount() + " $");

                setItem(slot, new ItemBuilder(mat)
                        .name(sign + " " + formattedAmount + " &8(" + typeName + "&8)")
                        .lore(
                                authorLabel,
                                "&7Datum: &e" + dateFormat.format(new Date(tx.getTimestamp()))
                        )
                        .build());
                slot++;
            }
        }

        boolean canDeposit = member != null && (clan.isLeader(player.getUniqueId()) || member.hasPermission(Permission.BANK_DEPOSIT));
        boolean canWithdraw = member != null && (clan.isLeader(player.getUniqueId()) || member.hasPermission(Permission.BANK_WITHDRAW));

        // Deposit button
        setItem(47, new ItemBuilder(Material.EMERALD)
                .name("&a&l✦ Geld Einzahlen")
                .lore(
                        "&7Zahle Geld von deinem Konto",
                        "&7in die Clankasse ein.",
                        "",
                        canDeposit ? "&a▶ &7Klicke zum Einzahlen" : "&c✖ Keine Berechtigung"
                )
                .build(), () -> {
            if (!canDeposit) {
                plugin.getMessageManager().send(player, "general.no-permission");
                return;
            }
            if (eco == null || !eco.isAvailable()) {
                plugin.getMessageManager().send(player, "bank.not-available");
                return;
            }

            plugin.getChatInputManager().request(player, "Gib den Betrag ein, den du einzahlen möchtest:", input -> {
                ClanMember currentMember = clan.getMember(player.getUniqueId());
                if (currentMember == null || (!clan.isLeader(player.getUniqueId()) && !currentMember.hasPermission(Permission.BANK_DEPOSIT))) {
                    plugin.getMessageManager().send(player, "general.no-permission");
                    return;
                }
                Double parsed = EconomyManager.parseAmount(input);
                if (parsed == null || parsed <= 0) {
                    plugin.getMessageManager().send(player, "bank.invalid-amount");
                    return;
                }
                double amount = parsed;

                if (!eco.hasBalance(player, amount)) {
                    plugin.getMessageManager().send(player, "bank.insufficient-player-funds");
                    return;
                }

                if (!eco.withdrawPlayer(player, amount)) {
                    plugin.getMessageManager().send(player, "bank.error");
                    return;
                }

                clan.deposit(amount);
                plugin.getDatabaseManager().updateClan(clan);
                ClanBankTransaction tx = new ClanBankTransaction(
                        clan.getId(),
                        player.getUniqueId(),
                        player.getName(),
                        ClanBankTransaction.Type.DEPOSIT,
                        amount,
                        System.currentTimeMillis()
                );
                plugin.getDatabaseManager().logBankTransaction(tx);

                plugin.getMessageManager().send(player, "bank.deposit-success",
                        MessageManager.of("amount", eco.format(amount), "balance", eco.format(clan.getBalance())));
                clan.broadcastMessage(plugin.getMessageManager().get("bank.broadcast-deposit",
                        MessageManager.of("player", player.getName(), "amount", eco.format(amount))));

                new ClanBankTransactionsGUI(plugin, player, clan).open();
            });
        });

        // Back button
        addBackButton(49, () -> new ClanMainGUI(plugin, player, clan).open());

        // Withdraw button
        setItem(51, new ItemBuilder(Material.REDSTONE)
                .name("&c&l✦ Geld Auszahlen")
                .lore(
                        "&7Hebe Geld aus der Clankasse",
                        "&7auf dein Konto ab.",
                        "",
                        canWithdraw ? "&a▶ &7Klicke zum Auszahlen" : "&c✖ Keine Berechtigung"
                )
                .build(), () -> {
            if (!canWithdraw) {
                plugin.getMessageManager().send(player, "general.no-permission");
                return;
            }
            if (eco == null || !eco.isAvailable()) {
                plugin.getMessageManager().send(player, "bank.not-available");
                return;
            }

            plugin.getChatInputManager().request(player, "Gib den Betrag ein, den du auszahlen möchtest:", input -> {
                ClanMember currentMember = clan.getMember(player.getUniqueId());
                if (currentMember == null || (!clan.isLeader(player.getUniqueId()) && !currentMember.hasPermission(Permission.BANK_WITHDRAW))) {
                    plugin.getMessageManager().send(player, "general.no-permission");
                    return;
                }
                Double parsed = EconomyManager.parseAmount(input);
                if (parsed == null || parsed <= 0) {
                    plugin.getMessageManager().send(player, "bank.invalid-amount");
                    return;
                }
                double amount = parsed;

                if (!clan.withdraw(amount)) {
                    plugin.getMessageManager().send(player, "bank.insufficient-clan-funds");
                    return;
                }

                if (!eco.depositPlayer(player, amount)) {
                    clan.deposit(amount);
                    plugin.getMessageManager().send(player, "bank.error");
                    return;
                }

                plugin.getDatabaseManager().updateClan(clan);
                ClanBankTransaction tx = new ClanBankTransaction(
                        clan.getId(),
                        player.getUniqueId(),
                        player.getName(),
                        ClanBankTransaction.Type.WITHDRAW,
                        amount,
                        System.currentTimeMillis()
                );
                plugin.getDatabaseManager().logBankTransaction(tx);

                plugin.getMessageManager().send(player, "bank.withdraw-success",
                        MessageManager.of("amount", eco.format(amount), "balance", eco.format(clan.getBalance())));
                clan.broadcastMessage(plugin.getMessageManager().get("bank.broadcast-withdraw",
                        MessageManager.of("player", player.getName(), "amount", eco.format(amount))));

                new ClanBankTransactionsGUI(plugin, player, clan).open();
            });
        });

        fillEmpty(Material.BLACK_STAINED_GLASS_PANE);
    }
}
