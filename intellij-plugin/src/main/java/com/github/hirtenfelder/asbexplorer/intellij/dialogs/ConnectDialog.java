package com.github.hirtenfelder.asbexplorer.intellij.dialogs;

import com.github.hirtenfelder.asbexplorer.model.ConnectionInfo;
import com.github.hirtenfelder.asbexplorer.model.ConnectionOptions;
import com.github.hirtenfelder.asbexplorer.model.EntityType;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBPasswordField;
import com.intellij.ui.components.JBTextField;
import com.intellij.util.ui.UIUtil;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Neue Verbindung: Name, Connection String und Optionen für Entity-Connection-Strings. */
public final class ConnectDialog extends FormDialog<ConnectDialog.Result> {

    public record Result(String name, ConnectionOptions options, boolean save) {
    }

    private static final String TYPE_AUTO = "Detect automatically (requires Manage right)";
    private static final String TYPE_QUEUE = "Queue";
    private static final String TYPE_TOPIC = "Topic";

    private final JBTextField name;
    private final JBPasswordField connectionString = new JBPasswordField();
    private final ComboBox<String> entityType = new ComboBox<>(new String[]{TYPE_AUTO, TYPE_QUEUE, TYPE_TOPIC});
    private final JBTextField subscriptions;
    private final JBCheckBox save;

    public ConnectDialog(Project project) {
        super(project, "Connect to Azure Service Bus", "Connect");
        name = text("Name:", "", "e.g. Test namespace");
        connectionString.setColumns(50);
        connectionString.getEmptyText().setText("Endpoint=sb://<namespace>.servicebus.windows.net/;SharedAccessKeyName=…;SharedAccessKey=…");
        form.addLabeledComponent("Connection string:", connectionString);
        JBCheckBox show = new JBCheckBox("Show connection string");
        char echo = connectionString.getEchoChar();
        show.addActionListener(e -> connectionString.setEchoChar(show.isSelected() ? (char) 0 : echo));
        form.addComponent(show);

        JBLabel scopedHint = new JBLabel("Only for connection strings with EntityPath (access to a single queue/topic):");
        scopedHint.setComponentStyle(UIUtil.ComponentStyle.SMALL);
        scopedHint.setForeground(UIUtil.getContextHelpForeground());
        form.addComponent(scopedHint);
        form.addLabeledComponent("Entity type:", entityType);
        subscriptions = text("Subscriptions:", "", "only for topics without Manage right: comma-separated names");

        save = check("Save connection (connection string is stored in the IDE password safe)", true);

        connectionString.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateEnabled(); }
            @Override public void removeUpdate(DocumentEvent e) { updateEnabled(); }
            @Override public void changedUpdate(DocumentEvent e) { updateEnabled(); }
        });
        entityType.addActionListener(e -> updateEnabled());
        updateEnabled();
        init();
    }

    private String connectionStringText() {
        return new String(connectionString.getPassword()).strip();
    }

    private void updateEnabled() {
        boolean scoped = connectionStringText().toLowerCase(Locale.ROOT).contains("entitypath=");
        entityType.setEnabled(scoped);
        subscriptions.setEnabled(scoped && !TYPE_QUEUE.equals(entityType.getSelectedItem()));
    }

    @Override
    public javax.swing.JComponent getPreferredFocusedComponent() {
        return name;
    }

    @Override
    protected Result buildResult() {
        String cs = connectionStringText();
        ConnectionInfo info = ConnectionInfo.parse(cs);
        String n = name.getText().strip();
        if (n.isEmpty()) {
            n = info.isEntityScoped() ? info.namespace() + "/" + info.entityPath() : info.namespace();
        }
        EntityType type = null;
        List<String> subs = List.of();
        if (info.isEntityScoped()) {
            Object selected = entityType.getSelectedItem();
            type = TYPE_QUEUE.equals(selected) ? EntityType.QUEUE : TYPE_TOPIC.equals(selected) ? EntityType.TOPIC : null;
            if (type != EntityType.QUEUE) {
                subs = Arrays.stream(subscriptions.getText().split("[,;\\s]+"))
                        .map(String::strip).filter(s -> !s.isEmpty()).distinct().toList();
            }
        }
        return new Result(n, new ConnectionOptions(cs, type, subs), save.isSelected());
    }
}
