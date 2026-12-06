package xo.ui;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * Window icon drawn in code (no image file needed).
 */
public final class AppIcon {

    private AppIcon() {
    }

    public static BufferedImage create(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Theme.antialias(g);
        g.setColor(Theme.BACKGROUND);
        g.fillRoundRect(0, 0, size, size, size / 4, size / 4);
        int half = size / 2;
        int pad = size / 8;
        g.setStroke(new BasicStroke(size / 12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.X_COLOR);
        g.drawLine(pad, pad + size / 4, half - pad / 2, half + size / 4 - pad);
        g.drawLine(half - pad / 2, pad + size / 4, pad, half + size / 4 - pad);
        g.setColor(Theme.O_COLOR);
        g.drawOval(half + pad / 2, pad + size / 4, half - pad - pad / 2, half - pad - pad / 2);
        g.dispose();
        return img;
    }
}
