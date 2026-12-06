package xo.network;

import xo.model.Symbol;

/**
 * Events received from the TCP game server.
 * <p>
 * Methods are called on the network reader thread of {@link GameConnection}.
 * A Swing implementation must switch to the Event Dispatch Thread
 * (see {@code xo.client.GameController}).
 */
public interface GameListener {

    /** The server accepted the ticket. */
    void onWelcome(Symbol mySymbol, String roomId, String roomName);

    /** The room waits for a second player. */
    void onWaiting();

    /** A new match starts (first match or rematch). */
    void onStart(String xName, String oName, Symbol firstPlayer);

    /** Authoritative board after a move. */
    void onState(String board, Symbol turn);

    /**
     * End of the match.
     *
     * @param winner      winning symbol, or {@code null} for a draw
     * @param winningLine the three winning cells, or {@code null}
     */
    void onResult(Symbol winner, int[] winningLine);

    /** The server rejected an action (wrong turn, occupied cell, ...). */
    void onServerError(String message);

    /** The opponent asked for a new match. */
    void onRematchVote(String playerName);

    /** The opponent left or lost the connection. */
    void onOpponentLeft(String playerName);

    /** The connection to the server is closed. {@code expected} is true when we closed it ourselves. */
    void onDisconnected(String reason, boolean expected);
}
