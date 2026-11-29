package com.github.hirtenfelder.asbexplorer.intellij.dialogs;

import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBTextField;

import javax.swing.JComponent;

public final class AddRuleDialog extends FormDialog<AddRuleDialog.Result> {

    public record Result(String name, String sqlFilter, String sqlAction) {
    }

    private final JBTextField name;
    private final JBTextField filter;
    private final JBTextField action;

    public AddRuleDialog(Project project, String subscriptionPath) {
        super(project, "New SQL Rule for " + subscriptionPath, "Create");
        name = text("Name:", "", "e.g. OnlyInvoices");
        filter = text("SQL filter:", "1=1", "e.g. sys.Label = 'invoice' AND priority > 3");
        action = text("SQL action:", "", "optional, e.g. SET processed = 'true'");
        init();
    }

    @Override
    public JComponent getPreferredFocusedComponent() {
        return name;
    }

    @Override
    protected Result buildResult() {
        return new Result(required(name, "Name"), required(filter, "SQL filter"), optional(action));
    }
}
