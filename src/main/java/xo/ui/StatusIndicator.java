package xo.ui;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;

/**
 * Colored dot followed by a short text, e.g. "● Connected".
 */
public class StatusIndicator extends JComponent {

    /** Possible states and their color. */
    public enum State {
        OFFLINE(Theme.TEXT_FAINT), CONNECTING(Theme.WARNING), ONLINE(Theme.SUCCESS), ERROR(Theme.DANGER);

        final Color color;

        State(Color color) {
            this.color = color;
        }
    }

    private State state = State.OFFLINE;
    private String text = "Not connected";

    public StatusIndicator() {
        setFont(Theme.SMALL);
    }

    public void setStatus(State state, String text) {
        this.state = state;
        this.text = text;
        setToolTipText(text);
        revalidate();
        repaint();
    }

    public State getState() {
        return state;
    }

    public String getText() {
        return text;
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(text) + 20, Math.max(18, fm.getHeight()));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.antialias(g2);
        int d = 9;
        int cy = getHeight() / 2;
        g2.setColor(Theme.alpha(state.color, 70));
        g2.fillOval(0, cy - d / 2 - 2, d + 4, d + 4);
        g2.setColor(state.color);
        g2.fillOval(2, cy - d / 2, d, d);
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(Theme.TEXT_MUTED);
        g2.drawString(text, 20, cy - fm.getHeight() / 2 + fm.getAscent());
        g2.dispose();
    }
}
