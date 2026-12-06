package xo.game;

import xo.model.Symbol;

/**
 * One Tic-Tac-Toe match: board, whose turn it is, and the final result.
 * <p>
 * The server owns one {@code Match} per room and is the only place where
 * moves are validated. Clients never modify the board themselves; they only
 * display what the server sends them.
 * <p>
 * This class is not thread-safe on its own: the server calls it while holding
 * the lock of the room (see {@code xo.server.GameRoom}).
 */
public class Match {

    private final Board board = new Board();
    private final Symbol firstPlayer;
    private Symbol turn;
    private boolean over;
    private Symbol winner;
    private int[] winningLine;

    /** @param firstPlayer symbol that plays first in this match */
    public Match(Symbol firstPlayer) {
        this.firstPlayer = firstPlayer;
        this.turn = firstPlayer;
    }

    /**
     * Validates and applies a move.
     *
     * @param player symbol of the player who sent the move
     * @param cell   cell index 0..8
     * @return the outcome; the board is changed only if {@link MoveResult#isAccepted()}
     */
    public MoveResult play(Symbol player, int cell) {
        if (over) {
            return MoveResult.GAME_OVER;
        }
        if (player != turn) {
            return MoveResult.NOT_YOUR_TURN;
        }
        if (!Board.isValidIndex(cell)) {
            return MoveResult.INVALID_CELL;
        }
        if (!board.isEmpty(cell)) {
            return MoveResult.CELL_OCCUPIED;
        }

        board.place(cell, player);

        int[] line = board.findWinningLine();
        if (line != null) {
            over = true;
            winner = player;
            winningLine = line;
            return MoveResult.WIN;
        }
        if (board.isFull()) {
            over = true;
            return MoveResult.DRAW;
        }
        turn = turn.opponent();
        return MoveResult.OK;
    }

    public Board getBoard() {
        return board;
    }

    public Symbol getTurn() {
        return turn;
    }

    public Symbol getFirstPlayer() {
        return firstPlayer;
    }

    public boolean isOver() {
        return over;
    }

    /** @return the winner, or {@code null} for a draw or a match in progress. */
    public Symbol getWinner() {
        return winner;
    }

    /** @return the 3 winning cells, or {@code null}. */
    public int[] getWinningLine() {
        return winningLine == null ? null : winningLine.clone();
    }
}
