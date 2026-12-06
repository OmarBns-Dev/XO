package xo.client;

import xo.game.Board;
import xo.model.JoinTicket;
import xo.model.NameRules;
import xo.model.RoomInfo;
import xo.model.Symbol;
import xo.network.GameConnection;
import xo.network.GameListener;
import xo.rmi.LobbyException;
import xo.ui.MainFrame;
import xo.ui.StatusIndicator;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.io.IOException;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Brain of the client: connects the Swing screens to the two network layers.
 * <ul>
 *   <li>RMI ({@link LobbyClient}) for login, room list, create and join;</li>
 *   <li>TCP ({@link GameConnection}) for the match itself.</li>
 * </ul>
 * <b>Threads:</b> every method of this class runs on the Swing Event Dispatch Thread (EDT).
 * Blocking network calls are sent to a background executor and their result comes back
 * with {@link SwingUtilities#invokeLater}; events from the TCP reader thread are also
 * moved to the EDT. The UI therefore never freezes and Swing is never touched from
 * another thread.
 */
public class ClientController {

    private static final int LOBBY_REFRESH_MS = 2_000;
    private static final int HEARTBEAT_MS = 5_000;
    private static final int RESULT_DELAY_MS = 1_300;

    private final ClientConfig config;
    private final ExecutorService network = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "xo-network");
        t.setDaemon(true);
        return t;
    });
    private MainFrame frame;

    // lobby (RMI)
    private LobbyClient lobby;
    private final Timer refreshTimer;
    private final Timer heartbeatTimer;

    // current match (TCP)
    private GameConnection connection;
    private JoinTicket ticket;
    private Symbol mySymbol;
    private String xName = "";
    private String oName = "";
    private Board board = new Board();
    private Symbol turn;
    private boolean matchOver;
    private int wins;
    private int losses;
    private int draws;

    public ClientController(ClientConfig config) {
        this.config = config;
        refreshTimer = new Timer(LOBBY_REFRESH_MS, e -> refreshLobby());
        heartbeatTimer = new Timer(HEARTBEAT_MS, e -> sendHeartbeat());
    }

    public void attach(MainFrame frame) {
        this.frame = frame;
    }

    public ClientConfig getConfig() {
        return config;
    }

    public boolean isConnected() {
        return lobby != null;
    }

    public String getUsername() {
        return lobby == null ? "" : lobby.getPlayerName();
    }

    // =================================================================== main menu

    /** "Connect" button: RMI lookup + registration of the username. */
    public void connect(String username, String host, String portText) {
        String nameError = NameRules.checkPlayerName(username);
        if (nameError != null) {
            frame.menu().showError(nameError);
            return;
        }
        int port;
        try {
            port = Integer.parseInt(portText.trim());
        } catch (NumberFormatException e) {
            frame.menu().showError("The port must be a number (default 1099).");
            return;
        }
        String server = host.trim().isEmpty() ? "127.0.0.1" : host.trim();
        if (lobby != null) {
            disconnectLobby();
        }
        frame.menu().setConnecting(server, port);

        background(() -> LobbyClient.connect(server, port, username.trim()),
                client -> {
                    lobby = client;
                    heartbeatTimer.start();
                    frame.menu().setConnected(client.getPlayerName(), server + ":" + port);
                    frame.lobby().setPlayer(client.getPlayerName(), server);
                },
                error -> frame.menu().setConnectionFailed(describe(error)));
    }

    /** "Disconnect" / back to menu. */
    public void disconnectLobby() {
        leaveMatch();
        refreshTimer.stop();
        heartbeatTimer.stop();
        LobbyClient old = lobby;
        lobby = null;
        if (old != null) {
            network.execute(old::disconnect);
        }
        frame.menu().setDisconnected();
        frame.showMenu();
    }

    /** "Join Game" on the main menu. */
    public void openLobby() {
        if (lobby == null) {
            frame.menu().showError("Connect to the server first.");
            return;
        }
        frame.lobby().clearMessage();
        frame.showLobby();
        refreshTimer.start();
        refreshLobby();
    }

    /** "Create Game" on the main menu: creates a room with a default name. */
    public void quickCreate() {
        openLobby();
        if (lobby != null) {
            createRoom("");
        }
    }

    // =================================================================== lobby (RMI)

    public void refreshLobby() {
        LobbyClient client = lobby;
        if (client == null) {
            return;
        }
        background(() -> new LobbySnapshot(client.listRooms(), client.onlinePlayers()),
                snap -> {
                    if (client == lobby) {
                        frame.lobby().setRooms(snap.rooms);
                        frame.lobby().setOnlinePlayers(snap.players);
                        frame.lobby().setServerStatus(StatusIndicator.State.ONLINE, "Lobby online");
                    }
                },
                error -> {
                    if (client == lobby) {
                        frame.lobby().setServerStatus(StatusIndicator.State.ERROR, "Lobby unreachable");
                        frame.lobby().showMessage(describe(error), true);
                    }
                });
    }

    public void createRoom(String roomName) {
        if (lobby == null || connection != null) {
            return;
        }
        LobbyClient client = lobby;
        frame.lobby().setBusy(true);
        background(() -> client.createRoom(roomName),
                this::openGameConnection,
                error -> {
                    frame.lobby().setBusy(false);
                    frame.lobby().showMessage(describe(error), true);
                });
    }

    public void joinRoom(RoomInfo room) {
        if (lobby == null || connection != null) {
            return;
        }
        if (room == null) {
            frame.lobby().showMessage("Select a room in the list first.", true);
            return;
        }
        if (!room.isAvailable()) {
            frame.lobby().showMessage("\"" + room.getName() + "\" is full or already playing.", true);
            return;
        }
        LobbyClient client = lobby;
        frame.lobby().setBusy(true);
        background(() -> client.joinRoom(room.getId()),
                this::openGameConnection,
                error -> {
                    frame.lobby().setBusy(false);
                    frame.lobby().showMessage(describe(error), true);
                    refreshLobby();
                });
    }

    /** "Cancel" while waiting for an opponent. */
    public void cancelWaiting() {
        leaveMatch();
        frame.lobby().hideWaiting();
        frame.lobby().showMessage("Room closed.", false);
        refreshLobby();
    }

    // =================================================================== bridge RMI -> TCP

    /**
     * Called with the ticket obtained through RMI: opens the TCP game socket and
     * presents the ticket's token so the server attaches us to the right seat.
     */
    private void openGameConnection(JoinTicket newTicket) {
        ticket = newTicket;
        mySymbol = newTicket.getSymbol();
        wins = losses = draws = 0;
        GameConnection conn = new GameConnection(new EdtListener());
        connection = conn;
        String host = lobby.getHost();
        frame.lobby().showWaiting(newTicket.getRoomName(), mySymbol, mySymbol == Symbol.O);
        background(() -> {
                    conn.connect(host, newTicket.getTcpPort(), newTicket.getToken());
                    return Boolean.TRUE;
                },
                ok -> frame.lobby().setBusy(false),
                error -> {
                    if (conn == connection) {
                        connection = null;
                    }
                    frame.lobby().setBusy(false);
                    frame.lobby().hideWaiting();
                    frame.lobby().showMessage("Cannot open the game connection (TCP port "
                            + newTicket.getTcpPort() + "): " + describe(error), true);
                });
    }

    // =================================================================== game (TCP)

    /** Click on a cell: the move is only <i>sent</i>; the board changes when the server confirms. */
    public void playCell(int cell) {
        if (connection == null || matchOver) {
            return;
        }
        if (turn != mySymbol) {
            frame.game().setMessage("Not your turn yet.", true);
            return;
        }
        if (!board.isEmpty(cell)) {
            frame.game().setMessage("This cell is already taken.", true);
            return;
        }
        connection.sendMove(cell);
    }

    /** "Restart" during a match: asks the opponent for a new match. */
    public void requestRestart() {
        if (connection == null) {
            return;
        }
        connection.sendRestart();
        frame.game().setMessage("Restart requested. Waiting for your opponent to accept...", false);
    }

    /** "Play again" on the results screen. */
    public void playAgain() {
        if (connection == null) {
            frame.result().setMessage("Your opponent left. Return to the lobby to find a new match.");
            return;
        }
        connection.sendRestart();
        frame.result().setWaitingForRematch();
    }

    /** "Return to lobby" from the game or results screen. */
    public void returnToLobby() {
        leaveMatch();
        frame.lobby().hideWaiting();
        openLobby();
    }

    private void leaveMatch() {
        GameConnection conn = connection;
        connection = null;
        ticket = null;
        matchOver = false;
        if (conn != null) {
            network.execute(conn::leave);
        }
    }

    /** Closes everything when the window is closed. */
    public void shutdown() {
        refreshTimer.stop();
        heartbeatTimer.stop();
        GameConnection conn = connection;
        LobbyClient client = lobby;
        connection = null;
        lobby = null;
        network.execute(() -> {
            if (conn != null) {
                conn.leave();
            }
            if (client != null) {
                client.disconnect();
            }
        });
        network.shutdown();
        try {
            network.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void sendHeartbeat() {
        LobbyClient client = lobby;
        if (client == null) {
            return;
        }
        background(() -> {
                    client.heartbeat();
                    return Boolean.TRUE;
                },
                ok -> frame.menu().setConnected(client.getPlayerName(), null),
                error -> {
                    if (client == lobby) {
                        frame.menu().setConnectionFailed("Lost contact with the server: " + describe(error));
                    }
                });
    }

    // =================================================================== TCP events (on EDT)

    private void onStart(String x, String o, Symbol first) {
        xName = x;
        oName = o;
        board = new Board();
        turn = first;
        matchOver = false;
        refreshTimer.stop();
        frame.lobby().hideWaiting();
        frame.game().startMatch(xName, oName, mySymbol, ticket == null ? "" : ticket.getRoomName());
        frame.game().setConnectionStatus(StatusIndicator.State.ONLINE, "Connected (TCP)");
        frame.game().update(board, turn, null);
        frame.game().setMessage(first == mySymbol ? "You start. Good luck!" : opponentName() + " starts.", false);
        frame.showGame();
    }

    private void onState(String encoded, Symbol newTurn) {
        board = Board.decode(encoded);
        turn = newTurn;
        frame.game().update(board, turn, null);
        if (!matchOver) {
            frame.game().setMessage(" ", false);
        }
    }

    private void onResult(Symbol winner, int[] line) {
        matchOver = true;
        turn = null;
        frame.game().update(board, null, line);
        String headline;
        if (winner == null) {
            draws++;
            headline = "Draw";
        } else if (winner == mySymbol) {
            wins++;
            headline = "You win!";
        } else {
            losses++;
            headline = opponentName() + " wins";
        }
        frame.game().setMessage(headline, false);

        Board finalBoard = board;
        Timer delay = new Timer(RESULT_DELAY_MS, e -> {
            if (matchOver && connection != null) {
                frame.result().showResult(winner == null ? null : winner == mySymbol,
                        opponentName(), mySymbol, finalBoard, line, wins, losses, draws);
                frame.showResult();
            }
        });
        delay.setRepeats(false);
        delay.start();
    }

    private void onOpponentLeft(String name) {
        GameConnection conn = connection;
        connection = null;
        if (conn != null) {
            network.execute(conn::leave);
        }
        frame.result().showOpponentLeft(name, board, wins, losses, draws);
        frame.showResult();
    }

    private void onConnectionLost(String reason) {
        connection = null;
        matchOver = false;
        frame.game().setConnectionStatus(StatusIndicator.State.ERROR, "Disconnected");
        frame.lobby().hideWaiting();
        frame.lobby().setBusy(false);
        openLobby();
        frame.lobby().showMessage("Game connection lost: " + reason, true);
    }

    private void onRematchVote(String name) {
        if (frame.isShowingResult()) {
            frame.result().setMessage(name + " wants to play again. Click \"Play again\" to accept.");
        } else {
            frame.game().setMessage(name + " wants to restart. Click \"Restart\" to accept.", false);
        }
    }

    private void onServerError(String message) {
        if (frame.isShowingGame()) {
            frame.game().setMessage(message, true);
        } else if (frame.isShowingResult()) {
            frame.result().setMessage(message);
        } else {
            frame.lobby().showMessage(message, true);
        }
    }

    private String opponentName() {
        return mySymbol == Symbol.X ? oName : xName;
    }

    /**
     * Receives events from the TCP reader thread and replays them on the EDT.
     * Events from an old connection (after leaving a room) are ignored.
     */
    private final class EdtListener implements GameListener {

        private GameConnection owner() {
            return connection;
        }

        private void onEdt(Runnable action) {
            GameListener self = this;
            SwingUtilities.invokeLater(() -> {
                GameConnection current = owner();
                if (current != null && listenerOf(current) == self) {
                    action.run();
                }
            });
        }

        @Override
        public void onWelcome(Symbol symbol, String roomId, String roomName) {
            onEdt(() -> {
                mySymbol = symbol;
                frame.lobby().showWaiting(roomName, symbol, false);
            });
        }

        @Override
        public void onWaiting() {
            onEdt(() -> frame.lobby().showWaiting(ticket == null ? "" : ticket.getRoomName(), mySymbol, false));
        }

        @Override
        public void onStart(String x, String o, Symbol first) {
            onEdt(() -> ClientController.this.onStart(x, o, first));
        }

        @Override
        public void onState(String encoded, Symbol newTurn) {
            onEdt(() -> ClientController.this.onState(encoded, newTurn));
        }

        @Override
        public void onResult(Symbol winner, int[] line) {
            onEdt(() -> ClientController.this.onResult(winner, line));
        }

        @Override
        public void onServerError(String message) {
            onEdt(() -> ClientController.this.onServerError(message));
        }

        @Override
        public void onRematchVote(String playerName) {
            onEdt(() -> ClientController.this.onRematchVote(playerName));
        }

        @Override
        public void onOpponentLeft(String playerName) {
            onEdt(() -> ClientController.this.onOpponentLeft(playerName));
        }

        @Override
        public void onDisconnected(String reason, boolean expected) {
            if (!expected) {
                onEdt(() -> onConnectionLost(reason));
            }
        }
    }

    /** Each connection is created with its own listener; this finds it back. */
    private GameListener listenerOf(GameConnection conn) {
        return conn.getListener();
    }

    // =================================================================== helpers

    /** Runs a blocking call on the network thread and delivers the outcome on the EDT. */
    private <T> void background(Callable<T> task, Consumer<T> onSuccess, Consumer<Exception> onError) {
        network.execute(() -> {
            try {
                T result = task.call();
                SwingUtilities.invokeLater(() -> onSuccess.accept(result));
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> onError.accept(e));
            }
        });
    }

    /** Turns technical exceptions into messages a player understands. */
    static String describe(Exception e) {
        if (e instanceof LobbyException) {
            return e.getMessage();
        }
        if (e instanceof NotBoundException) {
            return "No X O lobby service is registered on this server.";
        }
        if (e instanceof RemoteException) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            return "Server unreachable (" + cause.getClass().getSimpleName() + "). Check the IP address, "
                    + "the port and that the server is running.";
        }
        if (e instanceof IOException) {
            return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }
        return e.toString();
    }

    /** Result of one lobby refresh. */
    private static final class LobbySnapshot {
        final List<RoomInfo> rooms;
        final List<String> players;

        LobbySnapshot(List<RoomInfo> rooms, List<String> players) {
            this.rooms = rooms;
            this.players = players;
        }
    }
}
