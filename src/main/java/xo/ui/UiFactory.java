package xo.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;

/**
 * Small helpers that create consistently styled components.
 */
public final class UiFactory {

    private UiFactory() {
    }

    public static JLabel label(String text, Font font, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    /** Upper-case small caption shown above an input field. */
    public static JLabel caption(String text) {
        return label(text.toUpperCase(), Theme.LABEL, Theme.TEXT_MUTED);
    }

    /** Rounded border that also paints the field background. */
    static final class RoundedFieldBorder implements Border {
        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            g2.setColor(c.hasFocus() ? Theme.ACCENT : Theme.BORDER);
            g2.drawRoundRect(x, y, w - 1, h - 1, 12, 12);
            g2.dispose();
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return new Insets(10, 12, 10, 12);
        }

        @Override
        public boolean isBorderOpaque() {
            return false;
        }
    }

    /** Text field that paints its rounded dark background (Swing text fields cannot do it alone). */
    public static JTextField roundedField(String value, int columns) {
        JTextField f = new JTextField(value, columns) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.antialias(g2);
                g2.setColor(Theme.SURFACE_HIGH);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        f.setFont(Theme.BODY);
        f.setForeground(Theme.TEXT);
        f.setCaretColor(Theme.TEXT);
        f.setSelectionColor(Theme.alpha(Theme.ACCENT, 120));
        f.setSelectedTextColor(Theme.TEXT);
        f.setOpaque(false);
        f.setBorder(new RoundedFieldBorder());
        f.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                f.repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                f.repaint();
            }
        });
        return f;
    }

    public static javax.swing.border.EmptyBorder padding(int v, int h) {
        return (javax.swing.border.EmptyBorder) BorderFactory.createEmptyBorder(v, h, v, h);
    }
}
