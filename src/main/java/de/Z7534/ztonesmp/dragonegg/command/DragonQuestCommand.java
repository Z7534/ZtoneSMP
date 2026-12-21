package de.Z7534.ztonesmp.dragonegg.command;

import de.Z7534.ztonesmp.dragonegg.config.DragonEggConfig;
import de.Z7534.ztonesmp.dragonegg.gui.DragonEggQuestGui;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggManager;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggQuestManager;
import de.Z7534.ztonesmp.util.Text;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class DragonQuestCommand implements CommandExecutor, TabCompleter {

    private final DragonEggConfig config;
    private final DragonEggManager eggManager;
    private final DragonEggQuestManager questManager;

    public DragonQuestCommand(DragonEggConfig config, DragonEggManager eggManager, DragonEggQuestManager questManager) {
        this.config = config;
        this.eggManager = eggManager;
        this.questManager = questManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Text.line(config.getPrefix() + " <red>Dieser Befehl ist nur für Spieler!</red>"));
            return true;
        }
        if (!config.isQuestEnabled()) {
            player.sendMessage(Text.line(config.getPrefix() + " <red>Die DragonEgg-Quests sind derzeit deaktiviert.</red>"));
            return true;
        }
        if (!eggManager.checkHoldsEgg(player)) {
            player.sendMessage(config.getMessage("quest-no-egg"));
            return true;
        }
        DragonEggQuestGui.openQuestGui(player, config, questManager);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return List.of();
    }
}
