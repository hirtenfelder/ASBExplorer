package com.github.hirtenfelder.jsbe.intellij;

import com.github.hirtenfelder.jsbe.model.EntityRef;
import com.github.hirtenfelder.jsbe.model.MessageInfo;
import com.github.hirtenfelder.jsbe.service.ServiceBusService;
import com.intellij.openapi.project.Project;

/** Schnittstelle der Detailansichten zum Explorer. */
public interface ExplorerContext {

    Project project();

    ServiceBusService service();

    /** Nachrichtenzahlen einer Entity haben sich geändert. */
    void entityChanged(EntityRef ref);

    /** Öffnet den Sendedialog; {@code template} darf {@code null} sein. */
    void openSendDialog(EntityRef target, MessageInfo template);

    void createSubscription(String topic);

    void deleteEntity(EntityRef ref);
}
