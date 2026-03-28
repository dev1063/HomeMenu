package com.tuservidor.homegui;

import com.tuservidor.homegui.command.HomesCommand;
import com.tuservidor.homegui.gui.GUIManager;
import com.tuservidor.homegui.hook.EssentialsHook;
import com.tuservidor.homegui.listener.ChatListener;
import com.tuservidor.homegui.listener.InventoryListener;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.plugin.java.JavaPlugin;

public class Main extends JavaPlugin {

    private EssentialsHook essentialsHook;
    private GUIManager guiManager;

    @Override
    public void onEnable() {
        if (!setupEssentials()) {
            getLogger().severe("══════════════════════════════════════");
            getLogger().severe("  EssentialsX no encontrado!");
            getLogger().severe("  HomeGUI requiere EssentialsX para");
            getLogger().severe("  funcionar. Desactivando plugin...");
            getLogger().severe("══════════════════════════════════════");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        guiManager = new GUIManager(this);

        // Registrar comando
        var cmd = getCommand("homes");
        if (cmd != null) {
            cmd.setExecutor(new HomesCommand(this));
        }

        // Registrar listeners
        getServer().getPluginManager().registerEvents(new InventoryListener(this), this);
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);

        getLogger().info("HomeGUI v" + getDescription().getVersion() + " activado correctamente.");
        getLogger().info("Integración con EssentialsX: OK");
    }

    @Override
    public void onDisable() {
        // Cerrar inventarios abiertos para evitar problemas
        if (guiManager != null) {
            getServer().getOnlinePlayers().forEach(player -> {
                String title = player.getOpenInventory().title()
                        .equals(Component.empty()) ? "" :
                        net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                                .plainText().serialize(player.getOpenInventory().title());
                if (title.contains("Mis Homes") || title.contains("Eliminar home")) {
                    player.closeInventory();
                }
            });
            guiManager.getRenamingPlayers().clear();
        }
        getLogger().info("HomeGUI desactivado.");
    }

    private boolean setupEssentials() {
        var essPlugin = getServer().getPluginManager().getPlugin("Essentials");
        if (essPlugin == null || !essPlugin.isEnabled()) {
            return false;
        }
        essentialsHook = new EssentialsHook(this);
        return essentialsHook.isAvailable();
    }

    public EssentialsHook getEssentialsHook() {
        return essentialsHook;
    }

    public GUIManager getGUIManager() {
        return guiManager;
    }
}
