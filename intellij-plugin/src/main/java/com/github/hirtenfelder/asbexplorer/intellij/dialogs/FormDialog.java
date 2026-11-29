package com.github.hirtenfelder.asbexplorer.intellij.dialogs;

import com.github.hirtenfelder.asbexplorer.util.Formats;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.openapi.ui.ValidationInfo;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBTextField;
import com.intellij.util.ui.FormBuilder;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.Nullable;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import java.time.Duration;
import java.util.Optional;

/**
 * Basis für Eingabedialoge. Unterklassen fügen in ihrem Konstruktor Felder hinzu und rufen danach {@link #init()}.
 * Eine {@link IllegalArgumentException} aus {@link #buildResult()} wird als Validierungsfehler angezeigt.
 */
public abstract class FormDialog<R> extends DialogWrapper {

    protected final FormBuilder form = FormBuilder.createFormBuilder();
    private R result;

    protected FormDialog(Project project, String title, String okText) {
        super(project, true);
        setTitle(title);
        setOKButtonText(okText);
    }

    protected abstract R buildResult();

    /** Zeigt den Dialog; liefert das Ergebnis, wenn mit OK bestätigt. */
    public Optional<R> showAndGetResult() {
        return showAndGet() ? Optional.ofNullable(result) : Optional.empty();
    }

    @Override
    protected @Nullable JComponent createCenterPanel() {
        JPanel panel = form.getPanel();
        panel.setBorder(JBUI.Borders.empty(4));
        return panel;
    }

    @Override
    protected @Nullable ValidationInfo doValidate() {
        try {
            result = buildResult();
            return null;
        } catch (IllegalArgumentException e) {
            return new ValidationInfo(e.getMessage());
        }
    }

    protected JBTextField text(String label, String value, String hint) {
        JBTextField field = new JBTextField(value, 30);
        field.getEmptyText().setText(hint);
        form.addLabeledComponent(label, field);
        return field;
    }

    protected JBCheckBox check(String text, boolean selected) {
        JBCheckBox box = new JBCheckBox(text, selected);
        form.addComponent(box);
        return box;
    }

    protected JSpinner spinner(String label, int min, int max, int value) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, min, max, 1));
        form.addLabeledComponent(label, spinner);
        return spinner;
    }

    protected ComboBox<String> sizeCombo(String label) {
        ComboBox<String> combo = new ComboBox<>(new String[]{"1024", "2048", "3072", "4096", "5120"});
        combo.setEditable(true);
        form.addLabeledComponent(label, combo);
        return combo;
    }

    protected static String required(JBTextField field, String what) {
        String s = field.getText() == null ? "" : field.getText().strip();
        if (s.isEmpty()) {
            throw new IllegalArgumentException(what + " must not be empty.");
        }
        return s;
    }

    protected static int intValue(JSpinner spinner) {
        try {
            spinner.commitEdit();
        } catch (java.text.ParseException e) {
            throw new IllegalArgumentException("Invalid number: " + e.getMessage());
        }
        return (Integer) spinner.getValue();
    }

    protected static int sizeValue(ComboBox<String> combo) {
        Object item = combo.getEditor().getItem();
        try {
            int value = Integer.parseInt(String.valueOf(item).strip());
            if (value <= 0) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Max size must be a positive number.");
        }
    }

    protected static Duration duration(JBTextField field, String what) {
        try {
            return Formats.parseDuration(field.getText());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(what + ": " + e.getMessage());
        }
    }

    protected static String optional(JBTextField field) {
        return Formats.emptyToNull(field.getText());
    }
}
