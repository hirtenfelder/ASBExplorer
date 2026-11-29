package com.github.hirtenfelder.asbexplorer.intellij;

import com.intellij.openapi.util.IconLoader;

import javax.swing.Icon;

/** Icons des Plugins (SVG, hell/dunkel über das Suffix {@code _dark}). */
public final class AsbExplorerIcons {

    public static final Icon TOOL_WINDOW = load("/icons/toolWindow.svg");
    public static final Icon NAMESPACE = load("/icons/namespace.svg");
    public static final Icon QUEUE = load("/icons/queue.svg");
    public static final Icon TOPIC = load("/icons/topic.svg");
    public static final Icon SUBSCRIPTION = load("/icons/subscription.svg");

    private AsbExplorerIcons() {
    }

    private static Icon load(String path) {
        return IconLoader.getIcon(path, AsbExplorerIcons.class);
    }
}
