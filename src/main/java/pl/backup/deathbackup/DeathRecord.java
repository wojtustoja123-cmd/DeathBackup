package pl.backup.deathbackup;

import org.bukkit.inventory.ItemStack;

public class DeathRecord {

    public final String id;
    public final long time;
    public final String world;
    public final double x, y, z;
    public final String cause;
    public final int level;
    public final ItemStack[] items;
    public boolean restored;
    public String restoredBy;

    public DeathRecord(String id, long time, String world, double x, double y, double z,
                       String cause, int level, ItemStack[] items) {
        this.id = id;
        this.time = time;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.cause = cause;
        this.level = level;
        this.items = items;
    }

    public int countItems() {
        int c = 0;
        for (ItemStack i : items) {
            if (i != null && !i.getType().isAir()) c++;
        }
        return c;
    }
}
