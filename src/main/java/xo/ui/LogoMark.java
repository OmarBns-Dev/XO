package xo.ui;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;

/**
 * The "X O" logo, drawn with strokes in the two player colors.
 */
public class LogoMark extends JComponent {

    private final int size;

    public LogoMark(int size) {
        this.size = size;
        setPreferredSize(new Dimension(size * 2 + size / 3, size));
        setMinimumSize(getPreferredSize());
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.antialias(g2);
        int total = size * 2 + size / 3;
        int x0 = (getWidth() - total) / 2;
        int y0 = (getHeight() - size) / 2;
        int pad = size / 6;
        g2.setStroke(new BasicStroke(size / 7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(Theme.X_COLOR);
        g2.drawLine(x0 + pad, y0 + pad, x0 + size - pad, y0 + size - pad);
        g2.drawLine(x0 + size - pad, y0 + pad, x0 + pad, y0 + size - pad);
        int ox = x0 + size + size / 3;
        g2.setColor(Theme.O_COLOR);
        g2.drawOval(ox + pad, y0 + pad, size - 2 * pad, size - 2 * pad);
        g2.dispose();
    }
}
