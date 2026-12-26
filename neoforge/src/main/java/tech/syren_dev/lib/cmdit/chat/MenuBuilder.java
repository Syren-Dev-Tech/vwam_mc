package tech.syren_dev.lib.cmdit.chat;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a simple text menu with decorative title and clickable options.
 */
public final class MenuBuilder {
    private String title = "Menu";
    private int titleColor = 0xFFFF55;
    private final List<ClickAction> options = new ArrayList<>();
    private Character borderGlyph = '=';
    private int borderColor = 0x888888;
    private int borderWidth = 28;

    public MenuBuilder title(String value) {
        this.title = value;
        return this;
    }

    public MenuBuilder titleColor(int value) {
        this.titleColor = value;
        return this;
    }

    public MenuBuilder border(char glyph, int width, int color) {
        this.borderGlyph = glyph;
        this.borderWidth = Math.max(1, width);
        this.borderColor = color;
        return this;
    }

    public MenuBuilder option(ClickAction action) {
        this.options.add(action);
        return this;
    }

    public MutableComponent build() {
        CommandTextBuilder builder = new CommandTextBuilder().border(borderGlyph, borderWidth, borderColor).line(Component.literal(title).withStyle(style -> style.withColor(titleColor)));

        for (ClickAction option : options) {
            builder.actionRow("- ", option);
        }

        builder.border(borderGlyph, borderWidth, borderColor);
        return builder.build();
    }
}
