package com.github.hirtenfelder.asbexplorer.ui;

import javafx.scene.control.Dialog;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** App-Icon in mehreren Größen (erzeugt mit {@code tools/IconGenerator.java}). */
public final class AppIcons {

    private static final int[] SIZES = {16, 24, 32, 48, 64, 128, 256, 512};
    private static List<Image> images;

    private AppIcons() {
    }

    /** Klassenpfad-Ressource des Icons in der angegebenen Größe. */
    public static String resource(int size) {
        return "/com/github/hirtenfelder/asbexplorer/icons/app-" + size + ".png";
    }

    public static synchronized List<Image> images() {
        if (images == null) {
            List<Image> list = new ArrayList<>();
            for (int size : SIZES) {
                try (InputStream in = AppIcons.class.getResourceAsStream(resource(size))) {
                    if (in != null) {
                        list.add(new Image(in));
                    }
                } catch (java.io.IOException ignored) {
                    // Icon fehlt - nicht kritisch
                }
            }
            images = List.copyOf(list);
        }
        return images;
    }

    public static void apply(Window window) {
        if (window instanceof Stage stage) {
            stage.getIcons().setAll(images());
        }
    }

    public static void apply(Dialog<?> dialog) {
        apply(dialog.getDialogPane().getScene().getWindow());
    }
}
