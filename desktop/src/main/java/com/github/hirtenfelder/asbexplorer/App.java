package com.github.hirtenfelder.asbexplorer;

import com.github.hirtenfelder.asbexplorer.ui.AppIcons;
import com.github.hirtenfelder.asbexplorer.ui.MainWindow;
import javafx.application.Application;
import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

public class App extends Application {

    public static final String TITLE = "ASB Explorer";
    public static final String SUBTITLE = "The Azure Service Bus Explorer";
    public static final String PROJECT_URL = "https://github.com/hirtenfelder/ASBExplorer";

    private static HostServices hostServices;

    /** Öffnet die URL im Standardbrowser des Systems. */
    public static void openInBrowser(String url) {
        if (hostServices != null) {
            hostServices.showDocument(url);
        }
    }

    @Override
    public void start(Stage stage) {
        hostServices = getHostServices();
        MainWindow window = new MainWindow(stage);
        Scene scene = new Scene(window.root(), 1280, 820);
        scene.getStylesheets().add(Objects.requireNonNull(App.class.getResource("styles.css")).toExternalForm());
        stage.setScene(scene);
        stage.setTitle(TITLE + " – " + SUBTITLE);
        AppIcons.apply(stage);
        stage.show();
        Platform.runLater(window::showConnectDialog);
    }

    @Override
    public void stop() {
        // Das Azure SDK startet eigene (nicht-Daemon-)Threads; diese sollen das Beenden nicht blockieren.
        System.exit(0);
    }
}
