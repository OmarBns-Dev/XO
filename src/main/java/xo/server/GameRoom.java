package xo.server;

import xo.game.Match;
import xo.game.MoveResult;
import xo.model.RoomInfo;
import xo.model.RoomStatus;
import xo.model.Symbol;
import xo.network.Protocol;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A room on the server: two seats (X and O), the TCP connections of the
 * players, and the authoritative {@link Match}.
 * <p>
 * <b>Thread safety:</b> each player has its own {@link ClientHandler} thread and the
 * RMI lobby runs on RMI threads. All of them may touch the same room at the same
 * time, so every public method is {@code synchronized} on the room. This guarantees
 * that two moves are never applied simultaneously and that both players always
 * receive the same sequence of updates.
 */
public class GameRoom {

    /** Seconds a player has to open the TCP connection after getting a ticket through RMI. */
    static final long TICKET_TIMEOUT_MS = 30_000;

    private final String id;
    private final String name;
    private final String hostName;
    private final String hostToken;
    private final long createdAt;
    private final RoomManager manager;

    private String guestName;
    private String guestToken;
    private long guestReservedAt;

    private RoomStatus status = RoomStatus.WAITING;
    private final Map<Symbol, ClientHandler> connections = new EnumMap<>(Symbol.class);
    private final Set<Symbol> rematchVotes = EnumSet.noneOf(Symbol.class);
    private Match match;
    private Symbol nextFirstPlayer = Symbol.X;
    private boolean closed;

    GameRoom(String id, String name, String hostName, RoomManager manager) {
        this.id = id;
        this.name = name;
        this.hostName = hostName;
        this.manager = manager;
        this.hostToken = UUID.randomUUID().toString();
        this.createdAt = System.currentTimeMillis();
    }

    // ------------------------------------------------------------------ lobby side (RMI threads)

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getHostToken() {
        return hostToken;
    }

    public synchronized boolean isAvailable() {
        return !closed && status == RoomStatus.WAITING && guestName == null;
    }

    public synchronized boolean hasPlayer(String playerName) {
        return hostName.equalsIgnoreCase(playerName)
                || (guestName != null && guestName.equalsIgnoreCase(playerName));
    }

    /**
     * Reserves the O seat for a player.
     *
     * @return the guest token, or {@code null} if the room is no longer available
     */
    public synchronized String reserveGuestSeat(String playerName) {
        if (!isAvailable()) {
            return null;
        }
        guestName = playerName;
        guestToken = UUID.randomUUID().toString();
        guestReservedAt = System.currentTimeMillis();
        status = RoomStatus.STARTING;
        return guestToken;
    }

    public synchronized RoomInfo toInfo() {
        return new RoomInfo(id, name, hostName, guestName, status);
    }

    /** @return the symbol that the token gives access to, or {@code null}. */
    public synchronized Symbol symbolForToken(String token) {
        if (closed || token == null) {
            return null;
        }
        if (token.equals(hostToken)) {
            return Symbol.X;
        }
        if (token.equals(guestToken)) {
            return Symbol.O;
        }
        return null;
    }

    /**
     * Frees seats whose owner never opened the TCP connection.
     *
     * @return true if the room must be removed
     */
    synchronized boolean expireUnusedTickets(long now) {
        if (closed) {
            return true;
        }
        if (!connections.containsKey(Symbol.X) && now - createdAt > TICKET_TIMEOUT_MS) {
            ServerLog.info("ROOM", "Room " + id + " removed: creator never connected");
            closed = true;
            return true;
        }
        if (guestName != null && !connections.containsKey(Symbol.O)
                && now - guestReservedAt > TICKET_TIMEOUT_MS) {
            ServerLog.info("ROOM", "Seat O of room " + id + " released: " + guestName + " never connected");
            guestName = null;
            guestToken = null;
            status = RoomStatus.WAITING;
        }
        return false;
    }

    // ------------------------------------------------------------------ game side (TCP threads)

    /**
     * Attaches a TCP connection to a seat.
     *
     * @return false if the seat is already taken or the room is closed
     */
    public synchronized boolean attach(ClientHandler handler, Symbol symbol) {
        if (closed || connections.containsKey(symbol)) {
            return false;
        }
        connections.put(symbol, handler);
        String player = playerName(symbol);
        handler.setPlayerName(player);
        handler.send(Protocol.format(Protocol.WELCOME, symbol, id, name));
        ServerLog.info("ROOM", player + " connected to room " + id + " as " + symbol);

        if (connections.size() == 2) {
            startMatch();
        } else {
            handler.send(Protocol.WAITING);
        }
        return true;
    }

    /** Starts a new match: called when the second player arrives and for every rematch. */
    private void startMatch() {
        match = new Match(nextFirstPlayer);
        nextFirstPlayer = nextFirstPlayer.opponent();   // alternate who starts
        rematchVotes.clear();
        status = RoomStatus.IN_GAME;
        broadcast(Protocol.format(Protocol.START, hostName, guestName, match.getFirstPlayer()));
        broadcastState();
        ServerLog.info("GAME", "Match started in room " + id + ": " + hostName + " (X) vs "
                + guestName + " (O), " + match.getFirstPlayer() + " plays first");
    }

    /** Validates a move sent by a player and broadcasts the new state. */
    public synchronized void handleMove(Symbol symbol, int cell) {
        ClientHandler sender = connections.get(symbol);
        if (closed || match == null || connections.size() < 2) {
            sendTo(sender, Protocol.format(Protocol.ERROR, "The match has not started."));
            return;
        }
        MoveResult result = match.play(symbol, cell);
        if (!result.isAccepted()) {
            ServerLog.info("GAME", "Room " + id + ": move " + symbol + "@" + cell + " rejected (" + result + ")");
            sendTo(sender, Protocol.format(Protocol.ERROR, result.message()));
            return;
        }
        ServerLog.info("GAME", "Room " + id + ": " + symbol + " plays cell " + cell
                + " -> " + match.getBoard().encode());
        broadcastState();

        if (result == MoveResult.WIN) {
            int[] line = match.getWinningLine();
            broadcast(Protocol.format(Protocol.RESULT, Protocol.WIN, symbol,
                    line[0] + "," + line[1] + "," + line[2]));
            status = RoomStatus.FINISHED;
            ServerLog.info("GAME", "Room " + id + ": " + playerName(symbol) + " (" + symbol + ") wins");
        } else if (result == MoveResult.DRAW) {
            broadcast(Protocol.format(Protocol.RESULT, Protocol.DRAW));
            status = RoomStatus.FINISHED;
            ServerLog.info("GAME", "Room " + id + ": draw");
        }
    }

    /**
     * A player asks for a new match ("Play again" or "Restart").
     * The match restarts only when both players agree.
     */
    public synchronized void requestRematch(Symbol symbol) {
        ClientHandler sender = connections.get(symbol);
        if (closed || connections.size() < 2) {
            sendTo(sender, Protocol.format(Protocol.ERROR, "Your opponent is no longer here."));
            return;
        }
        rematchVotes.add(symbol);
        if (rematchVotes.size() == 2) {
            ServerLog.info("GAME", "Room " + id + ": both players agreed, new match");
            startMatch();
        } else {
            sendTo(connections.get(symbol.opponent()),
                    Protocol.format(Protocol.REMATCH_VOTE, playerName(symbol)));
        }
    }

    /**
     * A player left (LEAVE message) or its connection broke.
     * The other player is informed and the room is closed.
     */
    public synchronized void detach(Symbol symbol, String reason) {
        if (connections.get(symbol) == null) {
            return;
        }
        connections.remove(symbol);
        String leaving = playerName(symbol);
        ServerLog.info("ROOM", leaving + " left room " + id + " (" + reason + ")");
        if (!closed) {
            closed = true;
            ClientHandler other = connections.get(symbol.opponent());
            sendTo(other, Protocol.format(Protocol.OPPONENT_LEFT, leaving));
            manager.removeRoom(id);
            ServerLog.info("ROOM", "Room " + id + " closed");
        }
    }

    // ------------------------------------------------------------------ helpers

    private String playerName(Symbol symbol) {
        return symbol == Symbol.X ? hostName : guestName;
    }

    private void broadcastState() {
        String turn = match.isOver() ? "" : match.getTurn().toString();
        broadcast(Protocol.format(Protocol.STATE, match.getBoard().encode(), turn));
    }

    private void broadcast(String line) {
        for (ClientHandler h : connections.values()) {
            h.send(line);
        }
    }

    private static void sendTo(ClientHandler handler, String line) {
        if (handler != null) {
            handler.send(line);
        }
    }
}
