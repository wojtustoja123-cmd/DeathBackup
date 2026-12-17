package pl.backup.deathbackup;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class GuiManager implements Listener {

    private static final int PER_PAGE = 45;
    private static final int PREV = 45, MID = 49, NEXT = 53;
    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZoneId.systemDefault());

    private final DeathBackupPlugin plugin;
    private final DataManager data;

    public GuiManager(DeathBackupPlugin plugin, DataManager data) {
        this.plugin = plugin;
        this.data = data;
    }

    // ------------------------------------------------------------ holders

    static abstract class BackupHolder implements InventoryHolder {
        Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    static class PlayersHolder extends BackupHolder {
        int page;
        final Map<Integer, UUID> slots = new HashMap<>();
    }

    static class DeathsHolder extends BackupHolder {
        UUID target;
        int page;
        final Map<Integer, String> slots = new HashMap<>();
    }

    static class ItemsHolder extends BackupHolder {
        UUID target;
        String id;
    }

    // ------------------------------------------------------------ helpers

    private static Component txt(String s, NamedTextColor c) {
        return Component.text(s, c).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack item(Material m, Component name, List<Component> lore) {
        ItemStack s = new ItemStack(m);
        ItemMeta meta = s.getItemMeta();
        meta.displayName(name);
        if (lore != null) meta.lore(lore);
        s.setItemMeta(meta);
        return s;
    }

    private static ItemStack filler() {
        ItemStack s = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = s.getItemMeta();
        meta.setHideTooltip(true);
        s.setItemMeta(meta);
        return s;
    }

    private static void fillBottom(Inventory inv, int from) {
        for (int i = from; i < inv.getSize(); i++) inv.setItem(i, filler());
    }

    private static boolean isAir(ItemStack s) {
        return s == null || s.getType().isAir();
    }

    private void later(Runnable r) {
        Bukkit.getScheduler().runTask(plugin, r);
    }

    // ------------------------------------------------------------ menu 1: glowki graczy

    public void openPlayers(Player viewer, int page) {
        List<DataManager.PlayerEntry> all = data.getAllPlayers();
        int pages = Math.max(1, (int) Math.ceil(all.size() / (double) PER_PAGE));
        page = Math.max(0, Math.min(page, pages - 1));

        PlayersHolder h = new PlayersHolder();
        h.page = page;
        Inventory inv = Bukkit.createInventory(h, 54,
                Component.text("Backup - gracze (" + (page + 1) + "/" + pages + ")"));
        h.inventory = inv;

        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= all.size()) break;
            DataManager.PlayerEntry e = all.get(idx);

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(e.uuid()));
            meta.displayName(txt(e.name(), NamedTextColor.YELLOW));
            meta.lore(List.of(
                    txt("Zapisane smierci: " + e.deaths(), NamedTextColor.GRAY),
                    Component.empty(),
                    txt("Kliknij, aby zobaczyc smierci", NamedTextColor.GREEN)));
            head.setItemMeta(meta);

            inv.setItem(i, head);
            h.slots.put(i, e.uuid());
        }

        fillBottom(inv, 45);
        if (page > 0) inv.setItem(PREV, item(Material.ARROW, txt("<< Poprzednia strona", NamedTextColor.YELLOW), null));
        if (page < pages - 1) inv.setItem(NEXT, item(Material.ARROW, txt("Nastepna strona >>", NamedTextColor.YELLOW), null));
        inv.setItem(MID, item(Material.BARRIER, txt("Zamknij", NamedTextColor.RED), null));

        viewer.openInventory(inv);
    }

    // ------------------------------------------------------------ menu 2: smierci gracza

    public void openDeaths(Player viewer, UUID target, int page) {
        List<DeathRecord> list = data.getDeaths(target);
        String name = data.getName(target);
        int pages = Math.max(1, (int) Math.ceil(list.size() / (double) PER_PAGE));
        page = Math.max(0, Math.min(page, pages - 1));

        DeathsHolder h = new DeathsHolder();
        h.target = target;
        h.page = page;
        Inventory inv = Bukkit.createInventory(h, 54,
                Component.text("Smierci: " + name + " (" + (page + 1) + "/" + pages + ")"));
        h.inventory = inv;

        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= list.size()) break;
            DeathRecord r = list.get(idx);
            int number = list.size() - idx;

            List<Component> lore = new ArrayList<>();
            lore.add(txt("Data: " + FMT.format(Instant.ofEpochMilli(r.time)), NamedTextColor.GRAY));
            lore.add(txt("Przyczyna: " + r.cause, NamedTextColor.GRAY));
            lore.add(txt(String.format(Locale.US, "Miejsce: %s  %.0f, %.0f, %.0f", r.world, r.x, r.y, r.z), NamedTextColor.GRAY));
            lore.add(txt("Przedmiotow: " + r.countItems(), NamedTextColor.GRAY));
            lore.add(txt("Poziom XP: " + r.level, NamedTextColor.GRAY));
            if (r.restored) {
                lore.add(txt("Juz przywrocono" + (r.restoredBy != null ? " (" + r.restoredBy + ")" : ""), NamedTextColor.GOLD));
            }
            lore.add(Component.empty());
            lore.add(txt("Kliknij, aby zobaczyc itemy", NamedTextColor.GREEN));

            Material mat = r.restored ? Material.WITHER_SKELETON_SKULL : Material.SKELETON_SKULL;
            inv.setItem(i, item(mat, txt("Smierc #" + number, NamedTextColor.RED), lore));
            h.slots.put(i, r.id);
        }

        fillBottom(inv, 45);
        if (page > 0) inv.setItem(PREV, item(Material.ARROW, txt("<< Poprzednia strona", NamedTextColor.YELLOW), null));
        if (page < pages - 1) inv.setItem(NEXT, item(Material.ARROW, txt("Nastepna strona >>", NamedTextColor.YELLOW), null));
        inv.setItem(MID, item(Material.OAK_DOOR, txt("Wroc do listy graczy", NamedTextColor.YELLOW), null));

        viewer.openInventory(inv);
    }

    // ------------------------------------------------------------ menu 3: itemy z danej smierci

    public void openItems(Player viewer, UUID target, String id) {
        DeathRecord r = data.getDeath(target, id);
        if (r == null) {
            viewer.sendMessage(txt("Nie znaleziono tego wpisu.", NamedTextColor.RED));
            return;
        }
        String name = data.getName(target);

        ItemsHolder h = new ItemsHolder();
        h.target = target;
        h.id = id;
        Inventory inv = Bukkit.createInventory(h, 54,
                Component.text("Itemy: " + name + " | " + FMT.format(Instant.ofEpochMilli(r.time))));
        h.inventory = inv;

        ItemStack[] it = r.items;
        // glowny ekwipunek jak w grze: indeksy 9-35 -> gorne 3 rzedy, hotbar 0-8 -> 4. rzad
        for (int idx = 0; idx < Math.min(36, it.length); idx++) {
            if (isAir(it[idx])) continue;
            int slot = idx < 9 ? 27 + idx : idx - 9;
            inv.setItem(slot, it[idx].clone());
        }
        // zbroja: 39 helm, 38 napiersnik, 37 spodnie, 36 buty -> sloty 36..39
        if (it.length > 39) setIfPresent(inv, 36, it[39]);
        if (it.length > 38) setIfPresent(inv, 37, it[38]);
        if (it.length > 37) setIfPresent(inv, 38, it[37]);
        if (it.length > 36) setIfPresent(inv, 39, it[36]);
        // druga reka
        if (it.length > 40) setIfPresent(inv, 40, it[40]);

        for (int i = 41; i < 45; i++) inv.setItem(i, filler());
        fillBottom(inv, 45);

        inv.setItem(PREV, item(Material.ARROW, txt("<< Wroc do smierci", NamedTextColor.YELLOW), null));

        Player online = Bukkit.getPlayer(target);
        List<Component> lore = new ArrayList<>();
        lore.add(txt("Przedmiotow: " + r.countItems(), NamedTextColor.GRAY));
        lore.add(txt("Przyczyna: " + r.cause, NamedTextColor.GRAY));
        lore.add(Component.empty());
        if (online == null) {
            lore.add(txt("Gracz jest OFFLINE - nie mozna przywrocic", NamedTextColor.RED));
        } else if (r.restored) {
            lore.add(txt("Juz przywrocono" + (r.restoredBy != null ? " (" + r.restoredBy + ")" : ""), NamedTextColor.GOLD));
            lore.add(txt("SHIFT + klik, aby przywrocic ponownie", NamedTextColor.YELLOW));
        } else {
            lore.add(txt("Kliknij, aby oddac itemy graczowi " + name, NamedTextColor.GREEN));
        }
        inv.setItem(MID, item(online == null ? Material.RED_CONCRETE : Material.LIME_CONCRETE,
                txt("PRZYWROC ITEMY", online == null ? NamedTextColor.RED : NamedTextColor.GREEN), lore));

        viewer.openInventory(inv);
    }

    private static void setIfPresent(Inventory inv, int slot, ItemStack s) {
        if (!isAir(s)) inv.setItem(slot, s.clone());
    }

    // ------------------------------------------------------------ przywracanie

    private void restore(Player target, DeathRecord r) {
        PlayerInventory inv = target.getInventory();
        ItemStack[] it = r.items;

        for (int i = 0; i < it.length; i++) {
            if (isAir(it[i])) continue;
            ItemStack s = it[i].clone();
            boolean placed = false;

            switch (i) {
                case 36 -> { if (isAir(inv.getBoots())) { inv.setBoots(s); placed = true; } }
                case 37 -> { if (isAir(inv.getLeggings())) { inv.setLeggings(s); placed = true; } }
                case 38 -> { if (isAir(inv.getChestplate())) { inv.setChestplate(s); placed = true; } }
                case 39 -> { if (isAir(inv.getHelmet())) { inv.setHelmet(s); placed = true; } }
                case 40 -> { if (isAir(inv.getItemInOffHand())) { inv.setItemInOffHand(s); placed = true; } }
                default -> {
                    if (i < 36 && isAir(inv.getItem(i))) { inv.setItem(i, s); placed = true; }
                }
            }
            if (!placed) {
                Map<Integer, ItemStack> left = inv.addItem(s);
                for (ItemStack rest : left.values()) {
                    target.getWorld().dropItemNaturally(target.getLocation(), rest);
                }
            }
        }
    }

    private void handleRestore(Player admin, ItemsHolder h, boolean shift) {
        DeathRecord r = data.getDeath(h.target, h.id);
        if (r == null) {
            admin.sendMessage(txt("Nie znaleziono tego wpisu.", NamedTextColor.RED));
            return;
        }
        Player target = Bukkit.getPlayer(h.target);
        if (target == null) {
            admin.sendMessage(txt("Gracz jest offline - przywrocenie mozliwe tylko, gdy jest online.", NamedTextColor.RED));
            return;
        }
        if (r.restored && !shift) {
            admin.sendMessage(txt("Te itemy zostaly juz przywrocone. Kliknij z SHIFT, aby zrobic to ponownie.", NamedTextColor.GOLD));
            return;
        }

        restore(target, r);
        data.markRestored(h.target, h.id, admin.getName());

        admin.sendMessage(txt("Przywrocono " + r.countItems() + " przedmiotow graczowi " + target.getName() + ".", NamedTextColor.GREEN));
        if (!admin.equals(target)) {
            target.sendMessage(txt("Twoje itemy z ostatniej smierci zostaly Ci przywrocone przez " + admin.getName() + ".", NamedTextColor.GREEN));
        }
        openItems(admin, h.target, h.id);
    }

    // ------------------------------------------------------------ eventy

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof BackupHolder) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof BackupHolder holder)) return;
        e.setCancelled(true);

        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;

        if (!p.hasPermission("deathbackup.use")) {
            p.closeInventory();
            return;
        }

        int slot = e.getSlot();

        if (holder instanceof PlayersHolder h) {
            UUID uuid = h.slots.get(slot);
            if (uuid != null) {
                later(() -> openDeaths(p, uuid, 0));
            } else if (slot == PREV && h.page > 0) {
                later(() -> openPlayers(p, h.page - 1));
            } else if (slot == NEXT && e.getCurrentItem() != null && e.getCurrentItem().getType() == Material.ARROW) {
                later(() -> openPlayers(p, h.page + 1));
            } else if (slot == MID) {
                later(p::closeInventory);
            }
        } else if (holder instanceof DeathsHolder h) {
            String id = h.slots.get(slot);
            if (id != null) {
                later(() -> openItems(p, h.target, id));
            } else if (slot == PREV && h.page > 0) {
                later(() -> openDeaths(p, h.target, h.page - 1));
            } else if (slot == NEXT && e.getCurrentItem() != null && e.getCurrentItem().getType() == Material.ARROW) {
                later(() -> openDeaths(p, h.target, h.page + 1));
            } else if (slot == MID) {
                later(() -> openPlayers(p, 0));
            }
        } else if (holder instanceof ItemsHolder h) {
            if (slot == PREV) {
                later(() -> openDeaths(p, h.target, 0));
            } else if (slot == MID) {
                boolean shift = e.isShiftClick();
                later(() -> handleRestore(p, h, shift));
            }
        }
    }
}
