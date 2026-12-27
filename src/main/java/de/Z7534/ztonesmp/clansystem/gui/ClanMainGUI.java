package de.Z7534.ztonesmp.clansystem.gui;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.managers.MessageManager;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanHome;
import de.Z7534.ztonesmp.clansystem.models.ClanMember;
import de.Z7534.ztonesmp.clansystem.models.Permission;
import de.Z7534.ztonesmp.clansystem.utils.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public class ClanMainGUI extends AbstractGUI {

    private final Clan clan;
    private final ClanMember member;

    public ClanMainGUI(ZtoneSMP plugin, Player player, Clan clan) {
        super(plugin, player, plugin.getMessageManager().getRaw("gui.main"), 54);
        this.clan = clan;
        this.member = clan.getMember(player.getUniqueId());
    }

    @Override
    public void setup() {
        fillFancyBorder();

        int maxMembers = plugin.getConfigManager().getMaxMembers();
        int maxWarps = plugin.getConfigManager().getMaxWarps();

        java.util.List<String> lore = new java.util.ArrayList<>();
        lore.add("&7Suffix: &r" + (clan.getSuffix().isEmpty() ? "&8Keiner" : clan.getColoredSuffix()));
        lore.add("");
        lore.add("&7Clan-Kills: &c&l" + clan.getKills() + " &7Kills");
        lore.add("");
        lore.add("&7Mitglieder: &a" + clan.getMemberCount() + "&8/&a" + maxMembers);
        ClanMember leaderMember = clan.getMember(clan.getLeaderUuid());
        lore.add("&7Anführer: &e★ " + (leaderMember != null ? leaderMember.getName() : "Unbekannt"));

        setItem(4, new ItemBuilder(de.Z7534.ztonesmp.clansystem.utils.ClanIcons.fromName(clan.getIcon()))
                .name("&6&l✧ " + clan.getName() + " &6&l✧")
                .lore(lore)
                .glow()
                .build());

        String rankName = member != null ? member.getDisplayRankName() : "-";
        setItem(13, ownHead("&b&l✧ Dein Profil",
                "&7Name: &f" + player.getName(),
                "&7Rang: &e" + rankName,
                "",
                "&8Seit " + new java.text.SimpleDateFormat("dd.MM.yyyy").format(new java.util.Date(member != null ? member.getJoinedAt() : System.currentTimeMillis())) + " im Clan"
        ));

        if (plugin.getConfigManager().isQuestsEnabled() && plugin.getClanQuestManager() != null) {
            int doneQuests = plugin.getClanQuestManager().getCompletedCountThisWeek(clan.getId());
            int totalQuests = plugin.getClanQuestManager().getQuestsForClan(clan.getId()).size();
            double taxDiscount = plugin.getClanQuestManager().getTaxDiscountPercent(clan.getId());
            setItem(11, new ItemBuilder(Material.WRITABLE_BOOK)
                    .name("&6&l➔ Clan-Quests")
                    .lore(
                            "&7Wöchentliche Aufgaben für",
                            "&7deinen gesamten Clan.",
                            "",
                            "&7Fortschritt: &a" + doneQuests + "&8/&a" + totalQuests + " erledigt",
                            "&7Steuer-Rabatt: &b-" + (int) Math.round(taxDiscount) + "%",
                            "",
                            "&a▶ &7Klicke zum Öffnen"
                    )
                    .glow(doneQuests > 0)
                    .build(), () -> new ClanQuestsGUI(plugin, player, clan).open());
        }

        if (plugin.getConfigManager().isActivityLogEnabled() && plugin.getActivityLogManager() != null) {
            boolean canViewLogs = clan.isLeader(player.getUniqueId())
                    || (member != null && member.hasPermission(Permission.VIEW_LOGS));
            if (canViewLogs) {
                int logCount = plugin.getActivityLogManager().getLogs(clan.getId(), null).size();
                setItem(15, new ItemBuilder(Material.BOOKSHELF)
                        .name("&b&l➔ Aktivitäts-Log")
                        .lore(
                                "&7Zeigt alle Truhen-, Kassen-,",
                                "&7Einstellungs-, Rang- & Mitglieder-Logs.",
                                "",
                                "&7Gespeicherte Einträge: &e" + logCount,
                                "&8Tipp: &e/clan ping &8markiert deine Position",
                                "",
                                "&a▶ &7Klicke zum Öffnen"
                        )
                        .build(), () -> new ClanLogGUI(plugin, player, clan).open());
            } else {
                setItem(15, new ItemBuilder(Material.BOOKSHELF)
                        .name("&b&l➔ Aktivitäts-Log")
                        .lore(
                                "&c✖ Kein Zugriff",
                                "&8(Erfordert Rangrecht 'Aktivitäts-Log einsehen')"
                        )
                        .build());
            }
        }

        setItem(20, new ItemBuilder(Material.PAPER)
                .name("&a&l➔ Mitglieder")
                .lore(
                        "&7Zeigt alle Clan-Mitglieder",
                        "&7und deren Ränge an.",
                        "",
                        "&a▶ &7Klicke zum Öffnen"
                )
                .build(), () -> new ClanMembersGUI(plugin, player, clan).open());

        if (member != null && member.hasPermission(Permission.CHEST_ACCESS)) {
            setItem(22, new ItemBuilder(Material.CHEST)
                    .name("&6&l➔ Clan-Truhe")
                    .lore(
                            "&7Gemeinsames Lager für",
                            "&7alle Clan-Mitglieder.",
                            "",
                            "&a▶ &7Klicke zum Öffnen"
                    )
                    .glow()
                    .build(), () -> {
                if (clan.isInDebt()) {
                    plugin.getMessageManager().send(player, "clan.debt-lock-chest");
                    return;
                }
                new ClanChestGUI(plugin, player, clan).open();
            });
        } else {
            setItem(22, new ItemBuilder(Material.CHEST)
                    .name("&6&l➔ Clan-Truhe")
                    .lore(
                            "&c✖ Kein Zugriff"
                    )
                    .build());
        }

        ClanHome home = clan.getHomes().values().stream().findFirst().orElse(null);
        boolean canSetHome = clan.isLeader(player.getUniqueId())
                || (member != null && member.hasPermission(Permission.SET_HOME));
        boolean canDelHome = clan.isLeader(player.getUniqueId())
                || (member != null && member.hasPermission(Permission.DEL_HOME));

        if (home == null) {
            java.util.List<String> homeLore = new java.util.ArrayList<>();
            homeLore.add("&7Status: &cNicht gesetzt");
            homeLore.add("");
            if (canSetHome) {
                homeLore.add("&7Setze das Clan-Home an");
                homeLore.add("&7deiner aktuellen Position.");
                homeLore.add("");
                homeLore.add("&a▶ &7Klicke zum Setzen");
                setItem(24, new ItemBuilder(Material.RED_BED)
                        .name("&c&l➔ Clan-Home")
                        .lore(homeLore)
                        .build(), () -> {
                    if (clan.isInDebt()) {
                        plugin.getMessageManager().send(player, "clan.debt-lock-homes");
                        return;
                    }
                    player.performCommand("clan sethome");
                    refresh();
                    player.updateInventory();
                });
            } else {
                homeLore.add("&7Dein Clan hat noch kein");
                homeLore.add("&7Clan-Home gesetzt.");
                setItem(24, new ItemBuilder(Material.RED_BED)
                        .name("&c&l➔ Clan-Home")
                        .lore(homeLore)
                        .build());
            }
        } else {
            java.util.List<String> homeLore = new java.util.ArrayList<>();
            homeLore.add("&7Welt: &e" + home.getWorldName());
            homeLore.add("&7Position: &e" + (int) home.getX() + ", " + (int) home.getY() + ", " + (int) home.getZ());
            homeLore.add("");
            if (!canSetHome && !canDelHome) {
                homeLore.add("&a▶ &7Klicke zum Teleportieren");
            } else {
                homeLore.add("&a▶ &7Linksklick: Teleportieren");
                if (canSetHome) {
                    homeLore.add("&e▶ &7Rechtsklick: Position aktualisieren");
                }
                if (canDelHome) {
                    homeLore.add("&c▶ &7Shift + Rechtsklick: Löschen");
                }
            }

            setItem(24, new ItemBuilder(Material.RED_BED)
                    .name("&c&l➔ Clan-Home")
                    .lore(homeLore)
                    .glow()
                    .build(), event -> {
                if (clan.isInDebt()) {
                    plugin.getMessageManager().send(player, "clan.debt-lock-homes");
                    return;
                }

                if (!canSetHome && !canDelHome) {
                    player.closeInventory();
                    player.performCommand("clan home");
                    return;
                }

                if (event.isShiftClick() && event.isRightClick()) {
                    if (!canDelHome) {
                        plugin.getMessageManager().send(player, "general.no-permission");
                        return;
                    }
                    new ConfirmGUI(plugin, player,
                            "Clan-Home wirklich löschen?",
                            () -> {
                                if (clan.isInDebt()) {
                                    plugin.getMessageManager().send(player, "clan.debt-lock-homes");
                                    player.closeInventory();
                                    return;
                                }
                                clan.removeHome(home.getName());
                                plugin.getDatabaseManager().deleteHome(clan.getId(), home.getName());
                                if (plugin.getActivityLogManager() != null) {
                                    plugin.getActivityLogManager().logLocation(clan.getId(), player.getUniqueId(), player.getName(),
                                            "HOME_DELETE", "Clan-Home '" + home.getName() + "' gelöscht");
                                }
                                plugin.getMessageManager().send(player, "home.deleted",
                                        MessageManager.of("name", home.getName()));
                                new ClanMainGUI(plugin, player, clan).open();
                            },
                            () -> new ClanMainGUI(plugin, player, clan).open()
                    ).open();
                } else if (event.isRightClick()) {
                    if (!canSetHome || !player.hasPermission("clansystem.home")) {
                        plugin.getMessageManager().send(player, "general.no-permission");
                        return;
                    }
                    home.setLocation(player.getLocation());
                    plugin.getDatabaseManager().saveHome(home);
                    if (plugin.getActivityLogManager() != null) {
                        org.bukkit.Location loc = player.getLocation();
                        plugin.getActivityLogManager().logLocation(clan.getId(), player.getUniqueId(), player.getName(),
                                "HOME_SET", "Clan-Home '" + home.getName() + "' aktualisiert ("
                                        + (loc.getWorld() != null ? loc.getWorld().getName() : "?") + " "
                                        + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + ")");
                    }
                    plugin.getMessageManager().send(player, "home.position-updated",
                            MessageManager.of("name", home.getName()));
                    refresh();
                    player.updateInventory();
                } else if (event.isLeftClick()) {
                    player.closeInventory();
                    player.performCommand("clan home");
                }
            });
        }

        setItem(30, new ItemBuilder(Material.ENDER_PEARL)
                .name("&5&l➔ Clan-Warps")
                .lore(
                        "&7Verwalte die Clan-Warps.",
                        "&7Aktuell: &e" + clan.getWarpCount() + "&8/&e" + maxWarps,
                        "",
                        "&a▶ &7Klicke zum Öffnen"
                )
                .build(), () -> {
            if (clan.isInDebt()) {
                plugin.getMessageManager().send(player, "clan.debt-lock-warps");
                return;
            }
            new ClanWarpsGUI(plugin, player, clan).open();
        });

        if (plugin.getConfigManager().isClankasseEnabled()) {
            String formattedBalance = plugin.getEconomyManager() != null ? plugin.getEconomyManager().format(clan.getBalance()) : (clan.getBalance() + " $");
            ItemBuilder kasseItem = new ItemBuilder(Material.GOLD_INGOT)
                    .name("&6&l➔ Clankasse")
                    .addLore("&7Guthaben: &e" + formattedBalance);

            if (plugin.getConfigManager().isTaxesEnabled()) {
                double estimatedTax = plugin.getTaxManager() != null
                        ? plugin.getTaxManager().calculateClanTax(clan)
                        : plugin.getConfigManager().calculateTotalTax(clan.getBalance());
                double discount = plugin.getClanQuestManager() != null
                        ? plugin.getClanQuestManager().getTaxDiscountPercent(clan.getId()) : 0.0;
                String formattedTax = plugin.getEconomyManager() != null ? plugin.getEconomyManager().format(estimatedTax) : (estimatedTax + " $");
                String discountTag = discount > 0.0 ? " &8(&b-" + (int) Math.round(discount) + "% Quest-Rabatt&8)" : "";
                boolean inGrace = plugin.getTaxManager() != null && plugin.getTaxManager().isClanInGracePeriod(clan);
                long nextRun = plugin.getTaxManager() != null ? plugin.getTaxManager().getNextTaxRunTimestamp() : 0L;
                String nextRunStr = nextRun > 0 ? new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm").format(new java.util.Date(nextRun)) : "Demnächst";

                if (inGrace) {
                    long remainingDays = plugin.getTaxManager() != null ? plugin.getTaxManager().getRemainingGraceDays(clan) : 0L;
                    kasseItem.addLore(
                            "&7Steuer-Status: &aSchonfrist &8(&eNoch " + remainingDays + " Tage befreit&8)",
                            "&7Voraussichtliche Steuer: &e" + formattedTax + discountTag,
                            "&7Nächster Einzug: &7" + nextRunStr
                    );
                } else {
                    kasseItem.addLore(
                            "&7Nächste Steuer: &c" + formattedTax + discountTag,
                            "&7Fälligkeit: &e" + nextRunStr
                    );
                }
            }

            kasseItem.addLore(
                    "",
                    "&7Guthaben deines Clans.",
                    "&7Verwalte Ein- und Auszahlungen.",
                    "",
                    "&a▶ &7Linksklick: Transaktionen",
                    "&6▶ &7Rechtsklick: Clankasse-Top 10"
            );

            setItem(31, kasseItem.glow().build(),
                    () -> {
                        if (member != null && (clan.isLeader(player.getUniqueId()) || member.hasPermission(Permission.BANK_VIEW_TRANSACTIONS))) {
                            new ClanBankTransactionsGUI(plugin, player, clan).open();
                        }
                    },
                    () -> new ClanTopGUI(plugin, player, ClanTopGUI.Mode.BALANCE).open());
        }

        setItem(32, new ItemBuilder(Material.GOLDEN_SWORD)
                .name("&e&l➔ Allianzen")
                .lore(
                        "&7Verwalte Clan-Allianzen.",
                        "&7Aktuell: &e" + clan.getAllies().size() + " Verbündete",
                        "",
                        "&a▶ &7Klicke zum Öffnen"
                )
                .hideFlags()
                .build(), () -> {
            if (clan.isInDebt()) {
                plugin.getMessageManager().send(player, "clan.debt-lock-allies");
                return;
            }
            new ClanAlliesGUI(plugin, player, clan).open();
        });

        if (member != null && (member.hasPermission(Permission.SETTINGS) || member.hasPermission(Permission.RANK_MANAGE))) {
            setItem(39, new ItemBuilder(Material.COMPARATOR)
                    .name("&7&l➔ Einstellungen")
                    .lore(
                            "&7Clan-Einstellungen",
                            "&7bearbeiten.",
                            "",
                            "&a▶ &7Klicke zum Öffnen"
                    )
                    .build(), () -> {
                if (clan.isInDebt()) {
                    plugin.getMessageManager().send(player, "clan.debt-lock-settings");
                    return;
                }
                new ClanSettingsGUI(plugin, player, clan).open();
            });
        }

        setItem(41, new ItemBuilder(Material.BOOK)
                .name("&b&l➔ Clan-Liste")
                .lore(
                        "&7Zeige alle Clans",
                        "&7des Servers an.",
                        "",
                        "&a▶ &7Klicke zum Öffnen"
                )
                .build(), () -> new ClanListGUI(plugin, player).open());

        if (!clan.isLeader(player.getUniqueId())) {
            long cdSec = plugin.getConfigManager().getLeaveCooldownSeconds();
            String cdLine = cdSec > 0
                    ? "&7Danach gilt eine Abklingzeit von &e" + MessageManager.formatTime(cdSec) + "&7,"
                    : "&7Danach kannst du wieder einem";
            setItem(46, new ItemBuilder(Material.IRON_DOOR)
                    .name("&c&lClan verlassen")
                    .lore(
                            "&7Du verlässt den Clan &e" + clan.getName() + "&7.",
                            cdLine,
                            "&7bevor du einem Clan beitreten",
                            "&7oder einen erstellen kannst.",
                            "",
                            "&cKlicke zum Verlassen"
                    )
                    .build(), () -> new ConfirmGUI(plugin, player,
                    "Clan wirklich verlassen?",
                    () -> {
                        player.closeInventory();
                        player.performCommand("clan leave");
                    },
                    () -> new ClanMainGUI(plugin, player, clan).open()
            ).open());
        }

        de.Z7534.ztonesmp.clansystem.listeners.ChatListener.ChatMode chatMode =
                de.Z7534.ztonesmp.clansystem.listeners.ChatListener.getChatMode(player.getUniqueId());

        Material chatMaterial;
        String chatModeName;
        switch (chatMode) {
            case CLAN -> {
                chatMaterial = Material.GREEN_BANNER;
                chatModeName = "&aClan";
            }
            case ALLY -> {
                chatMaterial = Material.BLUE_BANNER;
                chatModeName = "&bAllianz";
            }
            default -> {
                chatMaterial = Material.WHITE_BANNER;
                chatModeName = "&fGlobal";
            }
        }

        setItem(48, new ItemBuilder(chatMaterial)
                .name("&e&l➔ Chat-Kanal: " + chatModeName)
                .lore(
                        "&7Aktuell schreibst du in den",
                        "&7" + chatModeName + " &7-Chat.",
                        "",
                        "&7Global &8→ &aClan &8→ &bAllianz &8→ &7Global",
                        "",
                        "&a▶ &7Klicke zum Wechseln"
                )
                .build(), () -> {
            de.Z7534.ztonesmp.clansystem.listeners.ChatListener.ChatMode next = switch (chatMode) {
                case GLOBAL -> de.Z7534.ztonesmp.clansystem.listeners.ChatListener.ChatMode.CLAN;
                case CLAN -> de.Z7534.ztonesmp.clansystem.listeners.ChatListener.ChatMode.ALLY;
                case ALLY -> de.Z7534.ztonesmp.clansystem.listeners.ChatListener.ChatMode.GLOBAL;
            };
            de.Z7534.ztonesmp.clansystem.listeners.ChatListener.setChatMode(player, next);

            String nextName = switch (next) {
                case GLOBAL -> "Global";
                case CLAN -> "Clan";
                case ALLY -> "Allianz";
            };
            plugin.getMessageManager().send(player, "chat.mode-switched",
                    de.Z7534.ztonesmp.clansystem.managers.MessageManager.of("mode", nextName));

            refresh();
            player.updateInventory();
        });

        addCloseButton(49);

        if (plugin.getConfigManager().isClankasseEnabled()) {
            setItem(50, new ItemBuilder(Material.NETHER_STAR)
                    .name("&6&l🏆 Clan-Rangliste (Top 10)")
                    .lore(
                            "&7Zeige die Top 10 Clans nach",
                            "&cKills &7oder &6Clankasse &7an.",
                            "",
                            "&a▶ &7Linksklick: Kills-Leaderboard",
                            "&6▶ &7Rechtsklick: Clankasse-Leaderboard"
                    )
                    .glow()
                    .build(),
                    () -> new ClanTopGUI(plugin, player, ClanTopGUI.Mode.KILLS).open(),
                    () -> new ClanTopGUI(plugin, player, ClanTopGUI.Mode.BALANCE).open());
        } else {
            setItem(50, new ItemBuilder(Material.NETHER_STAR)
                    .name("&6&l🏆 Clan-Rangliste (Top 10)")
                    .lore(
                            "&7Zeige die gefährlichsten Clans",
                            "&7nach Kills an.",
                            "",
                            "&a▶ &7Klicke zum Öffnen"
                    )
                    .glow()
                    .build(), () -> new ClanTopGUI(plugin, player, ClanTopGUI.Mode.KILLS).open());
        }

        fillEmpty(Material.BLACK_STAINED_GLASS_PANE);
    }
}
