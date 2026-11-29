package com.github.hirtenfelder.asbexplorer.intellij;

import com.github.hirtenfelder.asbexplorer.intellij.dialogs.AddRuleDialog;
import com.github.hirtenfelder.asbexplorer.model.EntityRef;
import com.github.hirtenfelder.asbexplorer.service.ServiceBusService.RuleInfo;
import com.github.hirtenfelder.asbexplorer.util.Errors;
import com.intellij.openapi.ui.MessageDialogBuilder;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.table.JBTable;
import com.intellij.util.ui.JBUI;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

/** Regeln (Filter/Actions) einer Subscription. */
final class RulesPanel extends JPanel {

    private final ExplorerContext context;
    private final EntityRef ref;
    private final RuleModel model = new RuleModel();
    private final JBTable table = new JBTable(model);

    RulesPanel(ExplorerContext context, EntityRef ref) {
        super(new BorderLayout());
        this.context = context;
        this.ref = ref;
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(4), JBUI.scale(2)));
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> load());
        JButton add = new JButton("Add Rule…");
        add.addActionListener(e -> add());
        JButton delete = new JButton("Delete Rule…");
        delete.addActionListener(e -> delete());
        toolbar.add(refresh);
        toolbar.add(add);
        toolbar.add(delete);
        add(toolbar, BorderLayout.NORTH);
        add(new JBScrollPane(table), BorderLayout.CENTER);
    }

    void load() {
        Background.runQuietly(context.project(), "Loading rules of " + ref,
                () -> context.service().listRules(ref.topic(), ref.name()),
                rules -> {
                    table.getEmptyText().setText("No rules – the subscription receives no messages");
                    model.setRules(rules);
                },
                t -> {
                    model.setRules(List.of());
                    table.getEmptyText().setText("Rules unavailable: " + Errors.describe(t));
                });
    }

    private void add() {
        new AddRuleDialog(context.project(), ref.path()).showAndGetResult().ifPresent(r ->
                Background.run(context.project(), "Creating rule " + r.name(), () -> {
                    context.service().createSqlRule(ref.topic(), ref.name(), r.name(), r.sqlFilter(), r.sqlAction());
                    return null;
                }, ignored -> load()));
    }

    private void delete() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return;
        }
        RuleInfo rule = model.rules.get(table.convertRowIndexToModel(row));
        if (!MessageDialogBuilder.yesNo("Delete Rule", "Delete rule '" + rule.name() + "' of " + ref + "?")
                .yesText("Delete").noText("Cancel").ask(context.project())) {
            return;
        }
        Background.run(context.project(), "Deleting rule " + rule.name(), () -> {
            context.service().deleteRule(ref.topic(), ref.name(), rule.name());
            return null;
        }, ignored -> load());
    }

    private static final class RuleModel extends AbstractTableModel {
        private List<RuleInfo> rules = new ArrayList<>();

        void setRules(List<RuleInfo> list) {
            rules = new ArrayList<>(list);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return rules.size();
        }

        @Override
        public int getColumnCount() {
            return 3;
        }

        @Override
        public String getColumnName(int column) {
            return switch (column) {
                case 0 -> "Name";
                case 1 -> "Filter";
                default -> "Action";
            };
        }

        @Override
        public Object getValueAt(int row, int column) {
            RuleInfo r = rules.get(row);
            return switch (column) {
                case 0 -> r.name();
                case 1 -> r.filter();
                default -> r.action();
            };
        }
    }
}
