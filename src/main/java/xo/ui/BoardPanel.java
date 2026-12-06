package xo.ui;

import xo.game.Board;
import xo.model.Symbol;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.IntConsumer;

/**
 * The 3x3 board, drawn with Java2D. It stays square and centered whatever the window size.
 * <p>
 * It only <b>displays</b> the board received from the server. A click calls the
 * {@code moveHandler}; the board changes only when the server answers with a new state.
 */
public class BoardPanel extends JComponent {

    private Board board = new Board();
    private int[] winningLine;
    private int hoverCell = -1;
    private boolean interactive;
    private Symbol mySymbol = Symbol.X;
    private IntConsumer moveHandler = cell -> { };
    /** 0..1 progress of the winning-line animation. */
    private float lineProgress;
    private final Timer lineTimer;

    public BoardPanel() {
        setPreferredSize(new Dimension(420, 420));
        setMinimumSize(new Dimension(240, 240));
        lineTimer = new Timer(16, e -> {
            lineProgress = Math.min(1f, lineProgress + 0.06f);
            if (lineProgress >= 1f) {
                ((Timer) e.getSource()).stop();
            }
            repaint();
        });

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int cell = cellAt(e.getX(), e.getY());
                if (cell != hoverCell) {
                    hoverCell = cell;
                    updateCursor();
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverCell = -1;
                repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                int cell = cellAt(e.getX(), e.getY());
                if (cell >= 0) {
                    moveHandler.accept(cell);
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    public void setMoveHandler(IntConsumer handler) {
        this.moveHandler = handler;
    }

    /** Replaces the displayed board (called when the server sends STATE). */
    public void setBoard(Board board) {
        this.board = board;
        updateCursor();
        repaint();
    }

    public Board getBoard() {
        return board;
    }

    public void setWinningLine(int[] line) {
        this.winningLine = line;
        lineProgress = 0f;
        if (line != null) {
            lineTimer.restart();
        } else {
            lineTimer.stop();
        }
        repaint();
    }

    /** When true, empty cells show a preview of the player's symbol under the mouse. */
    public void setInteractive(boolean interactive, Symbol mySymbol) {
        this.interactive = interactive;
        this.mySymbol = mySymbol;
        updateCursor();
        repaint();
    }

    private void updateCursor() {
        boolean playable = interactive && hoverCell >= 0 && board.isEmpty(hoverCell);
        setCursor(Cursor.getPredefinedCursor(playable ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    /** Square area of the board, centered in the component. */
    private Rectangle boardBounds() {
        int size = Math.min(getWidth(), getHeight()) - 8;
        size = Math.max(size, 30);
        return new Rectangle((getWidth() - size) / 2, (getHeight() - size) / 2, size, size);
    }

    /** Center of a cell in component coordinates (used by the GUI test to click cells). */
    public java.awt.Point cellCenter(int cell) {
        Rectangle b = boardBounds();
        int size = b.width / 3;
        return new java.awt.Point(b.x + (cell % 3) * size + size / 2, b.y + (cell / 3) * size + size / 2);
    }

    private int cellAt(int x, int y) {
        Rectangle b = boardBounds();
        if (!b.contains(x, y)) {
            return -1;
        }
        int col = Math.min(2, (x - b.x) * 3 / b.width);
        int row = Math.min(2, (y - b.y) * 3 / b.height);
        return row * 3 + col;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.antialias(g2);
        Rectangle b = boardBounds();
        int cell = b.width / 3;
        int gap = Math.max(6, cell / 14);
        int arc = Math.max(12, cell / 5);

        for (int i = 0; i < Board.SIZE; i++) {
            int x = b.x + (i % 3) * cell + gap / 2;
            int y = b.y + (i / 3) * cell + gap / 2;
            int s = cell - gap;
            boolean highlighted = isInWinningLine(i);
            g2.setColor(highlighted ? Theme.alpha(Theme.colorOf(board.get(i)), 38)
                    : (interactive && i == hoverCell && board.isEmpty(i)) ? Theme.SURFACE_HIGH : Theme.SURFACE);
            g2.fillRoundRect(x, y, s, s, arc, arc);
            g2.setColor(highlighted ? Theme.alpha(Theme.colorOf(board.get(i)), 140) : Theme.BORDER);
            g2.setStroke(new BasicStroke(1.2f));
            g2.drawRoundRect(x, y, s, s, arc, arc);

            Symbol symbol = board.get(i);
            if (symbol != null) {
                drawSymbol(g2, symbol, x, y, s, 255);
            } else if (interactive && i == hoverCell) {
                drawSymbol(g2, mySymbol, x, y, s, 60);
            }
        }

        if (winningLine != null && lineProgress > 0f) {
            drawWinningLine(g2, b, cell);
        }
        g2.dispose();
    }

    private boolean isInWinningLine(int index) {
        if (winningLine == null) {
            return false;
        }
        for (int c : winningLine) {
            if (c == index) {
                return true;
            }
        }
        return false;
    }

    private void drawSymbol(Graphics2D g2, Symbol symbol, int x, int y, int size, int alpha) {
        int pad = size / 4;
        float stroke = Math.max(4f, size / 9f);
        g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(Theme.alpha(Theme.colorOf(symbol), alpha));
        if (symbol == Symbol.X) {
            g2.drawLine(x + pad, y + pad, x + size - pad, y + size - pad);
            g2.drawLine(x + size - pad, y + pad, x + pad, y + size - pad);
        } else {
            g2.drawOval(x + pad, y + pad, size - 2 * pad, size - 2 * pad);
        }
    }

    private void drawWinningLine(Graphics2D g2, Rectangle b, int cell) {
        int a = winningLine[0];
        int c = winningLine[2];
        float x1 = b.x + (a % 3) * cell + cell / 2f;
        float y1 = b.y + (a / 3) * cell + cell / 2f;
        float x2 = b.x + (c % 3) * cell + cell / 2f;
        float y2 = b.y + (c / 3) * cell + cell / 2f;
        float ex = x1 + (x2 - x1) * lineProgress;
        float ey = y1 + (y2 - y1) * lineProgress;
        g2.setStroke(new BasicStroke(Math.max(5f, cell / 14f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(Theme.alpha(java.awt.Color.WHITE, 230));
        g2.drawLine(Math.round(x1), Math.round(y1), Math.round(ex), Math.round(ey));
    }
}
