package com.github.hirtenfelder.asbexplorer.intellij.dialogs;

import com.github.hirtenfelder.asbexplorer.model.EntityRef;
import com.github.hirtenfelder.asbexplorer.model.MessageInfo;
import com.github.hirtenfelder.asbexplorer.model.SendRequest;
import com.github.hirtenfelder.asbexplorer.util.Formats;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.ui.EditorTextField;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTextArea;
import com.intellij.ui.components.JBTextField;
import com.intellij.util.ui.JBUI;

import javax.swing.JComponent;
import javax.swing.JSpinner;

/** Nachricht senden. Der Body wird in einem IDE-Editor mit JSON-Hervorhebung bearbeitet. */
public final class SendMessageDialog extends FormDialog<SendRequest> {

    private final EditorTextField body;
    private final ComboBox<String> contentType = new ComboBox<>(new String[]{"application/json", "text/plain", "application/xml"});
    private final JBTextField messageId;
    private final JBTextField subject;
    private final JBTextField correlationId;
    private final JBTextField sessionId;
    private final JBTextField to;
    private final JBTextField replyTo;
    private final JBTextField ttl;
    private final JBTextField delay;
    private final JBTextArea properties = new JBTextArea(4, 40);
    private final JSpinner count;

    public SendMessageDialog(Project project, EntityRef target, MessageInfo template) {
        super(project, "Send Message to " + target, "Send");
        FileType json = FileTypeManager.getInstance().getFileTypeByExtension("json");
        String initialBody = template == null || template.binaryBody() ? "{\n  \n}" : template.body();
        body = new EditorTextField(EditorFactory.getInstance().createDocument(initialBody), project, json, false, false);
        body.setPreferredSize(JBUI.size(560, 220));
        form.addLabeledComponentFillVertically("Body:", body);

        contentType.setEditable(true);
        form.addLabeledComponent("Content type:", contentType);
        messageId = text("Message ID:", "", "empty = random UUID");
        subject = text("Subject (label):", "", "optional");
        correlationId = text("Correlation ID:", "", "optional");
        sessionId = text("Session ID:", "", "required for session-enabled entities");
        to = text("To:", "", "optional");
        replyTo = text("Reply to:", "", "optional");
        ttl = text("Time to live:", "", "empty = entity default, e.g. 01:00:00");
        delay = text("Delay delivery:", "", "empty = immediately, e.g. 00:05:00 (scheduled message)");
        properties.getEmptyText().setText("key=value (one per line)");
        form.addLabeledComponent("Application properties:", new JBScrollPane(properties));
        count = spinner("Count:", 1, 100_000, 1);

        if (template != null) {
            if (template.contentType() != null) {
                contentType.setSelectedItem(template.contentType());
            }
            subject.setText(nullToEmpty(template.subject()));
            correlationId.setText(nullToEmpty(template.correlationId()));
            sessionId.setText(nullToEmpty(template.sessionId()));
            to.setText(nullToEmpty(template.to()));
            replyTo.setText(nullToEmpty(template.replyTo()));
            properties.setText(Formats.formatProperties(template.applicationProperties()));
        }
        init();
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    @Override
    public JComponent getPreferredFocusedComponent() {
        return body;
    }

    @Override
    protected SendRequest buildResult() {
        return new SendRequest(
                body.getText(),
                Formats.emptyToNull(String.valueOf(contentType.getEditor().getItem())),
                optional(messageId),
                optional(subject),
                optional(correlationId),
                optional(sessionId),
                optional(to),
                optional(replyTo),
                duration(ttl, "Time to live"),
                duration(delay, "Delay delivery"),
                Formats.parseProperties(properties.getText()),
                intValue(count));
    }
}
