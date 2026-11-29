package com.github.hirtenfelder.asbexplorer.ui.dialogs;

import com.azure.messaging.servicebus.administration.models.CreateTopicOptions;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.stage.Window;

import java.time.Duration;

public final class CreateTopicDialog extends FormDialog<CreateTopicDialog.Result> {

    public record Result(String name, CreateTopicOptions options) {
    }

    private final TextField name;
    private final ComboBox<String> maxSize;
    private final TextField defaultTtl;
    private final TextField autoDelete;
    private final CheckBox duplicateDetection;
    private final TextField duplicateWindow;
    private final CheckBox partitioning;
    private final CheckBox ordering;
    private final CheckBox batched;

    public CreateTopicDialog(Window owner) {
        super(owner, "New topic", "Create a new topic", "Create");
        name = addText("Name:", "", "e.g. events");
        maxSize = addRow("Max size (MB):", CreateQueueDialog.sizeCombo());
        defaultTtl = addText("Default Message TTL:", "", "empty = default (unlimited)");
        autoDelete = addText("Auto Delete On Idle:", "", "empty = never");
        duplicateDetection = addCheck("Duplicate detection", false);
        duplicateWindow = addText("Duplicate detection window:", "00:10:00", "hh:mm:ss");
        duplicateWindow.disableProperty().bind(duplicateDetection.selectedProperty().not());
        partitioning = addCheck("Partitioning", false);
        ordering = addCheck("Support ordering", false);
        batched = addCheck("Batched Operations", true);
        setOnShown(e -> name.requestFocus());
    }

    @Override
    protected Result buildResult() {
        String n = requireText(name, "Name");
        CreateTopicOptions o = new CreateTopicOptions();
        o.setMaxSizeInMegabytes(CreateQueueDialog.sizeValue(maxSize));
        Duration ttl = duration(defaultTtl, "Default Message TTL");
        if (ttl != null) {
            o.setDefaultMessageTimeToLive(ttl);
        }
        Duration idle = duration(autoDelete, "Auto Delete On Idle");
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
