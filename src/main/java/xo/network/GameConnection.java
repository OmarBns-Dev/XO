package xo.network;

import xo.model.Symbol;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

/**
 * Client side of the TCP game connection.
 * <p>
 * Threads:
 * <ul>
 *   <li>a <b>reader thread</b> blocks on {@code readLine()} and turns each line into a
 *       {@link GameListener} call;</li>
 *   <li>a <b>ping thread</b> sends {@code PING} every few seconds so a dead link is detected
 *       by both sides (read timeout).</li>
 * </ul>
 * Sending is synchronized because the UI thread and the ping thread may write at the same time.
 */
public class GameConnection {

    private static final int CONNECT_TIMEOUT_MS = 5_000;

    private final GameListener listener;
    private Socket socket;
    private BufferedWriter out;
    private volatile boolean closing;
    private volatile boolean closedNotified;

    public GameConnection(GameListener listener) {
        this.listener = listener;
    }

    /**
     * Opens the socket, sends {@code HELLO|token} and starts the reader and ping threads.
     *
     * @throws IOException if the server cannot be reached
     */
    public void connect(String host, int port, String token) throws IOException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
        socket.setTcpNoDelay(true);
        socket.setSoTimeout(Protocol.READ_TIMEOUT_MS);
        out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

        send(Protocol.format(Protocol.HELLO, token));

        Thread reader = new Thread(() -> readLoop(in), "xo-game-reader");
        reader.setDaemon(true);
        reader.start();

        Thread pinger = new Thread(this::pingLoop, "xo-game-ping");
        pinger.setDaemon(true);
        pinger.start();
    }

    public GameListener getListener() {
        return listener;
    }

    public void sendMove(int cell) {
        send(Protocol.format(Protocol.MOVE, cell));
    }

    /** Asks for a new match (the server starts it when both players asked). */
    public void sendRestart() {
        send(Protocol.RESTART);
    }

    /** Leaves the room politely and closes the socket. */
    public void leave() {
        closing = true;
        send(Protocol.LEAVE);
        close();
    }

    public boolean isConnected() {
        return socket != null && socket.isConnected() && !socket.isClosed();
    }

    /** Closes the socket; the reader thread then stops. */
    public void close() {
        closing = true;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // already closed
            }
        }
        notifyClosed("Connection closed");
    }

    private synchronized void send(String line) {
        if (out == null || socket.isClosed()) {
            return;
        }
        try {
            out.write(line);
            out.write('\n');
            out.flush();
        } catch (IOException e) {
            close();
        }
    }

    private void readLoop(BufferedReader in) {
        String reason = "Server closed the connection";
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (!line.isEmpty()) {
                    dispatch(Protocol.parse(line));
                }
            }
        } catch (SocketTimeoutException e) {
            reason = "Server not responding (timeout)";
        } catch (IOException e) {
            reason = closing ? "Connection closed" : "Connection lost: " + e.getMessage();
        } finally {
            try {
                socket.close();
            } catch (IOException ignored) {
                // nothing to do
            }
            notifyClosed(reason);
        }
    }

    private void pingLoop() {
        while (!closing && !socket.isClosed()) {
            try {
                Thread.sleep(Protocol.PING_INTERVAL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            send(Protocol.PING);
        }
    }

    private void notifyClosed(String reason) {
        synchronized (this) {
            if (closedNotified) {
                return;
            }
            closedNotified = true;
        }
        listener.onDisconnected(reason, closing);
    }

    private void dispatch(Protocol.Message m) {
        try {
            switch (m.command()) {
                case Protocol.WELCOME:
                    listener.onWelcome(Symbol.parse(m.arg(0)), m.arg(1), m.arg(2));
                    break;
                case Protocol.WAITING:
                    listener.onWaiting();
                    break;
                case Protocol.START:
                    listener.onStart(m.arg(0), m.arg(1), Symbol.parse(m.arg(2)));
                    break;
                case Protocol.STATE:
                    listener.onState(m.arg(0), m.arg(1).isEmpty() ? null : Symbol.parse(m.arg(1)));
                    break;
                case Protocol.RESULT:
                    if (Protocol.WIN.equals(m.arg(0))) {
                        listener.onResult(Symbol.parse(m.arg(1)), parseLine(m.arg(2)));
                    } else {
                        listener.onResult(null, null);
                    }
                    break;
                case Protocol.ERROR:
                    listener.onServerError(m.arg(0));
                    break;
                case Protocol.REMATCH_VOTE:
                    listener.onRematchVote(m.arg(0));
                    break;
                case Protocol.OPPONENT_LEFT:
                    listener.onOpponentLeft(m.arg(0));
                    break;
                case Protocol.BYE:
                    closing = true;
                    listener.onServerError(m.arg(0));
                    break;
                case Protocol.PONG:
                    break;
                default:
                    // unknown message: ignore so that older clients keep working
                    break;
            }
        } catch (IllegalArgumentException e) {
            listener.onServerError("Malformed message from server: " + m);
        }
    }

    private static int[] parseLine(String text) {
        if (text.isEmpty()) {
            return null;
        }
        String[] parts = text.split(",");
        int[] line = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            line[i] = Integer.parseInt(parts[i].trim());
        }
        return line;
    }
}
