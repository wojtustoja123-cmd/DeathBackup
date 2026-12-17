package pl.backup.deathbackup;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Przechowuje śmierci graczy w plikach plugins/DeathBackup/data/<uuid>.yml */
public class DataManager {

    public record PlayerEntry(UUID uuid, String name, int deaths) {}

    private final DeathBackupPlugin plugin;
    private final File dir;

    public DataManager(DeathBackupPlugin plugin) {
        this.plugin = plugin;
        this.dir = new File(plugin.getDataFolder(), "data");
        if (!dir.exists() && !dir.mkdirs()) {
            plugin.getLogger().warning("Nie udalo sie utworzyc folderu data!");
        }
    }

    private File file(UUID uuid) {
        return new File(dir, uuid + ".yml");
    }

    public synchronized void saveDeath(UUID uuid, String playerName, DeathRecord r) {
        File f = file(uuid);
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
        cfg.set("name", playerName);

        // unikalny klucz
        long keyTime = r.time;
        while (cfg.contains("deaths." + keyTime)) keyTime++;
        String path = "deaths." + keyTime;

        cfg.set(path + ".time", r.time);
        cfg.set(path + ".world", r.world);
        cfg.set(path + ".x", r.x);
        cfg.set(path + ".y", r.y);
        cfg.set(path + ".z", r.z);
        cfg.set(path + ".cause", r.cause);
        cfg.set(path + ".level", r.level);
        cfg.set(path + ".restored", false);
        cfg.set(path + ".items", Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(r.items)));

        // przycinanie najstarszych
        int max = Math.max(1, plugin.getConfig().getInt("max-deaths-per-player", 50));
        ConfigurationSection sec = cfg.getConfigurationSection("deaths");
        if (sec != null && sec.getKeys(false).size() > max) {
            List<String> keys = new ArrayList<>(sec.getKeys(false));
            keys.sort(Comparator.comparingLong(Long::parseLong));
            for (int i = 0; i < keys.size() - max; i++) {
                cfg.set("deaths." + keys.get(i), null);
            }
        }
        write(cfg, f);
    }

    public synchronized List<DeathRecord> getDeaths(UUID uuid) {
        File f = file(uuid);
        List<DeathRecord> list = new ArrayList<>();
        if (!f.exists()) return list;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
        ConfigurationSection sec = cfg.getConfigurationSection("deaths");
        if (sec == null) return list;
        for (String key : sec.getKeys(false)) {
            DeathRecord r = read(sec.getConfigurationSection(key), key);
            if (r != null) list.add(r);
        }
        list.sort((a, b) -> Long.compare(b.time, a.time)); // najnowsze pierwsze
        return list;
    }

    public synchronized DeathRecord getDeath(UUID uuid, String id) {
        File f = file(uuid);
        if (!f.exists()) return null;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
        ConfigurationSection s = cfg.getConfigurationSection("deaths." + id);
        return s == null ? null : read(s, id);
    }

    public synchronized void markRestored(UUID uuid, String id, String by) {
        File f = file(uuid);
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
        cfg.set("deaths." + id + ".restored", true);
        cfg.set("deaths." + id + ".restoredBy", by);
        write(cfg, f);
    }

    public synchronized List<PlayerEntry> getAllPlayers() {
        List<PlayerEntry> out = new ArrayList<>();
        File[] files = dir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files == null) return out;
        for (File f : files) {
            try {
                UUID uuid = UUID.fromString(f.getName().replace(".yml", ""));
                YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
                ConfigurationSection sec = cfg.getConfigurationSection("deaths");
                int count = sec == null ? 0 : sec.getKeys(false).size();
                if (count == 0) continue;
                String name = cfg.getString("name", uuid.toString().substring(0, 8));
                out.add(new PlayerEntry(uuid, name, count));
            } catch (IllegalArgumentException ignored) {
            }
        }
        out.sort(Comparator.comparing(e -> e.name().toLowerCase(Locale.ROOT)));
        return out;
    }

    public synchronized String getName(UUID uuid) {
        File f = file(uuid);
        if (f.exists()) {
            String n = YamlConfiguration.loadConfiguration(f).getString("name");
            if (n != null) return n;
        }
        String n = Bukkit.getOfflinePlayer(uuid).getName();
        return n != null ? n : uuid.toString();
    }

    private DeathRecord read(ConfigurationSection s, String id) {
        if (s == null) return null;
        try {
            String b64 = s.getString("items", "");
            ItemStack[] items = ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(b64));
            DeathRecord r = new DeathRecord(id, s.getLong("time"), s.getString("world", "?"),
                    s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                    s.getString("cause", "Nieznana"), s.getInt("level"), items);
            r.restored = s.getBoolean("restored", false);
            r.restoredBy = s.getString("restoredBy");
            return r;
        } catch (Exception ex) {
            plugin.getLogger().warning("Nie mozna odczytac wpisu " + id + ": " + ex.getMessage());
            return null;
        }
    }

    private void write(YamlConfiguration cfg, File f) {
        try {
            cfg.save(f);
        } catch (IOException e) {
            plugin.getLogger().severe("Blad zapisu " + f.getName() + ": " + e.getMessage());
        }
    }
}
