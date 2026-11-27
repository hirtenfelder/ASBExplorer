package com.github.hirtenfelder.jsbe.ui;

import com.github.hirtenfelder.jsbe.model.EntityRef;
import com.github.hirtenfelder.jsbe.model.EntityType;
import com.github.hirtenfelder.jsbe.model.MessageInfo;
import com.github.hirtenfelder.jsbe.util.Formats;
import com.github.hirtenfelder.jsbe.util.JsonPretty;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Orientation;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Separator;
import javafx.scene.control.Spinner;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToolBar;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** Anzeige und Bearbeitung der Nachrichten einer Queue/Subscription bzw. deren Dead-Letter-Queue. */
public final class MessageBrowser extends BorderPane {

    private final Host host;
    private final EntityRef ref;
    private final boolean deadLetter;
    private final ObservableList<MessageInfo> messages = FXCollections.observableArrayList();
    private final TableView<MessageInfo> table = new TableView<>(messages);
    private final TextArea body = new TextArea();
    private final CheckBox formatJson = new CheckBox("JSON formatieren");
    private final PropertyTable properties = new PropertyTable();
    private final Spinner<Integer> count = new Spinner<>(1, 100_000, 100);
    private final Label info = new Label();

    public MessageBrowser(Host host, EntityRef ref, boolean deadLetter) {
        this.host = host;
        this.ref = ref;
        this.deadLetter = deadLetter;

        buildTable();
        BooleanBinding noSelection = Bindings.isEmpty(table.getSelectionModel().getSelectedItems());
        BooleanBinding notSingle = Bindings.size(table.getSelectionModel().getSelectedItems()).isNotEqualTo(1);

        count.setEditable(true);
        count.setPrefWidth(100);

        Button peek = new Button("Peek");
        peek.setOnAction(e -> peek());
        Button receive = new Button("Receive & Delete…");
        receive.setOnAction(e -> receiveAndDelete());
        Button deleteSelected = new Button("Ausgewählte löschen…");
        deleteSelected.disableProperty().bind(noSelection);
        deleteSelected.setOnAction(e -> deleteSelected());
        Button purge = new Button("Alle löschen (Purge)…");
        purge.setOnAction(e -> purge());

        ToolBar toolbar = new ToolBar(new Label("Anzahl:"), count, peek, receive, new Separator(), deleteSelected);
        if (deadLetter) {
            Button resubmitSelected = new Button("Ausgewählte resubmitten…");
            resubmitSelected.disableProperty().bind(noSelection);
            resubmitSelected.setOnAction(e -> resubmit(true));
            Button resubmitAll = new Button("Alle resubmitten…");
            resubmitAll.setOnAction(e -> resubmit(false));
            toolbar.getItems().addAll(resubmitSelected, resubmitAll);
        }
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        toolbar.getItems().addAll(new Separator(), purge, spacer, info);
        setTop(toolbar);

        // Detailbereich
        body.setEditable(false);
        body.setWrapText(false);
        body.getStyleClass().add("mono");
        formatJson.setSelected(true);
        formatJson.selectedProperty().addListener((obs, o, n) -> showSelected());
        Button copyBody = new Button("Body kopieren");
        copyBody.disableProperty().bind(notSingle);
        copyBody.setOnAction(e -> copy(body.getText()));
        Button resend = new Button("Als neue Nachricht senden…");
        resend.disableProperty().bind(notSingle);
        resend.setOnAction(e -> resendSelected());
        HBox bodyBar = new HBox(8, new Label("Body"), formatJson, copyBody, resend);
        bodyBar.setStyle("-fx-padding: 4; -fx-alignment: center-left;");
        VBox bodyBox = new VBox(bodyBar, body);
        VBox.setVgrow(body, Priority.ALWAYS);

        SplitPane details = new SplitPane(bodyBox, properties);
        details.setDividerPositions(0.6);
        SplitPane main = new SplitPane(table, details);
        main.setOrientation(Orientation.VERTICAL);
        main.setDividerPositions(0.5);
        setCenter(main);

        table.getSelectionModel().getSelectedItems().addListener(
                (javafx.collections.ListChangeListener<MessageInfo>) c -> showSelected());

        ContextMenu menu = new ContextMenu();
        MenuItem miCopyId = new MenuItem("Message ID kopieren");
        miCopyId.setOnAction(e -> {
            MessageInfo m = table.getSelectionModel().getSelectedItem();
            if (m != null) {
                copy(m.messageId());
            }
        });
        MenuItem miResend = new MenuItem("Als neue Nachricht senden…");
        miResend.setOnAction(e -> resendSelected());
        MenuItem miDelete = new MenuItem("Löschen…");
        miDelete.setOnAction(e -> deleteSelected());
        menu.getItems().addAll(miCopyId, miResend, new SeparatorMenuItem(), miDelete);
        table.setContextMenu(menu);

        info.setText("Noch nicht geladen – „Peek“ klicken");
    }

    private void buildTable() {
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.setPlaceholder(new Label("Keine Nachrichten geladen"));
        table.getColumns().add(column("Seq #", 80, m -> m.sequenceNumber()));
        table.getColumns().add(column("Message ID", 220, MessageInfo::messageId));
        table.getColumns().add(column("Subject", 140, MessageInfo::subject));
        table.getColumns().add(column("Enqueued", 140, m -> Formats.dateTime(m.enqueuedTime())));
        table.getColumns().add(column("Delivery #", 75, m -> m.deliveryCount()));
        table.getColumns().add(column("Content Type", 120, MessageInfo::contentType));
        table.getColumns().add(column("Session ID", 110, MessageInfo::sessionId));
        table.getColumns().add(column("Größe", 80, m -> Formats.bytes(m.bodySize())));
        if (deadLetter) {
            table.getColumns().add(column("Dead-Letter-Grund", 180, MessageInfo::deadLetterReason));
            table.getColumns().add(column("Fehlerbeschreibung", 220, MessageInfo::deadLetterDescription));
        }
    }

    private static <T> TableColumn<MessageInfo, T> column(String title, double width, Function<MessageInfo, T> getter) {
        TableColumn<MessageInfo, T> col = new TableColumn<>(title);
        col.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(getter.apply(c.getValue())));
        col.setPrefWidth(width);
        return col;
    }

    private String queueName() {
        return (deadLetter ? "Dead-Letter-Queue von " : "") + ref;
    }

    private int requestedCount() {
        try {
            int value = Integer.parseInt(count.getEditor().getText().strip());
            count.getValueFactory().setValue(value);
            return Math.max(1, value);
        } catch (NumberFormatException e) {
            count.getEditor().setText(String.valueOf(count.getValue()));
            return count.getValue();
        }
    }

    private void peek() {
        int max = requestedCount();
        host.runner().run("Peek " + queueName(), () -> host.service().peek(ref, deadLetter, max), list -> {
            messages.setAll(list);
            info.setText(list.size() + " Nachricht(en) – Peek, nichts wurde verändert");
            host.entityChanged(ref);
        });
    }

    private void receiveAndDelete() {
        int max = requestedCount();
        if (!Dialogs.confirm(host.window(), "Receive & Delete",
                "Bis zu " + max + " Nachricht(en) aus der " + queueName() + " empfangen und dabei ENDGÜLTIG löschen?",
                "Empfangen & löschen")) {
            return;
        }
        host.runner().run("Receive & Delete " + queueName(),
                () -> host.service().receiveAndDelete(ref, deadLetter, max), list -> {
                    messages.setAll(list);
                    info.setText(list.size() + " Nachricht(en) empfangen und gelöscht");
                    host.entityChanged(ref);
                });
    }

    private void deleteSelected() {
        Set<Long> seqs = selectedSequenceNumbers();
        if (seqs.isEmpty()) {
            return;
        }
        String extra = deadLetter ? "" : "\n\nHinweis: Andere Nachrichten werden dabei kurz gesperrt und wieder "
                + "freigegeben; ihr Delivery Count erhöht sich.";
        if (!Dialogs.confirm(host.window(), "Nachrichten löschen",
                seqs.size() + " ausgewählte Nachricht(en) aus der " + queueName() + " löschen?" + extra, "Löschen")) {
            return;
        }
        host.runner().run("Löschen in " + queueName(), () -> host.service().deleteMessages(ref, deadLetter, seqs),
                deleted -> {
                    messages.removeIf(m -> seqs.contains(m.sequenceNumber()));
                    info.setText(deleted + " von " + seqs.size() + " Nachricht(en) gelöscht");
                    if (deleted < seqs.size()) {
                        Dialogs.info(host.window(), "Nachrichten löschen", deleted + " von " + seqs.size()
                                + " Nachricht(en) wurden gefunden und gelöscht. Die übrigen existieren nicht mehr "
                                + "oder waren gesperrt.");
                    }
                    host.entityChanged(ref);
                });
    }

    private void resubmit(boolean selectedOnly) {
        Set<Long> seqs = selectedOnly ? selectedSequenceNumbers() : null;
        String what = selectedOnly ? seqs.size() + " ausgewählte Dead-Letter-Nachricht(en)" : "ALLE Dead-Letter-Nachrichten";
        String target = ref.type() == EntityType.SUBSCRIPTION
                ? "das Topic '" + ref.topic() + "' (alle passenden Subscriptions erhalten sie erneut!)"
                : "die Queue '" + ref.name() + "'";
        if (!Dialogs.confirm(host.window(), "Resubmit", what + " an " + target
                + " zurücksenden und aus der Dead-Letter-Queue entfernen?", "Resubmit")) {
            return;
        }
        host.runner().run("Resubmit aus " + queueName(), () -> host.service().resubmitDeadLetters(ref, seqs), n -> {
            if (seqs == null) {
                messages.clear();
            } else {
                messages.removeIf(m -> seqs.contains(m.sequenceNumber()));
            }
            info.setText(n + " Nachricht(en) resubmitted");
            host.entityChanged(ref);
            if (ref.type() == EntityType.SUBSCRIPTION) {
                host.entityChanged(EntityRef.topic(ref.topic()));
            }
        });
    }

    private void purge() {
        if (!Dialogs.confirm(host.window(), "Purge",
                "ALLE Nachrichten aus der " + queueName() + " endgültig löschen?", "Alle löschen")) {
            return;
        }
        host.runner().run("Purge " + queueName(),
                () -> host.service().purge(ref, deadLetter, n -> host.runner().status("Purge " + queueName() + ": " + n + " gelöscht …")),
                n -> {
                    messages.clear();
                    info.setText(n + " Nachricht(en) gelöscht");
                    host.entityChanged(ref);
                });
    }

    private void resendSelected() {
        MessageInfo m = table.getSelectionModel().getSelectedItem();
        if (m == null) {
            return;
        }
        EntityRef target = ref.type() == EntityType.SUBSCRIPTION ? EntityRef.topic(ref.topic()) : ref;
        host.openSendDialog(target, m);
    }

    private Set<Long> selectedSequenceNumbers() {
        Set<Long> seqs = new HashSet<>();
        for (MessageInfo m : List.copyOf(table.getSelectionModel().getSelectedItems())) {
            seqs.add(m.sequenceNumber());
        }
        return seqs;
    }

    private void showSelected() {
        var selected = table.getSelectionModel().getSelectedItems();
        if (selected.size() != 1) {
            body.clear();
            properties.setProps(List.of());
            return;
        }
        MessageInfo m = selected.getFirst();
        String text = m.body();
        if (formatJson.isSelected() && !m.binaryBody() && JsonPretty.looksLikeJson(text)) {
            text = JsonPretty.format(text);
        }
        body.setText(text);
        properties.setProps(m.allProperties());
    }

    private static void copy(String text) {
        ClipboardContent content = new ClipboardContent();
        content.putString(text == null ? "" : text);
        Clipboard.getSystemClipboard().setContent(content);
    }
}
