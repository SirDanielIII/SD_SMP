package ca.sirdanieliii.SD_SMP.coords;

import ca.sirdanieliii.SD_SMP.configuration.ConfigYML;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.errorMessage;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.*;

public final class CoordsUtility {
    private static String mainWorldName;

    // The Bukkit API does not guarantee the order of getWorlds().
    public static void loadMainWorldName(Path propertiesFile) {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(propertiesFile)) {
            properties.load(reader);
            mainWorldName = properties.getProperty("level-name");
        } catch (IOException | IllegalArgumentException e) {
            Bukkit.getLogger().warning(errorMessage("missing_properties_file"));
            mainWorldName = null;
        }
    }

    @Nullable
    public static String getMainWorldName() {
        if (mainWorldName != null) return mainWorldName;
        for (World world : Bukkit.getWorlds()) {
            if (world.getEnvironment() == World.Environment.NORMAL) return world.getName();
        }
        return null;
    }

    @Nullable
    public static UUID getMainWorldID(Dimension dimension) {
        String base = getMainWorldName();
        if (base == null || dimension == Dimension.CUSTOM) return null;
        String suffix = switch (dimension) {
            case NETHER -> "_nether";
            case THE_END -> "_the_end";
            default -> "";
        };
        World world = Bukkit.getWorld(base + suffix);
        return dimension.equals(world) ? world.getUID() : null;
    }

    public static UUID[] getDefaultWorldIDs() {
        return new UUID[]{
                getMainWorldID(Dimension.OVERWORLD),
                getMainWorldID(Dimension.NETHER),
                getMainWorldID(Dimension.THE_END)
        };
    }

    @Nullable
    private static World getWorldById(String id) {
        if (id.length() != 36) return null;
        try {
            return Bukkit.getWorld(UUID.fromString(id));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Nullable
    public static World findWorld(String argument) {
        if (argument.length() == 36 && argument.indexOf('-') == 8) return getWorldById(argument);
        World world = Bukkit.getWorld(argument);
        if (world != null) return world;
        for (World loaded : Bukkit.getWorlds()) {
            if (loaded.getName().equalsIgnoreCase(argument)) return loaded;
        }
        return null;
    }

    /** An explicit dimension without a world selects the server's main world of that dimension. */
    @Nullable
    public static World resolveWorld(Player player, Dimension dimension, @Nullable String argument) {
        if (dimension == null) {
            player.sendMessage(errorMessage("invalid_dimension"));
            return null;
        }
        if (argument == null) {
            UUID id = getMainWorldID(dimension);
            if (id == null) {
                player.sendMessage(dimension == Dimension.CUSTOM ? errorMessage("custom_dimension_not_linked")
                        : errorMessage("missing_dimension_in_server").replace("{dimension}", dimension.toString()));
                return null;
            }
            return Bukkit.getWorld(id);
        }
        World world = findWorld(argument);
        if (world == null) {
            player.sendMessage(errorMessage("invalid_world"));
            return null;
        }
        if (Dimension.getDimensionEnum(world.getEnvironment()) != dimension) {
            player.sendMessage(errorMessage("invalid_dimension_for_world")
                    .replace("{world}", world.getName()).replace("{dimension}", dimension.toString()));
            return null;
        }
        return world;
    }

    /** Never reset existing coordinates when updating the world's metadata. The caller saves once. */
    public static void addNewWorldToPlayerConfig(ConfigYML config, World world) {
        String path = "coordinates." + world.getUID();
        config.getConfig().set(path + ".world_name", world.getName());
        config.getConfig().set(path + ".dimension", Dimension.getDimensionEnum(world.getEnvironment()).toString());
        if (!config.getConfig().isConfigurationSection(path + ".coords")) {
            config.getConfig().createSection(path + ".coords");
        }
    }

    /**
     * Null filters match all loaded worlds, dimensions or names respectively.
     * Resolve each saved UUID once and look up a requested name directly.
     */
    public static List<Coord> retrieveCoords(ConfigYML config, Player player, @Nullable World world,
                                             @Nullable Dimension dimension, @Nullable String name) {
        ConfigurationSection root = config.getConfig().getConfigurationSection("coordinates");
        if (root == null || (name != null && !isValidYMLKey(name))) return List.of();

        List<Coord> result = new ArrayList<>();
        Set<String> ids = world == null ? root.getKeys(false) : Set.of(world.getUID().toString());
        for (String id : ids) {
            World loaded = world == null ? getWorldById(id) : world;
            if (loaded == null || (dimension != null && Dimension.getDimensionEnum(loaded.getEnvironment()) != dimension)) continue;
            ConfigurationSection coords = root.getConfigurationSection(id + ".coords");
            if (coords == null) continue;

            if (name != null) {
                addCoord(result, player, loaded, coords.getConfigurationSection(name));
            } else {
                for (String key : coords.getKeys(false)) {
                    if (isValidYMLKey(key)) addCoord(result, player, loaded, coords.getConfigurationSection(key));
                }
            }
        }
        World current = player.getWorld();
        // Sort the view before pagination. Keep same-name matches together, current world first.
        result.sort(Comparator.comparing(Coord::getName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Coord::getName)
                .thenComparing(coord -> !current.equals(coord.getWorld()))
                .thenComparing(Coord::getDimension)
                .thenComparing(coord -> coord.getWorld().getName(), String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    private static void addCoord(List<Coord> result, Player player, World world, ConfigurationSection section) {
        if (section != null && section.isInt("x") && section.isInt("y") && section.isInt("z")) {
            result.add(new Coord(player, world, section));
        }
    }

    public static TextComponent getWorldComponent(World world) {
        Dimension dimension = Dimension.getDimensionEnum(world.getEnvironment());
        TextComponent component = new TextComponent(world.getName());
        component.setColor(dimension.getChatColor());
        component.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(translateMsgClr(String.format("&7Dimension: %s\n&8%s",
                dimension.formattedStr(true, false, true), world.getUID())))));
        return component;
    }

    public static void chooseWorld(Player player, List<Coord> matches, String action, String arguments) {
        player.sendMessage(errorMessage("coords_choose_world").replace("{coord_name}", matches.get(0).getName()));
        for (Coord coord : matches) {
            TextComponent choice = translateMsgClrComponent("&E>>> " + action + " &Fin ");
            choice.addExtra(getWorldComponent(coord.getWorld()));
            String command = String.format("/coords %s %s %s %s%s", action, coord.getName(),
                    coord.getDimension(), coord.getWorld().getUID(), arguments);
            choice.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
            player.spigot().sendMessage(choice);
        }
    }

    public static String worldArgument(World world) {
        String name = world.getName();
        boolean useId = name.contains(" ") || name.matches("[+-]?[0-9]+") || name.startsWith("--")
                || (name.length() == 36 && name.indexOf('-') == 8);
        return useId ? world.getUID().toString() : name;
    }

    public static List<String> filterSuggestions(Collection<String> suggestions, String[] args) {
        String current = args[args.length - 1];
        return suggestions.stream().distinct()
                .filter(value -> value.regionMatches(true, 0, current, 0, current.length())).toList();
    }

    public static boolean isReservedName(String name) {
        return name.equalsIgnoreCase("all") || name.equalsIgnoreCase("here") || name.startsWith("--");
    }

    public static List<String> savedSuggestions(ConfigYML config, Player player, String[] args) {
        List<String> suggestions = new ArrayList<>();
        boolean send = args[0].equalsIgnoreCase("send");
        boolean list = args[0].equalsIgnoreCase("list");
        boolean track = args[0].equalsIgnoreCase("track");
        World scope = track ? player.getWorld() : null;
        if (args.length == 2) {
            suggestions.add(track ? "stop" : send ? "here" : "all");
            for (Coord coord : retrieveCoords(config, player, scope, null, null)) {
                String name = coord.getName();
                if (!isReservedName(name) && name.codePoints().noneMatch(Character::isWhitespace)) suggestions.add(name);
            }
        } else if (args.length <= 4 && !(send && args[1].equalsIgnoreCase("here"))) {
            String name = !send && !track && args[1].equalsIgnoreCase("all") ? null : args[1];
            Dimension dimension = args.length == 4 ? Dimension.getDimensionEnum(args[2]) : null;
            if (args.length == 4 && dimension == null) return suggestions;
            for (Coord coord : retrieveCoords(config, player, scope, dimension, name)) {
                suggestions.add(args.length == 3 ? coord.getDimension().toString() : worldArgument(coord.getWorld()));
            }
            if (list) suggestions.add("--SHOWALL");
        }
        return suggestions;
    }
}
