package xo.ui;

import xo.model.Symbol;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;

/**
 * Card showing a player: symbol, name, "you" tag. Highlighted when it is this player's turn.
 */
public class PlayerChip extends JComponent {

    private final Symbol symbol;
    private String name = "";
    private boolean me;
    private boolean active;

    public PlayerChip(Symbol symbol) {
        this.symbol = symbol;
        setPreferredSize(new Dimension(220, 64));
        setMinimumSize(new Dimension(150, 64));
    }

    public void setPlayer(String name, boolean me) {
        this.name = name;
        this.me = me;
        repaint();
    }

    public void setActive(boolean active) {
        this.active = active;
        repaint();
    }

    public String getPlayerName() {
        return name;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.antialias(g2);
        int w = getWidth();
        int h = getHeight();
        java.awt.Color color = Theme.colorOf(symbol);
        g2.setColor(active ? Theme.alpha(color, 30) : Theme.SURFACE);
        g2.fillRoundRect(0, 0, w - 1, h - 1, 18, 18);
        g2.setStroke(new BasicStroke(active ? 2f : 1f));
        g2.setColor(active ? color : Theme.BORDER);
        g2.drawRoundRect(1, 1, w - 3, h - 3, 18, 18);

        // symbol badge
        int s = h - 24;
        int bx = 12;
        int by = 12;
        g2.setColor(Theme.alpha(color, 35));
        g2.fillRoundRect(bx, by, s, s, 12, 12);
        g2.setColor(color);
        g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int p = s / 4;
        if (symbol == Symbol.X) {
            g2.drawLine(bx + p, by + p, bx + s - p, by + s - p);
            g2.drawLine(bx + s - p, by + p, bx + p, by + s - p);
        } else {
            g2.drawOval(bx + p, by + p, s - 2 * p, s - 2 * p);
        }

        // texts
        int tx = bx + s + 14;
        g2.setFont(Theme.BODY_BOLD);
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(Theme.TEXT);
        String display = name;
        while (display.length() > 1 && fm.stringWidth(display) > w - tx - 12) {
            display = display.substring(0, display.length() - 1);
        }
        g2.drawString(display, tx, h / 2 - 2);
        g2.setFont(Theme.SMALL);
        g2.setColor(active ? color : Theme.TEXT_MUTED);
        String sub = (me ? "You · " : "") + (active ? "Playing..." : "Player " + symbol);
        g2.drawString(sub, tx, h / 2 + 16);
        g2.dispose();
    }
}
