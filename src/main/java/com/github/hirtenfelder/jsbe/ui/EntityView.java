package com.github.hirtenfelder.jsbe.ui;

import com.github.hirtenfelder.jsbe.model.EntityRef;
import com.github.hirtenfelder.jsbe.model.EntityType;
import com.github.hirtenfelder.jsbe.model.Prop;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.List;

/** Detailansicht einer Queue, eines Topics oder einer Subscription. */
public final class EntityView extends BorderPane {

    private final Host host;
    private final EntityRef ref;
    private final PropertyTable properties = new PropertyTable();
    private RulesView rules;

    public EntityView(Host host, EntityRef ref) {
        this.host = host;
        this.ref = ref;

        Label title = new Label(ref.name());
        title.getStyleClass().add("title");
        Label subtitle = new Label(ref.type() == EntityType.SUBSCRIPTION
                ? "Subscription von Topic " + ref.topic() : ref.type().displayName());
        subtitle.getStyleClass().add("subtitle");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox header = new HBox(title, subtitle, spacer);
        header.getStyleClass().add("entity-header");

        Button refresh = new Button("Aktualisieren");
        refresh.setOnAction(e -> reload());
        header.getChildren().add(refresh);
        if (ref.isSendable()) {
            Button send = new Button("Nachricht senden…");
            send.setOnAction(e -> host.openSendDialog(ref, null));
            header.getChildren().add(send);
        }
        if (ref.type() == EntityType.TOPIC) {
            Button newSub = new Button("Neue Subscription…");
            newSub.setOnAction(e -> host.openCreateSubscriptionDialog(ref.name()));
            header.getChildren().add(newSub);
        }
        Button delete = new Button("Löschen…");
        delete.setOnAction(e -> host.deleteEntity(ref));
        header.getChildren().add(delete);
        setTop(header);

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().add(new Tab("Eigenschaften", properties));
        if (ref.type() == EntityType.SUBSCRIPTION) {
            rules = new RulesView(host, ref);
            tabs.getTabs().add(new Tab("Regeln", rules));
        }
        if (ref.isReceivable()) {
            tabs.getTabs().add(new Tab("Nachrichten", new MessageBrowser(host, ref, false)));
            tabs.getTabs().add(new Tab("Dead-Letter", new MessageBrowser(host, ref, true)));
        }
        setCenter(tabs);
        reload();
    }

    public EntityRef ref() {
        return ref;
    }

    public void reload() {
        host.runner().runQuietly("Eigenschaften laden für " + ref, () -> host.service().describe(ref), properties::setProps,
                t -> properties.setProps(List.of(
                        Prop.of("Name", ref.path()),
                        Prop.of("Eigenschaften nicht verfügbar", TaskRunner.describeFailure(t)),
                        Prop.of("Hinweis", "Nachrichten senden/empfangen funktioniert mit den Rechten 'Send' "
                                + "bzw. 'Listen' trotzdem."))));
        if (rules != null) {
            rules.load();
        }
        host.entityChanged(ref);
    }
}
