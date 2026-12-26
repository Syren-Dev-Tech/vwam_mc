package tech.syren_dev.lib.cmdit.chat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/**
 * Describes a clickable text action that can run or suggest a command.
 */
public record ClickAction(String label, String command, ClickEvent.Action clickType, Integer color, boolean bold, boolean underlined, String hoverText) {

    public static ClickAction runCommand(String label, String command) {
        return new ClickAction(label, command, ClickEvent.Action.RUN_COMMAND, null, false, false, null);
    }

    public static ClickAction suggestCommand(String label, String command) {
        return new ClickAction(label, command, ClickEvent.Action.SUGGEST_COMMAND, null, false, false, null);
    }

    public ClickAction withColor(int value) {
        return new ClickAction(label, command, clickType, value, bold, underlined, hoverText);
    }

    public ClickAction withBold(boolean value) {
        return new ClickAction(label, command, clickType, color, value, underlined, hoverText);
    }

    public ClickAction withUnderlined(boolean value) {
        return new ClickAction(label, command, clickType, color, bold, value, hoverText);
    }

    public ClickAction withHover(String value) {
        return new ClickAction(label, command, clickType, color, bold, underlined, value);
    }

    public MutableComponent toComponent() {
        return Component.literal(label).withStyle(style -> {
            var next = style.withClickEvent(new ClickEvent(clickType, command));

            if (hoverText != null && !hoverText.isBlank()) {
                next = next.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(hoverText)));
            }

            if (color != null) {
                next = next.withColor(color);
            }

            if (bold) {
                next = next.applyFormat(ChatFormatting.BOLD);
            }

            if (underlined) {
                next = next.applyFormat(ChatFormatting.UNDERLINE);
            }

            return next;
        });
    }
}
