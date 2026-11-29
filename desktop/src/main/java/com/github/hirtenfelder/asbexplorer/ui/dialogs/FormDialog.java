package com.github.hirtenfelder.asbexplorer.ui.dialogs;

import com.github.hirtenfelder.asbexplorer.ui.AppIcons;
import com.github.hirtenfelder.asbexplorer.ui.Dialogs;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.stage.Window;

/**
 * Basis für Eingabedialoge mit Formularraster. Validierung erfolgt in {@link #buildResult()}; eine
 * {@link IllegalArgumentException} verhindert das Schließen und wird angezeigt.
 */
public abstract class FormDialog<R> extends Dialog<R> {

    protected final GridPane grid = new GridPane();
    private int row;
    private R result;

    protected FormDialog(Window owner, String title, String header, String okLabel) {
        initOwner(owner);
        AppIcons.apply(this);
        setTitle(title);
        setHeaderText(header);
        setResizable(true);

        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(10));
        ColumnConstraints labels = new ColumnConstraints();
        labels.setMinWidth(170);
        ColumnConstraints fields = new ColumnConstraints();
        fields.setHgrow(Priority.ALWAYS);
        fields.setMinWidth(320);
        grid.getColumnConstraints().setAll(labels, fields);
        getDialogPane().setContent(grid);

        ButtonType ok = new ButtonType(okLabel, ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().setAll(ok, new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE));
        Button okButton = (Button) getDialogPane().lookupButton(ok);
        okButton.addEventFilter(ActionEvent.ACTION, e -> {
            try {
                result = buildResult();
            } catch (IllegalArgumentException ex) {
                Dialogs.error(getDialogPane().getScene().getWindow(), "Invalid input", ex.getMessage());
                e.consume();
            }
        });
        setResultConverter(bt -> bt == ok ? result : null);
    }

    protected abstract R buildResult();

    protected <N extends Node> N addRow(String label, N field) {
        Label l = new Label(label);
        l.setLabelFor(field);
        grid.add(l, 0, row);
        grid.add(field, 1, row);
        GridPane.setHgrow(field, Priority.ALWAYS);
        row++;
        return field;
    }

    protected <N extends Node> N addFullRow(N node) {
        grid.add(node, 0, row, 2, 1);
        row++;
        return node;
    }

    protected TextField addText(String label, String value, String prompt) {
        TextField field = new TextField(value);
        field.setPromptText(prompt);
        return addRow(label, field);
    }

    protected CheckBox addCheck(String text, boolean selected) {
        CheckBox box = new CheckBox(text);
        box.setSelected(selected);
        return addRow("", box);
    }

    protected Spinner<Integer> addSpinner(String label, int min, int max, int value) {
        Spinner<Integer> spinner = new Spinner<>(min, max, value);
        spinner.setEditable(true);
        spinner.setMaxWidth(Double.MAX_VALUE);
        return addRow(label, spinner);
    }

    protected static String requireText(TextField field, String what) {
        String s = field.getText() == null ? "" : field.getText().strip();
        if (s.isEmpty()) {
            throw new IllegalArgumentException(what + " must not be empty.");
        }
        return s;
    }

    /** Spinner übernehmen den getippten Wert erst bei Enter – hier explizit committen. */
    protected static int spinnerValue(Spinner<Integer> spinner, String what) {
        String text = spinner.getEditor().getText();
        try {
            int value = Integer.parseInt(text.strip());
            var factory = (javafx.scene.control.SpinnerValueFactory.IntegerSpinnerValueFactory) spinner.getValueFactory();
            if (value < factory.getMin() || value > factory.getMax()) {
                throw new IllegalArgumentException(what + " must be between " + factory.getMin() + " and "
                        + factory.getMax() + ".");
            }
            factory.setValue(value);
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(what + ": '" + text + "' is not a number.");
        }
    }

    protected static Integer parseIntOrNull(String text, String what) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(text.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(what + ": '" + text + "' is not a number.");
        }
    }

    protected static java.time.Duration duration(TextField field, String what) {
        try {
            return com.github.hirtenfelder.asbexplorer.util.Formats.parseDuration(field.getText());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(what + ": " + e.getMessage());
        }
    }
}
