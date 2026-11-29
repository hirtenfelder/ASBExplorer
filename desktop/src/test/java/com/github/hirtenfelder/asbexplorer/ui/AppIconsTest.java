package com.github.hirtenfelder.asbexplorer.ui;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class AppIconsTest {

    @Test
    void allIconSizesArePackaged() throws Exception {
        for (int size : new int[]{16, 24, 32, 48, 64, 128, 256, 512, 1024}) {
            try (InputStream in = AppIcons.class.getResourceAsStream(AppIcons.resource(size))) {
                assertNotNull(in, "Icon fehlt: " + size);
                BufferedImage img = ImageIO.read(in);
                assertEquals(size, img.getWidth());
                assertEquals(size, img.getHeight());
            }
        }
    }
}
