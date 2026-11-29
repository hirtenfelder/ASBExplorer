package com.github.hirtenfelder.asbexplorer.intellij;

import com.github.hirtenfelder.asbexplorer.model.EntityRef;
import com.github.hirtenfelder.asbexplorer.model.MessageInfo;
import com.github.hirtenfelder.asbexplorer.service.ServiceBusService;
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
