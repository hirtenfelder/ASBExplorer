package com.github.hirtenfelder.jsbe.ui;

import com.github.hirtenfelder.jsbe.model.EntityRef;
import com.github.hirtenfelder.jsbe.model.MessageInfo;
import com.github.hirtenfelder.jsbe.service.ServiceBusService;
import javafx.stage.Window;

/** Schnittstelle der Detailansichten zum Hauptfenster. */
public interface Host {

    ServiceBusService service();

    TaskRunner runner();

    Window window();

    /** Nachrichtenzahlen o.ä. einer Entity haben sich geändert. */
    void entityChanged(EntityRef ref);

    /** Entity wurde gelöscht. */
    void entityDeleted(EntityRef ref);

    /** Öffnet den Sendedialog; {@code template} darf {@code null} sein. */
    void openSendDialog(EntityRef target, MessageInfo template);

    void openCreateSubscriptionDialog(String topic);

    void deleteEntity(EntityRef ref);
}
