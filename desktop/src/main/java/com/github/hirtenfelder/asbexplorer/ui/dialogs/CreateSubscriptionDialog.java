package com.github.hirtenfelder.asbexplorer.ui.dialogs;

import com.azure.messaging.servicebus.administration.models.CreateSubscriptionOptions;
import com.github.hirtenfelder.asbexplorer.util.Formats;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.stage.Window;

import java.time.Duration;

public final class CreateSubscriptionDialog extends FormDialog<CreateSubscriptionDialog.Result> {

    /** @param sqlFilter optionaler SQL-Filter für die Standardregel, sonst {@code null} */
    public record Result(String topic, String name, CreateSubscriptionOptions options, String sqlFilter) {
    }

    private final String topic;
    private final TextField name;
    private final TextField lockDuration;
    private final Spinner<Integer> maxDelivery;
    private final TextField defaultTtl;
    private final TextField autoDelete;
    private final CheckBox session;
    private final CheckBox deadLetterOnExpiration;
    private final CheckBox deadLetterOnFilterError;
    private final CheckBox batched;
    private final TextField forwardTo;
    private final TextField forwardDlqTo;
    private final TextField sqlFilter;

    public CreateSubscriptionDialog(Window owner, String topic) {
        super(owner, "New subscription", "Create a new subscription for topic '" + topic + "'", "Create");
        this.topic = topic;
        name = addText("Name:", "", "e.g. billing");
        sqlFilter = addText("SQL filter:", "", "empty = all messages (1=1), e.g. sys.Label = 'invoice'");
        lockDuration = addText("Lock Duration:", "00:01:00", "hh:mm:ss");
        maxDelivery = addSpinner("Max Delivery Count:", 1, 2000, 10);
        defaultTtl = addText("Default Message TTL:", "", "empty = default");
        autoDelete = addText("Auto Delete On Idle:", "", "empty = never");
        session = addCheck("Requires session", false);
        deadLetterOnExpiration = addCheck("Dead lettering on expiration", false);
        deadLetterOnFilterError = addCheck("Dead lettering on filter errors", true);
        batched = addCheck("Batched Operations", true);
        forwardTo = addText("Forward To:", "", "optional");
        forwardDlqTo = addText("Forward Dead-Lettered To:", "", "optional");
        setOnShown(e -> name.requestFocus());
    }

    @Override
    protected Result buildResult() {
        String n = requireText(name, "Name");
        CreateSubscriptionOptions o = new CreateSubscriptionOptions();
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
        o.setDeadLetteringOnMessageExpiration(deadLetterOnExpiration.isSelected());
        o.setEnableDeadLetteringOnFilterEvaluationExceptions(deadLetterOnFilterError.isSelected());
        o.setBatchedOperationsEnabled(batched.isSelected());
        o.setForwardTo(Formats.emptyToNull(forwardTo.getText()));
        o.setForwardDeadLetteredMessagesTo(Formats.emptyToNull(forwardDlqTo.getText()));
        return new Result(topic, n, o, Formats.emptyToNull(sqlFilter.getText()));
    }
}
