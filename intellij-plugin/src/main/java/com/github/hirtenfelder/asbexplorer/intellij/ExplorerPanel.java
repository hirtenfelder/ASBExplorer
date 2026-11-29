package com.github.hirtenfelder.asbexplorer.intellij;

import com.github.hirtenfelder.asbexplorer.intellij.ConnectionStore.SavedConnection;
import com.github.hirtenfelder.asbexplorer.intellij.dialogs.ConnectDialog;
import com.github.hirtenfelder.asbexplorer.intellij.dialogs.CreateQueueDialog;
import com.github.hirtenfelder.asbexplorer.intellij.dialogs.CreateSubscriptionDialog;
import com.github.hirtenfelder.asbexplorer.intellij.dialogs.CreateTopicDialog;
import com.github.hirtenfelder.asbexplorer.intellij.dialogs.SendMessageDialog;
import com.github.hirtenfelder.asbexplorer.model.ConnectionInfo;
import com.github.hirtenfelder.asbexplorer.model.ConnectionOptions;
import com.github.hirtenfelder.asbexplorer.model.EntityCounts;
import com.github.hirtenfelder.asbexplorer.model.EntityRef;
import com.github.hirtenfelder.asbexplorer.model.EntityType;
import com.github.hirtenfelder.asbexplorer.model.MessageInfo;
import com.github.hirtenfelder.asbexplorer.model.Prop;
import com.github.hirtenfelder.asbexplorer.service.ServiceBusService;
import com.github.hirtenfelder.asbexplorer.service.ServiceBusService.QueueEntry;
import com.github.hirtenfelder.asbexplorer.service.ServiceBusService.Snapshot;
import com.github.hirtenfelder.asbexplorer.service.ServiceBusService.SubscriptionEntry;
import com.github.hirtenfelder.asbexplorer.service.ServiceBusService.TopicEntry;
import com.github.hirtenfelder.asbexplorer.util.Formats;
import com.intellij.icons.AllIcons;
import com.intellij.ide.DataManager;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionToolbar;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.MessageDialogBuilder;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.ui.SimpleToolWindowPanel;
import com.intellij.openapi.ui.popup.JBPopupFactory;
import com.intellij.openapi.ui.popup.ListPopup;
import com.intellij.ui.ColoredTreeCellRenderer;
import com.intellij.ui.DocumentAdapter;
import com.intellij.ui.OnePixelSplitter;
import com.intellij.ui.PopupHandler;
import com.intellij.ui.ScrollPaneFactory;
import com.intellij.ui.SearchTextField;
import com.intellij.ui.SimpleTextAttributes;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.treeStructure.Tree;
import com.intellij.util.ui.JBFont;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;
import org.jetbrains.annotations.NotNull;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTree;
import javax.swing.event.DocumentEvent;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** Inhalt des Tool Windows: Toolbar, Entity-Baum oben, Details unten. */
final class ExplorerPanel extends SimpleToolWindowPanel implements ExplorerContext, Disposable {

    private enum Kind {
        NAMESPACE, QUEUES, TOPICS, QUEUE, TOPIC, SUBSCRIPTION
    }

    /** Wert eines Baumknotens. */
    private record Node(Kind kind, EntityRef ref, String name) {
        Object key() {
            return ref != null ? ref : kind;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** Ergebnis eines Verbindungsaufbaus im Hintergrund. */
    private record Connected(ServiceBusService service, Snapshot snapshot, SavedConnection saved) {
    }

    private final Project project;
    private final ConnectionStore store = ConnectionStore.getInstance();
    private final DefaultTreeModel model = new DefaultTreeModel(null);
    private final Tree tree = new Tree(model);
    private final SearchTextField filter = new SearchTextField(false);
    private final JPanel detail = new JPanel(new BorderLayout());

    private final Map<EntityRef, DefaultMutableTreeNode> items = new HashMap<>();
    private final Map<EntityRef, EntityCounts> counts = new HashMap<>();
    /** Manuell hinzugefügte Entities (wenn sie mangels Manage-Recht nicht aufgelistet werden können). */
    private final Set<EntityRef> manualEntities = new LinkedHashSet<>();
    private volatile ServiceBusService service;
    private volatile Snapshot snapshot;
    private SavedConnection savedConnection;
    /** Zähler, um veraltete Ergebnisse nach einem Verbindungswechsel zu verwerfen. */
    private int generation;

    ExplorerPanel(Project project) {
        super(true, true);
        this.project = project;

        DefaultActionGroup actions = new DefaultActionGroup();
        actions.add(new DumbAwareAction("Connect…", "Connect to a namespace or entity", AsbExplorerIcons.NAMESPACE) {
            @Override
            public void actionPerformed(@NotNull AnActionEvent e) {
                Component anchor = e.getInputEvent() == null ? tree : e.getInputEvent().getComponent();
                showConnectPopup(anchor);
            }

            @Override
            public @NotNull ActionUpdateThread getActionUpdateThread() {
                return ActionUpdateThread.BGT;
            }
        });
        actions.add(action("Disconnect", AllIcons.Actions.Suspend, this::disconnect, () -> service != null));
        actions.addSeparator();
        actions.add(action("Refresh", AllIcons.Actions.Refresh, this::refresh, () -> service != null));
        actions.add(action("New Queue…", AsbExplorerIcons.QUEUE, this::createQueue, this::hasNamespaceAccess));
        actions.add(action("New Topic…", AsbExplorerIcons.TOPIC, this::createTopic, this::hasNamespaceAccess));
        ActionToolbar toolbar = ActionManager.getInstance().createActionToolbar("JServiceBusExplorer", actions, true);
        toolbar.setTargetComponent(this);
        setToolbar(toolbar.getComponent());

        tree.setRootVisible(true);
        tree.setCellRenderer(new Renderer());
        tree.getEmptyText().setText("Not connected");
        tree.getEmptyText().appendSecondaryText("Connect…", SimpleTextAttributes.LINK_PLAIN_ATTRIBUTES,
                e -> showConnectPopup(tree));
        tree.addTreeSelectionListener(e -> onSelection());
        PopupHandler.installPopupMenu(tree, contextMenu(), "JServiceBusExplorerTree");

        filter.getTextEditor().getEmptyText().setText("Filter (name contains …)");
        filter.addDocumentListener(new DocumentAdapter() {
            @Override
            protected void textChanged(@NotNull DocumentEvent e) {
                rebuildTree();
            }
        });

        JPanel top = new JPanel(new BorderLayout());
        top.add(filter, BorderLayout.NORTH);
        top.add(ScrollPaneFactory.createScrollPane(tree, true), BorderLayout.CENTER);

        OnePixelSplitter splitter = new OnePixelSplitter(true, "JServiceBusExplorer.splitter", 0.35f);
        splitter.setFirstComponent(top);
        splitter.setSecondComponent(detail);
        setContent(splitter);
        showPlaceholder("Not connected. Use “Connect…” in the toolbar.");
    }

    @Override
    public void dispose() {
        generation++;
        service = null;
    }

    private static AnAction action(String text, Icon icon, Runnable run, BooleanSupplier enabled) {
        return new DumbAwareAction(text, null, icon) {
            @Override
            public void actionPerformed(@NotNull AnActionEvent e) {
                run.run();
            }

            @Override
            public void update(@NotNull AnActionEvent e) {
                e.getPresentation().setEnabled(enabled.getAsBoolean());
            }

            @Override
            public @NotNull ActionUpdateThread getActionUpdateThread() {
                // update() liest nur Felder - das ist im Hintergrund unbedenklich und blockiert den EDT nicht
                return ActionUpdateThread.BGT;
            }
        };
    }

    private static AnAction action(String text, Icon icon, Runnable run) {
        return action(text, icon, run, () -> true);
    }

    // ------------------------------------------------------------------ Verbindung

    private void showConnectPopup(Component anchor) {
        List<SavedConnection> saved = store.connections();
        DefaultActionGroup group = new DefaultActionGroup();
        for (SavedConnection c : saved) {
            group.add(action(c.name, AsbExplorerIcons.NAMESPACE, () -> connectSaved(c)));
        }
        if (!saved.isEmpty()) {
            group.addSeparator();
        }
        group.add(action("New Connection…", AllIcons.General.Add, this::showConnectDialog));
        if (!saved.isEmpty()) {
            DefaultActionGroup remove = new DefaultActionGroup("Remove Saved Connection", true);
            for (SavedConnection c : saved) {
                remove.add(action(c.name, null, () -> removeSaved(c)));
            }
            group.add(remove);
        }
        ListPopup popup = JBPopupFactory.getInstance().createActionGroupPopup("Connect", group,
                DataManager.getInstance().getDataContext(anchor), JBPopupFactory.ActionSelectionAid.SPEEDSEARCH, true);
        popup.showUnderneathOf(anchor);
    }

    private void showConnectDialog() {
        new ConnectDialog(project).showAndGetResult().ifPresent(r ->
                Background.run(project, "Connecting to " + r.name(), () -> {
                    ServiceBusService svc = new ServiceBusService(r.options());
                    Snapshot s = svc.loadSnapshot();
                    // Erst nach erfolgreichem Verbinden speichern
                    SavedConnection saved = r.save() ? store.save(r.name(), r.options()) : null;
                    return new Connected(svc, s, saved);
                }, this::applyConnection));
    }

    private void connectSaved(SavedConnection connection) {
        Background.run(project, "Connecting to " + connection.name, () -> {
            ConnectionOptions options = store.load(connection);
            ServiceBusService svc = new ServiceBusService(options);
            return new Connected(svc, svc.loadSnapshot(), connection);
        }, this::applyConnection);
    }

    private void removeSaved(SavedConnection connection) {
        if (!MessageDialogBuilder.yesNo("Remove Saved Connection",
                "Remove the saved connection '" + connection.name + "' including its stored connection string?")
                .yesText("Remove").noText("Cancel").ask(project)) {
            return;
        }
        Background.run(project, "Removing connection " + connection.name, () -> {
            store.remove(connection);
            return null;
        }, ignored -> {
            if (savedConnection != null && savedConnection.id.equals(connection.id)) {
                savedConnection = null;
            }
        });
    }

    private void applyConnection(Connected connected) {
        generation++;
        service = connected.service();
        savedConnection = connected.saved();
        manualEntities.clear();
        if (savedConnection != null) {
            manualEntities.addAll(store.manualEntities(savedConnection));
        }
        counts.clear();
        filter.setText("");
        applySnapshot(connected.snapshot());
        EntityRef scoped = service.scopedEntity();
        if (scoped != null && items.containsKey(scoped)) {
            selectRef(scoped);
        } else if (model.getRoot() != null) {
            tree.setSelectionRow(0);
        }
        if (connected.snapshot().listingDenied() && manualEntities.isEmpty()) {
            Messages.showInfoMessage(project, "The key does not have the 'Manage' right, so queues and topics "
                    + "cannot be listed.\n\nAdd existing entities by right-clicking “Queues” or “Topics” → “Add "
                    + "Existing …”. Sending ('Send' right) and receiving ('Listen' right) then work as usual.",
                    "Limited Access");
        }
    }

    private void disconnect() {
        generation++;
        service = null;
        snapshot = null;
        savedConnection = null;
        manualEntities.clear();
        items.clear();
        counts.clear();
        model.setRoot(null);
        showPlaceholder("Not connected.");
    }

    private boolean hasNamespaceAccess() {
        return service != null && !service.isEntityScoped() && (snapshot == null || !snapshot.listingDenied());
    }

    // ------------------------------------------------------------------ Baum

    private void refresh() {
        if (service == null) {
            return;
        }
        int gen = generation;
        ServiceBusService svc = service;
        Background.run(project, "Loading entities", svc::loadSnapshot, s -> {
            if (gen == generation) {
                applySnapshot(s);
                if (detail.getComponentCount() == 1 && detail.getComponent(0) instanceof EntityDetailPanel p) {
                    p.reload();
                }
            }
        });
    }

    private void applySnapshot(Snapshot s) {
        snapshot = withManualEntities(s);
        for (QueueEntry q : snapshot.queues()) {
            putCounts(EntityRef.queue(q.name()), q.counts());
        }
        for (TopicEntry t : snapshot.topics()) {
            for (SubscriptionEntry sub : t.subscriptions()) {
                putCounts(EntityRef.subscription(t.name(), sub.name()), sub.counts());
            }
        }
        rebuildTree();
    }

    private void putCounts(EntityRef ref, EntityCounts c) {
        if (c.isKnown() || !counts.containsKey(ref)) {
            counts.put(ref, c);
        }
    }

    /** Ergänzt manuell hinzugefügte Entities, die im Snapshot fehlen. */
    private Snapshot withManualEntities(Snapshot s) {
        if (manualEntities.isEmpty()) {
            return s;
        }
        List<QueueEntry> queues = new ArrayList<>(s.queues());
        Set<String> knownQueues = new HashSet<>();
        queues.forEach(q -> knownQueues.add(q.name()));
        Map<String, List<SubscriptionEntry>> topics = new LinkedHashMap<>();
        for (TopicEntry t : s.topics()) {
            topics.put(t.name(), new ArrayList<>(t.subscriptions()));
        }
        for (EntityRef ref : manualEntities) {
            switch (ref.type()) {
                case QUEUE -> {
                    if (knownQueues.add(ref.name())) {
                        queues.add(new QueueEntry(ref.name(), counts.getOrDefault(ref, EntityCounts.UNKNOWN)));
                    }
                }
                case TOPIC -> topics.computeIfAbsent(ref.name(), k -> new ArrayList<>());
                case SUBSCRIPTION -> {
                    List<SubscriptionEntry> subs = topics.computeIfAbsent(ref.topic(), k -> new ArrayList<>());
                    if (subs.stream().noneMatch(x -> x.name().equals(ref.name()))) {
                        subs.add(new SubscriptionEntry(ref.topic(), ref.name(), counts.getOrDefault(ref, EntityCounts.UNKNOWN)));
                    }
                }
            }
        }
        List<TopicEntry> topicEntries = topics.entrySet().stream()
                .map(e -> new TopicEntry(e.getKey(), List.copyOf(e.getValue()))).toList();
        return new Snapshot(List.copyOf(queues), topicEntries, s.listingDenied());
    }

    private void rebuildTree() {
        if (snapshot == null || service == null) {
            return;
        }
        // Aufklapp- und Auswahlzustand merken
        Set<Object> expanded = new HashSet<>();
        boolean firstBuild = model.getRoot() == null;
        if (!firstBuild) {
            Enumeration<TreePath> paths = tree.getExpandedDescendants(new TreePath(model.getRoot()));
            if (paths != null) {
                while (paths.hasMoreElements()) {
                    Node n = node(paths.nextElement().getLastPathComponent());
                    if (n != null) {
                        expanded.add(n.key());
                    }
                }
            }
        }
        Node selected = node(tree.getLastSelectedPathComponent());

        String f = filter.getText() == null ? "" : filter.getText().strip().toLowerCase(Locale.ROOT);
        items.clear();
        ConnectionInfo info = service.info();
        DefaultMutableTreeNode root = new DefaultMutableTreeNode(new Node(Kind.NAMESPACE, null, info.host()));

        DefaultMutableTreeNode queues = new DefaultMutableTreeNode(new Node(Kind.QUEUES, null, "Queues"));
        for (QueueEntry q : snapshot.queues()) {
            if (matches(q.name(), f)) {
                EntityRef ref = EntityRef.queue(q.name());
                DefaultMutableTreeNode item = new DefaultMutableTreeNode(new Node(Kind.QUEUE, ref, q.name()));
                items.put(ref, item);
                queues.add(item);
            }
        }
        DefaultMutableTreeNode topics = new DefaultMutableTreeNode(new Node(Kind.TOPICS, null, "Topics"));
        for (TopicEntry t : snapshot.topics()) {
            boolean topicMatches = matches(t.name(), f);
            List<SubscriptionEntry> subs = t.subscriptions().stream()
                    .filter(s -> topicMatches || matches(s.name(), f)).toList();
            if (!topicMatches && subs.isEmpty()) {
                continue;
            }
            EntityRef ref = EntityRef.topic(t.name());
            DefaultMutableTreeNode topicItem = new DefaultMutableTreeNode(new Node(Kind.TOPIC, ref, t.name()));
            items.put(ref, topicItem);
            for (SubscriptionEntry s : subs) {
                EntityRef subRef = EntityRef.subscription(t.name(), s.name());
                DefaultMutableTreeNode subItem = new DefaultMutableTreeNode(new Node(Kind.SUBSCRIPTION, subRef, s.name()));
                items.put(subRef, subItem);
                topicItem.add(subItem);
            }
            topics.add(topicItem);
        }
        root.add(queues);
        root.add(topics);
        model.setRoot(root);

        // Zustand wiederherstellen
        tree.expandPath(new TreePath(root.getPath()));
        for (DefaultMutableTreeNode folder : List.of(queues, topics)) {
            Node n = node(folder);
            if (firstBuild || !f.isEmpty() || expanded.contains(n.key())) {
                tree.expandPath(new TreePath(folder.getPath()));
            }
        }
        for (int i = 0; i < topics.getChildCount(); i++) {
            DefaultMutableTreeNode topic = (DefaultMutableTreeNode) topics.getChildAt(i);
            if (!f.isEmpty() || expanded.contains(node(topic).key())) {
                tree.expandPath(new TreePath(topic.getPath()));
            }
        }
        if (selected != null) {
            DefaultMutableTreeNode target = switch (selected.kind()) {
                case NAMESPACE -> root;
                case QUEUES -> queues;
                case TOPICS -> topics;
                default -> items.get(selected.ref());
            };
            if (target != null) {
                tree.setSelectionPath(new TreePath(target.getPath()));
            }
        }
    }

    private static boolean matches(String name, String filter) {
        return filter.isEmpty() || name.toLowerCase(Locale.ROOT).contains(filter);
    }

    private static Node node(Object treeNode) {
        return treeNode instanceof DefaultMutableTreeNode n && n.getUserObject() instanceof Node data ? data : null;
    }

    private void selectRef(EntityRef ref) {
        DefaultMutableTreeNode item = items.get(ref);
        if (item != null) {
            TreePath path = new TreePath(item.getPath());
            tree.setSelectionPath(path);
            tree.scrollPathToVisible(path);
        }
    }

    private final class Renderer extends ColoredTreeCellRenderer {
        @Override
        public void customizeCellRenderer(@NotNull JTree t, Object value, boolean selected, boolean expanded,
                                          boolean leaf, int row, boolean hasFocus) {
            Node n = node(value);
            if (n == null) {
                return;
            }
            DefaultMutableTreeNode treeNode = (DefaultMutableTreeNode) value;
            setIcon(switch (n.kind()) {
                case NAMESPACE -> AsbExplorerIcons.NAMESPACE;
                case QUEUES, TOPICS -> AllIcons.Nodes.Folder;
                case QUEUE -> AsbExplorerIcons.QUEUE;
                case TOPIC -> AsbExplorerIcons.TOPIC;
                case SUBSCRIPTION -> AsbExplorerIcons.SUBSCRIPTION;
            });
            append(n.name());
            switch (n.kind()) {
                case QUEUES, TOPICS -> append("  " + treeNode.getChildCount(), SimpleTextAttributes.GRAYED_ATTRIBUTES);
                case TOPIC -> append("  " + treeNode.getChildCount() + " subscription(s)", SimpleTextAttributes.GRAYED_ATTRIBUTES);
                case QUEUE, SUBSCRIPTION -> {
                    EntityCounts c = counts.getOrDefault(n.ref(), EntityCounts.UNKNOWN);
                    if (c.isKnown()) {
                        append("  " + c.active(), SimpleTextAttributes.GRAYED_ATTRIBUTES);
                        append("  DLQ " + c.deadLetter(), c.deadLetter() > 0
                                ? SimpleTextAttributes.ERROR_ATTRIBUTES : SimpleTextAttributes.GRAYED_ATTRIBUTES);
                    }
                }
                default -> {
                }
            }
        }
    }

    private DefaultActionGroup contextMenu() {
        // Wird bei jedem Öffnen anhand des ausgewählten Knotens neu befüllt
        return new DefaultActionGroup() {
            @Override
            public AnAction @NotNull [] getChildren(AnActionEvent e) {
                Node n = node(tree.getLastSelectedPathComponent());
                if (n == null || service == null) {
                    return AnAction.EMPTY_ARRAY;
                }
                List<AnAction> list = new ArrayList<>();
                switch (n.kind()) {
                    case NAMESPACE -> {
                        list.add(action("Refresh", AllIcons.Actions.Refresh, ExplorerPanel.this::refresh));
                        list.add(action("New Queue…", AsbExplorerIcons.QUEUE, ExplorerPanel.this::createQueue, ExplorerPanel.this::hasNamespaceAccess));
                        list.add(action("New Topic…", AsbExplorerIcons.TOPIC, ExplorerPanel.this::createTopic, ExplorerPanel.this::hasNamespaceAccess));
                    }
                    case QUEUES -> {
                        list.add(action("Add Existing Queue…", AllIcons.General.Add, () -> addManualEntity(EntityType.QUEUE, null)));
                        list.add(action("New Queue…", AsbExplorerIcons.QUEUE, ExplorerPanel.this::createQueue, ExplorerPanel.this::hasNamespaceAccess));
                    }
                    case TOPICS -> {
                        list.add(action("Add Existing Topic…", AllIcons.General.Add, () -> addManualEntity(EntityType.TOPIC, null)));
                        list.add(action("New Topic…", AsbExplorerIcons.TOPIC, ExplorerPanel.this::createTopic, ExplorerPanel.this::hasNamespaceAccess));
                    }
                    case QUEUE -> {
                        list.add(action("Send Message…", AllIcons.Actions.Execute, () -> openSendDialog(n.ref(), null)));
                        list.add(action("Delete Queue…", AllIcons.General.Remove, () -> deleteEntity(n.ref())));
                    }
                    case TOPIC -> {
                        list.add(action("Send Message…", AllIcons.Actions.Execute, () -> openSendDialog(n.ref(), null)));
                        list.add(action("New Subscription…", AsbExplorerIcons.SUBSCRIPTION, () -> createSubscription(n.ref().name())));
                        list.add(action("Add Existing Subscription…", AllIcons.General.Add,
                                () -> addManualEntity(EntityType.SUBSCRIPTION, n.ref().name())));
                        list.add(action("Delete Topic…", AllIcons.General.Remove, () -> deleteEntity(n.ref())));
                    }
                    case SUBSCRIPTION -> {
                        list.add(action("Send Message to Topic…", AllIcons.Actions.Execute,
                                () -> openSendDialog(EntityRef.topic(n.ref().topic()), null)));
                        list.add(action("Delete Subscription…", AllIcons.General.Remove, () -> deleteEntity(n.ref())));
                    }
                }
                if (n.ref() != null && manualEntities.contains(n.ref())) {
                    list.add(action("Remove from View", null, () -> removeManualEntity(n.ref())));
                }
                return list.toArray(AnAction.EMPTY_ARRAY);
            }
        };
    }

    // ------------------------------------------------------------------ Detailansicht

    private void onSelection() {
        Node n = node(tree.getLastSelectedPathComponent());
        if (n == null || service == null) {
            return;
        }
        if (n.ref() != null && detail.getComponentCount() == 1
                && detail.getComponent(0) instanceof EntityDetailPanel p && p.ref().equals(n.ref())) {
            return; // gleiche Entity (z.B. nach Neuaufbau des Baums) - Ansicht behalten
        }
        switch (n.kind()) {
            case NAMESPACE -> showNamespace();
            case QUEUES -> showFolder("Queues", "New Queue…", this::createQueue,
                    "Add Existing Queue…", () -> addManualEntity(EntityType.QUEUE, null));
            case TOPICS -> showFolder("Topics", "New Topic…", this::createTopic,
                    "Add Existing Topic…", () -> addManualEntity(EntityType.TOPIC, null));
            default -> setDetail(new EntityDetailPanel(this, n.ref()));
        }
    }

    private void showNamespace() {
        ConnectionInfo info = service.info();
        PropertiesTable table = new PropertiesTable();
        List<Prop> base = new ArrayList<>(List.of(
                Prop.of("Endpoint", info.endpoint()),
                Prop.of("Namespace", info.namespace()),
                Prop.of("SAS key", info.keyName()),
                Prop.of("Saved connection", savedConnection == null ? "(not saved)" : savedConnection.name),
                Prop.of("Queues", snapshot == null ? "" : snapshot.queues().size()),
                Prop.of("Topics", snapshot == null ? "" : snapshot.topics().size())));
        if (service.isEntityScoped()) {
            base.add(Prop.of("Access", "Only " + service.scopedEntity() + " (connection string with EntityPath)"));
        }
        table.setProps(base);
        JPanel panel = new JPanel(new BorderLayout());
        JBLabel title = new JBLabel(info.host(), AsbExplorerIcons.NAMESPACE, JBLabel.LEFT);
        title.setFont(JBFont.h4());
        title.setBorder(JBUI.Borders.empty(6));
        panel.add(title, BorderLayout.NORTH);
        panel.add(new JBScrollPane(table), BorderLayout.CENTER);
        setDetail(panel);
        if (!hasNamespaceAccess()) {
            return; // Namespace-Eigenschaften erfordern Namespace-Rechte
        }
        ServiceBusService svc = service;
        Background.runQuietly(project, "Loading namespace properties", svc::namespaceProperties, np -> {
            List<Prop> all = new ArrayList<>(base);
            all.add(Prop.of("SKU", np.getMessagingSku()));
            all.add(Prop.of("Messaging units", np.getMessagingUnits()));
            all.add(Prop.of("Type", np.getNamespaceType()));
            all.add(Prop.of("Created", Formats.dateTime(np.getCreatedTime())));
            all.add(Prop.of("Updated", Formats.dateTime(np.getModifiedTime())));
            table.setProps(all);
        }, ignored -> {
        });
    }

    private void showFolder(String name, String createText, Runnable create, String addText, Runnable add) {
        JPanel box = new JPanel(new GridBagLayout());
        JPanel content = new JPanel(new BorderLayout(0, JBUI.scale(8)));
        JBLabel title = new JBLabel(name);
        title.setFont(JBFont.h4());
        content.add(title, BorderLayout.NORTH);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, JBUI.scale(6), 0));
        JButton createButton = new JButton(createText);
        createButton.setEnabled(hasNamespaceAccess());
        createButton.addActionListener(e -> create.run());
        JButton addButton = new JButton(addText);
        addButton.addActionListener(e -> add.run());
        buttons.add(createButton);
        buttons.add(addButton);
        content.add(buttons, BorderLayout.CENTER);
        if (snapshot != null && snapshot.listingDenied()) {
            JBLabel hint = new JBLabel("Without the Manage right entities cannot be listed – please add existing ones by name.");
            hint.setForeground(UIUtil.getContextHelpForeground());
            content.add(hint, BorderLayout.SOUTH);
        }
        box.add(content);
        setDetail(box);
    }

    private void showPlaceholder(String text) {
        JPanel box = new JPanel(new GridBagLayout());
        JBLabel label = new JBLabel(text);
        label.setForeground(UIUtil.getContextHelpForeground());
        box.add(label);
        setDetail(box);
    }

    private void setDetail(JComponent component) {
        detail.removeAll();
        detail.add(component, BorderLayout.CENTER);
        detail.revalidate();
        detail.repaint();
    }

    // ------------------------------------------------------------------ Aktionen

    private void createQueue() {
        if (!hasNamespaceAccess()) {
            return;
        }
        ServiceBusService svc = service;
        new CreateQueueDialog(project).showAndGetResult().ifPresent(r ->
                Background.run(project, "Creating queue " + r.name(), () -> {
                    svc.createQueue(r.name(), r.options());
                    return svc.loadSnapshot();
                }, s -> {
                    applySnapshot(s);
                    selectRef(EntityRef.queue(r.name()));
                }));
    }

    private void createTopic() {
        if (!hasNamespaceAccess()) {
            return;
        }
        ServiceBusService svc = service;
        new CreateTopicDialog(project).showAndGetResult().ifPresent(r ->
                Background.run(project, "Creating topic " + r.name(), () -> {
                    svc.createTopic(r.name(), r.options());
                    return svc.loadSnapshot();
                }, s -> {
                    applySnapshot(s);
                    selectRef(EntityRef.topic(r.name()));
                }));
    }

    @Override
    public void createSubscription(String topic) {
        if (service == null) {
            return;
        }
        ServiceBusService svc = service;
        new CreateSubscriptionDialog(project, topic).showAndGetResult().ifPresent(r ->
                Background.run(project, "Creating subscription " + r.name(), () -> {
                    svc.createSubscription(r.topic(), r.name(), r.options(), r.sqlFilter());
                    return svc.loadSnapshot();
                }, s -> {
                    applySnapshot(s);
                    selectRef(EntityRef.subscription(r.topic(), r.name()));
                }));
    }

    @Override
    public void deleteEntity(EntityRef ref) {
        if (service == null) {
            return;
        }
        String extra = ref.type() == EntityType.TOPIC ? "\n\nAll subscriptions of the topic will be deleted as well." : "";
        if (!MessageDialogBuilder.yesNo("Delete", "Permanently delete " + ref + " including all messages?" + extra)
                .yesText("Delete").noText("Cancel").icon(Messages.getWarningIcon()).ask(project)) {
            return;
        }
        ServiceBusService svc = service;
        Background.run(project, "Deleting " + ref, () -> {
            svc.delete(ref);
            return null;
        }, ignored -> {
            manualEntities.remove(ref);
            persistManualEntities();
            DefaultMutableTreeNode item = items.get(ref);
            if (item != null && item.getParent() != null) {
                tree.setSelectionPath(new TreePath(((DefaultMutableTreeNode) item.getParent()).getPath()));
            }
            refresh();
        });
    }

    @Override
    public void openSendDialog(EntityRef target, MessageInfo template) {
        if (service == null) {
            return;
        }
        ServiceBusService svc = service;
        new SendMessageDialog(project, target, template).showAndGetResult().ifPresent(req ->
                Background.run(project, "Sending to " + target, () -> svc.send(target, req), n -> {
                    Background.info(project, n + " message(s) sent to " + target);
                    entityChanged(target);
                    if (target.type() == EntityType.TOPIC) {
                        counts.keySet().stream()
                                .filter(r -> r.type() == EntityType.SUBSCRIPTION && r.topic().equals(target.name()))
                                .toList()
                                .forEach(this::entityChanged);
                    }
                }));
    }

    private void addManualEntity(EntityType type, String topic) {
        if (service == null) {
            return;
        }
        String what = switch (type) {
            case QUEUE -> "an existing queue";
            case TOPIC -> "an existing topic";
            case SUBSCRIPTION -> "an existing subscription of topic '" + topic + "'";
        };
        String name = Messages.showInputDialog(project, "Name of " + what + ".\n"
                        + "Useful when entities cannot be listed because the Manage right is missing.",
                "Add Existing " + type.displayName(), null);
        if (name == null || name.isBlank()) {
            return;
        }
        EntityRef ref = type == EntityType.SUBSCRIPTION
                ? EntityRef.subscription(topic, name.strip())
                : new EntityRef(type, name.strip(), null);
        manualEntities.add(ref);
        persistManualEntities();
        applySnapshot(snapshot);
        selectRef(ref);
        entityChanged(ref);
    }

    private void removeManualEntity(EntityRef ref) {
        manualEntities.remove(ref);
        if (ref.type() == EntityType.TOPIC) {
            manualEntities.removeIf(r -> r.type() == EntityType.SUBSCRIPTION && r.topic().equals(ref.name()));
        }
        persistManualEntities();
        refresh();
    }

    private void persistManualEntities() {
        if (savedConnection != null) {
            store.setManualEntities(savedConnection, manualEntities);
        }
    }

    // ------------------------------------------------------------------ ExplorerContext

    @Override
    public Project project() {
        return project;
    }

    @Override
    public ServiceBusService service() {
        return service;
    }

    @Override
    public void entityChanged(EntityRef ref) {
        if (service == null || ref.type() == EntityType.TOPIC) {
            return;
        }
        int gen = generation;
        ServiceBusService svc = service;
        Background.runQuietly(project, "Refreshing counts of " + ref, () -> svc.counts(ref), c -> {
            if (gen != generation) {
                return;
            }
            counts.put(ref, c);
            DefaultMutableTreeNode item = items.get(ref);
            if (item != null) {
                model.nodeChanged(item);
            }
        }, ignored -> {
            // Zähler bleiben unverändert (z.B. ohne Manage-Recht)
        });
    }
}
