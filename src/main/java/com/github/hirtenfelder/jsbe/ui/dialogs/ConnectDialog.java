package com.github.hirtenfelder.jsbe.ui.dialogs;

import com.github.hirtenfelder.jsbe.model.ConnectionInfo;
import com.github.hirtenfelder.jsbe.model.ConnectionOptions;
import com.github.hirtenfelder.jsbe.model.EntityType;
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

    private static final String TYPE_AUTO = "Automatisch erkennen (benötigt Manage-Recht)";
    private static final String TYPE_QUEUE = "Queue";
    private static final String TYPE_TOPIC = "Topic";

    private final PasswordField hidden = new PasswordField();
    private final TextField visible = new TextField();
    private final ComboBox<String> entityType = new ComboBox<>();
    private final TextField subscriptions;
    private final CheckBox remember;

    public ConnectDialog(Window owner, ConnectionOptions initial, boolean rememberInitial) {
        super(owner, "Verbinden", "Mit einem Azure-Service-Bus-Namespace oder einer einzelnen Queue/einem Topic verbinden",
                "Verbinden");

        visible.textProperty().bindBidirectional(hidden.textProperty());
        hidden.setText(initial == null ? "" : initial.connectionString());
        String prompt = "Endpoint=sb://<namespace>.servicebus.windows.net/;SharedAccessKeyName=…;SharedAccessKey=…[;EntityPath=…]";
        hidden.setPromptText(prompt);
        visible.setPromptText(prompt);
        visible.setVisible(false);
        hidden.setPrefColumnCount(60);
        addRow("Connection String:", new StackPane(hidden, visible));

        CheckBox show = addCheck("Connection String anzeigen", false);
        show.selectedProperty().addListener((obs, o, n) -> {
            visible.setVisible(n);
            hidden.setVisible(!n);
        });

        Label scopedHint = new Label("Nur für Connection Strings mit EntityPath (Zugriff auf eine einzelne Queue/ein Topic):");
        scopedHint.getStyleClass().add("hint");
        addFullRow(scopedHint);

        entityType.getItems().addAll(TYPE_AUTO, TYPE_QUEUE, TYPE_TOPIC);
        entityType.setMaxWidth(Double.MAX_VALUE);
        entityType.setValue(initial == null || initial.entityType() == null ? TYPE_AUTO
                : initial.entityType() == EntityType.QUEUE ? TYPE_QUEUE : TYPE_TOPIC);
        addRow("Entity-Typ:", entityType);

        subscriptions = addText("Subscriptions:",
                initial == null ? "" : String.join(", ", initial.subscriptions()),
                "nur bei Topics ohne Manage-Recht: Namen kommagetrennt, z.B. billing, audit");

        // Felder nur aktiv, wenn der Connection String einen EntityPath enthält
        Runnable updateEnabled = () -> {
            boolean scoped = hasEntityPath(hidden.getText());
            entityType.setDisable(!scoped);
            subscriptions.setDisable(!scoped || TYPE_QUEUE.equals(entityType.getValue()));
        };
        hidden.textProperty().addListener((obs, o, n) -> updateEnabled.run());
        entityType.valueProperty().addListener((obs, o, n) -> updateEnabled.run());
        updateEnabled.run();

        remember = addCheck("Verbindung merken", rememberInitial);

        Label hint = new Label("Hinweis: Gemerkte Connection Strings werden unverschlüsselt in den Java Preferences "
                + "des Benutzers gespeichert.");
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
