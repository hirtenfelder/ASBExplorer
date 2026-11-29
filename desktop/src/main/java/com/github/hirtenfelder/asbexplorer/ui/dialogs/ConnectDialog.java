package com.github.hirtenfelder.asbexplorer.ui.dialogs;

import com.github.hirtenfelder.asbexplorer.model.ConnectionInfo;
import com.github.hirtenfelder.asbexplorer.model.ConnectionOptions;
import com.github.hirtenfelder.asbexplorer.model.EntityType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Abfrage des Connection Strings (Namespace- oder Entity-Ebene). */
public final class ConnectDialog extends FormDialog<ConnectDialog.Result> {

    public record Result(ConnectionOptions options, boolean remember) {
    }

    private static final String TYPE_AUTO = "Detect automatically (requires Manage right)";
    private static final String TYPE_QUEUE = "Queue";
    private static final String TYPE_TOPIC = "Topic";

    private final PasswordField hidden = new PasswordField();
    private final TextField visible = new TextField();
    private final ComboBox<String> entityType = new ComboBox<>();
    private final TextField subscriptions;
    private final CheckBox remember;

    public ConnectDialog(Window owner, ConnectionOptions initial, boolean rememberInitial) {
        super(owner, "Connect", "Connect to an Azure Service Bus namespace or a single queue/topic",
                "Connect");

        visible.textProperty().bindBidirectional(hidden.textProperty());
        hidden.setText(initial == null ? "" : initial.connectionString());
        String prompt = "Endpoint=sb://<namespace>.servicebus.windows.net/;SharedAccessKeyName=…;SharedAccessKey=…[;EntityPath=…]";
        hidden.setPromptText(prompt);
        visible.setPromptText(prompt);
        visible.setVisible(false);
        hidden.setPrefColumnCount(60);
        addRow("Connection string:", new StackPane(hidden, visible));

        CheckBox show = addCheck("Show connection string", false);
        show.selectedProperty().addListener((obs, o, n) -> {
            visible.setVisible(n);
            hidden.setVisible(!n);
        });

        Label scopedHint = new Label("Only for connection strings with EntityPath (access to a single queue/topic):");
        scopedHint.getStyleClass().add("hint");
        addFullRow(scopedHint);

        entityType.getItems().addAll(TYPE_AUTO, TYPE_QUEUE, TYPE_TOPIC);
        entityType.setMaxWidth(Double.MAX_VALUE);
        entityType.setValue(initial == null || initial.entityType() == null ? TYPE_AUTO
                : initial.entityType() == EntityType.QUEUE ? TYPE_QUEUE : TYPE_TOPIC);
        addRow("Entity type:", entityType);

        subscriptions = addText("Subscriptions:",
                initial == null ? "" : String.join(", ", initial.subscriptions()),
                "only for topics without Manage right: comma-separated names, e.g. billing, audit");

        // Felder nur aktiv, wenn der Connection String einen EntityPath enthält
        Runnable updateEnabled = () -> {
            boolean scoped = hasEntityPath(hidden.getText());
            entityType.setDisable(!scoped);
            subscriptions.setDisable(!scoped || TYPE_QUEUE.equals(entityType.getValue()));
        };
        hidden.textProperty().addListener((obs, o, n) -> updateEnabled.run());
        entityType.valueProperty().addListener((obs, o, n) -> updateEnabled.run());
        updateEnabled.run();

        remember = addCheck("Remember connection", rememberInitial);

        Label hint = new Label("Note: Saved connection strings are stored unencrypted in the user's Java preferences.");
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        addFullRow(hint);

        setOnShown(e -> hidden.requestFocus());
    }

    private static boolean hasEntityPath(String cs) {
        return cs != null && cs.toLowerCase(Locale.ROOT).contains("entitypath=");
    }

    @Override
    protected Result buildResult() {
        String cs = hidden.getText() == null ? "" : hidden.getText().strip();
        ConnectionInfo info = ConnectionInfo.parse(cs); // validiert, wirft IllegalArgumentException
        EntityType type = null;
        List<String> subs = List.of();
        if (info.isEntityScoped()) {
            type = switch (entityType.getValue()) {
                case TYPE_QUEUE -> EntityType.QUEUE;
                case TYPE_TOPIC -> EntityType.TOPIC;
                default -> null;
            };
            if (type != EntityType.QUEUE) {
                subs = parseList(subscriptions.getText());
            }
        }
        return new Result(new ConnectionOptions(cs, type, subs), remember.isSelected());
    }

    static List<String> parseList(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.split("[,;\\s]+"))
                .map(String::strip)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }
}
