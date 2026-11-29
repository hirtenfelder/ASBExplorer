package com.github.hirtenfelder.asbexplorer.intellij.dialogs;

import com.azure.messaging.servicebus.administration.models.CreateSubscriptionOptions;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBTextField;

import javax.swing.JComponent;
import javax.swing.JSpinner;
import java.time.Duration;

public final class CreateSubscriptionDialog extends FormDialog<CreateSubscriptionDialog.Result> {

    /** @param sqlFilter optionaler SQL-Filter für die Standardregel, sonst {@code null} */
    public record Result(String topic, String name, CreateSubscriptionOptions options, String sqlFilter) {
    }

    private final String topic;
    private final JBTextField name;
    private final JBTextField sqlFilter;
    private final JBTextField lockDuration;
    private final JSpinner maxDelivery;
    private final JBTextField defaultTtl;
    private final JBTextField autoDelete;
    private final JBCheckBox session;
    private final JBCheckBox deadLetterOnExpiration;
    private final JBCheckBox deadLetterOnFilterError;
    private final JBCheckBox batched;
    private final JBTextField forwardTo;
    private final JBTextField forwardDlqTo;

    public CreateSubscriptionDialog(Project project, String topic) {
        super(project, "New Subscription for Topic '" + topic + "'", "Create");
        this.topic = topic;
        name = text("Name:", "", "e.g. billing");
        sqlFilter = text("SQL filter:", "", "empty = all messages (1=1), e.g. sys.Label = 'invoice'");
        lockDuration = text("Lock duration:", "00:01:00", "hh:mm:ss");
        maxDelivery = spinner("Max delivery count:", 1, 2000, 10);
        defaultTtl = text("Default message TTL:", "", "empty = default");
        autoDelete = text("Auto delete on idle:", "", "empty = never");
        session = check("Requires session", false);
        deadLetterOnExpiration = check("Dead lettering on expiration", false);
        deadLetterOnFilterError = check("Dead lettering on filter errors", true);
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
        CreateSubscriptionOptions o = new CreateSubscriptionOptions();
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
        o.setDeadLetteringOnMessageExpiration(deadLetterOnExpiration.isSelected());
        o.setEnableDeadLetteringOnFilterEvaluationExceptions(deadLetterOnFilterError.isSelected());
        o.setBatchedOperationsEnabled(batched.isSelected());
        o.setForwardTo(optional(forwardTo));
        o.setForwardDeadLetteredMessagesTo(optional(forwardDlqTo));
        return new Result(topic, n, o, optional(sqlFilter));
    }
}
