package com.github.hirtenfelder.asbexplorer.intellij;

import com.github.hirtenfelder.asbexplorer.model.EntityRef;
import com.github.hirtenfelder.asbexplorer.model.EntityType;
import com.github.hirtenfelder.asbexplorer.model.Prop;
import com.github.hirtenfelder.asbexplorer.util.Errors;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTabbedPane;
import com.intellij.util.ui.JBFont;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;
import com.intellij.util.ui.WrapLayout;

import javax.swing.JButton;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;

/** Details einer Queue, eines Topics oder einer Subscription. */
final class EntityDetailPanel extends JPanel {

    private final ExplorerContext context;
    private final EntityRef ref;
    private final PropertiesTable properties = new PropertiesTable();
    private RulesPanel rules;

    EntityDetailPanel(ExplorerContext context, EntityRef ref) {
        super(new BorderLayout());
        this.context = context;
        this.ref = ref;

        JPanel header = new JPanel(new WrapLayout(FlowLayout.LEFT, JBUI.scale(6), JBUI.scale(4)));
        JBLabel title = new JBLabel(ref.name(), iconFor(ref.type()), JBLabel.LEFT);
        title.setFont(JBFont.h4());
        JBLabel subtitle = new JBLabel(ref.type() == EntityType.SUBSCRIPTION
                ? "Subscription of topic " + ref.topic() : ref.type().displayName());
        subtitle.setForeground(UIUtil.getContextHelpForeground());
        header.add(title);
        header.add(subtitle);
        header.add(button("Refresh", this::reload));
        if (ref.isSendable()) {
            header.add(button("Send Message…", () -> context.openSendDialog(ref, null)));
        }
        if (ref.type() == EntityType.TOPIC) {
            header.add(button("New Subscription…", () -> context.createSubscription(ref.name())));
        }
        header.add(button("Delete…", () -> context.deleteEntity(ref)));
        add(header, BorderLayout.NORTH);

        JBTabbedPane tabs = new JBTabbedPane();
        tabs.addTab("Properties", new JBScrollPane(properties));
        if (ref.type() == EntityType.SUBSCRIPTION) {
            rules = new RulesPanel(context, ref);
            tabs.addTab("Rules", rules);
        }
        if (ref.isReceivable()) {
            tabs.addTab("Messages", new MessageBrowserPanel(context, ref, false));
            tabs.addTab("Dead-letter", new MessageBrowserPanel(context, ref, true));
        }
        add(tabs, BorderLayout.CENTER);
        reload();
    }

    static javax.swing.Icon iconFor(EntityType type) {
        return switch (type) {
            case QUEUE -> AsbExplorerIcons.QUEUE;
            case TOPIC -> AsbExplorerIcons.TOPIC;
            case SUBSCRIPTION -> AsbExplorerIcons.SUBSCRIPTION;
        };
    }

    private static JButton button(String text, Runnable action) {
        JButton b = new JButton(text);
        b.addActionListener(e -> action.run());
        return b;
    }

    EntityRef ref() {
        return ref;
    }

    void reload() {
        Background.runQuietly(context.project(), "Loading properties of " + ref,
                () -> context.service().describe(ref), properties::setProps,
                t -> properties.setProps(List.of(
                        Prop.of("Name", ref.path()),
                        Prop.of("Properties unavailable", Errors.describe(t)),
                        Prop.of("Note", "Sending/receiving messages still works with the 'Send' or 'Listen' right."))));
        if (rules != null) {
            rules.load();
        }
        context.entityChanged(ref);
    }
}
