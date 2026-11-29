package com.github.hirtenfelder.asbexplorer.intellij.dialogs;

import com.azure.messaging.servicebus.administration.models.CreateQueueOptions;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBTextField;

import javax.swing.JComponent;
import javax.swing.JSpinner;
import java.time.Duration;

public final class CreateQueueDialog extends FormDialog<CreateQueueDialog.Result> {

    public record Result(String name, CreateQueueOptions options) {
    }

    private final JBTextField name;
    private final ComboBox<String> maxSize;
    private final JBTextField lockDuration;
    private final JSpinner maxDelivery;
    private final JBTextField defaultTtl;
    private final JBTextField autoDelete;
    private final JBCheckBox session;
    private final JBCheckBox duplicateDetection;
    private final JBTextField duplicateWindow;
    private final JBCheckBox deadLetterOnExpiration;
    private final JBCheckBox partitioning;
    private final JBCheckBox batched;
    private final JBTextField forwardTo;
    private final JBTextField forwardDlqTo;

    public CreateQueueDialog(Project project) {
        super(project, "New Queue", "Create");
        name = text("Name:", "", "e.g. orders");
        maxSize = sizeCombo("Max size (MB):");
        lockDuration = text("Lock duration:", "00:01:00", "hh:mm:ss");
        maxDelivery = spinner("Max delivery count:", 1, 2000, 10);
        defaultTtl = text("Default message TTL:", "", "empty = default (unlimited), e.g. 14.00:00:00");
        autoDelete = text("Auto delete on idle:", "", "empty = never");
        session = check("Requires session", false);
        duplicateDetection = check("Duplicate detection", false);
        duplicateWindow = text("Duplicate detection window:", "00:10:00", "hh:mm:ss");
        duplicateWindow.setEnabled(false);
        duplicateDetection.addActionListener(e -> duplicateWindow.setEnabled(duplicateDetection.isSelected()));
        deadLetterOnExpiration = check("Dead lettering on expiration", false);
        partitioning = check("Partitioning", false);
        batched = check("Batched operations", true);
        forwardTo = text("Forward to:", "", "optional");
        forwardDlqTo = text("Forward dead-lettered to:", "", "optional");
        init();
    }

    @Override
    public JComponent getPreferredFocusedComponent() {
        return name;
    }

    @Override
    protected Result buildResult() {
        String n = required(name, "Name");
        CreateQueueOptions o = new CreateQueueOptions();
        o.setMaxSizeInMegabytes(sizeValue(maxSize));
        Duration lock = duration(lockDuration, "Lock duration");
        if (lock != null) {
            o.setLockDuration(lock);
        }
        o.setMaxDeliveryCount(intValue(maxDelivery));
        Duration ttl = duration(defaultTtl, "Default message TTL");
        if (ttl != null) {
            o.setDefaultMessageTimeToLive(ttl);
        }
        Duration idle = duration(autoDelete, "Auto delete on idle");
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
        o.setForwardTo(optional(forwardTo));
        o.setForwardDeadLetteredMessagesTo(optional(forwardDlqTo));
        return new Result(n, o);
    }
}
