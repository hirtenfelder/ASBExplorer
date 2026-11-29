package com.github.hirtenfelder.asbexplorer.intellij;

import com.github.hirtenfelder.asbexplorer.model.Prop;
import com.intellij.ui.table.JBTable;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

/** Zweispaltige Tabelle für Name/Wert-Paare (Strg+C kopiert die markierten Zellen). */
public final class PropertiesTable extends JBTable {

    private final Model model;

    public PropertiesTable() {
        this(new Model());
    }

    private PropertiesTable(Model model) {
        super(model);
        this.model = model;
        getColumnModel().getColumn(0).setPreferredWidth(200);
        getColumnModel().getColumn(1).setPreferredWidth(400);
        getEmptyText().setText("No data");
        setStriped(true);
    }

    public void setProps(List<Prop> props) {
        model.props = new ArrayList<>(props);
        model.fireTableDataChanged();
    }

    private static final class Model extends AbstractTableModel {
        private List<Prop> props = new ArrayList<>();

        @Override
        public int getRowCount() {
            return props.size();
        }

        @Override
        public int getColumnCount() {
            return 2;
        }

        @Override
        public String getColumnName(int column) {
            return column == 0 ? "Property" : "Value";
        }

        @Override
        public Object getValueAt(int row, int column) {
            Prop p = props.get(row);
            return column == 0 ? p.name() : p.value();
        }
    }
}
