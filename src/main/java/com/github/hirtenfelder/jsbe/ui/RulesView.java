package com.github.hirtenfelder.jsbe.ui;

import com.github.hirtenfelder.jsbe.model.EntityRef;
import com.github.hirtenfelder.jsbe.service.ServiceBusService.RuleInfo;
import com.github.hirtenfelder.jsbe.ui.dialogs.AddRuleDialog;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;

import java.util.List;
import java.util.function.Function;

/** Regeln (Filter/Actions) einer Subscription. */
public final class RulesView extends BorderPane {

    private final Host host;
    private final EntityRef ref;
    private final TableView<RuleInfo> table = new TableView<>();

    public RulesView(Host host, EntityRef ref) {
        this.host = host;
        this.ref = ref;

        table.getColumns().add(column("Name", 160, RuleInfo::name));
        table.getColumns().add(column("Filter", 420, RuleInfo::filter));
        table.getColumns().add(column("Action", 260, RuleInfo::action));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("Keine Regeln – die Subscription erhält keine Nachrichten"));

        Button refresh = new Button("Aktualisieren");
        refresh.setOnAction(e -> load());
        Button add = new Button("Regel hinzufügen…");
        add.setOnAction(e -> add());
        Button delete = new Button("Regel löschen…");
        delete.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        delete.setOnAction(e -> delete());
        setTop(new ToolBar(refresh, add, delete));
        setCenter(table);
    }

    private static TableColumn<RuleInfo, String> column(String title, double width, Function<RuleInfo, String> getter) {
        TableColumn<RuleInfo, String> col = new TableColumn<>(title);
        col.setCellValueFactory(c -> new ReadOnlyStringWrapper(getter.apply(c.getValue())));
        col.setPrefWidth(width);
        return col;
    }

    public void load() {
        host.runner().runQuietly("Regeln laden für " + ref, () -> host.service().listRules(ref.topic(), ref.name()),
                (List<RuleInfo> rules) -> {
                    table.setPlaceholder(new Label("Keine Regeln – die Subscription erhält keine Nachrichten"));
                    table.setItems(FXCollections.observableArrayList(rules));
                },
                t -> {
                    table.getItems().clear();
                    table.setPlaceholder(new Label("Regeln nicht verfügbar: " + TaskRunner.describeFailure(t)));
                });
    }

    private void add() {
        new AddRuleDialog(host.window(), ref.path()).showAndWait().ifPresent(r ->
                host.runner().run("Regel anlegen " + r.name(),
                        () -> {
                            host.service().createSqlRule(ref.topic(), ref.name(), r.name(), r.sqlFilter(), r.sqlAction());
                            return null;
                        },
                        ignored -> load()));
    }

    private void delete() {
        RuleInfo rule = table.getSelectionModel().getSelectedItem();
        if (rule == null || !Dialogs.confirm(host.window(), "Regel löschen",
                "Regel '" + rule.name() + "' von " + ref + " löschen?", "Löschen")) {
            return;
        }
        host.runner().run("Regel löschen " + rule.name(),
                () -> {
                    host.service().deleteRule(ref.topic(), ref.name(), rule.name());
                    return null;
                },
                ignored -> load());
    }
}
