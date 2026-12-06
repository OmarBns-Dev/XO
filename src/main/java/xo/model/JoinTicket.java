package xo.model;

import java.io.Serializable;

/**
 * Returned by the RMI lobby when a player creates or joins a room.
 * <p>
 * The ticket is the bridge between the two technologies: the client obtains it
 * through RMI, then presents its {@code token} on the TCP game socket so the
 * server knows which room and which symbol the connection belongs to.
 */
public final class JoinTicket implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String roomId;
    private final String roomName;
    private final String token;
    private final Symbol symbol;
    private final int tcpPort;

    public JoinTicket(String roomId, String roomName, String token, Symbol symbol, int tcpPort) {
        this.roomId = roomId;
        this.roomName = roomName;
        this.token = token;
        this.symbol = symbol;
        this.tcpPort = tcpPort;
    }

    public String getRoomId() {
        return roomId;
    }

    public String getRoomName() {
        return roomName;
    }

    /** One-time secret that authorises the TCP connection for this seat. */
    public String getToken() {
        return token;
    }

    /** Symbol assigned to the player: X for the creator, O for the player who joins. */
    public Symbol getSymbol() {
        return symbol;
    }

    /** Port of the TCP game server. */
    public int getTcpPort() {
        return tcpPort;
    }
}
