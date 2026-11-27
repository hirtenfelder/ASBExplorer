package com.github.hirtenfelder.jsbe.ui;

import com.azure.messaging.servicebus.administration.models.NamespaceProperties;
import com.github.hirtenfelder.jsbe.App;
import com.github.hirtenfelder.jsbe.model.ConnectionInfo;
import com.github.hirtenfelder.jsbe.model.ConnectionOptions;
import com.github.hirtenfelder.jsbe.model.EntityCounts;
import com.github.hirtenfelder.jsbe.model.EntityRef;
import com.github.hirtenfelder.jsbe.model.EntityType;
import com.github.hirtenfelder.jsbe.model.MessageInfo;
import com.github.hirtenfelder.jsbe.model.Prop;
import com.github.hirtenfelder.jsbe.service.ServiceBusService;
import com.github.hirtenfelder.jsbe.service.ServiceBusService.QueueEntry;
import com.github.hirtenfelder.jsbe.service.ServiceBusService.Snapshot;
import com.github.hirtenfelder.jsbe.service.ServiceBusService.SubscriptionEntry;
import com.github.hirtenfelder.jsbe.service.ServiceBusService.TopicEntry;
import com.github.hirtenfelder.jsbe.ui.NodeData.Kind;
import com.github.hirtenfelder.jsbe.ui.dialogs.ConnectDialog;
import com.github.hirtenfelder.jsbe.ui.dialogs.CreateQueueDialog;
import com.github.hirtenfelder.jsbe.ui.dialogs.CreateSubscriptionDialog;
import com.github.hirtenfelder.jsbe.ui.dialogs.CreateTopicDialog;
import com.github.hirtenfelder.jsbe.ui.dialogs.SendMessageDialog;
import com.github.hirtenfelder.jsbe.util.Formats;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ToolBar;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/** Hauptfenster: Entity-Baum links, Detailansicht rechts. */
public final class MainWindow implements Host {

    private static final String PREF_CONNECTION = "connectionString";
    private static final String PREF_ENTITY_TYPE = "entityType";
    private static final String PREF_SUBSCRIPTIONS = "subscriptions";
    private static final String PREF_MANUAL_ENTITIES = "manualEntities";

    private final Stage stage;
    private final Preferences prefs = Preferences.userNodeForPackage(MainWindow.class);
    private final BorderPane root = new BorderPane();
    private final TreeView<NodeData> tree = new TreeView<>();
    private final TextField filter = new TextField();
    private final StackPane detail = new StackPane();
    private final Label statusLabel = new Label("Nicht verbunden");
    private final ProgressIndicator progress = new ProgressIndicator();
    private final TaskRunner runner;
    private final BooleanProperty connected = new SimpleBooleanProperty(false);
    /** Verbunden mit Namespace-Rechten (nicht nur auf eine einzelne Entity beschränkt). */
    private final BooleanProperty namespaceAccess = new SimpleBooleanProperty(false);
    /** Manuell hinzugefügte Entities (wenn sie mangels Manage-Recht nicht aufgelistet werden können). */
    private final Set<EntityRef> manualEntities = new LinkedHashSet<>();

    private final Map<EntityRef, TreeItem<NodeData>> items = new HashMap<>();
    private final Map<EntityRef, EntityCounts> counts = new HashMap<>();
    private ServiceBusService service;
    private Snapshot snapshot;
    /** Zähler, um veraltete Ergebnisse nach einem Verbindungswechsel zu verwerfen. */
    private int connectionGeneration;

    public MainWindow(Stage stage) {
        this.stage = stage;
        this.runner = new TaskRunner(statusLabel, progress, stage);
        migrateLegacyPreferences();
        buildUi();
        showPlaceholder("Nicht verbunden. Über „Verbinden…“ einen Connection String eingeben.");
    }

    /** Frühere Package-Namen, deren Einstellungen beim ersten Start übernommen werden. */
    private static final List<String> LEGACY_PREFERENCE_NODES = List.of("com/github/hirtenfelder/ui", "de/jsbe/ui");

    /** Übernimmt Einstellungen aus früheren Package-Namen (einmalig, der jüngste Eintrag gewinnt). */
    private void migrateLegacyPreferences() {
        try {
            if (prefs.keys().length > 0) {
                return;
            }
            Preferences userRoot = Preferences.userRoot();
            for (String path : LEGACY_PREFERENCE_NODES) {
                if (!userRoot.nodeExists(path)) {
                    continue;
                }
                Preferences legacy = userRoot.node(path);
                if (prefs.keys().length == 0) {
                    for (String key : legacy.keys()) {
                        prefs.put(key, legacy.get(key, ""));
                    }
                }
                legacy.removeNode();
            }
            prefs.flush();
        } catch (BackingStoreException | IllegalStateException e) {
            // nicht kritisch - der Benutzer muss sich dann neu verbinden
        }
    }

    public Parent root() {
        return root;
    }

    // ------------------------------------------------------------------ Aufbau

    private void buildUi() {
        MenuItem connect = new MenuItem("Verbinden…");
        connect.setAccelerator(new KeyCodeCombination(KeyCode.O, KeyCombination.SHORTCUT_DOWN));
        connect.setOnAction(e -> showConnectDialog());
        MenuItem disconnect = new MenuItem("Trennen");
        disconnect.setOnAction(e -> disconnect());
        MenuItem forget = new MenuItem("Gemerkten Connection String löschen");
        forget.setOnAction(e -> {
            forgetConnection();
            statusLabel.setText("Gemerkter Connection String gelöscht");
        });
        MenuItem exit = new MenuItem("Beenden");
        exit.setOnAction(e -> stage.close());
        Menu file = new Menu("Datei", null, connect, disconnect, new SeparatorMenuItem(), forget,
                new SeparatorMenuItem(), exit);

        MenuItem refresh = new MenuItem("Aktualisieren");
        refresh.setAccelerator(new KeyCodeCombination(KeyCode.F5));
        refresh.setOnAction(e -> refresh());
        MenuItem newQueue = new MenuItem("Neue Queue…");
        newQueue.setOnAction(e -> createQueue());
        MenuItem newTopic = new MenuItem("Neues Topic…");
        newTopic.setOnAction(e -> createTopic());
        newQueue.disableProperty().bind(namespaceAccess.not());
        newTopic.disableProperty().bind(namespaceAccess.not());
        Menu entities = new Menu("Entities", null, refresh, new SeparatorMenuItem(), newQueue, newTopic);

        MenuItem about = new MenuItem("Über");
        about.setOnAction(e -> Dialogs.about(stage));
        Menu help = new Menu("Hilfe", null, about);

        MenuBar menuBar = new MenuBar(file, entities, help);

        Button bConnect = new Button("Verbinden…");
        bConnect.setOnAction(e -> showConnectDialog());
        Button bRefresh = new Button("Aktualisieren");
        bRefresh.setOnAction(e -> refresh());
        Button bQueue = new Button("Neue Queue…");
        bQueue.setOnAction(e -> createQueue());
        Button bTopic = new Button("Neues Topic…");
        bTopic.setOnAction(e -> createTopic());
        ToolBar toolBar = new ToolBar(bConnect, bRefresh, bQueue, bTopic);
        bRefresh.disableProperty().bind(connected.not());
        bQueue.disableProperty().bind(namespaceAccess.not());
        bTopic.disableProperty().bind(namespaceAccess.not());

        root.setTop(new VBox(menuBar, toolBar));

        // Baum
        filter.setPromptText("Filter (Name enthält …)");
        filter.textProperty().addListener((obs, o, n) -> rebuildTree());
        tree.setShowRoot(true);
        tree.setCellFactory(tv -> new EntityTreeCell());
        tree.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> onSelection(n));
        VBox left = new VBox(4, filter, tree);
        left.setStyle("-fx-padding: 4;");
        VBox.setVgrow(tree, Priority.ALWAYS);

        SplitPane split = new SplitPane(left, detail);
        split.setDividerPositions(0.27);
        SplitPane.setResizableWithParent(left, false);
        root.setCenter(split);

        // Statusleiste
        progress.setPrefSize(16, 16);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox status = new HBox(8, statusLabel, spacer, progress);
        status.setAlignment(Pos.CENTER_LEFT);
        status.getStyleClass().add("status-bar");
        root.setBottom(status);
    }

    private final class EntityTreeCell extends TreeCell<NodeData> {
        @Override
        protected void updateItem(NodeData item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setContextMenu(null);
                return;
            }
            setText(item.label());
            Label badge = new Label(switch (item.kind()) {
                case NAMESPACE -> "NS";
                case QUEUES, TOPICS -> "▤";
                case QUEUE -> "Q";
                case TOPIC -> "T";
                case SUBSCRIPTION -> "S";
            });
            badge.getStyleClass().addAll("badge", switch (item.kind()) {
                case NAMESPACE -> "badge-ns";
                case QUEUES, TOPICS -> "badge-folder";
                case QUEUE -> "badge-queue";
                case TOPIC -> "badge-topic";
                case SUBSCRIPTION -> "badge-sub";
            });
            setGraphic(badge);
            setContextMenu(contextMenuFor(item));
        }
    }

    private ContextMenu contextMenuFor(NodeData node) {
        List<MenuItem> menu = new ArrayList<>();
        switch (node.kind()) {
            case NAMESPACE -> {
                menu.add(item("Aktualisieren", this::refresh));
                menu.add(item("Neue Queue…", this::createQueue));
                menu.add(item("Neues Topic…", this::createTopic));
            }
            case QUEUES -> {
                menu.add(item("Vorhandene Queue hinzufügen…", () -> addManualEntity(EntityType.QUEUE, null)));
                menu.add(item("Neue Queue…", this::createQueue));
                menu.add(item("Aktualisieren", this::refresh));
            }
            case TOPICS -> {
                menu.add(item("Vorhandenes Topic hinzufügen…", () -> addManualEntity(EntityType.TOPIC, null)));
                menu.add(item("Neues Topic…", this::createTopic));
                menu.add(item("Aktualisieren", this::refresh));
            }
            case QUEUE -> {
                menu.add(item("Nachricht senden…", () -> openSendDialog(node.ref(), null)));
                menu.add(new SeparatorMenuItem());
                menu.add(item("Queue löschen…", () -> deleteEntity(node.ref())));
            }
            case TOPIC -> {
                menu.add(item("Nachricht senden…", () -> openSendDialog(node.ref(), null)));
                menu.add(item("Neue Subscription…", () -> openCreateSubscriptionDialog(node.ref().name())));
                menu.add(item("Vorhandene Subscription hinzufügen…",
                        () -> addManualEntity(EntityType.SUBSCRIPTION, node.ref().name())));
                menu.add(new SeparatorMenuItem());
                menu.add(item("Topic löschen…", () -> deleteEntity(node.ref())));
            }
            case SUBSCRIPTION -> {
                menu.add(item("Nachricht an Topic senden…",
                        () -> openSendDialog(EntityRef.topic(node.ref().topic()), null)));
                menu.add(new SeparatorMenuItem());
                menu.add(item("Subscription löschen…", () -> deleteEntity(node.ref())));
            }
        }
        if (node.ref() != null && manualEntities.contains(node.ref())) {
            menu.add(new SeparatorMenuItem());
            menu.add(item("Aus Ansicht entfernen", () -> removeManualEntity(node.ref())));
        }
        return new ContextMenu(menu.toArray(MenuItem[]::new));
    }

    private static MenuItem item(String text, Runnable action) {
        MenuItem mi = new MenuItem(text);
        mi.setOnAction(e -> action.run());
        return mi;
    }

    // ------------------------------------------------------------------ Verbindung

    public void showConnectDialog() {
        String remembered = prefs.get(PREF_CONNECTION, "");
        ConnectionOptions initial = rememberedOptions(remembered);
        new ConnectDialog(stage, initial, !remembered.isEmpty()).showAndWait().ifPresent(result -> {
            ConnectionOptions options = result.options();
            if (result.remember()) {
                if (!options.connectionString().equals(prefs.get(PREF_CONNECTION, null))) {
                    prefs.remove(PREF_MANUAL_ENTITIES); // gehören zur bisherigen Verbindung
                }
                prefs.put(PREF_CONNECTION, options.connectionString());
                if (options.entityType() == null) {
                    prefs.remove(PREF_ENTITY_TYPE);
                } else {
                    prefs.put(PREF_ENTITY_TYPE, options.entityType().name());
                }
                prefs.put(PREF_SUBSCRIPTIONS, String.join(",", options.subscriptions()));
            } else {
                forgetConnection();
            }
            connect(options);
        });
    }

    private ConnectionOptions rememberedOptions(String connectionString) {
        EntityType type = null;
        try {
            String t = prefs.get(PREF_ENTITY_TYPE, null);
            type = t == null ? null : EntityType.valueOf(t);
        } catch (IllegalArgumentException ignored) {
            // ungültiger gespeicherter Wert
        }
        List<String> subs = List.of(prefs.get(PREF_SUBSCRIPTIONS, "").split(",")).stream()
                .map(String::strip)
                .filter(x -> !x.isEmpty())
                .toList();
        return new ConnectionOptions(connectionString, type == EntityType.SUBSCRIPTION ? null : type, subs);
    }

    private void forgetConnection() {
        prefs.remove(PREF_CONNECTION);
        prefs.remove(PREF_ENTITY_TYPE);
        prefs.remove(PREF_SUBSCRIPTIONS);
        prefs.remove(PREF_MANUAL_ENTITIES);
    }

    /** Gemerkte manuelle Entities, sofern sie zum angegebenen Connection String gehören. */
    private Set<EntityRef> rememberedManualEntities(String connectionString) {
        Set<EntityRef> result = new LinkedHashSet<>();
        if (!connectionString.equals(prefs.get(PREF_CONNECTION, null))) {
            return result;
        }
        for (String line : prefs.get(PREF_MANUAL_ENTITIES, "").split("\\R")) {
            if (!line.isBlank()) {
                try {
                    result.add(EntityRef.decode(line.strip()));
                } catch (IllegalArgumentException ignored) {
                    // ungültiger Eintrag
                }
            }
        }
        return result;
    }

    /** Speichert die manuellen Entities, falls die aktuelle Verbindung gemerkt ist. */
    private void persistManualEntities() {
        if (service != null && service.info().connectionString().equals(prefs.get(PREF_CONNECTION, null))) {
            prefs.put(PREF_MANUAL_ENTITIES, String.join("\n", manualEntities.stream().map(EntityRef::encode).toList()));
        }
    }

    private void connect(ConnectionOptions options) {
        int generation = ++connectionGeneration;
        runner.run("Verbinden", () -> {
            ServiceBusService svc = new ServiceBusService(options);
            return new Object[]{svc, svc.loadSnapshot()};
        }, result -> {
            if (generation != connectionGeneration) {
                return;
            }
            service = (ServiceBusService) result[0];
            Snapshot loaded = (Snapshot) result[1];
            connected.set(true);
            namespaceAccess.set(!service.isEntityScoped() && !loaded.listingDenied());
            manualEntities.clear();
            manualEntities.addAll(rememberedManualEntities(options.connectionString()));
            String where = service.isEntityScoped()
                    ? service.info().host() + " / " + service.scopedEntity()
                    : service.info().host();
            stage.setTitle(App.TITLE + " – " + where);
            filter.clear();
            applySnapshot(loaded);
            // Bei Entity-Verbindungen gleich die Entity anzeigen
            EntityRef scoped = service.scopedEntity();
            if (scoped != null && items.containsKey(scoped)) {
                selectRef(scoped);
            } else {
                tree.getSelectionModel().select(tree.getRoot());
            }
            statusLabel.setText("Verbunden mit " + where + (loaded.listingDenied() ? " (ohne Manage-Recht)" : ""));
            if (loaded.listingDenied() && manualEntities.isEmpty()) {
                Dialogs.info(stage, "Eingeschränkter Zugriff", "Der Schlüssel hat kein Recht 'Manage'. Queues und "
                        + "Topics können daher nicht aufgelistet werden.\n\n"
                        + "Vorhandene Entities per Rechtsklick auf „Queues“ bzw. „Topics“ → „Vorhandene … hinzufügen…“ "
                        + "eintragen. Senden (Recht 'Send') und Empfangen (Recht 'Listen') funktionieren dann wie gewohnt."
                        + "\n\nBei gemerkter Verbindung werden die Einträge mitgespeichert.");
            }
        });
    }

    private void disconnect() {
        connectionGeneration++;
        service = null;
        connected.set(false);
        namespaceAccess.set(false);
        manualEntities.clear();
        snapshot = null;
        items.clear();
        counts.clear();
        tree.setRoot(null);
        stage.setTitle(App.TITLE);
        statusLabel.setText("Nicht verbunden");
        showPlaceholder("Nicht verbunden.");
    }

    private boolean requireConnection() {
        if (service == null) {
            Dialogs.error(stage, "Nicht verbunden", "Bitte zuerst mit einem Namespace verbinden.");
            return false;
        }
        return true;
    }

    private boolean requireNamespaceAccess() {
        if (snapshot != null && snapshot.listingDenied()) {
            Dialogs.error(stage, "Nicht möglich", "Der Schlüssel der aktuellen Verbindung hat kein Recht 'Manage'. "
                    + "Zum Anlegen wird ein Schlüssel mit Manage-Recht benötigt.");
            return false;
        }
        if (service.isEntityScoped()) {
            Dialogs.error(stage, "Nicht möglich", "Die aktuelle Verbindung ist auf "
                    + service.scopedEntity() + " beschränkt. Zum Anlegen wird ein Namespace-Connection-String benötigt.");
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ Baum

    private void refresh() {
        if (!requireConnection()) {
            return;
        }
        int generation = connectionGeneration;
        ServiceBusService svc = service;
        runner.run("Entities laden", svc::loadSnapshot, s -> {
            if (generation == connectionGeneration) {
                applySnapshot(s);
                if (detail.getChildren().size() == 1 && detail.getChildren().getFirst() instanceof EntityView ev) {
                    ev.reload();
                }
            }
        });
    }

    private void applySnapshot(Snapshot s) {
        snapshot = withManualEntities(s);
        s = snapshot;
        counts.clear();
        for (QueueEntry q : s.queues()) {
            counts.put(EntityRef.queue(q.name()), q.counts());
        }
        for (TopicEntry t : s.topics()) {
            for (SubscriptionEntry sub : t.subscriptions()) {
                counts.put(EntityRef.subscription(t.name(), sub.name()), sub.counts());
            }
        }
        rebuildTree();
    }

    /** Ergänzt manuell hinzugefügte Entities, die im Snapshot fehlen. */
    private Snapshot withManualEntities(Snapshot s) {
        if (manualEntities.isEmpty()) {
            return s;
        }
        // Queues
        List<QueueEntry> queues = new ArrayList<>(s.queues());
        Set<String> knownQueues = new HashSet<>();
        queues.forEach(q -> knownQueues.add(q.name()));
        for (EntityRef ref : manualEntities) {
            if (ref.type() == EntityType.QUEUE && knownQueues.add(ref.name())) {
                queues.add(new QueueEntry(ref.name(), counts.getOrDefault(ref, EntityCounts.UNKNOWN)));
            }
        }
        // Topics (auch implizit über manuelle Subscriptions)
        Map<String, List<SubscriptionEntry>> topics = new java.util.LinkedHashMap<>();
        for (TopicEntry t : s.topics()) {
            topics.put(t.name(), new ArrayList<>(t.subscriptions()));
        }
        for (EntityRef ref : manualEntities) {
            if (ref.type() == EntityType.TOPIC) {
                topics.computeIfAbsent(ref.name(), k -> new ArrayList<>());
            } else if (ref.type() == EntityType.SUBSCRIPTION) {
                List<SubscriptionEntry> subs = topics.computeIfAbsent(ref.topic(), k -> new ArrayList<>());
                if (subs.stream().noneMatch(x -> x.name().equals(ref.name()))) {
                    subs.add(new SubscriptionEntry(ref.topic(), ref.name(), counts.getOrDefault(ref, EntityCounts.UNKNOWN)));
                }
            }
        }
        List<TopicEntry> topicEntries = topics.entrySet().stream()
                .map(e -> new TopicEntry(e.getKey(), List.copyOf(e.getValue())))
                .toList();
        return new Snapshot(List.copyOf(queues), topicEntries, s.listingDenied());
    }

    private void addManualEntity(EntityType type, String topic) {
        if (!requireConnection()) {
            return;
        }
        String what = switch (type) {
            case QUEUE -> "einer vorhandenen Queue";
            case TOPIC -> "eines vorhandenen Topics";
            case SUBSCRIPTION -> "einer vorhandenen Subscription von Topic '" + topic + "'";
        };
        TextInputDialog dialog = new TextInputDialog();
        dialog.initOwner(stage);
        AppIcons.apply(dialog);
        dialog.setTitle(type.displayName() + " hinzufügen");
        dialog.setHeaderText("Name " + what + ".\n"
                + "Nützlich, wenn Entities mangels Manage-Recht nicht aufgelistet werden können.");
        dialog.setContentText("Name:");
        dialog.showAndWait().map(String::strip).filter(n -> !n.isEmpty()).ifPresent(name -> {
            EntityRef ref = type == EntityType.SUBSCRIPTION
                    ? EntityRef.subscription(topic, name)
                    : new EntityRef(type, name, null);
            manualEntities.add(ref);
            persistManualEntities();
            applySnapshot(snapshot);
            selectRef(ref);
            entityChanged(ref);
        });
    }

    private void removeManualEntity(EntityRef ref) {
        manualEntities.remove(ref);
        if (ref.type() == EntityType.TOPIC) {
            manualEntities.removeIf(r -> r.type() == EntityType.SUBSCRIPTION && r.topic().equals(ref.name()));
        }
        persistManualEntities();
        refresh();
    }

    private void rebuildTree() {
        if (snapshot == null || service == null) {
            return;
        }
        // Zustand merken
        Set<EntityRef> expanded = new HashSet<>();
        boolean queuesExpanded = true;
        boolean topicsExpanded = true;
        TreeItem<NodeData> oldRoot = tree.getRoot();
        if (oldRoot != null) {
            for (TreeItem<NodeData> folder : oldRoot.getChildren()) {
                if (folder.getValue().kind() == Kind.QUEUES) {
                    queuesExpanded = folder.isExpanded();
                } else if (folder.getValue().kind() == Kind.TOPICS) {
                    topicsExpanded = folder.isExpanded();
                    for (TreeItem<NodeData> topic : folder.getChildren()) {
                        if (topic.isExpanded()) {
                            expanded.add(topic.getValue().ref());
                        }
                    }
                }
            }
        }
        TreeItem<NodeData> selectedItem = tree.getSelectionModel().getSelectedItem();
        NodeData selected = selectedItem == null ? null : selectedItem.getValue();

        String f = filter.getText() == null ? "" : filter.getText().strip().toLowerCase(Locale.ROOT);
        items.clear();

        ConnectionInfo info = service.info();
        TreeItem<NodeData> root = new TreeItem<>(new NodeData(Kind.NAMESPACE, null, info.host()));
        root.setExpanded(true);

        TreeItem<NodeData> queues = new TreeItem<>();
        int queueCount = 0;
        for (QueueEntry q : snapshot.queues()) {
            if (!matches(q.name(), f)) {
                continue;
            }
            EntityRef ref = EntityRef.queue(q.name());
            TreeItem<NodeData> item = new TreeItem<>(new NodeData(Kind.QUEUE, ref, label(ref)));
            items.put(ref, item);
            queues.getChildren().add(item);
            queueCount++;
        }
        queues.setValue(new NodeData(Kind.QUEUES, null, "Queues (" + queueCount + ")"));
        queues.setExpanded(queuesExpanded || !f.isEmpty());

        TreeItem<NodeData> topics = new TreeItem<>();
        int topicCount = 0;
        for (TopicEntry t : snapshot.topics()) {
            boolean topicMatches = matches(t.name(), f);
            List<SubscriptionEntry> subs = t.subscriptions().stream()
                    .filter(s -> topicMatches || matches(s.name(), f))
                    .toList();
            if (!topicMatches && subs.isEmpty()) {
                continue;
            }
            EntityRef ref = EntityRef.topic(t.name());
            TreeItem<NodeData> topicItem = new TreeItem<>(
                    new NodeData(Kind.TOPIC, ref, t.name() + " (" + t.subscriptions().size() + ")"));
            items.put(ref, topicItem);
            for (SubscriptionEntry s : subs) {
                EntityRef subRef = EntityRef.subscription(t.name(), s.name());
                TreeItem<NodeData> subItem = new TreeItem<>(new NodeData(Kind.SUBSCRIPTION, subRef, label(subRef)));
                items.put(subRef, subItem);
                topicItem.getChildren().add(subItem);
            }
            topicItem.setExpanded(expanded.contains(ref) || !f.isEmpty());
            topics.getChildren().add(topicItem);
            topicCount++;
        }
        topics.setValue(new NodeData(Kind.TOPICS, null, "Topics (" + topicCount + ")"));
        topics.setExpanded(topicsExpanded || !f.isEmpty());

        root.getChildren().setAll(List.of(queues, topics));
        tree.setRoot(root);

        // Auswahl wiederherstellen
        if (selected != null) {
            TreeItem<NodeData> toSelect = switch (selected.kind()) {
                case NAMESPACE -> root;
                case QUEUES -> queues;
                case TOPICS -> topics;
                default -> items.get(selected.ref());
            };
            if (toSelect != null) {
                tree.getSelectionModel().select(toSelect);
            }
        }
    }

    private static boolean matches(String name, String filter) {
        return filter.isEmpty() || name.toLowerCase(Locale.ROOT).contains(filter);
    }

    private String label(EntityRef ref) {
        EntityCounts c = counts.getOrDefault(ref, EntityCounts.UNKNOWN);
        if (!c.isKnown()) {
            return ref.name();
        }
        return ref.name() + " (" + c.active() + ", DLQ " + c.deadLetter() + ")";
    }

    private void onSelection(TreeItem<NodeData> item) {
        if (item == null || item.getValue() == null) {
            return;
        }
        NodeData node = item.getValue();
        // Gleiche Entity erneut ausgewählt (z.B. nach Baum-Neuaufbau): Ansicht behalten
        if (node.ref() != null && detail.getChildren().size() == 1
                && detail.getChildren().getFirst() instanceof EntityView ev && ev.ref().equals(node.ref())) {
            return;
        }
        switch (node.kind()) {
            case NAMESPACE -> showNamespace();
            case QUEUES -> showFolder("Queues", snapshot == null ? 0 : snapshot.queues().size(),
                    "Neue Queue…", this::createQueue,
                    "Vorhandene Queue hinzufügen…", () -> addManualEntity(EntityType.QUEUE, null));
            case TOPICS -> showFolder("Topics", snapshot == null ? 0 : snapshot.topics().size(),
                    "Neues Topic…", this::createTopic,
                    "Vorhandenes Topic hinzufügen…", () -> addManualEntity(EntityType.TOPIC, null));
            default -> setDetail(new EntityView(this, node.ref()));
        }
    }

    private void showNamespace() {
        if (service == null) {
            return;
        }
        ConnectionInfo info = service.info();
        Label title = new Label(info.host());
        title.getStyleClass().add("title");
        HBox header = new HBox(title);
        header.getStyleClass().add("entity-header");
        PropertyTable table = new PropertyTable();
        List<Prop> base = new ArrayList<>(List.of(
                Prop.of("Endpoint", info.endpoint()),
                Prop.of("Namespace", info.namespace()),
                Prop.of("SAS-Schlüssel", info.keyName()),
                Prop.of("Emulator", info.emulator()),
                Prop.of("Queues", snapshot == null ? "" : snapshot.queues().size()),
                Prop.of("Topics", snapshot == null ? "" : snapshot.topics().size())));
        if (service.isEntityScoped()) {
            base.add(Prop.of("Zugriff", "Nur " + (service.scopedEntity() == null ? info.entityPath()
                    : service.scopedEntity()) + " (Connection String mit EntityPath)"));
        }
        table.setProps(base);
        BorderPane pane = new BorderPane(table);
        pane.setTop(header);
        setDetail(pane);
        if (service.isEntityScoped()) {
            return; // Namespace-Eigenschaften erfordern Namespace-Rechte
        }

        ServiceBusService svc = service;
        runner.run("Namespace-Eigenschaften laden", svc::namespaceProperties, (NamespaceProperties np) -> {
            List<Prop> all = new ArrayList<>(base);
            all.add(Prop.of("Name", np.getName()));
            all.add(Prop.of("SKU", np.getMessagingSku()));
            all.add(Prop.of("Messaging Units", np.getMessagingUnits()));
            all.add(Prop.of("Typ", np.getNamespaceType()));
            all.add(Prop.of("Erstellt", Formats.dateTime(np.getCreatedTime())));
            all.add(Prop.of("Geändert", Formats.dateTime(np.getModifiedTime())));
            table.setProps(all);
        });
    }

    private void showFolder(String name, int count, String createText, Runnable create,
                            String addExistingText, Runnable addExisting) {
        Label title = new Label(name + " (" + count + ")");
        title.getStyleClass().add("title");
        Button createButton = new Button(createText);
        createButton.setOnAction(e -> create.run());
        createButton.disableProperty().bind(namespaceAccess.not());
        Button addButton = new Button(addExistingText);
        addButton.setOnAction(e -> addExisting.run());
        VBox box = new VBox(12, title, new HBox(8, createButton, addButton));
        ((HBox) box.getChildren().get(1)).setAlignment(Pos.CENTER);
        box.setAlignment(Pos.CENTER);
        if (snapshot != null && snapshot.listingDenied()) {
            Label hint = new Label("Ohne Manage-Recht können Entities nicht aufgelistet werden – "
                    + "vorhandene bitte per Name hinzufügen.");
            hint.getStyleClass().add("hint");
            box.getChildren().add(hint);
        }
        setDetail(box);
    }

    private void showPlaceholder(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("subtitle");
        setDetail(label);
    }

    private void setDetail(Node node) {
        detail.getChildren().setAll(node);
    }

    // ------------------------------------------------------------------ Aktionen

    private void createQueue() {
        if (!requireConnection() || !requireNamespaceAccess()) {
            return;
        }
        ServiceBusService svc = service;
        new CreateQueueDialog(stage).showAndWait().ifPresent(r -> runner.run("Queue anlegen " + r.name(), () -> {
            svc.createQueue(r.name(), r.options());
            return svc.loadSnapshot();
        }, s -> {
            applySnapshot(s);
            selectRef(EntityRef.queue(r.name()));
        }));
    }

    private void createTopic() {
        if (!requireConnection() || !requireNamespaceAccess()) {
            return;
        }
        ServiceBusService svc = service;
        new CreateTopicDialog(stage).showAndWait().ifPresent(r -> runner.run("Topic anlegen " + r.name(), () -> {
            svc.createTopic(r.name(), r.options());
            return svc.loadSnapshot();
        }, s -> {
            applySnapshot(s);
            selectRef(EntityRef.topic(r.name()));
        }));
    }

    @Override
    public void openCreateSubscriptionDialog(String topic) {
        if (!requireConnection()) {
            return;
        }
        ServiceBusService svc = service;
        new CreateSubscriptionDialog(stage, topic).showAndWait().ifPresent(r ->
                runner.run("Subscription anlegen " + r.name(), () -> {
                    svc.createSubscription(r.topic(), r.name(), r.options(), r.sqlFilter());
                    return svc.loadSnapshot();
                }, s -> {
                    applySnapshot(s);
                    selectRef(EntityRef.subscription(r.topic(), r.name()));
                }));
    }

    @Override
    public void deleteEntity(EntityRef ref) {
        if (!requireConnection()) {
            return;
        }
        String extra = ref.type() == EntityType.TOPIC ? "\n\nAlle Subscriptions des Topics werden ebenfalls gelöscht." : "";
        if (!Dialogs.confirm(stage, "Löschen", ref + " mit allen Nachrichten endgültig löschen?" + extra, "Löschen")) {
            return;
        }
        ServiceBusService svc = service;
        runner.run("Löschen " + ref, () -> {
            svc.delete(ref);
            return null;
        }, ignored -> entityDeleted(ref));
    }

    @Override
    public void entityDeleted(EntityRef ref) {
        TreeItem<NodeData> item = items.get(ref);
        TreeItem<NodeData> parent = item == null ? null : item.getParent();
        if (parent != null) {
            tree.getSelectionModel().select(parent);
        }
        refresh();
    }

    @Override
    public void openSendDialog(EntityRef target, MessageInfo template) {
        if (!requireConnection()) {
            return;
        }
        ServiceBusService svc = service;
        new SendMessageDialog(stage, target, template).showAndWait().ifPresent(req ->
                runner.run("Senden an " + target, () -> svc.send(target, req), n -> {
                    statusLabel.setText(n + " Nachricht(en) an " + target + " gesendet");
                    entityChanged(target);
                    if (target.type() == EntityType.TOPIC) {
                        counts.keySet().stream()
                                .filter(r -> r.type() == EntityType.SUBSCRIPTION && r.topic().equals(target.name()))
                                .toList()
                                .forEach(this::entityChanged);
                    }
                }));
    }

    private void selectRef(EntityRef ref) {
        TreeItem<NodeData> item = items.get(ref);
        if (item != null) {
            if (item.getParent() != null) {
                item.getParent().setExpanded(true);
            }
            tree.getSelectionModel().select(item);
            tree.scrollTo(tree.getRow(item));
        }
    }

    // ------------------------------------------------------------------ Host

    @Override
    public ServiceBusService service() {
        return service;
    }

    @Override
    public TaskRunner runner() {
        return runner;
    }

    @Override
    public Window window() {
        return stage;
    }

    @Override
    public void entityChanged(EntityRef ref) {
        if (service == null || ref.type() == EntityType.TOPIC) {
            return;
        }
        int generation = connectionGeneration;
        ServiceBusService svc = service;
        // Still im Hintergrund aktualisieren, Fehler nicht als Dialog anzeigen
        Thread.ofVirtual().start(() -> {
            try {
                EntityCounts c = svc.counts(ref);
                Platform.runLater(() -> {
                    if (generation != connectionGeneration) {
                        return;
                    }
                    counts.put(ref, c);
                    TreeItem<NodeData> item = items.get(ref);
                    if (item != null) {
                        item.setValue(item.getValue().withLabel(label(ref)));
                    }
                });
            } catch (RuntimeException ignored) {
                // Zähler bleiben unverändert
            }
        });
    }
}
