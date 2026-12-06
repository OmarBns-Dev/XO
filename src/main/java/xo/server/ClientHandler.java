package xo.server;

import xo.model.Symbol;
import xo.network.Protocol;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

/**
 * One TCP connection = one {@code ClientHandler} running on its own thread.
 * <p>
 * Life cycle:
 * <ol>
 *   <li>read {@code HELLO|token}, find the room that issued the token, attach to the seat;</li>
 *   <li>loop on {@code MOVE}, {@code RESTART}, {@code PING}, {@code LEAVE};</li>
 *   <li>on {@code LEAVE}, end of stream, timeout or I/O error: detach from the room.</li>
 * </ol>
 * The server never crashes because of a client: every error ends only this handler.
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final RoomManager rooms;
    private BufferedWriter out;
    private GameRoom room;
    private Symbol symbol;
    private volatile String playerName = "?";

    public ClientHandler(Socket socket, RoomManager rooms) {
        this.socket = socket;
        this.rooms = rooms;
    }

    @Override
    public void run() {
        String address = socket.getRemoteSocketAddress().toString();
        Thread.currentThread().setName("xo-client-" + address);
        String reason = "connection closed";
        try {
            socket.setSoTimeout(Protocol.READ_TIMEOUT_MS);
            socket.setTcpNoDelay(true);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

            if (!handshake(in.readLine())) {
                return;
            }

            String line;
            while ((line = in.readLine()) != null) {
                Protocol.Message m = Protocol.parse(line);
                if (Protocol.LEAVE.equals(m.command())) {
                    reason = "left the room";
                    break;
                }
                handle(m);
            }
        } catch (SocketTimeoutException e) {
            reason = "timeout, no data for " + Protocol.READ_TIMEOUT_MS / 1000 + " s";
        } catch (IOException e) {
            reason = "connection lost (" + e.getMessage() + ")";
        } catch (RuntimeException e) {
            reason = "unexpected error " + e;
            ServerLog.error("TCP", "Handler of " + playerName + " failed: " + e);
        } finally {
            if (room != null) {
                room.detach(symbol, reason);
            }
            closeQuietly();
            ServerLog.info("TCP", "Connection closed: " + address + " (" + playerName + ")");
        }
    }

    /** Checks the token received through RMI and attaches this connection to its seat. */
    private boolean handshake(String firstLine) {
        if (firstLine == null) {
            return false;
        }
        Protocol.Message hello = Protocol.parse(firstLine);
        if (!Protocol.HELLO.equals(hello.command())) {
            send(Protocol.format(Protocol.BYE, "Expected HELLO first."));
            return false;
        }
        GameRoom target = rooms.findRoomByToken(hello.arg(0));
        Symbol seat = target == null ? null : target.symbolForToken(hello.arg(0));
        if (seat == null) {
            send(Protocol.format(Protocol.BYE, "Invalid or expired ticket. Join the room again from the lobby."));
            ServerLog.info("TCP", "Rejected connection with unknown ticket");
            return false;
        }
        if (!target.attach(this, seat)) {
            send(Protocol.format(Protocol.BYE, "This seat is already connected."));
            return false;
        }
        room = target;
        symbol = seat;
        return true;
    }

    private void handle(Protocol.Message m) {
        switch (m.command()) {
            case Protocol.MOVE:
                int cell;
                try {
                    cell = Integer.parseInt(m.arg(0));
                } catch (NumberFormatException e) {
                    send(Protocol.format(Protocol.ERROR, "Invalid move."));
                    return;
                }
                room.handleMove(symbol, cell);
                break;
            case Protocol.RESTART:
                room.requestRematch(symbol);
                break;
            case Protocol.PING:
                send(Protocol.PONG);
                break;
            default:
                send(Protocol.format(Protocol.ERROR, "Unknown command " + m.command()));
        }
    }

    /** Thread-safe send: called by this thread and by the other player's thread (broadcasts). */
    public synchronized void send(String line) {
        if (out == null || socket.isClosed()) {
            return;
        }
        try {
            out.write(line);
            out.write('\n');
            out.flush();
        } catch (IOException e) {
            // the reader loop of this handler will notice the broken connection
            closeQuietly();
        }
    }

    void setPlayerName(String name) {
        this.playerName = name;
    }

    void closeQuietly() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // already closed
        }
    }
}
