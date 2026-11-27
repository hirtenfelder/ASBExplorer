package com.github.hirtenfelder.jsbe;

import com.github.hirtenfelder.jsbe.ui.AppIcons;
import com.github.hirtenfelder.jsbe.ui.MainWindow;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

public class App extends Application {

    public static final String TITLE = "JServiceBus Explorer";

    @Override
    public void start(Stage stage) {
        MainWindow window = new MainWindow(stage);
        Scene scene = new Scene(window.root(), 1280, 820);
        scene.getStylesheets().add(Objects.requireNonNull(App.class.getResource("styles.css")).toExternalForm());
        stage.setScene(scene);
        stage.setTitle(TITLE);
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
