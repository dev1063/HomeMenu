package com.tuservidor.homegui.hook;

import com.earth2me.essentials.Essentials;
import com.earth2me.essentials.User;
import com.tuservidor.homegui.Main;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Clase de integración con la API de EssentialsX.
 * Encapsula todas las llamadas al API de Essentials para
 * facilitar el mantenimiento y manejo de errores.
 */
public class EssentialsHook {

    private final Main plugin;
    private Essentials essentials;
    private boolean available;

    public EssentialsHook(Main plugin) {
        this.plugin = plugin;
        var essPlugin = plugin.getServer().getPluginManager().getPlugin("Essentials");
        if (essPlugin instanceof Essentials ess) {
            this.essentials = ess;
            this.available = true;
        } else {
            this.available = false;
            plugin.getLogger().warning("No se pudo obtener la instancia de EssentialsX.");
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * Obtiene el usuario de EssentialsX para el jugador dado.
     */
    public User getUser(Player player) {
        if (!available) return null;
        try {
            return essentials.getUser(player);
        } catch (Exception e) {
            plugin.getLogger().warning("Error al obtener usuario de Essentials para " + player.getName() + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Retorna la lista de homes del jugador, ordenada alfabéticamente.
     */
    public List<String> getHomes(Player player) {
        if (!available) return new ArrayList<>();
        try {
            User user = getUser(player);
            if (user == null) return new ArrayList<>();
            List<String> homes = new ArrayList<>(user.getHomes());
            Collections.sort(homes, String.CASE_INSENSITIVE_ORDER);
            return homes;
        } catch (Exception e) {
            plugin.getLogger().warning("Error al obtener homes de " + player.getName() + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * Retorna la ubicación de un home específico del jugador.
     */
    public Location getHome(Player player, String name) {
        if (!available) return null;
        try {
            User user = getUser(player);
            if (user == null) return null;
            return user.getHome(name);
        } catch (Exception e) {
            plugin.getLogger().warning("Error al obtener home '" + name + "' de " + player.getName() + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Elimina un home del jugador.
     *
     * @return true si se eliminó correctamente, false en caso de error.
     */
    public boolean deleteHome(Player player, String name) {
        if (!available) return false;
        try {
            User user = getUser(player);
            if (user == null) return false;
            user.delHome(name);
            return true;
        } catch (Exception e) {
            plugin.getLogger().warning("Error al eliminar home '" + name + "' de " + player.getName() + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Renombra un home: crea uno nuevo con la nueva ubicación y elimina el anterior.
     *
     * @return true si se renombró correctamente, false en caso de error.
     */
    public boolean renameHome(Player player, String oldName, String newName) {
        if (!available) return false;
        try {
            User user = getUser(player);
            if (user == null) return false;
            Location loc = user.getHome(oldName);
            if (loc == null) {
                plugin.getLogger().warning("Home '" + oldName + "' no encontrado para renombrar.");
                return false;
            }
            user.setHome(newName, loc);
            user.delHome(oldName);
            return true;
        } catch (Exception e) {
            plugin.getLogger().warning("Error al renombrar home '" + oldName + "' → '" + newName + "' de " + player.getName() + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Comprueba si el jugador ya tiene un home con el nombre dado.
     */
    public boolean homeExists(Player player, String name) {
        List<String> homes = getHomes(player);
        return homes.stream().anyMatch(h -> h.equalsIgnoreCase(name));
    }
}
