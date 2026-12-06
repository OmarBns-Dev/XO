package xo.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * TCP game server.
 * <p>
 * An <b>accept thread</b> waits for new connections; each accepted socket is given to a
 * {@link ClientHandler} that runs in a thread pool (one thread per connected player).
 */
public class GameServer {

    private final int port;
    private final RoomManager rooms;
    private final ExecutorService clientThreads;
    private final AtomicInteger clientCount = new AtomicInteger();
    private ServerSocket serverSocket;
    private Thread acceptThread;

    public GameServer(int port, RoomManager rooms) {
        this.port = port;
        this.rooms = rooms;
        this.clientThreads = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "xo-client-" + clientCount.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
    }

    /** Opens the server socket and starts accepting players. */
    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        acceptThread = new Thread(this::acceptLoop, "xo-tcp-accept");
        acceptThread.start();
    }

    private void acceptLoop() {
        while (!serverSocket.isClosed()) {
            try {
                Socket socket = serverSocket.accept();
                ServerLog.info("TCP", "New connection from " + socket.getRemoteSocketAddress());
                clientThreads.execute(new ClientHandler(socket, rooms));
            } catch (SocketException e) {
                // server socket closed by stop()
                break;
            } catch (IOException e) {
                ServerLog.error("TCP", "Accept failed: " + e.getMessage());
            }
        }
    }

    public int getPort() {
        return serverSocket == null ? port : serverSocket.getLocalPort();
    }

    public void stop() {
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
            // nothing to do
        }
        clientThreads.shutdownNow();
    }
}
