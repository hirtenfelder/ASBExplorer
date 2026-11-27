package com.github.hirtenfelder.jsbe.service;

import com.azure.core.exception.ClientAuthenticationException;
import com.azure.core.util.BinaryData;
import com.azure.messaging.servicebus.ServiceBusClientBuilder;
import com.azure.messaging.servicebus.ServiceBusMessage;
import com.azure.messaging.servicebus.ServiceBusMessageBatch;
import com.azure.messaging.servicebus.ServiceBusReceivedMessage;
import com.azure.messaging.servicebus.ServiceBusReceiverClient;
import com.azure.messaging.servicebus.ServiceBusSenderClient;
import com.azure.messaging.servicebus.administration.ServiceBusAdministrationClient;
import com.azure.messaging.servicebus.administration.ServiceBusAdministrationClientBuilder;
import com.azure.messaging.servicebus.administration.models.CorrelationRuleFilter;
import com.azure.messaging.servicebus.administration.models.CreateQueueOptions;
import com.azure.messaging.servicebus.administration.models.CreateRuleOptions;
import com.azure.messaging.servicebus.administration.models.CreateSubscriptionOptions;
import com.azure.messaging.servicebus.administration.models.CreateTopicOptions;
import com.azure.messaging.servicebus.administration.models.EmptyRuleAction;
import com.azure.messaging.servicebus.administration.models.NamespaceProperties;
import com.azure.messaging.servicebus.administration.models.QueueProperties;
import com.azure.messaging.servicebus.administration.models.QueueRuntimeProperties;
import com.azure.messaging.servicebus.administration.models.RuleAction;
import com.azure.messaging.servicebus.administration.models.RuleFilter;
import com.azure.messaging.servicebus.administration.models.RuleProperties;
import com.azure.messaging.servicebus.administration.models.SqlRuleAction;
import com.azure.messaging.servicebus.administration.models.SqlRuleFilter;
import com.azure.messaging.servicebus.administration.models.SubscriptionProperties;
import com.azure.messaging.servicebus.administration.models.SubscriptionRuntimeProperties;
import com.azure.messaging.servicebus.administration.models.TopicProperties;
import com.azure.messaging.servicebus.administration.models.TopicRuntimeProperties;
import com.azure.messaging.servicebus.models.ServiceBusReceiveMode;
import com.azure.messaging.servicebus.models.SubQueue;
import com.github.hirtenfelder.jsbe.model.ConnectionInfo;
import com.github.hirtenfelder.jsbe.model.ConnectionOptions;
import com.github.hirtenfelder.jsbe.model.EntityCounts;
import com.github.hirtenfelder.jsbe.model.EntityRef;
import com.github.hirtenfelder.jsbe.model.EntityType;
import com.github.hirtenfelder.jsbe.model.MessageInfo;
import com.github.hirtenfelder.jsbe.model.Prop;
import com.github.hirtenfelder.jsbe.model.SendRequest;
import com.github.hirtenfelder.jsbe.util.Formats;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.LongConsumer;

/**
 * Kapselt alle Zugriffe auf einen Service-Bus-Namespace. Alle Methoden sind blockierend und dürfen nicht
 * auf dem JavaFX-Application-Thread aufgerufen werden.
 */
public final class ServiceBusService {

    /** Anzeigeformat einer Regel. */
    public record RuleInfo(String name, String filter, String action) {
    }

    /** Ergebnis des Ladens der Entity-Liste. */
    public record QueueEntry(String name, EntityCounts counts) {
    }

    public record SubscriptionEntry(String topic, String name, EntityCounts counts) {
    }

    public record TopicEntry(String name, List<SubscriptionEntry> subscriptions) {
    }

    /**
     * @param listingDenied {@code true}, wenn Queues/Topics mangels Manage-Recht nicht aufgelistet werden konnten
     */
    public record Snapshot(List<QueueEntry> queues, List<TopicEntry> topics, boolean listingDenied) {

        public Snapshot(List<QueueEntry> queues, List<TopicEntry> topics) {
            this(queues, topics, false);
        }
    }

    private static final int PEEK_BATCH = 250;
    private static final int RECEIVE_BATCH = 250;
    private static final Duration RECEIVE_WAIT = Duration.ofSeconds(3);
    /** Obergrenze für das Durchsuchen einer Entity nach bestimmten Sequenznummern. */
    private static final int MAX_SCAN = 10_000;

    private final ConnectionInfo info;
    private final ConnectionOptions options;
    private final ServiceBusAdministrationClient admin;
    private final ServiceBusClientBuilder clientBuilder;
    /** Bei Entity-Connection-Strings: die (ggf. erkannte) Entity, sonst {@code null}. */
    private volatile EntityRef scopedEntity;

    public ServiceBusService(String connectionString) {
        this(ConnectionOptions.of(connectionString));
    }

    public ServiceBusService(ConnectionOptions options) {
        this.options = options;
        this.info = ConnectionInfo.parse(options.connectionString());
        ServiceBusAdministrationClientBuilder adminBuilder = new ServiceBusAdministrationClientBuilder();
        if (info.isEntityScoped()) {
            // Admin-Client akzeptiert keinen EntityPath und signiert sonst für den Namespace (siehe EntitySasCredential)
            EntitySasCredential credential = info.sharedAccessKey() != null
                    ? EntitySasCredential.fromKey(info.host(), info.entityPath(), info.keyName(), info.sharedAccessKey())
                    : EntitySasCredential.fromSignature(info.sharedAccessSignature());
            adminBuilder.credential(info.host(), credential);
        } else {
            adminBuilder.connectionString(info.connectionString());
        }
        this.admin = adminBuilder.buildClient();
        // Der Messaging-Client unterstützt EntityPath selbst und signiert pro Entity
        this.clientBuilder = new ServiceBusClientBuilder().connectionString(info.connectionString());
    }

    public ConnectionInfo info() {
        return info;
    }

    public boolean isEntityScoped() {
        return info.isEntityScoped();
    }

    /** Die Entity, auf die der Connection String beschränkt ist (erst nach {@link #loadSnapshot()} bekannt). */
    public EntityRef scopedEntity() {
        return scopedEntity;
    }

    // ------------------------------------------------------------------ Verwaltung

    public NamespaceProperties namespaceProperties() {
        return admin.getNamespaceProperties();
    }

    public List<String> listQueueNames() {
        List<String> names = new ArrayList<>();
        for (QueueProperties q : admin.listQueues()) {
            names.add(q.getName());
        }
        return names;
    }

    public List<String> listTopicNames() {
        List<String> names = new ArrayList<>();
        for (TopicProperties t : admin.listTopics()) {
            names.add(t.getName());
        }
        return names;
    }

    public List<String> listSubscriptionNames(String topic) {
        List<String> names = new ArrayList<>();
        for (SubscriptionProperties s : admin.listSubscriptions(topic)) {
            names.add(s.getSubscriptionName());
        }
        return names;
    }

    /**
     * Lädt alle Queues, Topics und Subscriptions inklusive Nachrichtenzähler. Die Zähler werden parallel
     * abgefragt; schlägt eine Abfrage fehl, ist der Zähler {@link EntityCounts#UNKNOWN}.
     */
    public Snapshot loadSnapshot() {
        if (info.isEntityScoped()) {
            return loadScopedSnapshot();
        }
        List<String> queueNames;
        List<String> topicNames;
        try {
            queueNames = listQueueNames();
            topicNames = listTopicNames();
        } catch (ClientAuthenticationException e) {
            // Schlüssel ohne Manage-Recht (nur Send/Listen): Entities müssen manuell hinzugefügt werden
            return new Snapshot(List.of(), List.of(), true);
        }
        ExecutorService pool = Executors.newFixedThreadPool(8, r -> {
            Thread t = new Thread(r, "jsbe-snapshot");
            t.setDaemon(true);
            return t;
        });
        try {
            List<CompletableFuture<QueueEntry>> queues = queueNames.stream()
                    .map(n -> CompletableFuture.supplyAsync(() -> new QueueEntry(n, safeCounts(EntityRef.queue(n))), pool))
                    .toList();
            List<CompletableFuture<TopicEntry>> topics = topicNames.stream()
                    .map(t -> CompletableFuture.supplyAsync(() -> new TopicEntry(t, listSubscriptionNames(t).stream()
                            .map(s -> new SubscriptionEntry(t, s, safeCounts(EntityRef.subscription(t, s))))
                            .toList()), pool))
                    .toList();
            return new Snapshot(
                    queues.stream().map(ServiceBusService::await).toList(),
                    topics.stream().map(ServiceBusService::await).toList());
        } finally {
            pool.shutdownNow();
        }
    }

    /**
     * Snapshot für Entity-Connection-Strings: Es ist nur die eine Queue bzw. das eine Topic sichtbar. Ohne
     * Manage-Recht schlagen Verwaltungsabfragen fehl; dann werden Typ und Subscriptions aus den
     * {@link ConnectionOptions} verwendet.
     */
    private Snapshot loadScopedSnapshot() {
        String name = info.entityPath();
        EntityType type = options.entityType() != null ? options.entityType() : detectEntityType(name);
        if (type == EntityType.QUEUE) {
            scopedEntity = EntityRef.queue(name);
            return new Snapshot(List.of(new QueueEntry(name, safeCounts(scopedEntity))), List.of());
        }
        scopedEntity = EntityRef.topic(name);
        Set<String> subscriptions = new LinkedHashSet<>(options.subscriptions());
        try {
            subscriptions.addAll(listSubscriptionNames(name));
        } catch (RuntimeException e) {
            // Keine Berechtigung zum Auflisten - nur die manuell angegebenen Subscriptions anzeigen
        }
        List<SubscriptionEntry> subs = subscriptions.stream()
                .map(s -> new SubscriptionEntry(name, s, safeCounts(EntityRef.subscription(name, s))))
                .toList();
        return new Snapshot(List.of(), List.of(new TopicEntry(name, subs)));
    }

    private EntityType detectEntityType(String name) {
        try {
            if (admin.getQueueExists(name)) {
                return EntityType.QUEUE;
            }
            if (admin.getTopicExists(name)) {
                return EntityType.TOPIC;
            }
        } catch (RuntimeException e) {
            throw new IllegalStateException("Der Typ von '" + name + "' (Queue oder Topic) konnte nicht ermittelt "
                    + "werden, vermutlich fehlt das Recht 'Manage'. Bitte den Typ im Verbindungsdialog angeben.", e);
        }
        throw new IllegalStateException("Es gibt weder eine Queue noch ein Topic namens '" + name + "'.");
    }

    private static <T> T await(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException re) {
                throw re;
            }
            throw e;
        }
    }

    private EntityCounts safeCounts(EntityRef ref) {
        try {
            return counts(ref);
        } catch (RuntimeException e) {
            return EntityCounts.UNKNOWN;
        }
    }

    public EntityCounts counts(EntityRef ref) {
        return switch (ref.type()) {
            case QUEUE -> {
                QueueRuntimeProperties r = admin.getQueueRuntimeProperties(ref.name());
                yield new EntityCounts(r.getActiveMessageCount(), r.getDeadLetterMessageCount(),
                        r.getScheduledMessageCount(), r.getTotalMessageCount());
            }
            case SUBSCRIPTION -> {
                SubscriptionRuntimeProperties r = admin.getSubscriptionRuntimeProperties(ref.topic(), ref.name());
                yield new EntityCounts(r.getActiveMessageCount(), r.getDeadLetterMessageCount(),
                        0, r.getTotalMessageCount());
            }
            case TOPIC -> {
                TopicRuntimeProperties r = admin.getTopicRuntimeProperties(ref.name());
                yield new EntityCounts(0, 0, r.getScheduledMessageCount(), 0);
            }
        };
    }

    /**
     * Prüft, ob die Entity Sessions erfordert. Ohne Manage-Recht ist das nicht abfragbar; dann wird
     * {@code false} angenommen (der Dienst meldet beim Empfangen ggf. selbst einen Fehler).
     */
    private boolean requiresSessionOrFalse(EntityRef ref) {
        try {
            return requiresSession(ref);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public boolean requiresSession(EntityRef ref) {
        return switch (ref.type()) {
            case QUEUE -> admin.getQueue(ref.name()).isSessionRequired();
            case SUBSCRIPTION -> admin.getSubscription(ref.topic(), ref.name()).isSessionRequired();
            case TOPIC -> false;
        };
    }

    /** Liefert alle Eigenschaften (Konfiguration und Laufzeitwerte) einer Entity zur Anzeige. */
    public List<Prop> describe(EntityRef ref) {
        List<Prop> p = new ArrayList<>();
        switch (ref.type()) {
            case QUEUE -> {
                QueueProperties q = admin.getQueue(ref.name());
                QueueRuntimeProperties r = admin.getQueueRuntimeProperties(ref.name());
                p.add(Prop.of("Name", q.getName()));
                p.add(Prop.of("Status", q.getStatus()));
                p.add(Prop.of("Aktive Nachrichten", r.getActiveMessageCount()));
                p.add(Prop.of("Dead-Letter-Nachrichten", r.getDeadLetterMessageCount()));
                p.add(Prop.of("Geplante Nachrichten", r.getScheduledMessageCount()));
                p.add(Prop.of("Transfer-Nachrichten", r.getTransferMessageCount()));
                p.add(Prop.of("Transfer-Dead-Letter-Nachrichten", r.getTransferDeadLetterMessageCount()));
                p.add(Prop.of("Nachrichten gesamt", r.getTotalMessageCount()));
                p.add(Prop.of("Größe", Formats.bytes(r.getSizeInBytes())));
                p.add(Prop.of("Max. Größe", q.getMaxSizeInMegabytes() + " MB"));
                p.add(Prop.of("Max. Nachrichtengröße", q.getMaxMessageSizeInKilobytes() + " KB"));
                p.add(Prop.of("Lock Duration", Formats.duration(q.getLockDuration())));
                p.add(Prop.of("Max Delivery Count", q.getMaxDeliveryCount()));
                p.add(Prop.of("Default Message TTL", Formats.duration(q.getDefaultMessageTimeToLive())));
                p.add(Prop.of("Auto Delete On Idle", Formats.duration(q.getAutoDeleteOnIdle())));
                p.add(Prop.of("Sessions erforderlich", q.isSessionRequired()));
                p.add(Prop.of("Duplikaterkennung", q.isDuplicateDetectionRequired()));
                p.add(Prop.of("Duplikaterkennung Zeitfenster", Formats.duration(q.getDuplicateDetectionHistoryTimeWindow())));
                p.add(Prop.of("Dead Lettering bei Ablauf", q.isDeadLetteringOnMessageExpiration()));
                p.add(Prop.of("Partitionierung", q.isPartitioningEnabled()));
                p.add(Prop.of("Batched Operations", q.isBatchedOperationsEnabled()));
                p.add(Prop.of("Forward To", q.getForwardTo()));
                p.add(Prop.of("Forward Dead-Lettered To", q.getForwardDeadLetteredMessagesTo()));
                p.add(Prop.of("User Metadata", q.getUserMetadata()));
                p.add(Prop.of("Erstellt", Formats.dateTime(r.getCreatedAt())));
                p.add(Prop.of("Geändert", Formats.dateTime(r.getUpdatedAt())));
                p.add(Prop.of("Letzter Zugriff", Formats.dateTime(r.getAccessedAt())));
            }
            case TOPIC -> {
                TopicProperties t = admin.getTopic(ref.name());
                TopicRuntimeProperties r = admin.getTopicRuntimeProperties(ref.name());
                p.add(Prop.of("Name", t.getName()));
                p.add(Prop.of("Status", t.getStatus()));
                p.add(Prop.of("Subscriptions", r.getSubscriptionCount()));
                p.add(Prop.of("Geplante Nachrichten", r.getScheduledMessageCount()));
                p.add(Prop.of("Größe", Formats.bytes(r.getSizeInBytes())));
                p.add(Prop.of("Max. Größe", t.getMaxSizeInMegabytes() + " MB"));
                p.add(Prop.of("Max. Nachrichtengröße", t.getMaxMessageSizeInKilobytes() + " KB"));
                p.add(Prop.of("Default Message TTL", Formats.duration(t.getDefaultMessageTimeToLive())));
                p.add(Prop.of("Auto Delete On Idle", Formats.duration(t.getAutoDeleteOnIdle())));
                p.add(Prop.of("Duplikaterkennung", t.isDuplicateDetectionRequired()));
                p.add(Prop.of("Duplikaterkennung Zeitfenster", Formats.duration(t.getDuplicateDetectionHistoryTimeWindow())));
                p.add(Prop.of("Partitionierung", t.isPartitioningEnabled()));
                p.add(Prop.of("Ordering unterstützt", t.isOrderingSupported()));
                p.add(Prop.of("Batched Operations", t.isBatchedOperationsEnabled()));
                p.add(Prop.of("User Metadata", t.getUserMetadata()));
                p.add(Prop.of("Erstellt", Formats.dateTime(r.getCreatedAt())));
                p.add(Prop.of("Geändert", Formats.dateTime(r.getUpdatedAt())));
                p.add(Prop.of("Letzter Zugriff", Formats.dateTime(r.getAccessedAt())));
            }
            case SUBSCRIPTION -> {
                SubscriptionProperties s = admin.getSubscription(ref.topic(), ref.name());
                SubscriptionRuntimeProperties r = admin.getSubscriptionRuntimeProperties(ref.topic(), ref.name());
                p.add(Prop.of("Name", s.getSubscriptionName()));
                p.add(Prop.of("Topic", s.getTopicName()));
                p.add(Prop.of("Status", s.getStatus()));
                p.add(Prop.of("Aktive Nachrichten", r.getActiveMessageCount()));
                p.add(Prop.of("Dead-Letter-Nachrichten", r.getDeadLetterMessageCount()));
                p.add(Prop.of("Transfer-Nachrichten", r.getTransferMessageCount()));
                p.add(Prop.of("Transfer-Dead-Letter-Nachrichten", r.getTransferDeadLetterMessageCount()));
                p.add(Prop.of("Nachrichten gesamt", r.getTotalMessageCount()));
                p.add(Prop.of("Lock Duration", Formats.duration(s.getLockDuration())));
                p.add(Prop.of("Max Delivery Count", s.getMaxDeliveryCount()));
                p.add(Prop.of("Default Message TTL", Formats.duration(s.getDefaultMessageTimeToLive())));
                p.add(Prop.of("Auto Delete On Idle", Formats.duration(s.getAutoDeleteOnIdle())));
                p.add(Prop.of("Sessions erforderlich", s.isSessionRequired()));
                p.add(Prop.of("Dead Lettering bei Ablauf", s.isDeadLetteringOnMessageExpiration()));
                p.add(Prop.of("Dead Lettering bei Filterfehlern", s.isDeadLetteringOnFilterEvaluationExceptions()));
                p.add(Prop.of("Batched Operations", s.isBatchedOperationsEnabled()));
                p.add(Prop.of("Forward To", s.getForwardTo()));
                p.add(Prop.of("Forward Dead-Lettered To", s.getForwardDeadLetteredMessagesTo()));
                p.add(Prop.of("User Metadata", s.getUserMetadata()));
                p.add(Prop.of("Erstellt", Formats.dateTime(r.getCreatedAt())));
                p.add(Prop.of("Geändert", Formats.dateTime(r.getUpdatedAt())));
                p.add(Prop.of("Letzter Zugriff", Formats.dateTime(r.getAccessedAt())));
            }
        }
        return p;
    }

    public void createQueue(String name, CreateQueueOptions options) {
        admin.createQueue(name, options);
    }

    public void createTopic(String name, CreateTopicOptions options) {
        admin.createTopic(name, options);
    }

    /**
     * Legt eine Subscription an. Ist {@code sqlFilter} gesetzt, wird statt der Standardregel ({@code 1=1})
     * eine Regel {@code $Default} mit diesem SQL-Filter angelegt.
     */
    public void createSubscription(String topic, String name, CreateSubscriptionOptions options, String sqlFilter) {
        if (sqlFilter == null || sqlFilter.isBlank()) {
            admin.createSubscription(topic, name, options);
        } else {
            admin.createSubscription(topic, name, "$Default", options,
                    new CreateRuleOptions(new SqlRuleFilter(sqlFilter.strip())));
        }
    }

    public void delete(EntityRef ref) {
        switch (ref.type()) {
            case QUEUE -> admin.deleteQueue(ref.name());
            case TOPIC -> admin.deleteTopic(ref.name());
            case SUBSCRIPTION -> admin.deleteSubscription(ref.topic(), ref.name());
        }
    }

    public List<RuleInfo> listRules(String topic, String subscription) {
        List<RuleInfo> rules = new ArrayList<>();
        for (RuleProperties r : admin.listRules(topic, subscription)) {
            rules.add(new RuleInfo(r.getName(), describeFilter(r.getFilter()), describeAction(r.getAction())));
        }
        return rules;
    }

    public void createSqlRule(String topic, String subscription, String ruleName, String sqlFilter, String sqlAction) {
        CreateRuleOptions options = new CreateRuleOptions(new SqlRuleFilter(sqlFilter));
        if (sqlAction != null && !sqlAction.isBlank()) {
            options.setAction(new SqlRuleAction(sqlAction));
        }
        admin.createRule(topic, subscription, ruleName, options);
    }

    public void deleteRule(String topic, String subscription, String ruleName) {
        admin.deleteRule(topic, subscription, ruleName);
    }

    static String describeFilter(RuleFilter filter) {
        if (filter instanceof SqlRuleFilter sql) {
            return "SQL: " + sql.getSqlExpression();
        }
        if (filter instanceof CorrelationRuleFilter c) {
            List<String> parts = new ArrayList<>();
            addIfSet(parts, "CorrelationId", c.getCorrelationId());
            addIfSet(parts, "MessageId", c.getMessageId());
            addIfSet(parts, "Subject", c.getLabel());
            addIfSet(parts, "To", c.getTo());
            addIfSet(parts, "ReplyTo", c.getReplyTo());
            addIfSet(parts, "SessionId", c.getSessionId());
            addIfSet(parts, "ReplyToSessionId", c.getReplyToSessionId());
            addIfSet(parts, "ContentType", c.getContentType());
            c.getProperties().forEach((k, v) -> parts.add(k + "=" + v));
            return "Correlation: " + String.join(", ", parts);
        }
        return filter == null ? "" : filter.toString();
    }

    static String describeAction(RuleAction action) {
        if (action instanceof SqlRuleAction sql) {
            return sql.getSqlExpression();
        }
        if (action == null || action instanceof EmptyRuleAction) {
            return "";
        }
        return action.toString();
    }

    private static void addIfSet(List<String> parts, String name, String value) {
        if (value != null && !value.isEmpty()) {
            parts.add(name + "=" + value);
        }
    }

    // ------------------------------------------------------------------ Nachrichten

    /** Sendet die Nachricht(en) an eine Queue oder ein Topic. Liefert die Anzahl gesendeter Nachrichten. */
    public int send(EntityRef target, SendRequest req) {
        if (!target.isSendable()) {
            throw new IllegalArgumentException("An " + target + " kann nicht gesendet werden.");
        }
        try (ServiceBusSenderClient sender = sender(target)) {
            ServiceBusMessageBatch batch = sender.createMessageBatch();
            for (int i = 0; i < req.count(); i++) {
                ServiceBusMessage msg = buildMessage(req, i);
                if (!batch.tryAddMessage(msg)) {
                    if (batch.getCount() == 0) {
                        throw new IllegalArgumentException("Nachricht ist zu groß für einen Batch ("
                                + batch.getMaxSizeInBytes() + " Bytes).");
                    }
                    sender.sendMessages(batch);
                    batch = sender.createMessageBatch();
                    if (!batch.tryAddMessage(msg)) {
                        throw new IllegalArgumentException("Nachricht ist zu groß für einen Batch.");
                    }
                }
            }
            if (batch.getCount() > 0) {
                sender.sendMessages(batch);
            }
        }
        return req.count();
    }

    static ServiceBusMessage buildMessage(SendRequest req, int index) {
        ServiceBusMessage msg = new ServiceBusMessage(BinaryData.fromString(req.body() == null ? "" : req.body()));
        String messageId = req.messageId();
        if (messageId == null) {
            messageId = UUID.randomUUID().toString();
        } else if (req.count() > 1) {
            messageId = messageId + "-" + (index + 1);
        }
        msg.setMessageId(messageId);
        msg.setContentType(req.contentType());
        msg.setSubject(req.subject());
        msg.setCorrelationId(req.correlationId());
        msg.setSessionId(req.sessionId());
        msg.setTo(req.to());
        msg.setReplyTo(req.replyTo());
        if (req.timeToLive() != null) {
            msg.setTimeToLive(req.timeToLive());
        }
        if (req.scheduleDelay() != null && !req.scheduleDelay().isZero()) {
            msg.setScheduledEnqueueTime(OffsetDateTime.now().plus(req.scheduleDelay()));
        }
        msg.getApplicationProperties().putAll(req.applicationProperties());
        return msg;
    }

    /** Liest bis zu {@code max} Nachrichten, ohne sie zu sperren oder zu entfernen. */
    public List<MessageInfo> peek(EntityRef ref, boolean deadLetter, int max) {
        checkReceivable(ref, deadLetter);
        List<MessageInfo> result = new ArrayList<>();
        try (ServiceBusReceiverClient receiver = receiver(ref, deadLetter, ServiceBusReceiveMode.PEEK_LOCK)) {
            long fromSequence = 0;
            while (result.size() < max) {
                int batchSize = Math.min(PEEK_BATCH, max - result.size());
                int received = 0;
                long last = fromSequence;
                for (ServiceBusReceivedMessage m : receiver.peekMessages(batchSize, fromSequence)) {
                    result.add(MessageInfo.from(m));
                    last = Math.max(last, m.getSequenceNumber());
                    received++;
                }
                if (received == 0) {
                    break;
                }
                fromSequence = last + 1;
            }
        }
        return result;
    }

    /** Empfängt und entfernt bis zu {@code max} Nachrichten. */
    public List<MessageInfo> receiveAndDelete(EntityRef ref, boolean deadLetter, int max) {
        checkReceivable(ref, deadLetter);
        List<MessageInfo> result = new ArrayList<>();
        try (ServiceBusReceiverClient receiver = receiver(ref, deadLetter, ServiceBusReceiveMode.RECEIVE_AND_DELETE)) {
            while (result.size() < max) {
                int received = 0;
                for (ServiceBusReceivedMessage m : receiver.receiveMessages(Math.min(RECEIVE_BATCH, max - result.size()), RECEIVE_WAIT)) {
                    result.add(MessageInfo.from(m));
                    received++;
                }
                if (received == 0) {
                    break;
                }
            }
        }
        return result;
    }

    /** Entfernt alle Nachrichten. Liefert die Anzahl entfernter Nachrichten. */
    public long purge(EntityRef ref, boolean deadLetter, LongConsumer progress) {
        checkReceivable(ref, deadLetter);
        long total = 0;
        try (ServiceBusReceiverClient receiver = receiver(ref, deadLetter, ServiceBusReceiveMode.RECEIVE_AND_DELETE)) {
            while (true) {
                int received = 0;
                for (ServiceBusReceivedMessage ignored : receiver.receiveMessages(RECEIVE_BATCH, RECEIVE_WAIT)) {
                    received++;
                }
                if (received == 0) {
                    break;
                }
                total += received;
                if (progress != null) {
                    progress.accept(total);
                }
            }
        }
        return total;
    }

    /**
     * Löscht die Nachrichten mit den angegebenen Sequenznummern. Dazu werden Nachrichten im Peek-Lock-Modus
     * empfangen; nicht betroffene Nachrichten werden wieder freigegeben (ihr Delivery Count steigt dabei).
     */
    public int deleteMessages(EntityRef ref, boolean deadLetter, Set<Long> sequenceNumbers) {
        checkReceivable(ref, deadLetter);
        try (ServiceBusReceiverClient receiver = receiver(ref, deadLetter, ServiceBusReceiveMode.PEEK_LOCK)) {
            return processLocked(receiver, sequenceNumbers, m -> {
            });
        }
    }

    /**
     * Sendet Dead-Letter-Nachrichten erneut an die ursprüngliche Entity (bei Subscriptions an das Topic) und
     * entfernt sie aus der DLQ. {@code sequenceNumbers == null} bedeutet: alle.
     */
    public int resubmitDeadLetters(EntityRef ref, Set<Long> sequenceNumbers) {
        if (!ref.isReceivable()) {
            throw new IllegalArgumentException("Für " + ref + " gibt es keine Dead-Letter-Queue.");
        }
        EntityRef target = ref.type() == EntityType.SUBSCRIPTION ? EntityRef.topic(ref.topic()) : ref;
        try (ServiceBusSenderClient sender = sender(target);
             ServiceBusReceiverClient receiver = receiver(ref, true, ServiceBusReceiveMode.PEEK_LOCK)) {
            return processLocked(receiver, sequenceNumbers, m -> sender.sendMessage(copyForResubmit(m)));
        }
    }

    static ServiceBusMessage copyForResubmit(ServiceBusReceivedMessage m) {
        ServiceBusMessage copy = new ServiceBusMessage(m);
        copy.getApplicationProperties().remove("DeadLetterReason");
        copy.getApplicationProperties().remove("DeadLetterErrorDescription");
        return copy;
    }

    @FunctionalInterface
    private interface MessageAction {
        void apply(ServiceBusReceivedMessage message);
    }

    private int processLocked(ServiceBusReceiverClient receiver, Set<Long> sequenceNumbers, MessageAction action) {
        Set<Long> remaining = sequenceNumbers == null ? null : new HashSet<>(sequenceNumbers);
        Set<Long> seen = new HashSet<>();
        List<ServiceBusReceivedMessage> held = new ArrayList<>();
        int processed = 0;
        try {
            while ((remaining == null || !remaining.isEmpty()) && seen.size() < MAX_SCAN) {
                int received = 0;
                int fresh = 0;
                for (ServiceBusReceivedMessage m : receiver.receiveMessages(RECEIVE_BATCH, RECEIVE_WAIT)) {
                    received++;
                    if (seen.add(m.getSequenceNumber())) {
                        fresh++;
                    }
                    if (remaining == null || remaining.remove(m.getSequenceNumber())) {
                        action.apply(m);
                        receiver.complete(m);
                        processed++;
                    } else {
                        held.add(m);
                    }
                }
                // Ende erreicht oder nur noch bereits gesehene Nachrichten (abgelaufene Locks)
                if (received == 0 || fresh == 0) {
                    break;
                }
            }
        } finally {
            for (ServiceBusReceivedMessage m : held) {
                try {
                    receiver.abandon(m);
                } catch (RuntimeException ignored) {
                    // Lock evtl. bereits abgelaufen - Nachricht ist dann ohnehin wieder verfügbar
                }
            }
        }
        return processed;
    }

    private void checkReceivable(EntityRef ref, boolean deadLetter) {
        if (!ref.isReceivable()) {
            throw new IllegalArgumentException("Von einem Topic kann nicht direkt empfangen werden. "
                    + "Bitte eine Subscription auswählen.");
        }
        if (!deadLetter && requiresSessionOrFalse(ref)) {
            throw new UnsupportedOperationException(ref + " erfordert Sessions. Das Lesen session-basierter "
                    + "Nachrichten wird in dieser Version nur für die Dead-Letter-Queue unterstützt.");
        }
    }

    private ServiceBusSenderClient sender(EntityRef target) {
        var b = clientBuilder.sender();
        if (target.type() == EntityType.QUEUE) {
            b.queueName(target.name());
        } else {
            b.topicName(target.name());
        }
        return b.buildClient();
    }

    private ServiceBusReceiverClient receiver(EntityRef ref, boolean deadLetter, ServiceBusReceiveMode mode) {
        var b = clientBuilder.receiver().receiveMode(mode).prefetchCount(0);
        if (ref.type() == EntityType.QUEUE) {
            b.queueName(ref.name());
        } else {
            b.topicName(ref.topic()).subscriptionName(ref.name());
        }
        if (deadLetter) {
            b.subQueue(SubQueue.DEAD_LETTER_QUEUE);
        }
        return b.buildClient();
    }
}
