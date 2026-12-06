package xo.game;

import org.junit.Test;
import xo.model.Symbol;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Unit tests of the game rules: every winning line, draws and invalid moves.
 */
public class BoardTest {

    private static Board boardWith(Symbol s, int... cells) {
        Board b = new Board();
        for (int c : cells) {
            b.place(c, s);
        }
        return b;
    }

    @Test
    public void detectsAllHorizontalWins() {
        assertArrayEquals(new int[]{0, 1, 2}, boardWith(Symbol.X, 0, 1, 2).findWinningLine());
        assertArrayEquals(new int[]{3, 4, 5}, boardWith(Symbol.O, 3, 4, 5).findWinningLine());
        assertArrayEquals(new int[]{6, 7, 8}, boardWith(Symbol.X, 6, 7, 8).findWinningLine());
    }

    @Test
    public void detectsAllVerticalWins() {
        assertArrayEquals(new int[]{0, 3, 6}, boardWith(Symbol.O, 0, 3, 6).findWinningLine());
        assertArrayEquals(new int[]{1, 4, 7}, boardWith(Symbol.X, 1, 4, 7).findWinningLine());
        assertArrayEquals(new int[]{2, 5, 8}, boardWith(Symbol.O, 2, 5, 8).findWinningLine());
    }

    @Test
    public void detectsBothDiagonalWins() {
        assertEquals(Symbol.X, boardWith(Symbol.X, 0, 4, 8).getWinner());
        assertEquals(Symbol.O, boardWith(Symbol.O, 2, 4, 6).getWinner());
    }

    @Test
    public void noWinnerOnMixedLine() {
        Board b = new Board();
        b.place(0, Symbol.X);
        b.place(1, Symbol.O);
        b.place(2, Symbol.X);
        assertNull(b.getWinner());
        assertFalse(b.isDraw());
    }

    @Test
    public void detectsDraw() {
        // X O X
        // X O O
        // O X X
        Board b = Board.decode("XOXXOOOXX");
        assertNull(b.getWinner());
        assertTrue(b.isFull());
        assertTrue(b.isDraw());
    }

    @Test
    public void rejectsOccupiedCellAndOutOfRange() {
        Board b = new Board();
        b.place(4, Symbol.X);
        try {
            b.place(4, Symbol.O);
            fail("occupied cell accepted");
        } catch (IllegalArgumentException expected) {
            assertEquals(Symbol.X, b.get(4));
        }
        try {
            b.place(9, Symbol.O);
            fail("cell 9 accepted");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }

    @Test
    public void encodeDecodeRoundTrip() {
        Board b = Board.decode("XO-X-O--X");
        assertEquals("XO-X-O--X", b.encode());
        assertEquals(Symbol.O, b.get(1));
        assertTrue(b.isEmpty(2));
    }
}
