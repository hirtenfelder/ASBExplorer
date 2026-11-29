package com.github.hirtenfelder.asbexplorer.ui.dialogs;

import com.github.hirtenfelder.asbexplorer.util.Formats;
import javafx.scene.control.TextField;
import javafx.stage.Window;

public final class AddRuleDialog extends FormDialog<AddRuleDialog.Result> {

    public record Result(String name, String sqlFilter, String sqlAction) {
    }

    private final TextField name;
    private final TextField filter;
    private final TextField action;

    public AddRuleDialog(Window owner, String subscriptionPath) {
        super(owner, "New rule", "New SQL rule for " + subscriptionPath, "Create");
        name = addText("Name:", "", "e.g. OnlyInvoices");
        filter = addText("SQL filter:", "1=1", "e.g. sys.Label = 'invoice' AND priority > 3");
        action = addText("SQL action:", "", "optional, e.g. SET processed = 'true'");
        setOnShown(e -> name.requestFocus());
    }

    @Override
    protected Result buildResult() {
        return new Result(requireText(name, "Name"), requireText(filter, "SQL filter"),
                Formats.emptyToNull(action.getText()));
    }
}
