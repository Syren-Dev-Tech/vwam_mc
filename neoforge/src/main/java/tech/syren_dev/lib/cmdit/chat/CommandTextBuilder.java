package tech.syren_dev.lib.cmdit.chat;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/**
 * Builder for simple decorative command/chat blocks with clickable actions.
 */
public final class CommandTextBuilder {
    private final List<MutableComponent> lines = new ArrayList<>();

    public CommandTextBuilder line(String text) {
        lines.add(Component.literal(text));
        return this;
    }

    public CommandTextBuilder line(Component component) {
        lines.add(component.copy());
        return this;
    }

    public CommandTextBuilder border(char glyph, int width, int color) {
        String value = String.valueOf(glyph).repeat(Math.max(1, width));
        lines.add(Component.literal(value).withStyle(style -> style.withColor(color)));
        return this;
    }

    public CommandTextBuilder actionRow(String prefix, ClickAction... actions) {
        MutableComponent row = Component.literal(prefix == null ? "" : prefix);
        for (int i = 0; i < actions.length; i++) {
            row.append(actions[i].toComponent());
            if (i < actions.length - 1) {
                row.append(Component.literal(" "));
            }
        }
        lines.add(row);
        return this;
    }

    public CommandTextBuilder acceptReject(String acceptCommand, String rejectCommand) {
        ClickAction accept = ClickAction.runCommand("[ACCEPT]", acceptCommand).withColor(0x55FF55).withBold(true).withHover("Click to accept");
        ClickAction reject = ClickAction.runCommand("[REJECT]", rejectCommand).withColor(0xFF5555).withBold(true).withHover("Click to reject");
        return actionRow("", accept, reject);
    }

    public List<Component> buildLines() {
        return lines.stream().map(line -> (Component) line.copy()).toList();
    }

    public MutableComponent build() {
        MutableComponent all = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            all.append(lines.get(i).copy());
            if (i < lines.size() - 1) {
                all.append("\n");
            }
        }
        return all;
    }
}
