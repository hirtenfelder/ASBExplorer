package com.github.hirtenfelder.asbexplorer.ui;

import com.github.hirtenfelder.asbexplorer.model.Prop;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

import java.util.List;

/** Zweispaltige Tabelle für Name/Wert-Paare. */
public final class PropertyTable extends TableView<Prop> {

    public PropertyTable() {
        TableColumn<Prop, String> name = new TableColumn<>("Property");
        name.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().name()));
        name.setPrefWidth(240);
        TableColumn<Prop, String> value = new TableColumn<>("Value");
        value.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().value()));
        value.setPrefWidth(420);
        getColumns().setAll(List.of(name, value));
        setColumnResizePolicy(CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        setPlaceholder(new Label("No data"));

        MenuItem copy = new MenuItem("Copy value");
        copy.setOnAction(e -> {
            Prop selected = getSelectionModel().getSelectedItem();
            if (selected != null) {
                ClipboardContent content = new ClipboardContent();
                content.putString(selected.value());
                Clipboard.getSystemClipboard().setContent(content);
            }
        });
        setContextMenu(new ContextMenu(copy));
    }

    public void setProps(List<Prop> props) {
        setItems(FXCollections.observableArrayList(props));
    }
}
