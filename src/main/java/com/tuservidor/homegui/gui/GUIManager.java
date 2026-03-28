package com.tuservidor.homegui.gui;

import com.tuservidor.homegui.Main;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * Gestiona la creación y lógica de todos los GUIs del plugin.
 * <p>
 * GUIs disponibles:
 *   - Homes GUI: muestra todos los homes del jugador.
 *   - Confirm Delete GUI: pide confirmación antes de eliminar un home.
 */
public class GUIManager {

    // Identificadores de tipo de GUI almacenados en PersistentDataContainer
    public static final String GUI_HOMES        = "homes";
    public static final String GUI_CONFIRM_DEL  = "confirm_delete";
    public static final String ACTION_CLOSE     = "close";
    public static final String ACTION_REFRESH   = "refresh";
    public static final String ACTION_BORDER    = "border";
    public static final String ACTION_CANCEL    = "cancel";

    private final Main plugin;
    private final NamespacedKey homeNameKey;
    private final NamespacedKey guiTypeKey;

    // Jugadores en proceso de renombrar un home: UUID → nombre original del home
    private final Map<UUID, String> renamingPlayers = new HashMap<>();

    public GUIManager(Main plugin) {
        this.plugin = plugin;
        this.homeNameKey = new NamespacedKey(plugin, "home_name");
        this.guiTypeKey  = new NamespacedKey(plugin, "gui_type");
    }

    // ─────────────────────────────────────────────────────────────
    //  GUI: Lista de Homes
    // ─────────────────────────────────────────────────────────────

    /**
     * Abre el menú principal de homes para el jugador.
     */
    public void openHomesGUI(Player player) {
        List<String> homes = plugin.getEssentialsHook().getHomes(player);

        int size = calculateSize(homes.size());
        Inventory inv = Bukkit.createInventory(null, size,
                Component.text("» ").color(NamedTextColor.DARK_AQUA)
                        .append(Component.text("Mis Homes").color(NamedTextColor.AQUA)
                                .decorate(TextDecoration.BOLD))
                        .append(Component.text(" «").color(NamedTextColor.DARK_AQUA)));

        fillBorders(inv, size);

        // Añadir items de homes en las celdas interiores
        int[] contentSlots = getContentSlots(size);
        for (int i = 0; i < homes.size() && i < contentSlots.length; i++) {
            inv.setItem(contentSlots[i], buildHomeItem(player, homes.get(i)));
        }

        // Botón Cerrar (centro de la fila inferior)
        inv.setItem(size - 5, buildCloseButton());

        // Botón Refrescar (esquina inferior derecha interior)
        inv.setItem(size - 2, buildRefreshButton());

        // Contador de homes (esquina inferior izquierda interior)
        inv.setItem(size - 8, buildInfoItem(homes.size()));

        player.openInventory(inv);
    }

    // ─────────────────────────────────────────────────────────────
    //  GUI: Confirmación de Eliminación
    // ─────────────────────────────────────────────────────────────

    /**
     * Abre el diálogo de confirmación para eliminar un home.
     */
    public void openConfirmDeleteGUI(Player player, String homeName) {
        Inventory inv = Bukkit.createInventory(null, 27,
                Component.text("¿Eliminar '").color(NamedTextColor.RED)
                        .append(Component.text(homeName).color(NamedTextColor.WHITE)
                                .decorate(TextDecoration.BOLD))
                        .append(Component.text("'?").color(NamedTextColor.RED)));

        // Relleno de cristal gris
        ItemStack gray = buildGlassPane(Material.GRAY_STAINED_GLASS_PANE, " ", ACTION_BORDER);
        for (int i = 0; i < 27; i++) inv.setItem(i, gray);

        // Botón CONFIRMAR — slot 11
        ItemStack confirm = new ItemStack(Material.GREEN_WOOL);
        ItemMeta cMeta = confirm.getItemMeta();
        cMeta.displayName(Component.text("✔ Confirmar eliminación")
                .color(NamedTextColor.GREEN).decorate(TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        cMeta.lore(List.of(
                Component.empty(),
                Component.text("  Haz click para eliminar").color(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("  el home ").color(NamedTextColor.GRAY)
                        .append(Component.text("'" + homeName + "'").color(NamedTextColor.GOLD))
                        .append(Component.text(" permanentemente.").color(NamedTextColor.GRAY))
                        .decoration(TextDecoration.ITALIC, false),
                Component.empty()
        ));
        cMeta.getPersistentDataContainer().set(homeNameKey, PersistentDataType.STRING, homeName);
        cMeta.getPersistentDataContainer().set(guiTypeKey,  PersistentDataType.STRING, GUI_CONFIRM_DEL);
        confirm.setItemMeta(cMeta);
        inv.setItem(11, confirm);

        // Botón CANCELAR — slot 15
        ItemStack cancel = new ItemStack(Material.RED_WOOL);
        ItemMeta xMeta = cancel.getItemMeta();
        xMeta.displayName(Component.text("✘ Cancelar")
                .color(NamedTextColor.RED).decorate(TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        xMeta.lore(List.of(
                Component.empty(),
                Component.text("  Volver al menú de homes.").color(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.empty()
        ));
        xMeta.getPersistentDataContainer().set(guiTypeKey, PersistentDataType.STRING, ACTION_CANCEL);
        cancel.setItemMeta(xMeta);
        inv.setItem(15, cancel);

        player.openInventory(inv);
    }

    // ─────────────────────────────────────────────────────────────
    //  Lógica de Renombrar
    // ─────────────────────────────────────────────────────────────

    /**
     * Inicia el proceso de renombrar un home: cierra el GUI y espera input en chat.
     */
    public void startRenaming(Player player, String homeName) {
        renamingPlayers.put(player.getUniqueId(), homeName);
        player.closeInventory();
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
        player.sendMessage(Component.text("─────────────────────────────────").color(NamedTextColor.DARK_AQUA));
        player.sendMessage(Component.text(" ✏ Renombrar home").color(NamedTextColor.AQUA)
                .decorate(TextDecoration.BOLD));
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text(" Home actual: ").color(NamedTextColor.GRAY)
                .append(Component.text(homeName).color(NamedTextColor.GOLD)
                        .decorate(TextDecoration.BOLD)));
        player.sendMessage(Component.text(" Escribe el nuevo nombre en el chat.").color(NamedTextColor.WHITE));
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text(" Reglas: ").color(NamedTextColor.YELLOW)
                .append(Component.text("máx. 16 chars, sin espacios,").color(NamedTextColor.GRAY)));
        player.sendMessage(Component.text("         ").color(NamedTextColor.YELLOW)
                .append(Component.text("solo letras/números/guiones.").color(NamedTextColor.GRAY)));
        player.sendMessage(Component.text(" Escribe ").color(NamedTextColor.GRAY)
                .append(Component.text("cancel").color(NamedTextColor.RED).decorate(TextDecoration.BOLD))
                .append(Component.text(" para cancelar.").color(NamedTextColor.GRAY)));
        player.sendMessage(Component.text("─────────────────────────────────").color(NamedTextColor.DARK_AQUA));
    }

    // ─────────────────────────────────────────────────────────────
    //  Builders de Items
    // ─────────────────────────────────────────────────────────────

    private ItemStack buildHomeItem(Player player, String homeName) {
        Location loc = plugin.getEssentialsHook().getHome(player, homeName);

        ItemStack item = new ItemStack(Material.RED_BED);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(Component.text("⌂  " + homeName)
                .color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));

        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty());

        if (loc != null) {
            String worldName = loc.getWorld() != null ? loc.getWorld().getName() : "Desconocido";
            lore.add(Component.text("  📍 Ubicación").color(NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text("     Mundo: ").color(NamedTextColor.GRAY)
                    .append(Component.text(worldName).color(NamedTextColor.WHITE))
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text(String.format("     X: %.1f  Y: %.1f  Z: %.1f",
                            loc.getX(), loc.getY(), loc.getZ()))
                    .color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        } else {
            lore.add(Component.text("  Ubicación no disponible").color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false));
        }

        lore.add(Component.empty());
        lore.add(Component.text("  ⚡ Acciones").color(NamedTextColor.YELLOW)
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text("  ▶ ").color(NamedTextColor.GREEN)
                .append(Component.text("Click Izquierdo").color(NamedTextColor.GREEN).decorate(TextDecoration.BOLD))
                .append(Component.text("  →  Teleportar").color(NamedTextColor.WHITE))
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text("  ▶ ").color(NamedTextColor.RED)
                .append(Component.text("Click Derecho").color(NamedTextColor.RED).decorate(TextDecoration.BOLD))
                .append(Component.text("    →  Eliminar").color(NamedTextColor.WHITE))
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text("  ▶ ").color(NamedTextColor.AQUA)
                .append(Component.text("Shift + Click").color(NamedTextColor.AQUA).decorate(TextDecoration.BOLD))
                .append(Component.text("   →  Renombrar").color(NamedTextColor.WHITE))
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.empty());

        meta.lore(lore);
        meta.getPersistentDataContainer().set(homeNameKey, PersistentDataType.STRING, homeName);
        meta.getPersistentDataContainer().set(guiTypeKey,  PersistentDataType.STRING, GUI_HOMES);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildCloseButton() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("✖  Cerrar menú")
                .color(NamedTextColor.RED).decorate(TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("  Click para cerrar.").color(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false)
        ));
        meta.getPersistentDataContainer().set(guiTypeKey, PersistentDataType.STRING, ACTION_CLOSE);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildRefreshButton() {
        ItemStack item = new ItemStack(Material.CLOCK);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("↻  Actualizar")
                .color(NamedTextColor.AQUA).decorate(TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("  Click para recargar la lista.").color(NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false)
        ));
        meta.getPersistentDataContainer().set(guiTypeKey, PersistentDataType.STRING, ACTION_REFRESH);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildInfoItem(int totalHomes) {
        ItemStack item = new ItemStack(Material.BOOK);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("ℹ  Información")
                .color(NamedTextColor.WHITE).decorate(TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("  Homes totales: ").color(NamedTextColor.GRAY)
                        .append(Component.text(String.valueOf(totalHomes)).color(NamedTextColor.GOLD)
                                .decorate(TextDecoration.BOLD))
                        .decoration(TextDecoration.ITALIC, false)
        ));
        meta.getPersistentDataContainer().set(guiTypeKey, PersistentDataType.STRING, ACTION_BORDER);
        item.setItemMeta(meta);
        return item;
    }

    // ─────────────────────────────────────────────────────────────
    //  Utilidades de GUI
    // ─────────────────────────────────────────────────────────────

    /**
     * Rellena el borde de un inventario con cristales de color.
     */
    private void fillBorders(Inventory inv, int size) {
        ItemStack pane = buildGlassPane(Material.CYAN_STAINED_GLASS_PANE, " ", ACTION_BORDER);
        int rows = size / 9;
        // Fila superior e inferior
        for (int i = 0; i < 9; i++)          inv.setItem(i, pane);
        for (int i = size - 9; i < size; i++) inv.setItem(i, pane);
        // Columnas laterales
        for (int row = 1; row < rows - 1; row++) {
            inv.setItem(row * 9,     pane);
            inv.setItem(row * 9 + 8, pane);
        }
    }

    private ItemStack buildGlassPane(Material material, String name, String guiType) {
        ItemStack pane = new ItemStack(material);
        ItemMeta meta = pane.getItemMeta();
        meta.displayName(Component.text(name).decoration(TextDecoration.ITALIC, false));
        meta.getPersistentDataContainer().set(guiTypeKey, PersistentDataType.STRING, guiType);
        pane.setItemMeta(meta);
        return pane;
    }

    /**
     * Calcula el tamaño del inventario (múltiplo de 9, mínimo 27) según la cantidad de homes.
     * Cada fila interior tiene 7 celdas de contenido (sin contar bordes).
     */
    private int calculateSize(int homesCount) {
        if (homesCount <= 7)  return 27; // 1 fila interior
        if (homesCount <= 14) return 36; // 2 filas interiores
        if (homesCount <= 21) return 45; // 3 filas interiores
        return 54;                        // 4 filas interiores (máx)
    }

    /**
     * Devuelve los slots interiores del inventario (sin bordes).
     */
    private int[] getContentSlots(int size) {
        List<Integer> slots = new ArrayList<>();
        int rows = size / 9;
        for (int row = 1; row < rows - 1; row++) {
            for (int col = 1; col <= 7; col++) {
                slots.add(row * 9 + col);
            }
        }
        return slots.stream().mapToInt(Integer::intValue).toArray();
    }

    // ─────────────────────────────────────────────────────────────
    //  Getters públicos
    // ─────────────────────────────────────────────────────────────

    public NamespacedKey getHomeNameKey() { return homeNameKey; }
    public NamespacedKey getGuiTypeKey()  { return guiTypeKey;  }
    public Map<UUID, String> getRenamingPlayers() { return renamingPlayers; }
}
