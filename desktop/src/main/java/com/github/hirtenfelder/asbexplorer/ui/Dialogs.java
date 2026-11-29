package com.github.hirtenfelder.asbexplorer.ui;

import com.github.hirtenfelder.asbexplorer.App;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.layout.Priority;
import javafx.stage.Window;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Optional;

/** Standard-Meldungsdialoge. */
public final class Dialogs {

    private Dialogs() {
    }

    public static void error(Window owner, String title, Throwable t) {
        Throwable root = rootCause(t);
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(owner);
        AppIcons.apply(alert);
        alert.setTitle("Error");
        alert.setHeaderText(title);
        String message = root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage();
        alert.setContentText(abbreviate(message, 1200));

        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        TextArea details = new TextArea(sw.toString());
        details.setEditable(false);
        details.getStyleClass().add("mono");
        details.setPrefRowCount(16);
        GridPane.setVgrow(details, Priority.ALWAYS);
        GridPane.setHgrow(details, Priority.ALWAYS);
        GridPane pane = new GridPane();
        pane.add(new Label("Details:"), 0, 0);
        pane.add(details, 0, 1);
        alert.getDialogPane().setExpandableContent(pane);
        alert.setResizable(true);
        alert.showAndWait();
    }

    public static void error(Window owner, String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.initOwner(owner);
        AppIcons.apply(alert);
        alert.setTitle("Error");
        alert.setHeaderText(title);
        alert.showAndWait();
    }

    public static void info(Window owner, String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.initOwner(owner);
        AppIcons.apply(alert);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    /** Info-Dialog ("Über") mit App-Icon, Version und verwendeten Komponenten. */
    public static void about(Window owner) {
        Alert alert = new Alert(Alert.AlertType.NONE, null, ButtonType.OK);
        alert.initOwner(owner);
        AppIcons.apply(alert);
        alert.setTitle("About " + App.TITLE);
        alert.setHeaderText(null);

        ImageView icon = new ImageView(AppIcons.images().stream()
                .filter(i -> i.getWidth() == 128).findFirst()
                .orElse(AppIcons.images().isEmpty() ? null : AppIcons.images().getLast()));
        icon.setFitWidth(96);
        icon.setFitHeight(96);
        icon.setPreserveRatio(true);
        icon.setSmooth(true);

        Label title = new Label(App.TITLE);
        title.getStyleClass().add("title");
        String version = App.class.getPackage().getImplementationVersion();
        Label subtitle = new Label(App.SUBTITLE);
        subtitle.setStyle("-fx-font-weight: bold;");
        Label versionLabel = new Label(version == null ? "Development version" : "Version " + version);
        versionLabel.getStyleClass().add("subtitle");
        Label description = new Label("Manage queues, topics and subscriptions, send and inspect messages and "
                + "handle dead-lettered messages.");
        description.setWrapText(true);
        Label components = new Label("Java " + Runtime.version().feature()
                + " · JavaFX " + System.getProperty("javafx.version", "?")
                + " · Azure SDK (azure-messaging-servicebus)");
        components.getStyleClass().add("hint");
        Hyperlink projectLink = new Hyperlink(App.PROJECT_URL.replaceFirst("^https://", ""));
        projectLink.setOnAction(e -> App.openInBrowser(App.PROJECT_URL));
        projectLink.setPadding(Insets.EMPTY);

        VBox text = new VBox(6, title, subtitle, versionLabel, description, projectLink, components);
        text.setPrefWidth(380);
        HBox content = new HBox(20, icon, text);
        content.setAlignment(Pos.TOP_LEFT);
        content.setPadding(new Insets(16));
        alert.getDialogPane().setContent(content);
        alert.showAndWait();
    }

    /** Bestätigungsdialog. Liefert {@code true}, wenn der Benutzer bestätigt. */
    public static boolean confirm(Window owner, String title, String message, String okLabel) {
        ButtonType ok = new ButtonType(okLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ok, cancel);
        alert.initOwner(owner);
        AppIcons.apply(alert);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.getDialogPane().setMinWidth(480);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ok;
    }

    private static Throwable rootCause(Throwable t) {
        Throwable current = t;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        // Bei aussagekräftiger äußerer Meldung lieber diese verwenden
        if (current.getMessage() == null && t.getMessage() != null) {
            return t;
        }
        return current;
    }

    private static String abbreviate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + " …";
    }
}
