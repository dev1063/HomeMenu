package com.tuservidor.homegui.listener;

import com.tuservidor.homegui.Main;
import com.tuservidor.homegui.gui.GUIManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Escucha los clicks dentro de los GUIs de HomeGUI.
 * Identifica cada item mediante su PersistentDataContainer
 * para determinar qué acción ejecutar.
 */
public class InventoryListener implements Listener {

    private final Main plugin;

    public InventoryListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getCurrentItem() == null) return;

        ItemMeta meta = event.getCurrentItem().getItemMeta();
        if (meta == null) return;

        String guiType = meta.getPersistentDataContainer()
                .get(plugin.getGUIManager().getGuiTypeKey(), PersistentDataType.STRING);

        // Solo cancelar si el item pertenece a nuestro plugin
        if (guiType == null) return;
        event.setCancelled(true);

        switch (guiType) {
            case GUIManager.GUI_HOMES       -> handleHomesClick(event, player, meta);
            case GUIManager.GUI_CONFIRM_DEL -> handleConfirmDeleteClick(player, meta);
            case GUIManager.ACTION_CANCEL   -> handleCancelClick(player);
            case GUIManager.ACTION_CLOSE    -> handleCloseClick(player);
            case GUIManager.ACTION_REFRESH  -> handleRefreshClick(player);
            // ACTION_BORDER y otros: ignorar silenciosamente
        }
    }

    // ─────────────────────────────────────────────────────────────
    //  Handlers de cada tipo de click
    // ─────────────────────────────────────────────────────────────

    /**
     * Clicks sobre un item de home en el menú principal.
     * - Click izquierdo         → teleportar
     * - Click derecho           → abrir confirmación de eliminación
     * - Shift + cualquier click → iniciar renombrado
     */
    private void handleHomesClick(InventoryClickEvent event, Player player, ItemMeta meta) {
        String homeName = meta.getPersistentDataContainer()
                .get(plugin.getGUIManager().getHomeNameKey(), PersistentDataType.STRING);
        if (homeName == null) return;

        if (event.isShiftClick()) {
            plugin.getGUIManager().startRenaming(player, homeName);
            return;
        }

        if (event.isRightClick()) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 0.8f);
            plugin.getGUIManager().openConfirmDeleteGUI(player, homeName);
            return;
        }

        if (event.isLeftClick()) {
            teleportToHome(player, homeName);
        }
    }

    /**
     * Click sobre el botón CONFIRMAR en el diálogo de eliminación.
     */
    private void handleConfirmDeleteClick(Player player, ItemMeta meta) {
        String homeName = meta.getPersistentDataContainer()
                .get(plugin.getGUIManager().getHomeNameKey(), PersistentDataType.STRING);
        if (homeName == null) return;

        boolean deleted = plugin.getEssentialsHook().deleteHome(player, homeName);
        player.closeInventory();

        if (deleted) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.0f);
            player.sendMessage(Component.text("✔ Home ").color(NamedTextColor.GREEN)
                    .append(Component.text("'" + homeName + "'").color(NamedTextColor.GOLD))
                    .append(Component.text(" eliminado correctamente.").color(NamedTextColor.GREEN)));
            // Reabrir menú actualizado en el siguiente tick
            plugin.getServer().getScheduler().runTask(plugin,
                    () -> plugin.getGUIManager().openHomesGUI(player));
        } else {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            player.sendMessage(Component.text("✘ No se pudo eliminar el home '")
                    .color(NamedTextColor.RED)
                    .append(Component.text(homeName).color(NamedTextColor.WHITE))
                    .append(Component.text("'. Revisa la consola.").color(NamedTextColor.RED)));
        }
    }

    /**
     * Click en CANCELAR del diálogo de confirmación: volver al menú principal.
     */
    private void handleCancelClick(Player player) {
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
        plugin.getServer().getScheduler().runTask(plugin,
                () -> plugin.getGUIManager().openHomesGUI(player));
    }

    /**
     * Click en el botón Cerrar.
     */
    private void handleCloseClick(Player player) {
        player.closeInventory();
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 0.9f);
    }

    /**
     * Click en el botón Refrescar.
     */
    private void handleRefreshClick(Player player) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
        plugin.getServer().getScheduler().runTask(plugin,
                () -> plugin.getGUIManager().openHomesGUI(player));
    }

    // ─────────────────────────────────────────────────────────────
    //  Lógica de teleportación
    // ─────────────────────────────────────────────────────────────

    private void teleportToHome(Player player, String homeName) {
        Location loc = plugin.getEssentialsHook().getHome(player, homeName);
        if (loc == null) {
            player.sendMessage(Component.text("✘ No se pudo obtener la ubicación del home '")
                    .color(NamedTextColor.RED)
                    .append(Component.text(homeName).color(NamedTextColor.WHITE))
                    .append(Component.text("'.").color(NamedTextColor.RED)));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return;
        }

        player.closeInventory();
        player.teleport(loc);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
        player.sendMessage(Component.text("✔ Teleportado a ").color(NamedTextColor.GREEN)
                .append(Component.text("'" + homeName + "'").color(NamedTextColor.GOLD))
                .append(Component.text("!").color(NamedTextColor.GREEN)));
    }
}
