package com.github.hirtenfelder.jsbe.ui.dialogs;

import com.github.hirtenfelder.jsbe.util.Formats;
import javafx.scene.control.TextField;
import javafx.stage.Window;

public final class AddRuleDialog extends FormDialog<AddRuleDialog.Result> {

    public record Result(String name, String sqlFilter, String sqlAction) {
    }

    private final TextField name;
    private final TextField filter;
    private final TextField action;

    public AddRuleDialog(Window owner, String subscriptionPath) {
        super(owner, "Neue Regel", "Neue SQL-Regel für " + subscriptionPath, "Anlegen");
        name = addText("Name:", "", "z.B. OnlyInvoices");
        filter = addText("SQL-Filter:", "1=1", "z.B. sys.Label = 'invoice' AND priority > 3");
        action = addText("SQL-Action:", "", "optional, z.B. SET processed = 'true'");
        setOnShown(e -> name.requestFocus());
    }

    @Override
    protected Result buildResult() {
        return new Result(requireText(name, "Name"), requireText(filter, "SQL-Filter"),
                Formats.emptyToNull(action.getText()));
    }
}
