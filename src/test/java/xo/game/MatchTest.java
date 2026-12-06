package xo.game;

import org.junit.Test;
import xo.model.Symbol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Tests of the server-side move validation.
 */
public class MatchTest {

    @Test
    public void turnsAlternateAndWrongTurnIsRejected() {
        Match m = new Match(Symbol.X);
        assertEquals(MoveResult.NOT_YOUR_TURN, m.play(Symbol.O, 0));
        assertEquals(MoveResult.OK, m.play(Symbol.X, 0));
        assertEquals(Symbol.O, m.getTurn());
        assertEquals(MoveResult.NOT_YOUR_TURN, m.play(Symbol.X, 1));
        assertEquals(MoveResult.CELL_OCCUPIED, m.play(Symbol.O, 0));
        assertEquals(MoveResult.INVALID_CELL, m.play(Symbol.O, -1));
        assertEquals(MoveResult.INVALID_CELL, m.play(Symbol.O, 9));
        assertEquals("X--------", m.getBoard().encode());
    }

    @Test
    public void winEndsTheMatch() {
        Match m = new Match(Symbol.X);
        m.play(Symbol.X, 0);
        m.play(Symbol.O, 3);
        m.play(Symbol.X, 1);
        m.play(Symbol.O, 4);
        assertEquals(MoveResult.WIN, m.play(Symbol.X, 2));
        assertTrue(m.isOver());
        assertEquals(Symbol.X, m.getWinner());
        assertEquals(MoveResult.GAME_OVER, m.play(Symbol.O, 5));
    }

    @Test
    public void fullBoardWithoutLineIsDraw() {
        Match m = new Match(Symbol.O);
        int[] order = {0, 1, 2, 4, 3, 5, 7, 6};
        Symbol s = Symbol.O;
        for (int cell : order) {
            assertEquals(MoveResult.OK, m.play(s, cell));
            s = s.opponent();
        }
        assertEquals(MoveResult.DRAW, m.play(Symbol.O, 8));
        assertTrue(m.isOver());
        assertNull(m.getWinner());
    }
}
