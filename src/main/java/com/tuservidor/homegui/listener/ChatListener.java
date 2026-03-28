package com.tuservidor.homegui.listener;

import com.tuservidor.homegui.Main;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Map;
import java.util.UUID;

/**
 * Captura los mensajes de chat de jugadores que están en proceso de renombrar un home.
 * Utiliza AsyncChatEvent (API moderna de Paper) para no bloquear el hilo principal.
 *
 * La teleportación de vuelta al GUI se realiza en el hilo principal mediante
 * runTask(), ya que Bukkit/Paper requiere operaciones de inventario en el main thread.
 */
public class ChatListener implements Listener {

    private static final int MAX_HOME_NAME_LENGTH = 16;
    private static final String VALID_NAME_REGEX  = "[a-zA-Z0-9_\\-]+";

    private final Main plugin;

    public ChatListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        Map<UUID, String> renamingPlayers = plugin.getGUIManager().getRenamingPlayers();
        if (!renamingPlayers.containsKey(uuid)) return;

        // Cancelar el evento de chat: no queremos que el mensaje sea visible
        event.setCancelled(true);

        String input    = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        String oldName  = renamingPlayers.remove(uuid);

        // ── Cancelación ──────────────────────────────────────────
        if (input.equalsIgnoreCase("cancel")) {
            player.sendMessage(Component.text("✘ Renombrado cancelado.").color(NamedTextColor.YELLOW));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            reopenGUI(player);
            return;
        }

        // ── Validaciones ─────────────────────────────────────────

        if (input.isEmpty()) {
            sendError(player, "El nombre no puede estar vacío.");
            return;
        }

        if (input.length() > MAX_HOME_NAME_LENGTH) {
            sendError(player, "El nombre no puede tener más de " + MAX_HOME_NAME_LENGTH + " caracteres (tienes " + input.length() + ").");
            return;
        }

        if (input.contains(" ")) {
            sendError(player, "El nombre no puede contener espacios.");
            return;
        }

        if (!input.matches(VALID_NAME_REGEX)) {
            sendError(player, "Solo se permiten letras, números, guiones (-) y guiones bajos (_).");
            return;
        }

        if (input.equalsIgnoreCase(oldName)) {
            sendError(player, "El nuevo nombre es igual al actual.");
            return;
        }

        if (plugin.getEssentialsHook().homeExists(player, input)) {
            sendError(player, "Ya tienes un home llamado '" + input + "'.");
            return;
        }

        // ── Renombrar (en hilo principal) ─────────────────────────
        final String newName = input;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            boolean success = plugin.getEssentialsHook().renameHome(player, oldName, newName);
            if (success) {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
                player.sendMessage(Component.text("✔ Home renombrado: ").color(NamedTextColor.GREEN)
                        .append(Component.text("'" + oldName + "'").color(NamedTextColor.GOLD))
                        .append(Component.text("  →  ").color(NamedTextColor.GRAY))
                        .append(Component.text("'" + newName + "'").color(NamedTextColor.GOLD)));
                plugin.getGUIManager().openHomesGUI(player);
            } else {
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                player.sendMessage(Component.text("✘ Error al renombrar el home. Revisa la consola.")
                        .color(NamedTextColor.RED));
            }
        });
    }

    // ─────────────────────────────────────────────────────────────
    //  Helpers
    // ─────────────────────────────────────────────────────────────

    private void sendError(Player player, String message) {
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
        player.sendMessage(Component.text("✘ " + message).color(NamedTextColor.RED));
    }

    private void reopenGUI(Player player) {
        plugin.getServer().getScheduler().runTask(plugin,
                () -> plugin.getGUIManager().openHomesGUI(player));
    }
}
