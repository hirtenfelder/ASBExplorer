package com.github.hirtenfelder.asbexplorer.intellij;

import com.github.hirtenfelder.asbexplorer.model.ConnectionOptions;
import com.github.hirtenfelder.asbexplorer.model.EntityRef;
import com.github.hirtenfelder.asbexplorer.model.EntityType;
import com.intellij.credentialStore.CredentialAttributes;
import com.intellij.credentialStore.CredentialAttributesKt;
import com.intellij.ide.passwordSafe.PasswordSafe;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Gespeicherte Verbindungen. Name, Entity-Typ und manuell hinzugefügte Entities liegen in der IDE-Konfiguration
 * ({@code jservicebus-explorer.xml}), der Connection String selbst verschlüsselt im IDE-Passwortspeicher.
 */
@Service(Service.Level.APP)
// Name und Datei stammen aus der Zeit vor der Umbenennung in ASBExplorer und bleiben für bestehende Installationen gleich
@State(name = "JServiceBusExplorerConnections", storages = @Storage("jservicebus-explorer.xml"))
public final class ConnectionStore implements PersistentStateComponent<ConnectionStore.StoreState> {

    // Interner Schlüssel im Passwortspeicher - unverändert seit vor der Umbenennung in ASBExplorer,
    // damit gespeicherte Connection Strings erhalten bleiben. Nicht ändern!
    private static final String CREDENTIAL_SUBSYSTEM = "JServiceBus Explorer";

    public static final class StoreState {
        public List<SavedConnection> connections = new ArrayList<>();
    }

    public static final class SavedConnection {
        public String id = "";
        public String name = "";
        /** {@code QUEUE}, {@code TOPIC} oder leer (automatisch). */
        public String entityType = "";
        public List<String> subscriptions = new ArrayList<>();
        /** Kodierte {@link EntityRef}s (siehe {@link EntityRef#encode()}). */
        public List<String> manualEntities = new ArrayList<>();

        @Override
        public String toString() {
            return name;
        }
    }

    private StoreState state = new StoreState();

    public static ConnectionStore getInstance() {
        return ApplicationManager.getApplication().getService(ConnectionStore.class);
    }

    @Override
    public @NotNull StoreState getState() {
        return state;
    }

    @Override
    public void loadState(@NotNull StoreState loaded) {
        state = loaded;
    }

    public List<SavedConnection> connections() {
        return List.copyOf(state.connections);
    }

    /** Speichert eine Verbindung (gleicher Name wird ersetzt). Nicht auf dem EDT aufrufen. */
    public SavedConnection save(String name, ConnectionOptions options) {
        SavedConnection existing = state.connections.stream()
                .filter(c -> c.name.equals(name)).findFirst().orElse(null);
        SavedConnection connection = existing != null ? existing : new SavedConnection();
        if (existing == null) {
            connection.id = UUID.randomUUID().toString();
            connection.name = name;
            state.connections.add(connection);
        }
        connection.entityType = options.entityType() == null ? "" : options.entityType().name();
        connection.subscriptions = new ArrayList<>(options.subscriptions());
        PasswordSafe.getInstance().setPassword(credentials(connection), options.connectionString());
        return connection;
    }

    /** Liest die Verbindung inkl. Connection String aus dem Passwortspeicher. Nicht auf dem EDT aufrufen. */
    public ConnectionOptions load(SavedConnection connection) {
        String cs = PasswordSafe.getInstance().getPassword(credentials(connection));
        if (cs == null || cs.isBlank()) {
            throw new IllegalStateException("No connection string stored for '" + connection.name + "'.");
        }
        EntityType type = connection.entityType == null || connection.entityType.isEmpty()
                ? null : EntityType.valueOf(connection.entityType);
        return new ConnectionOptions(cs, type, connection.subscriptions);
    }

    /** Entfernt die Verbindung inkl. Connection String. Nicht auf dem EDT aufrufen. */
    public void remove(SavedConnection connection) {
        state.connections.removeIf(c -> c.id.equals(connection.id));
        PasswordSafe.getInstance().setPassword(credentials(connection), null);
    }

    public List<EntityRef> manualEntities(SavedConnection connection) {
        List<EntityRef> refs = new ArrayList<>();
        for (String encoded : connection.manualEntities) {
            try {
                refs.add(EntityRef.decode(encoded));
            } catch (IllegalArgumentException ignored) {
                // ungültiger Eintrag
            }
        }
        return refs;
    }

    public void setManualEntities(SavedConnection connection, Collection<EntityRef> refs) {
        connection.manualEntities = new ArrayList<>(refs.stream().map(EntityRef::encode).toList());
    }

    private static CredentialAttributes credentials(SavedConnection connection) {
        return new CredentialAttributes(CredentialAttributesKt.generateServiceName(CREDENTIAL_SUBSYSTEM, connection.id));
    }
}
