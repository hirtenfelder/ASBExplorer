package com.github.hirtenfelder.asbexplorer.intellij;

import com.github.hirtenfelder.asbexplorer.model.EntityRef;
import com.github.hirtenfelder.asbexplorer.model.EntityType;
import com.github.hirtenfelder.asbexplorer.model.MessageInfo;
import com.github.hirtenfelder.asbexplorer.util.Formats;
import com.github.hirtenfelder.asbexplorer.util.JsonPretty;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.openapi.fileTypes.PlainTextFileType;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.ui.MessageDialogBuilder;
import com.intellij.openapi.ui.Messages;
import com.intellij.ui.EditorTextField;
import com.intellij.ui.OnePixelSplitter;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTabbedPane;
import com.intellij.ui.table.JBTable;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;
import com.intellij.util.ui.WrapLayout;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.datatransfer.StringSelection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** Nachrichten einer Queue/Subscription bzw. deren Dead-Letter-Queue. */
final class MessageBrowserPanel extends JPanel {

    private record Column(String title, int width, Function<MessageInfo, Object> getter) {
    }

    private final ExplorerContext context;
    private final EntityRef ref;
    private final boolean deadLetter;
    private final List<Column> columns = new ArrayList<>();
    private final MessageModel model = new MessageModel();
    private final JBTable table = new JBTable(model);
    private final EditorTextField body;
    private final JBCheckBox formatJson = new JBCheckBox("Format JSON", true);
    private final PropertiesTable properties = new PropertiesTable();
    private final JSpinner count = new JSpinner(new SpinnerNumberModel(100, 1, 100_000, 50));
    private final JBLabel info = new JBLabel("Not loaded yet – click “Peek”");

    MessageBrowserPanel(ExplorerContext context, EntityRef ref, boolean deadLetter) {
        super(new BorderLayout());
        this.context = context;
        this.ref = ref;
        this.deadLetter = deadLetter;

        columns.add(new Column("Seq #", 70, MessageInfo::sequenceNumber));
        columns.add(new Column("Message ID", 200, MessageInfo::messageId));
        columns.add(new Column("Subject", 120, MessageInfo::subject));
        columns.add(new Column("Enqueued", 140, m -> Formats.dateTime(m.enqueuedTime())));
        columns.add(new Column("Delivery #", 70, MessageInfo::deliveryCount));
        columns.add(new Column("Content type", 110, MessageInfo::contentType));
        columns.add(new Column("Session ID", 100, MessageInfo::sessionId));
        columns.add(new Column("Size", 70, m -> Formats.bytes(m.bodySize())));
        if (deadLetter) {
            columns.add(new Column("Dead-letter reason", 160, MessageInfo::deadLetterReason));
            columns.add(new Column("Error description", 200, MessageInfo::deadLetterDescription));
        }
        model.fireTableStructureChanged();
        for (int i = 0; i < columns.size(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(columns.get(i).width());
        }
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.setAutoResizeMode(JBTable.AUTO_RESIZE_OFF);
        table.getEmptyText().setText("No messages loaded");
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelected();
            }
        });

        // Toolbar
        JPanel toolbar = new JPanel(new WrapLayout(FlowLayout.LEFT, JBUI.scale(4), JBUI.scale(2)));
        toolbar.add(new JBLabel("Count:"));
        toolbar.add(count);
        toolbar.add(button("Peek", this::peek));
        toolbar.add(button("Receive & Delete…", this::receiveAndDelete));
        toolbar.add(button("Delete Selected…", this::deleteSelected));
        if (deadLetter) {
            toolbar.add(button("Resubmit Selected…", () -> resubmit(true)));
            toolbar.add(button("Resubmit All…", () -> resubmit(false)));
        }
        toolbar.add(button("Purge…", this::purge));
        info.setForeground(UIUtil.getContextHelpForeground());
        toolbar.add(info);
        add(toolbar, BorderLayout.NORTH);

        // Details
        body = new EditorTextField(EditorFactory.getInstance().createDocument(""), context.project(),
                PlainTextFileType.INSTANCE, true, false);
        formatJson.addActionListener(e -> showSelected());
        JPanel bodyBar = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(4), 0));
        bodyBar.add(formatJson);
        bodyBar.add(button("Copy Body", () -> CopyPasteManager.getInstance().setContents(new StringSelection(body.getText()))));
        bodyBar.add(button("Send as New Message…", this::resendSelected));
        JPanel bodyPanel = new JPanel(new BorderLayout());
        bodyPanel.add(bodyBar, BorderLayout.NORTH);
        bodyPanel.add(body, BorderLayout.CENTER);

        JBTabbedPane details = new JBTabbedPane();
        details.addTab("Body", bodyPanel);
        details.addTab("Properties", new JBScrollPane(properties));

        OnePixelSplitter splitter = new OnePixelSplitter(true, 0.45f);
        splitter.setFirstComponent(new JBScrollPane(table));
        splitter.setSecondComponent(details);
        add(splitter, BorderLayout.CENTER);
    }

    private static JButton button(String text, Runnable action) {
        JButton b = new JButton(text);
        b.addActionListener(e -> action.run());
        return b;
    }

    private String queueName() {
        return (deadLetter ? "dead-letter queue of " : "") + ref;
    }

    private int requestedCount() {
        try {
            count.commitEdit();
        } catch (java.text.ParseException ignored) {
            // alten Wert behalten
        }
        return (Integer) count.getValue();
    }

    private boolean confirm(String title, String message, String okText) {
        return MessageDialogBuilder.yesNo(title, message).yesText(okText).noText("Cancel")
                .icon(Messages.getWarningIcon()).ask(context.project());
    }

    private void peek() {
        int max = requestedCount();
        Background.run(context.project(), "Peek " + queueName(), () -> context.service().peek(ref, deadLetter, max), list -> {
            model.setMessages(list);
            info.setText(list.size() + " message(s) – peek, nothing was changed");
            context.entityChanged(ref);
        });
    }

    private void receiveAndDelete() {
        int max = requestedCount();
        if (!confirm("Receive & Delete", "Receive up to " + max + " message(s) from " + queueName()
                + " and delete them PERMANENTLY?", "Receive & Delete")) {
            return;
        }
        Background.run(context.project(), "Receive & delete " + queueName(),
                () -> context.service().receiveAndDelete(ref, deadLetter, max), list -> {
                    model.setMessages(list);
                    info.setText(list.size() + " message(s) received and deleted");
                    context.entityChanged(ref);
                });
    }

    private void deleteSelected() {
        Set<Long> seqs = selectedSequenceNumbers();
        if (seqs.isEmpty()) {
            return;
        }
        String extra = deadLetter ? "" : "\n\nNote: Other messages are briefly locked and released again; "
                + "their delivery count increases.";
        if (!confirm("Delete Messages", "Delete " + seqs.size() + " selected message(s) from " + queueName() + "?"
                + extra, "Delete")) {
            return;
        }
        Background.run(context.project(), "Deleting messages in " + queueName(),
                () -> context.service().deleteMessages(ref, deadLetter, seqs), deleted -> {
                    model.remove(seqs);
                    info.setText(deleted + " of " + seqs.size() + " message(s) deleted");
                    context.entityChanged(ref);
                });
    }

    private void resubmit(boolean selectedOnly) {
        Set<Long> seqs = selectedOnly ? selectedSequenceNumbers() : null;
        if (selectedOnly && seqs.isEmpty()) {
            return;
        }
        String what = selectedOnly ? seqs.size() + " selected dead-letter message(s)" : "ALL dead-letter messages";
        String target = ref.type() == EntityType.SUBSCRIPTION
                ? "topic '" + ref.topic() + "' (all matching subscriptions will receive them again!)"
                : "queue '" + ref.name() + "'";
        if (!confirm("Resubmit", "Send " + what + " back to " + target
                + " and remove them from the dead-letter queue?", "Resubmit")) {
            return;
        }
        Background.run(context.project(), "Resubmitting from " + queueName(),
                () -> context.service().resubmitDeadLetters(ref, seqs), n -> {
                    if (seqs == null) {
                        model.setMessages(List.of());
                    } else {
                        model.remove(seqs);
                    }
                    info.setText(n + " message(s) resubmitted");
                    context.entityChanged(ref);
                });
    }

    private void purge() {
        if (!confirm("Purge", "Permanently delete ALL messages from " + queueName() + "?", "Delete All")) {
            return;
        }
        Background.run(context.project(), "Purging " + queueName(),
                () -> context.service().purge(ref, deadLetter, null), n -> {
                    model.setMessages(List.of());
                    info.setText(n + " message(s) deleted");
                    context.entityChanged(ref);
                });
    }

    private void resendSelected() {
        List<MessageInfo> selected = selectedMessages();
        if (selected.size() != 1) {
            return;
        }
        EntityRef target = ref.type() == EntityType.SUBSCRIPTION ? EntityRef.topic(ref.topic()) : ref;
        context.openSendDialog(target, selected.getFirst());
    }

    private List<MessageInfo> selectedMessages() {
        List<MessageInfo> list = new ArrayList<>();
        for (int row : table.getSelectedRows()) {
            list.add(model.messages.get(table.convertRowIndexToModel(row)));
        }
        return list;
    }

    private Set<Long> selectedSequenceNumbers() {
        Set<Long> seqs = new HashSet<>();
        selectedMessages().forEach(m -> seqs.add(m.sequenceNumber()));
        return seqs;
    }

    private void showSelected() {
        List<MessageInfo> selected = selectedMessages();
        if (selected.size() != 1) {
            body.setText("");
            properties.setProps(List.of());
            return;
        }
        MessageInfo m = selected.getFirst();
        String text = m.body() == null ? "" : m.body();
        boolean json = !m.binaryBody() && JsonPretty.looksLikeJson(text);
        if (json && formatJson.isSelected()) {
            text = JsonPretty.format(text);
        }
        body.setFileType(json ? FileTypeManager.getInstance().getFileTypeByExtension("json") : PlainTextFileType.INSTANCE);
        body.setText(text.replace("\r\n", "\n"));
        properties.setProps(m.allProperties());
    }

    private final class MessageModel extends AbstractTableModel {
        private List<MessageInfo> messages = new ArrayList<>();

        void setMessages(List<MessageInfo> list) {
            messages = new ArrayList<>(list);
            fireTableDataChanged();
        }

        void remove(Set<Long> seqs) {
            messages.removeIf(m -> seqs.contains(m.sequenceNumber()));
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return messages.size();
        }

        @Override
        public int getColumnCount() {
            return columns.size();
        }

        @Override
        public String getColumnName(int column) {
            return columns.get(column).title();
        }

        @Override
        public Object getValueAt(int row, int column) {
            Object value = columns.get(column).getter().apply(messages.get(row));
            return value == null ? "" : value;
        }
    }
}
