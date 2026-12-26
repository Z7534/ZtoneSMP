package de.Z7534.ztonesmp.itemstacker;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.itemstacker.command.ItemStackerCommand;
import de.Z7534.ztonesmp.itemstacker.config.ItemStackerConfig;
import de.Z7534.ztonesmp.itemstacker.listener.ItemStackerListener;
import de.Z7534.ztonesmp.itemstacker.manager.ItemStackerManager;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;

public class ItemStackerModule {

    private final ZtoneSMP plugin;
    private ItemStackerConfig config;
    private ItemStackerManager manager;

    public ItemStackerModule(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    public void onEnable() {
        this.config = new ItemStackerConfig(plugin);
        this.config.load();

        this.manager = new ItemStackerManager(plugin, config);
        this.manager.start();

        Bukkit.getPluginManager().registerEvents(new ItemStackerListener(manager, config), plugin);

        PluginCommand cmd = plugin.getCommand("itemstacker");
        if (cmd != null) {
            ItemStackerCommand executor = new ItemStackerCommand(manager, config);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        plugin.getLogger().info("ItemStacker-Modul wurde aktiviert.");
    }

    public void onDisable() {
        if (manager != null) {
            manager.stop();
        }
        plugin.getLogger().info("ItemStacker-Modul wurde deaktiviert.");
    }

    public void reload() {
        if (config != null) {
            config.load();
        }
        if (manager != null) {
            manager.start();
            manager.refreshAllDisplaysAsync();
        }
    }

    public ItemStackerConfig getConfig() {
        return config;
    }

    public ItemStackerManager getManager() {
        return manager;
    }
}
