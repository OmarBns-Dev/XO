package xo.game;

import xo.model.Symbol;

import java.util.Arrays;

/**
 * A 3x3 Tic-Tac-Toe board with win and draw detection.
 * <p>
 * Cells are numbered 0..8, row by row:
 * <pre>
 *  0 | 1 | 2
 *  3 | 4 | 5
 *  6 | 7 | 8
 * </pre>
 * This class contains only game rules: no networking, no threads.
 */
public class Board {

    public static final int SIZE = 9;

    /** Every line that wins: 3 rows, 3 columns, 2 diagonals. */
    static final int[][] LINES = {
            {0, 1, 2}, {3, 4, 5}, {6, 7, 8},   // horizontal
            {0, 3, 6}, {1, 4, 7}, {2, 5, 8},   // vertical
            {0, 4, 8}, {2, 4, 6}               // diagonal
    };

    private final Symbol[] cells = new Symbol[SIZE];

    public static boolean isValidIndex(int index) {
        return index >= 0 && index < SIZE;
    }

    public boolean isEmpty(int index) {
        return cells[index] == null;
    }

    public Symbol get(int index) {
        return cells[index];
    }

    /**
     * Places a symbol.
     *
     * @throws IllegalArgumentException if the index is outside the board or the cell is occupied
     */
    public void place(int index, Symbol symbol) {
        if (!isValidIndex(index)) {
            throw new IllegalArgumentException("Cell " + index + " is outside the board");
        }
        if (cells[index] != null) {
            throw new IllegalArgumentException("Cell " + index + " is already occupied");
        }
        cells[index] = symbol;
    }

    /** @return the winning line (3 cell indexes) or {@code null} if nobody has won. */
    public int[] findWinningLine() {
        for (int[] line : LINES) {
            Symbol a = cells[line[0]];
            if (a != null && a == cells[line[1]] && a == cells[line[2]]) {
                return line.clone();
            }
        }
        return null;
    }

    /** @return the winner, or {@code null} if nobody has won yet. */
    public Symbol getWinner() {
        int[] line = findWinningLine();
        return line == null ? null : cells[line[0]];
    }

    public boolean isFull() {
        for (Symbol s : cells) {
            if (s == null) {
                return false;
            }
        }
        return true;
    }

    /** A draw is a full board without a winner. */
    public boolean isDraw() {
        return isFull() && getWinner() == null;
    }

    public void clear() {
        Arrays.fill(cells, null);
    }

    /**
     * Compact form used by the network protocol: 9 characters, 'X', 'O' or '-'.
     * Example: {@code "XO-X-O--X"}.
     */
    public String encode() {
        StringBuilder sb = new StringBuilder(SIZE);
        for (Symbol s : cells) {
            sb.append(s == null ? '-' : s.toChar());
        }
        return sb.toString();
    }

    /** Builds a board from the string produced by {@link #encode()}. */
    public static Board decode(String text) {
        if (text == null || text.length() != SIZE) {
            throw new IllegalArgumentException("Board must have " + SIZE + " characters: " + text);
        }
        Board board = new Board();
        for (int i = 0; i < SIZE; i++) {
            char c = text.charAt(i);
            if (c == 'X') {
                board.cells[i] = Symbol.X;
            } else if (c == 'O') {
                board.cells[i] = Symbol.O;
            } else if (c != '-') {
                throw new IllegalArgumentException("Invalid board character '" + c + "'");
            }
        }
        return board;
    }

    @Override
    public String toString() {
        return encode();
    }
}
