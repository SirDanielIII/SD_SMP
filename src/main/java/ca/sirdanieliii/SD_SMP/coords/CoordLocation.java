package ca.sirdanieliii.SD_SMP.coords;

import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.UUID;

import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClrComponent;

/** A session snapshot. Keep the exact position without retaining a player or a loaded world. */
public record CoordLocation(String name, UUID worldId, String worldName, Dimension dimension,
                            double x, double y, double z, float yaw, float pitch) {
    public static CoordLocation at(String name, Location location) {
        World world = location.getWorld();
        return new CoordLocation(name, world.getUID(), world.getName(), Dimension.getDimensionEnum(world.getEnvironment()),
                location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    public boolean samePosition(CoordLocation other) {
        return worldId.equals(other.worldId) && x == other.x && y == other.y && z == other.z;
    }

    public TextComponent getComponent() {
        TextComponent line = new TextComponent();
        TextComponent label = new TextComponent(name);
        label.setColor(ChatColor.AQUA);
        line.addExtra(label);
        String colour = dimension.getClr();
        line.addExtra(translateMsgClrComponent(String.format(" %s[&F%d %d %d%s] &Fin ", colour,
                (int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z), colour)));
        TextComponent world = new TextComponent(worldName + " (" + dimension.formattedStr(false, false, true) + ")");
        world.setColor(dimension.getChatColor());
        line.addExtra(world);
        return line;
    }
}
