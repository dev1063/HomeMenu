package com.tuservidor.homegui.command;

import com.tuservidor.homegui.Main;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Maneja el comando /homes.
 * Abre el menú GUI de homes al jugador que lo ejecuta.
 */
public class HomesCommand implements CommandExecutor {

    private final Main plugin;

    public HomesCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("[HomeGUI] Este comando solo puede ser ejecutado por un jugador.")
                    .color(NamedTextColor.RED));
            return true;
        }

        if (!player.hasPermission("homegui.use")) {
            player.sendMessage(Component.text("✘ No tienes permiso para usar este comando.")
                    .color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return true;
        }

        if (!plugin.getEssentialsHook().isAvailable()) {
            player.sendMessage(Component.text("✘ EssentialsX no está disponible en este momento.")
                    .color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return true;
        }

        plugin.getGUIManager().openHomesGUI(player);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.0f);
        return true;
    }
}
