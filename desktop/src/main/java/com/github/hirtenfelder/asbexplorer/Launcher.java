package com.github.hirtenfelder.asbexplorer;

import com.github.hirtenfelder.asbexplorer.ui.AppIcons;
import javafx.application.Application;

import javax.imageio.ImageIO;
import java.awt.Taskbar;
import java.io.InputStream;
import java.util.Locale;

/**
 * Einstiegspunkt. Diese Klasse erbt bewusst nicht von {@link Application}, damit die Anwendung auch ohne
 * Modulpfad (z.B. direkt aus der IDE oder per {@code java -jar}) startet.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        setMacDockIcon();
        Application.launch(App.class, args);
    }

    /** JavaFX setzt unter macOS kein Dock-Icon; das geht nur über {@code java.awt.Taskbar}. */
    private static void setMacDockIcon() {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac")) {
            return;
        }
        try (InputStream in = Launcher.class.getResourceAsStream(AppIcons.resource(512))) {
            if (in != null && Taskbar.isTaskbarSupported()
                    && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
                Taskbar.getTaskbar().setIconImage(ImageIO.read(in));
            }
        } catch (Throwable t) {
            // Nur Kosmetik - der Start darf daran nicht scheitern
        }
    }
}
