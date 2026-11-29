package com.github.hirtenfelder.asbexplorer.ui.dialogs;

import com.github.hirtenfelder.asbexplorer.model.EntityRef;
import com.github.hirtenfelder.asbexplorer.model.MessageInfo;
import com.github.hirtenfelder.asbexplorer.model.SendRequest;
import com.github.hirtenfelder.asbexplorer.util.Formats;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Map;

public final class SendMessageDialog extends FormDialog<SendRequest> {

    private final TextArea body = new TextArea();
    private final ComboBox<String> contentType = new ComboBox<>();
    private final TextField messageId;
    private final TextField subject;
    private final TextField correlationId;
    private final TextField sessionId;
    private final TextField to;
    private final TextField replyTo;
    private final TextField ttl;
    private final TextField delay;
    private final TextArea properties = new TextArea();
    private final Spinner<Integer> count;

    public SendMessageDialog(Window owner, EntityRef target, MessageInfo template) {
        super(owner, "Send message", "Send a message to " + target, "Send");

        body.setPrefRowCount(10);
        body.setPrefColumnCount(60);
        body.getStyleClass().add("mono");
        VBox.setVgrow(body, Priority.ALWAYS);
        addRow("Body:", body);

        contentType.getItems().addAll("application/json", "text/plain", "application/xml");
        contentType.setEditable(true);
        contentType.setMaxWidth(Double.MAX_VALUE);
        contentType.setValue("application/json");
        addRow("Content Type:", contentType);

        messageId = addText("Message ID:", "", "empty = random UUID");
        subject = addText("Subject (Label):", "", "optional");
        correlationId = addText("Correlation ID:", "", "optional");
        sessionId = addText("Session ID:", "", "required for session-enabled entities");
        to = addText("To:", "", "optional");
        replyTo = addText("Reply To:", "", "optional");
        ttl = addText("Time To Live:", "", "empty = entity default, e.g. 01:00:00");
        delay = addText("Delay delivery:", "", "empty = immediately, e.g. 00:05:00 (scheduled message)");

        properties.setPrefRowCount(4);
        properties.setPromptText("key=value (one per line)");
        properties.getStyleClass().add("mono");
        addRow("Application Properties:", properties);

        count = addSpinner("Count:", 1, 100_000, 1);

        if (template != null) {
            body.setText(template.binaryBody() ? "" : template.body());
            if (template.contentType() != null) {
                contentType.setValue(template.contentType());
            }
            subject.setText(nullToEmpty(template.subject()));
            correlationId.setText(nullToEmpty(template.correlationId()));
            sessionId.setText(nullToEmpty(template.sessionId()));
            to.setText(nullToEmpty(template.to()));
            replyTo.setText(nullToEmpty(template.replyTo()));
            properties.setText(Formats.formatProperties(template.applicationProperties()));
        }
        setOnShown(e -> body.requestFocus());
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    @Override
    protected SendRequest buildResult() {
        Map<String, Object> props = Formats.parseProperties(properties.getText());
        String ct = contentType.getEditor().getText();
        return new SendRequest(
                body.getText(),
                Formats.emptyToNull(ct),
                Formats.emptyToNull(messageId.getText()),
                Formats.emptyToNull(subject.getText()),
                Formats.emptyToNull(correlationId.getText()),
                Formats.emptyToNull(sessionId.getText()),
                Formats.emptyToNull(to.getText()),
                Formats.emptyToNull(replyTo.getText()),
                duration(ttl, "Time To Live"),
                duration(delay, "Delay delivery"),
                props,
                spinnerValue(count, "Count"));
    }
}
