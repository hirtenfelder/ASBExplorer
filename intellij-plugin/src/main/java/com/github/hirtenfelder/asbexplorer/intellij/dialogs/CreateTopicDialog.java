package com.github.hirtenfelder.asbexplorer.intellij.dialogs;

import com.azure.messaging.servicebus.administration.models.CreateTopicOptions;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBTextField;

import javax.swing.JComponent;
import java.time.Duration;

public final class CreateTopicDialog extends FormDialog<CreateTopicDialog.Result> {

    public record Result(String name, CreateTopicOptions options) {
    }

    private final JBTextField name;
    private final ComboBox<String> maxSize;
    private final JBTextField defaultTtl;
    private final JBTextField autoDelete;
    private final JBCheckBox duplicateDetection;
    private final JBTextField duplicateWindow;
    private final JBCheckBox partitioning;
    private final JBCheckBox ordering;
    private final JBCheckBox batched;

    public CreateTopicDialog(Project project) {
        super(project, "New Topic", "Create");
        name = text("Name:", "", "e.g. events");
        maxSize = sizeCombo("Max size (MB):");
        defaultTtl = text("Default message TTL:", "", "empty = default (unlimited)");
        autoDelete = text("Auto delete on idle:", "", "empty = never");
        duplicateDetection = check("Duplicate detection", false);
        duplicateWindow = text("Duplicate detection window:", "00:10:00", "hh:mm:ss");
        duplicateWindow.setEnabled(false);
        duplicateDetection.addActionListener(e -> duplicateWindow.setEnabled(duplicateDetection.isSelected()));
        partitioning = check("Partitioning", false);
        ordering = check("Support ordering", false);
        batched = check("Batched operations", true);
        init();
    }

    @Override
    public JComponent getPreferredFocusedComponent() {
        return name;
    }

    @Override
    protected Result buildResult() {
        String n = required(name, "Name");
        CreateTopicOptions o = new CreateTopicOptions();
        o.setMaxSizeInMegabytes(sizeValue(maxSize));
        Duration ttl = duration(defaultTtl, "Default message TTL");
        if (ttl != null) {
            o.setDefaultMessageTimeToLive(ttl);
        }
        Duration idle = duration(autoDelete, "Auto delete on idle");
        if (idle != null) {
            o.setAutoDeleteOnIdle(idle);
        }
        o.setDuplicateDetectionRequired(duplicateDetection.isSelected());
        if (duplicateDetection.isSelected()) {
            Duration window = duration(duplicateWindow, "Duplicate detection window");
            if (window != null) {
                o.setDuplicateDetectionHistoryTimeWindow(window);
            }
        }
        o.setPartitioningEnabled(partitioning.isSelected());
        o.setOrderingSupported(ordering.isSelected());
        o.setBatchedOperationsEnabled(batched.isSelected());
        return new Result(n, o);
    }
}
