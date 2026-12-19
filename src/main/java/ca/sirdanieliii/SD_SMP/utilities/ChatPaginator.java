package ca.sirdanieliii.SD_SMP.utilities;

import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.Function;

public class ChatPaginator {
    private final TextComponent header;
    private final int page;
    private final int totalPages;
    private final ChatColor colour;
    private final List<TextComponent> dataInPage;
    private TextComponent footer;

    /**
     * @param name the description to put in the header
     * @param data list of data to paginate
     * @param page page number, with 1 being the lowest
     */
    public ChatPaginator(TextComponent name, List<TextComponent> data, int page, ChatColor colour) {
        this(name, data, page, colour, Function.identity());
    }

    public <T> ChatPaginator(TextComponent name, List<T> data, int page, ChatColor colour, Function<T, TextComponent> render) {
        this.header = Utilities.replaceStr("━━━━━━━━━━━━ ║ {name} ║ ━━━━━━━━━━━━", "{name}", name);
        footer = Utilities.translateMsgClrComponent("&F━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        this.page = page;
        int pageSize = Math.max(1, ConfigManager.linesPerPaginatedChat);
        totalPages = data.isEmpty() ? 0 : 1 + (data.size() - 1) / pageSize;
        if (page < 1 || page > totalPages) {
            dataInPage = List.of();
        } else {
            int start = (page - 1) * pageSize;
            dataInPage = data.subList(start, start + Math.min(pageSize, data.size() - start)).stream().map(render).toList();
        }
        this.colour = colour;
    }

    /**
     * Customize the footer to be different from the default "&F━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
     *
     * @param leftArrow     TextComponent to be used as the left arrow
     * @param rightArrow    TextComponent to be used as the right arrow
     * @param pageLeftCmd   command to run on left arrow click
     * @param pageRightCmd  command to run on right arrow click
     * @param arrowValid    colour of arrows if there are pages to go to
     * @param arrowInvalid  colour of arrows if there are no pages to go to
     * @param pageNumberClr colour of page description
     */
    public void configureFooter(String leftArrow, String rightArrow, String pageLeftCmd, String pageRightCmd, ChatColor arrowValid, ChatColor arrowInvalid, ChatColor pageNumberClr) {
        TextComponent component = new TextComponent("━━━━━━━━━━");
        component.setColor(colour);
        TextComponent pageLeft = Utilities.translateMsgClrComponent(leftArrow);
        TextComponent pageRight = Utilities.translateMsgClrComponent(rightArrow);
        if (page > 1) { // Page 1 is the lowest page
            pageLeft.setColor(arrowValid);
            if (pageLeftCmd != null) {
                pageLeft.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, pageLeftCmd));
            }
        } else {
            pageLeft.setColor(arrowInvalid);
        }
        if (page < totalPages) {
            pageRight.setColor(arrowValid);
            if (pageRightCmd != null) {
                pageRight.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, pageRightCmd));
            }
        } else {
            pageRight.setColor(arrowInvalid);
        }

        footer = new TextComponent(component);
        footer.addExtra(pageLeft);
        footer.addExtra("Page ");
        TextComponent current = new TextComponent(String.valueOf(page));
        current.setColor(pageNumberClr);
        footer.addExtra(current);
        footer.addExtra(" of ");
        TextComponent total = new TextComponent(String.valueOf(totalPages));
        total.setColor(pageNumberClr);
        footer.addExtra(total);
        footer.addExtra(pageRight);
        footer.addExtra(component);
    }

    public void sendPaginatedMessage(Player... players) {
        for (Player player : players) {
            if (dataInPage.isEmpty()) {
                player.sendMessage(ConfigManager.errorMessage("invalid_page_number"));
                continue;
            }
            player.spigot().sendMessage(header);
            for (TextComponent component : dataInPage) {
                player.spigot().sendMessage(component);
            }
            player.spigot().sendMessage(footer);
        }
    }
}
