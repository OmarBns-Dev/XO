package xo.ui;

import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Flat button with rounded corners and a hover effect.
 */
public class RoundedButton extends JButton {

    /** Visual variants. */
    public enum Style { PRIMARY, SECONDARY, DANGER }

    private final Style style;
    private boolean hover;

    public RoundedButton(String text, Style style) {
        super(text);
        this.style = style;
        setFont(Theme.BODY_BOLD);
        setForeground(style == Style.SECONDARY ? Theme.TEXT : Color.WHITE);
        setFocusPainted(false);
        setBorderPainted(false);
        setContentAreaFilled(false);
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                repaint();
            }
        });
    }

    public RoundedButton(String text) {
        this(text, Style.PRIMARY);
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(getText()) + 44, 42);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.antialias(g2);
        Color fill;
        Color text = getForeground();
        switch (style) {
            case SECONDARY:
                fill = hover ? Theme.BORDER : Theme.SURFACE_HIGH;
                break;
            case DANGER:
                fill = hover ? Theme.DANGER : Theme.alpha(Theme.DANGER, 200);
                break;
            default:
                fill = hover ? Theme.ACCENT_HOVER : Theme.ACCENT;
        }
        if (!isEnabled()) {
            fill = Theme.SURFACE_HIGH;
            text = Theme.TEXT_FAINT;
        } else if (getModel().isPressed()) {
            fill = fill.darker();
        }
        int arc = 14;
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
        if (style == Style.SECONDARY && isEnabled()) {
            g2.setColor(Theme.BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
        }
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        int x = (getWidth() - fm.stringWidth(getText())) / 2;
        int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
        g2.setColor(text);
        g2.drawString(getText(), x, y);
        g2.dispose();
    }
}
