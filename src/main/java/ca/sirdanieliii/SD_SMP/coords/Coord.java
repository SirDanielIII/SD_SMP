package ca.sirdanieliii.SD_SMP.coords;

import ca.sirdanieliii.SD_SMP.PlayerCache;
import ca.sirdanieliii.SD_SMP.commands.CommandManager;
import ca.sirdanieliii.SD_SMP.commands.subcommands.coords.coordsTeleport;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import ca.sirdanieliii.SD_SMP.configuration.ConfigYML;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.Map;

import static ca.sirdanieliii.SD_SMP.commands.CommandManager.cmdHeader;
import static ca.sirdanieliii.SD_SMP.coords.CoordsUtility.getWorldComponent;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.*;

public class Coord {
    private final Player player;
    private final World world;
    private final String name;
    private final int x;
    private final int y;
    private final int z;

    public Coord(Player player, String name) {
        this(player, player.getWorld(), name, "~", "~", "~");
    }

    public Coord(Player player, World world, String name, int x, int y, int z) {
        this.player = player;
        this.world = world;
        this.name = name;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Coord(Player player, World world, String name, String x, String y, String z) {
        this.player = player;
        this.world = world;
        this.name = name;
        Location location = player.getLocation();
        this.x = parseNumberArg(x, location.getBlockX());
        this.y = parseNumberArg(y, location.getBlockY());
        this.z = parseNumberArg(z, location.getBlockZ());
    }

    public Coord(Player player, World world, ConfigurationSection section) {
        this(player, world, section.getName(), section.getInt("x"), section.getInt("y"), section.getInt("z"));
    }

    public boolean save(ConfigYML config, boolean force) {
        String path = getPath();
        if (!force && config.getConfig().contains(path)) {
            displayDuplicateCoordMessage();
            return false;
        }

        CoordsUtility.addNewWorldToPlayerConfig(config, world);
        config.getConfig().set(path + ".x", x);
        config.getConfig().set(path + ".y", y);
        config.getConfig().set(path + ".z", z);
        if (!config.save()) {
            player.sendMessage(ConfigManager.errorMessage("broken_player_config"));
            return false;
        }

        PlayerCache.get(player).getCoordActions().invalidate(this);
        TextComponent returnMsg = translateMsgClrComponent(cmdHeader("coords") + "&FSaved ");
        returnMsg.addExtra(getListComponent(player));
        player.spigot().sendMessage(returnMsg);
        return true;
    }

    public String getPath() {
        return String.format("coordinates.%s.coords.%s", world.getUID(), name);
    }

    public Dimension getDimension() {
        return Dimension.getDimensionEnum(world.getEnvironment());
    }

    public World getWorld() {
        return world;
    }

    public String getName() {
        return name;
    }

    public CoordLocation getDestination() {
        return CoordLocation.at(name, new Location(world, x + 0.5, y, z + 0.5));
    }

    private void displayDuplicateCoordMessage() {
        player.sendMessage(translateMsgClr("------------ | " + CommandManager.cmdClr("coords", true) + "COORDS &R&F| ------------>"));
        TextComponent errorStr = replaceStr(ConfigManager.errorMessage("coords_duplicate_2"), Map.of(
                "{coord_name}", new TextComponent(name), "{world}", getWorldComponent(world)));
        player.spigot().sendMessage(errorStr);

        TextComponent choice = new TextComponent(">>> ");
        TextComponent confirm = new TextComponent(String.format("Click to confirm overwrite of \"%s\"", name));
        confirm.setColor(ChatColor.YELLOW);
        confirm.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(translateMsgClr("&CThis action is not reversible!"))));
        // Freeze the exact destination even if the player moves before confirming.
        confirm.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                String.format("/coords set %s %d %d %d %s %s --force", name, x, y, z, getDimension(), world.getUID())));
        choice.addExtra(confirm);
        player.spigot().sendMessage(choice);
        player.sendMessage(ConfigManager.BLOCK_FOOTER);
    }

    public TextComponent getNameComponent() {
        TextComponent component = new TextComponent(name);
        component.setColor(ChatColor.AQUA);
        return component;
    }

    public TextComponent getListComponent(Player viewer) {
        TextComponent line = new TextComponent();
        line.addExtra(getNameComponent());
        line.addExtra(" ");
        line.addExtra(getCoordComponent(viewer));
        line.addExtra(translateMsgClrComponent("&F in "));
        line.addExtra(getWorldComponent(world));
        return line;
    }

    public TextComponent getCoordComponent(Player viewer) {
        String colour = getDimension().getClr();
        TextComponent component = translateMsgClrComponent(String.format("%s[&F%d %d %d%s]", colour, x, y, z, colour));
        if (viewer.hasPermission("sd_smp.coords.teleport")) {
            component.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text("Click to teleport")));
            component.setClickEvent(coordsTeleport.createClick(viewer, getDestination()));
        }
        return component;
    }

    private static int parseNumberArg(String arg, int block) {
        if (!arg.startsWith("~")) return Integer.parseInt(arg);
        return arg.length() == 1 ? block : Math.addExact(block, Integer.parseInt(arg.substring(1)));
    }
}
