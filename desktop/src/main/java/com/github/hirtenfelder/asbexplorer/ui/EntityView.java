package com.github.hirtenfelder.asbexplorer.ui;

import com.github.hirtenfelder.asbexplorer.model.EntityRef;
import com.github.hirtenfelder.asbexplorer.model.EntityType;
import com.github.hirtenfelder.asbexplorer.model.Prop;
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
                ? "Subscription of topic " + ref.topic() : ref.type().displayName());
        subtitle.getStyleClass().add("subtitle");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox header = new HBox(title, subtitle, spacer);
        header.getStyleClass().add("entity-header");

        Button refresh = new Button("Refresh");
        refresh.setOnAction(e -> reload());
        header.getChildren().add(refresh);
        if (ref.isSendable()) {
            Button send = new Button("Send message…");
            send.setOnAction(e -> host.openSendDialog(ref, null));
            header.getChildren().add(send);
        }
        if (ref.type() == EntityType.TOPIC) {
            Button newSub = new Button("New subscription…");
            newSub.setOnAction(e -> host.openCreateSubscriptionDialog(ref.name()));
            header.getChildren().add(newSub);
        }
        Button delete = new Button("Delete…");
        delete.setOnAction(e -> host.deleteEntity(ref));
        header.getChildren().add(delete);
        setTop(header);

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().add(new Tab("Properties", properties));
        if (ref.type() == EntityType.SUBSCRIPTION) {
            rules = new RulesView(host, ref);
            tabs.getTabs().add(new Tab("Rules", rules));
        }
        if (ref.isReceivable()) {
            tabs.getTabs().add(new Tab("Messages", new MessageBrowser(host, ref, false)));
            tabs.getTabs().add(new Tab("Dead-letter", new MessageBrowser(host, ref, true)));
        }
        setCenter(tabs);
        reload();
    }

    public EntityRef ref() {
        return ref;
    }

    public void reload() {
        host.runner().runQuietly("Loading properties of " + ref, () -> host.service().describe(ref), properties::setProps,
                t -> properties.setProps(List.of(
                        Prop.of("Name", ref.path()),
                        Prop.of("Properties unavailable", TaskRunner.describeFailure(t)),
                        Prop.of("Note", "Sending/receiving messages still works with the 'Send' "
                                + "or 'Listen' right."))));
        if (rules != null) {
            rules.load();
        }
        host.entityChanged(ref);
    }
}
