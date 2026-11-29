package com.github.hirtenfelder.asbexplorer.ui;

import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.stage.Window;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Führt blockierende Arbeit im Hintergrund aus und meldet Ergebnis bzw. Fehler auf dem FX-Thread.
 * Zeigt den Fortschritt in der Statusleiste an.
 */
public final class TaskRunner {

    private final ExecutorService executor = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "asbexplorer-worker");
        t.setDaemon(true);
        return t;
    });
    private final Label statusLabel;
    private final ProgressIndicator indicator;
    private final Window owner;
    private int running;

    public TaskRunner(Label statusLabel, ProgressIndicator indicator, Window owner) {
        this.statusLabel = statusLabel;
        this.indicator = indicator;
        this.owner = owner;
        indicator.setVisible(false);
    }

    public <T> void run(String description, Callable<T> work, Consumer<T> onSuccess) {
        run(description, work, onSuccess, null);
    }

    /**
     * @param onFailure wird zusätzlich zur Fehlermeldung aufgerufen (darf {@code null} sein)
     */
    public <T> void run(String description, Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onFailure) {
        run(description, work, onSuccess, onFailure, true);
    }

    /** Wie {@link #run}, zeigt bei Fehlern aber keinen Dialog; nur {@code onFailure} wird aufgerufen. */
    public <T> void runQuietly(String description, Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onFailure) {
        run(description, work, onSuccess, onFailure, false);
    }

    private <T> void run(String description, Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onFailure,
                         boolean showErrorDialog) {
        begin(description);
        executor.submit(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> {
                    end(description + " – done");
                    if (onSuccess != null) {
                        onSuccess.accept(result);
                    }
                });
            } catch (Throwable t) {
                Platform.runLater(() -> {
                    end(description + " – failed");
                    if (showErrorDialog) {
                        Dialogs.error(owner, description, t);
                    }
                    if (onFailure != null) {
                        onFailure.accept(t);
                    }
                });
            }
        });
    }

    /** Setzt den Statustext (threadsicher). */
    public void status(String text) {
        if (Platform.isFxApplicationThread()) {
            statusLabel.setText(text);
        } else {
            Platform.runLater(() -> statusLabel.setText(text));
        }
    }

    /** Kurze, für Benutzer verständliche Fehlermeldung (inkl. Hinweis bei fehlender Berechtigung). */
    public static String describeFailure(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String text = (String.valueOf(t.getMessage()) + " " + root.getMessage()).toLowerCase(java.util.Locale.ROOT);
        if (text.contains("401") || text.contains("unauthorized") || text.contains("manage")
                || text.contains("claim")) {
            return "Not authorized – the 'Manage' right is required for management data.";
        }
        String message = root.getMessage() != null ? root.getMessage() : t.getMessage();
        return message == null ? root.getClass().getSimpleName() : message;
    }

    private void begin(String description) {
        running++;
        indicator.setVisible(true);
        statusLabel.setText(description + " …");
    }

    private void end(String text) {
        running = Math.max(0, running - 1);
        indicator.setVisible(running > 0);
        statusLabel.setText(text);
    }
}
