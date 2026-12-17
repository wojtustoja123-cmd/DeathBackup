package pl.backup.deathbackup;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BackupCommand implements CommandExecutor, TabCompleter {

    private final DataManager data;
    private final GuiManager gui;

    public BackupCommand(DataManager data, GuiManager gui) {
        this.data = data;
        this.gui = gui;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(Component.text("Ta komenda jest tylko dla graczy.", NamedTextColor.RED));
            return true;
        }
        if (!p.hasPermission("deathbackup.use")) {
            p.sendMessage(Component.text("Brak uprawnien.", NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) {
            gui.openPlayers(p, 0);
            return true;
        }
        for (DataManager.PlayerEntry e : data.getAllPlayers()) {
            if (e.name().equalsIgnoreCase(args[0])) {
                gui.openDeaths(p, e.uuid(), 0);
                return true;
            }
        }
        p.sendMessage(Component.text("Nie znaleziono backupow gracza " + args[0] + ".", NamedTextColor.RED));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1 && sender.hasPermission("deathbackup.use")) {
            String pre = args[0].toLowerCase(Locale.ROOT);
            for (DataManager.PlayerEntry e : data.getAllPlayers()) {
                if (e.name().toLowerCase(Locale.ROOT).startsWith(pre)) out.add(e.name());
            }
        }
        return out;
    }
}
