package pl.backup.deathbackup;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class DeathBackupPlugin extends JavaPlugin {

    private DataManager dataManager;
    private GuiManager guiManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.dataManager = new DataManager(this);
        this.guiManager = new GuiManager(this, dataManager);

        getServer().getPluginManager().registerEvents(new DeathListener(this, dataManager), this);
        getServer().getPluginManager().registerEvents(guiManager, this);

        PluginCommand cmd = getCommand("backup");
        if (cmd != null) {
            BackupCommand executor = new BackupCommand(dataManager, guiManager);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }
        getLogger().info("DeathBackup wlaczony.");
    }
}
