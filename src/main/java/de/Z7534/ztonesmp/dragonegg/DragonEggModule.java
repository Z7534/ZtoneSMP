package de.Z7534.ztonesmp.dragonegg;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.dragonegg.command.DragonEggCommand;
import de.Z7534.ztonesmp.dragonegg.config.DragonEggConfig;
import de.Z7534.ztonesmp.dragonegg.listener.DragonEggListener;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggBypassManager;
import de.Z7534.ztonesmp.dragonegg.manager.DragonEggManager;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;

public class DragonEggModule {

    private final ZtoneSMP plugin;
    private DragonEggConfig config;
    private DragonEggBypassManager bypassManager;
    private DragonEggManager manager;
    private DragonEggListener listener;

    public DragonEggModule(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    public void onEnable() {
        this.config = new DragonEggConfig(plugin);
        this.config.load();

        this.bypassManager = new DragonEggBypassManager();
        for (Player online : Bukkit.getOnlinePlayers()) {
            bypassManager.handleJoin(online);
        }

        this.manager = new DragonEggManager(plugin, config, bypassManager);
        this.manager.start();

        this.listener = new DragonEggListener(plugin, config, manager, bypassManager);
        Bukkit.getPluginManager().registerEvents(listener, plugin);

        PluginCommand cmd = plugin.getCommand("dragonegg");
        if (cmd != null) {
            DragonEggCommand executor = new DragonEggCommand(plugin, config, manager, bypassManager);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        this.manager.scanAllOnlinePlayers();
        plugin.getLogger().info("DragonEgg-Modul wurde aktiviert.");
    }

    public void onDisable() {
        if (manager != null) {
            manager.stop();
        }
        if (bypassManager != null) {
            bypassManager.clear();
        }
        plugin.getLogger().info("DragonEgg-Modul wurde deaktiviert.");
    }

    public void reload() {
        if (config != null) {
            config.load();
        }
        if (manager != null) {
            manager.scanAllOnlinePlayers();
        }
    }

    public DragonEggConfig getConfig() {
        return config;
    }

    public DragonEggManager getManager() {
        return manager;
    }

    public DragonEggBypassManager getBypassManager() {
        return bypassManager;
    }
}
