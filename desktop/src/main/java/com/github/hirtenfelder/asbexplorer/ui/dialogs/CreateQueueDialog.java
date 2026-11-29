package com.github.hirtenfelder.asbexplorer.ui.dialogs;

import com.azure.messaging.servicebus.administration.models.CreateQueueOptions;
import com.github.hirtenfelder.asbexplorer.util.Formats;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.stage.Window;

import java.time.Duration;

public final class CreateQueueDialog extends FormDialog<CreateQueueDialog.Result> {

    public record Result(String name, CreateQueueOptions options) {
    }

    private final TextField name;
    private final ComboBox<String> maxSize;
    private final TextField lockDuration;
    private final Spinner<Integer> maxDelivery;
    private final TextField defaultTtl;
    private final TextField autoDelete;
    private final CheckBox session;
    private final CheckBox duplicateDetection;
    private final TextField duplicateWindow;
    private final CheckBox deadLetterOnExpiration;
    private final CheckBox partitioning;
    private final CheckBox batched;
    private final TextField forwardTo;
    private final TextField forwardDlqTo;

    public CreateQueueDialog(Window owner) {
        super(owner, "New queue", "Create a new queue", "Create");
        name = addText("Name:", "", "e.g. orders");
        maxSize = addRow("Max size (MB):", sizeCombo());
        lockDuration = addText("Lock Duration:", "00:01:00", "hh:mm:ss");
        maxDelivery = addSpinner("Max Delivery Count:", 1, 2000, 10);
        defaultTtl = addText("Default Message TTL:", "", "empty = default (unlimited), e.g. 14.00:00:00");
        autoDelete = addText("Auto Delete On Idle:", "", "empty = never");
        session = addCheck("Requires session", false);
        duplicateDetection = addCheck("Duplicate detection", false);
        duplicateWindow = addText("Duplicate detection window:", "00:10:00", "hh:mm:ss");
        duplicateWindow.disableProperty().bind(duplicateDetection.selectedProperty().not());
        deadLetterOnExpiration = addCheck("Dead lettering on expiration", false);
        partitioning = addCheck("Partitioning", false);
        batched = addCheck("Batched Operations", true);
        forwardTo = addText("Forward To:", "", "optional");
        forwardDlqTo = addText("Forward Dead-Lettered To:", "", "optional");
        setOnShown(e -> name.requestFocus());
    }

    static ComboBox<String> sizeCombo() {
        ComboBox<String> combo = new ComboBox<>();
        combo.getItems().addAll("1024", "2048", "3072", "4096", "5120");
        combo.setEditable(true);
        combo.setValue("1024");
        combo.setMaxWidth(Double.MAX_VALUE);
        return combo;
    }

    static int sizeValue(ComboBox<String> combo) {
        Integer v = parseIntOrNull(combo.getEditor().getText(), "Max size");
        if (v == null || v <= 0) {
            throw new IllegalArgumentException("Max size must be a positive number.");
        }
        return v;
    }

    @Override
    protected Result buildResult() {
        String n = requireText(name, "Name");
        CreateQueueOptions o = new CreateQueueOptions();
        o.setMaxSizeInMegabytes(sizeValue(maxSize));
        Duration lock = duration(lockDuration, "Lock Duration");
        if (lock != null) {
            o.setLockDuration(lock);
        }
        o.setMaxDeliveryCount(spinnerValue(maxDelivery, "Max Delivery Count"));
        Duration ttl = duration(defaultTtl, "Default Message TTL");
        if (ttl != null) {
            o.setDefaultMessageTimeToLive(ttl);
        }
        Duration idle = duration(autoDelete, "Auto Delete On Idle");
        if (idle != null) {
            o.setAutoDeleteOnIdle(idle);
        }
        o.setSessionRequired(session.isSelected());
        o.setDuplicateDetectionRequired(duplicateDetection.isSelected());
        if (duplicateDetection.isSelected()) {
            Duration window = duration(duplicateWindow, "Duplicate detection window");
            if (window != null) {
                o.setDuplicateDetectionHistoryTimeWindow(window);
            }
        }
        o.setDeadLetteringOnMessageExpiration(deadLetterOnExpiration.isSelected());
        o.setPartitioningEnabled(partitioning.isSelected());
        o.setBatchedOperationsEnabled(batched.isSelected());
        o.setForwardTo(Formats.emptyToNull(forwardTo.getText()));
        o.setForwardDeadLetteredMessagesTo(Formats.emptyToNull(forwardDlqTo.getText()));
        return new Result(n, o);
    }
}
