import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Erzeugt das App-Icon (Nachrichten-Warteschlange auf einem "Bus" plus Lupe) als PNG in mehreren Größen und
 * optional als {@code app.icns} (macOS) und {@code app.ico} (Windows) für die Installer.
 * <p>
 * Aufruf (aus dem Projektverzeichnis):
 * <pre>java tools/IconGenerator.java desktop/src/main/resources/com/github/hirtenfelder/asbexplorer/icons desktop/src/packaging</pre>
 * Gezeichnet wird in einem 1024er-Koordinatensystem, das auf die Zielgröße skaliert wird.
 */
public class IconGenerator {

    private static final int[] SIZES = {16, 24, 32, 48, 64, 128, 256, 512, 1024};

    private static final Color BLUE_LIGHT = new Color(0x3AA0F0);
    private static final Color BLUE_DARK = new Color(0x0A4A9A);
    private static final Color WHITE = Color.WHITE;
    private static final Color ACCENT = new Color(0xFFB900); // Akzent für die "aktive" Nachricht

    public static void main(String[] args) throws IOException {
        File dir = new File(args.length > 0 ? args[0] : "icons");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("Verzeichnis kann nicht angelegt werden: " + dir);
        }
        for (int size : SIZES) {
            File file = new File(dir, "app-" + size + ".png");
            ImageIO.write(render(size), "png", file);
            System.out.println("geschrieben: " + file);
        }
        if (args.length > 1) {
            File packaging = new File(args[1]);
            if (!packaging.isDirectory() && !packaging.mkdirs()) {
                throw new IOException("Verzeichnis kann nicht angelegt werden: " + packaging);
            }
            writeIcns(new File(packaging, "app.icns"));
            writeIco(new File(packaging, "app.ico"));
        }
    }

    private static byte[] png(int size) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(render(size), "png", out);
        return out.toByteArray();
    }

    /** Apple Icon Image (.icns) mit PNG-Einträgen (unterstützt ab macOS 10.7). */
    static void writeIcns(File file) throws IOException {
        // Typ -> Pixelgröße; ic11..ic14 sind die Retina-Varianten (@2x)
        String[] types = {"icp4", "icp5", "ic11", "ic12", "ic07", "ic13", "ic08", "ic14", "ic09", "ic10"};
        int[] sizes = {16, 32, 32, 64, 128, 256, 256, 512, 512, 1024};
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        DataOutputStream entries = new DataOutputStream(body);
        for (int i = 0; i < types.length; i++) {
            byte[] data = png(sizes[i]);
            entries.writeBytes(types[i]);
            entries.writeInt(8 + data.length);
            entries.write(data);
        }
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(file))) {
            out.writeBytes("icns");
            out.writeInt(8 + body.size());
            body.writeTo(out);
        }
        System.out.println("geschrieben: " + file);
    }

    /** Windows-Icon (.ico) mit PNG-Einträgen (unterstützt ab Windows Vista). */
    static void writeIco(File file) throws IOException {
        int[] sizes = {16, 24, 32, 48, 64, 128, 256};
        byte[][] images = new byte[sizes.length][];
        for (int i = 0; i < sizes.length; i++) {
            images[i] = png(sizes[i]);
        }
        int offset = 6 + 16 * sizes.length;
        ByteBuffer header = ByteBuffer.allocate(offset).order(ByteOrder.LITTLE_ENDIAN);
        header.putShort((short) 0).putShort((short) 1).putShort((short) sizes.length);
        for (int i = 0; i < sizes.length; i++) {
            header.put((byte) (sizes[i] >= 256 ? 0 : sizes[i]));   // Breite (0 = 256)
            header.put((byte) (sizes[i] >= 256 ? 0 : sizes[i]));   // Höhe
            header.put((byte) 0).put((byte) 0);                     // Palette, reserviert
            header.putShort((short) 1).putShort((short) 32);        // Farbebenen, Bit pro Pixel
            header.putInt(images[i].length).putInt(offset);
            offset += images[i].length;
        }
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(header.array());
            for (byte[] image : images) {
                out.write(image);
            }
        }
        System.out.println("geschrieben: " + file);
    }

    static BufferedImage render(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(size / 1024.0, size / 1024.0);
        boolean small = size <= 32; // kleine Größen: weniger Details, kräftigere Linien

        // Hintergrund: abgerundetes Quadrat mit diagonalem Verlauf (macOS-Raster: 100 px Rand)
        double margin = small ? 24 : 100;
        double side = 1024 - 2 * margin;
        Shape background = new RoundRectangle2D.Double(margin, margin, side, side, side * 0.45, side * 0.45);
        g.setPaint(new GradientPaint((float) margin, (float) margin, BLUE_LIGHT,
                (float) (margin + side), (float) (margin + side), BLUE_DARK));
        g.fill(background);

        // Dezenter Glanz oben links
        g.setClip(background);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(margin + side * 0.25, margin + side * 0.1),
                (float) (side * 0.75), new float[]{0f, 1f},
                new Color[]{new Color(255, 255, 255, 70), new Color(255, 255, 255, 0)}));
        g.fill(background);
        g.setClip(null);

        // Bus-Leitung mit Pfeil
        double railY = small ? 560 : 492;
        double railStroke = small ? 56 : 30;
        g.setColor(new Color(255, 255, 255, 230));
        g.setStroke(new BasicStroke((float) railStroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(small ? 150 : 215, railY, small ? 820 : 790, railY));
        Path2D arrow = new Path2D.Double();
        double tipX = small ? 880 : 830;
        double head = small ? 90 : 62;
        arrow.moveTo(tipX - head, railY - head);
        arrow.lineTo(tipX, railY);
        arrow.lineTo(tipX - head, railY + head);
        g.draw(arrow);

        // Nachrichten (Umschläge) auf der Leitung
        if (small) {
            drawEnvelope(g, 160, 250, 310, 220, 1f, WHITE);
            drawEnvelope(g, 540, 250, 310, 220, 1f, ACCENT);
        } else {
            drawEnvelope(g, 215, 285, 170, 120, 0.55f, WHITE);
            drawEnvelope(g, 410, 285, 170, 120, 0.8f, WHITE);
            drawEnvelope(g, 605, 285, 170, 120, 1f, ACCENT);
        }

        // Lupe ("Explorer")
        double cx = small ? 500 : 560;
        double cy = small ? 760 : 680;
        double r = small ? 120 : 120;
        double ring = small ? 70 : 44;
        // Schatten
        g.setColor(new Color(0, 0, 0, 45));
        g.setStroke(new BasicStroke((float) ring, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Double(cx - r + 10, cy - r + 14, 2 * r, 2 * r));
        // Glas
        g.setColor(new Color(0x0A4A9A));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        g.setColor(new Color(255, 255, 255, 60));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        // Griff
        double hx = cx + r * 0.72;
        double hy = cy + r * 0.72;
        double handleLen = small ? 120 : 120;
        g.setColor(WHITE);
        g.setStroke(new BasicStroke((float) (small ? 90 : 66), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(hx, hy, hx + handleLen, hy + handleLen));
        // Ring
        g.setStroke(new BasicStroke((float) ring, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        // Glanzlicht im Glas
        if (!small) {
            g.setColor(new Color(255, 255, 255, 150));
            g.setStroke(new BasicStroke(18f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new java.awt.geom.Arc2D.Double(cx - r * 0.62, cy - r * 0.62, r * 1.24, r * 1.24, 100, 70,
                    java.awt.geom.Arc2D.OPEN));
        }

        g.dispose();
        return img;
    }

    private static void drawEnvelope(Graphics2D g, double x, double y, double w, double h, float alpha, Color fill) {
        var old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        double arc = Math.min(w, h) * 0.22;
        g.setColor(fill);
        g.fill(new RoundRectangle2D.Double(x, y, w, h, arc, arc));
        // Umschlagklappe
        g.setColor(BLUE_DARK);
        g.setStroke(new BasicStroke((float) (h * 0.09), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D flap = new Path2D.Double();
        flap.moveTo(x + w * 0.14, y + h * 0.22);
        flap.lineTo(x + w * 0.5, y + h * 0.58);
        flap.lineTo(x + w * 0.86, y + h * 0.22);
        g.draw(flap);
        g.setComposite(old);
    }
}
