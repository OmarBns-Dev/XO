package xo.game;

/**
 * Outcome of {@link Match#play(xo.model.Symbol, int)}.
 */
public enum MoveResult {
    /** The move was applied and the game continues. */
    OK,
    /** The move was applied and it wins the game. */
    WIN,
    /** The move was applied and the board is full without a winner. */
    DRAW,
    /** Rejected: the match is already over. */
    GAME_OVER,
    /** Rejected: it is the other player's turn. */
    NOT_YOUR_TURN,
    /** Rejected: the cell index is not between 0 and 8. */
    INVALID_CELL,
    /** Rejected: the cell already contains a symbol. */
    CELL_OCCUPIED;

    /** @return true if the move changed the board. */
    public boolean isAccepted() {
        return this == OK || this == WIN || this == DRAW;
    }

    /** Message sent back to the player when a move is rejected. */
    public String message() {
        switch (this) {
            case GAME_OVER:
                return "The match is over.";
            case NOT_YOUR_TURN:
                return "Wait for your turn.";
            case INVALID_CELL:
                return "This cell does not exist.";
            case CELL_OCCUPIED:
                return "This cell is already taken.";
            default:
                return "";
        }
    }
}
