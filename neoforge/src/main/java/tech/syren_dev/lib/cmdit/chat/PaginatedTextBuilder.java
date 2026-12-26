package tech.syren_dev.lib.cmdit.chat;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/**
 * Produces paginated chat pages with clickable previous/next buttons.
 */
public final class PaginatedTextBuilder {
    private final List<Component> entries = new ArrayList<>();
    private int pageSize = 8;
    private String navigationCommandTemplate = "/menu page {page}";
    private String title = "Page";

    public PaginatedTextBuilder addLine(String text) {
        entries.add(Component.literal(text));
        return this;
    }

    public PaginatedTextBuilder addLine(Component component) {
        entries.add(component.copy());
        return this;
    }

    public PaginatedTextBuilder pageSize(int value) {
        this.pageSize = Math.max(1, value);
        return this;
    }

    public PaginatedTextBuilder title(String value) {
        this.title = value;
        return this;
    }

    public PaginatedTextBuilder navigationCommandTemplate(String value) {
        this.navigationCommandTemplate = value;
        return this;
    }

    public int totalPages() {
        return Math.max(1, (int) Math.ceil(entries.size() / (double) pageSize));
    }

    public MutableComponent buildPage(int page) {
        int total = totalPages();
        int clampedPage = Math.clamp(page, 1, total);

        CommandTextBuilder builder = new CommandTextBuilder().border('-', 32, 0x666666).line(Component.literal(title + " " + clampedPage + "/" + total).withStyle(style -> style.withColor(0xFFFF55)));

        int start = (clampedPage - 1) * pageSize;
        int end = Math.min(entries.size(), start + pageSize);
        for (int i = start; i < end; i++) {
            builder.line(entries.get(i));
        }

        ClickAction prev = ClickAction.runCommand("[< Prev]", toNavCommand(Math.max(1, clampedPage - 1))).withColor(0x55FFFF).withHover("Go to previous page");
        ClickAction next = ClickAction.runCommand("[Next >]", toNavCommand(Math.min(total, clampedPage + 1))).withColor(0x55FFFF).withHover("Go to next page");
        builder.actionRow("", prev, next);
        builder.border('-', 32, 0x666666);
        return builder.build();
    }

    private String toNavCommand(int page) {
        return navigationCommandTemplate.replace("{page}", Integer.toString(page));
    }
}
