package xo.model;

/**
 * Life cycle of a game room on the server.
 */
public enum RoomStatus {
    /** One player is in the room and waits for an opponent. Other players can join. */
    WAITING("Waiting for player"),
    /** A second player reserved the seat through RMI and is connecting over TCP. */
    STARTING("Starting"),
    /** Both players are connected and a match is being played. */
    IN_GAME("In game"),
    /** The last match ended; both players are still in the room (rematch possible). */
    FINISHED("Match finished");

    private final String label;

    RoomStatus(String label) {
        this.label = label;
    }

    /** Human readable label shown in the lobby. */
    public String label() {
        return label;
    }
}
