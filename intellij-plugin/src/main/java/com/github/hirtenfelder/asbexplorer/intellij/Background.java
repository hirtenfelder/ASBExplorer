package com.github.hirtenfelder.asbexplorer.intellij;

import com.github.hirtenfelder.asbexplorer.util.Errors;
import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.text.StringUtil;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Führt blockierende Service-Bus-Aufrufe als IDE-Hintergrund-Task aus. */
public final class Background {

    public static final String NOTIFICATION_GROUP = "ASB Explorer";

    private Background() {
    }

    /** Ergebnis auf dem EDT; Fehler werden als Benachrichtigung angezeigt. */
    public static <T> void run(Project project, String title, Callable<T> work, Consumer<T> onSuccess) {
        run(project, title, work, onSuccess, null, true);
    }

    /** Wie {@link #run}, aber ohne Fehler-Benachrichtigung; nur {@code onFailure} wird aufgerufen. */
    public static <T> void runQuietly(Project project, String title, Callable<T> work, Consumer<T> onSuccess,
                                      Consumer<Throwable> onFailure) {
        run(project, title, work, onSuccess, onFailure, false);
    }

    private static <T> void run(Project project, String title, Callable<T> work, Consumer<T> onSuccess,
                                Consumer<Throwable> onFailure, boolean notifyOnError) {
        new Task.Backgroundable(project, title, false) {
            private T result;

            @Override
            public void run(@NotNull ProgressIndicator indicator) {
                indicator.setIndeterminate(true);
                try {
                    result = withPluginClassLoader(work);
                } catch (RuntimeException e) {
                    throw e;
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }

            @Override
            public void onSuccess() {
                if (onSuccess != null) {
                    onSuccess.accept(result);
                }
            }

            @Override
            public void onThrowable(@NotNull Throwable error) {
                // Bewusst ohne super.onThrowable(): das würde einen IDE-Fehlerbericht auslösen
                if (notifyOnError) {
                    error(project, title + " failed", error);
                }
                if (onFailure != null) {
                    onFailure.accept(error);
                }
            }
        }.queue();
    }

    /**
     * Das Azure SDK lädt Komponenten (z.B. den HTTP-Client) per {@link java.util.ServiceLoader}. Im Plugin muss
     * dafür der Classloader des Plugins als Context-Classloader gesetzt sein.
     */
    public static <T> T withPluginClassLoader(Callable<T> work) throws Exception {
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(Background.class.getClassLoader());
        try {
            return work.call();
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    public static void error(Project project, String title, Throwable error) {
        notify(project, title, Errors.describe(error), NotificationType.ERROR);
    }

    public static void info(Project project, String text) {
        notify(project, "", text, NotificationType.INFORMATION);
    }

    private static void notify(Project project, String title, String content, NotificationType type) {
        NotificationGroupManager.getInstance()
                .getNotificationGroup(NOTIFICATION_GROUP)
                .createNotification(StringUtil.escapeXmlEntities(title), StringUtil.escapeXmlEntities(content), type)
                .notify(project);
    }
}
