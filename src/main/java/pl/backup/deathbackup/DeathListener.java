package pl.backup.deathbackup;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

public class DeathListener implements Listener {

    private final DeathBackupPlugin plugin;
    private final DataManager data;

    public DeathListener(DeathBackupPlugin plugin, DataManager data) {
        this.plugin = plugin;
        this.data = data;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();

        // 41 slotow: 0-35 ekwipunek, 36-39 zbroja (buty..helm), 40 druga reka
        ItemStack[] contents = p.getInventory().getContents();
        ItemStack[] copy = new ItemStack[contents.length];
        boolean any = false;
        for (int i = 0; i < contents.length; i++) {
            if (contents[i] != null && !contents[i].getType().isAir()) {
                copy[i] = contents[i].clone();
                any = true;
            }
        }
        if (!any) return; // pusty ekwipunek - nie ma co zapisywac

        Component msg = e.deathMessage();
        String cause = msg == null ? "Nieznana" : PlainTextComponentSerializer.plainText().serialize(msg);

        DeathRecord r = new DeathRecord("", System.currentTimeMillis(),
                p.getWorld().getName(), p.getLocation().getX(), p.getLocation().getY(), p.getLocation().getZ(),
                cause, p.getLevel(), copy);

        try {
            data.saveDeath(p.getUniqueId(), p.getName(), r);
        } catch (Exception ex) {
            plugin.getLogger().severe("Nie udalo sie zapisac smierci gracza " + p.getName() + ": " + ex.getMessage());
        }
    }
}
