package tech.syren_dev.lib.cmdit;

import tech.syren_dev.lib.cmdit.chat.CommandTextBuilder;
import tech.syren_dev.lib.cmdit.chat.MenuBuilder;
import tech.syren_dev.lib.cmdit.chat.PaginatedTextBuilder;

/**
 * Entry-point helpers for the cmdit command/chat builder APIs.
 */
public final class CommandBuilders {
    private CommandBuilders() {}

    public static CommandTextBuilder text() {
        return new CommandTextBuilder();
    }

    public static MenuBuilder menu() {
        return new MenuBuilder();
    }

    public static PaginatedTextBuilder pagination() {
        return new PaginatedTextBuilder();
    }
}
