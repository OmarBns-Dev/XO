package xo.server;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import xo.client.LobbyClient;
import xo.model.JoinTicket;
import xo.model.RoomInfo;
import xo.model.RoomStatus;
import xo.model.Symbol;
import xo.network.GameConnection;
import xo.network.GameListener;
import xo.rmi.LobbyException;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.Arrays;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * End-to-end test of the distributed part: a real server (RMI Registry + TCP server)
 * and real clients ({@link LobbyClient} over RMI, {@link GameConnection} over TCP),
 * all on localhost.
 */
public class NetworkIntegrationTest {

    private static XOServer server;
    private static int rmiPort;
    private static int tcpPort;

    @BeforeClass
    public static void startServer() throws IOException {
        ServerLog.setQuiet(true);
        rmiPort = freePort();
        tcpPort = freePort();
        server = new XOServer(ServerConfig.of("127.0.0.1", rmiPort, tcpPort));
        server.start();
    }

    @AfterClass
    public static void stopServer() {
        server.stop();
    }

    // ------------------------------------------------------------------ RMI lobby

    @Test
    public void rmiLobbyCreateListJoinAndAvailability() throws Exception {
        LobbyClient alice = LobbyClient.connect("127.0.0.1", rmiPort, "Alice");
        LobbyClient bob = LobbyClient.connect("127.0.0.1", rmiPort, "Bob");
        LobbyClient carol = LobbyClient.connect("127.0.0.1", rmiPort, "Carol");

        expectLobbyError(() -> LobbyClient.connect("127.0.0.1", rmiPort, "alice"), "already used");
        expectLobbyError(() -> LobbyClient.connect("127.0.0.1", rmiPort, "x"), "at least 2");
        expectLobbyError(() -> LobbyClient.connect("127.0.0.1", rmiPort, "bad|name"), "Use only");
        assertTrue(alice.onlinePlayers().containsAll(Arrays.asList("Alice", "Bob", "Carol")));

        JoinTicket ticket = alice.createRoom("Friday match");
        assertEquals(Symbol.X, ticket.getSymbol());
        assertEquals(tcpPort, ticket.getTcpPort());

        RoomInfo listed = find(bob, ticket.getRoomId());
        assertEquals("Friday match", listed.getName());
        assertEquals("Alice", listed.getHostName());
        assertEquals(1, listed.getPlayerCount());
        assertTrue(listed.isAvailable());

        expectLobbyError(() -> alice.createRoom("second"), "already in a room");

        JoinTicket bobTicket = bob.joinRoom(ticket.getRoomId());
        assertEquals(Symbol.O, bobTicket.getSymbol());
        RoomInfo full = find(carol, ticket.getRoomId());
        assertEquals(2, full.getPlayerCount());
        assertEquals(RoomStatus.STARTING, full.getStatus());
        assertFalse(full.isAvailable());

        expectLobbyError(() -> carol.joinRoom(ticket.getRoomId()), "no longer available");
        expectLobbyError(() -> carol.joinRoom("R999"), "no longer available");

        // free the room so other tests are not affected: connect both and leave
        Recorder ra = new Recorder();
        GameConnection ca = connect(ra, ticket);
        ra.expect("WELCOME");
        Recorder rb = new Recorder();
        GameConnection cb = connect(rb, bobTicket);
        rb.expect("START");
        ca.leave();
        rb.expect("OPPONENT_LEFT Alice");
        cb.leave();
        waitUntilRoomGone(carol, ticket.getRoomId());

        alice.disconnect();
        bob.disconnect();
        carol.disconnect();
    }

    // ------------------------------------------------------------------ TCP gameplay

    @Test
    public void fullMatchSynchronisationValidationWinRematchAndDraw() throws Exception {
        LobbyClient lobbyA = LobbyClient.connect("127.0.0.1", rmiPort, "Amine");
        LobbyClient lobbyB = LobbyClient.connect("127.0.0.1", rmiPort, "Sarra");

        JoinTicket ta = lobbyA.createRoom("");
        Recorder a = new Recorder();
        GameConnection ca = connect(a, ta);
        assertEquals("WELCOME X " + ta.getRoomId() + " Amine's room", a.expect("WELCOME"));
        a.expect("WAITING");

        JoinTicket tb = lobbyB.joinRoom(ta.getRoomId());
        Recorder b = new Recorder();
        GameConnection cb = connect(b, tb);
        assertEquals("WELCOME O " + ta.getRoomId() + " Amine's room", b.expect("WELCOME"));

        // match starts for both, X first, empty board
        assertEquals("START Amine Sarra X", a.expect("START"));
        assertEquals("START Amine Sarra X", b.expect("START"));
        assertEquals("STATE --------- X", a.expect("STATE"));
        assertEquals("STATE --------- X", b.expect("STATE"));
        assertEquals(RoomStatus.IN_GAME, lobbyA.listRooms().stream()
                .filter(r -> r.getId().equals(ta.getRoomId())).findFirst().get().getStatus());

        // O cannot play first
        cb.sendMove(4);
        assertTrue(b.expect("ERROR").contains("turn"));

        // X plays, both boards are identical
        ca.sendMove(0);
        assertEquals("STATE X-------- O", a.expect("STATE"));
        assertEquals("STATE X-------- O", b.expect("STATE"));

        // X cannot play twice, O cannot overwrite
        ca.sendMove(1);
        assertTrue(a.expect("ERROR").contains("turn"));
        cb.sendMove(0);
        assertTrue(b.expect("ERROR").contains("taken"));

        // continue: O 3, X 1, O 4, X 2 -> X wins on the top row
        move(cb, 3, a, b, "X--O----- X");
        move(ca, 1, a, b, "XX-O----- O");
        move(cb, 4, a, b, "XX-OO---- X");
        move(ca, 2, a, b, "XXXOO---- -");
        assertEquals("RESULT WIN X 0,1,2", a.expect("RESULT"));
        assertEquals("RESULT WIN X 0,1,2", b.expect("RESULT"));
        assertEquals(RoomStatus.FINISHED, lobbyB.listRooms().stream()
                .filter(r -> r.getId().equals(ta.getRoomId())).findFirst().get().getStatus());

        // no move accepted after the end
        cb.sendMove(8);
        assertTrue(b.expect("ERROR").contains("over"));

        // rematch needs both players; the first player alternates (O starts now)
        ca.sendRestart();
        assertEquals("REMATCH_VOTE Amine", b.expect("REMATCH_VOTE"));
        a.expectSilence(300);
        cb.sendRestart();
        assertEquals("START Amine Sarra O", a.expect("START"));
        assertEquals("START Amine Sarra O", b.expect("START"));
        assertEquals("STATE --------- O", a.expect("STATE"));
        assertEquals("STATE --------- O", b.expect("STATE"));

        // a draw:  O X O / O X X / X O O
        int[] cells = {0, 1, 2, 4, 3, 5, 7, 6, 8};
        GameConnection[] players = {cb, ca};   // O first
        String[] expected = {
                "O-------- X", "OX------- O", "OXO------ X", "OXO-X---- O", "OXOOX---- X",
                "OXOOXX--- O", "OXOOXX-O- X", "OXOOXXXO- O", "OXOOXXXOO -"};
        for (int i = 0; i < cells.length; i++) {
            move(players[i % 2], cells[i], a, b, expected[i]);
        }
        assertEquals("RESULT DRAW", a.expect("RESULT"));
        assertEquals("RESULT DRAW", b.expect("RESULT"));

        ca.leave();
        b.expect("OPPONENT_LEFT Amine");
        cb.leave();
        waitUntilRoomGone(lobbyA, ta.getRoomId());
        lobbyA.disconnect();
        lobbyB.disconnect();
    }

    @Test
    public void unexpectedDisconnectionIsReportedAndServerKeepsWorking() throws Exception {
        LobbyClient lobbyC = LobbyClient.connect("127.0.0.1", rmiPort, "Chaima");
        LobbyClient lobbyD = LobbyClient.connect("127.0.0.1", rmiPort, "Dhia");
        JoinTicket tc = lobbyC.createRoom("crash test");
        Recorder c = new Recorder();
        GameConnection cc = connect(c, tc);
        c.expect("WAITING");
        JoinTicket td = lobbyD.joinRoom(tc.getRoomId());
        Recorder d = new Recorder();
        GameConnection cd = connect(d, td);
        c.expect("STATE");
        d.expect("STATE");
        cc.sendMove(4);
        d.expect("STATE ----X---- O");

        // Dhia's socket is closed brutally (no LEAVE message), like a crashed client
        cd.close();
        assertEquals("OPPONENT_LEFT Dhia", c.expect("OPPONENT_LEFT"));
        waitUntilRoomGone(lobbyC, tc.getRoomId());
        cc.leave();

        // the server is still alive: a new match can be created and joined
        JoinTicket again = lobbyC.createRoom("after crash");
        assertTrue(lobbyD.joinRoom(again.getRoomId()) != null);
        Recorder c2 = new Recorder();
        GameConnection cc2 = connect(c2, again);
        c2.expect("WELCOME X");
        cc2.leave();
        lobbyC.disconnect();
        lobbyD.disconnect();
    }

    @Test
    public void invalidTicketIsRefusedOnTcp() throws Exception {
        Recorder r = new Recorder();
        GameConnection c = new GameConnection(r);
        c.connect("127.0.0.1", tcpPort, "not-a-real-token");
        assertTrue(r.expect("ERROR").contains("Invalid or expired ticket"));
        assertTrue(r.expect("DISCONNECTED").startsWith("DISCONNECTED true"));
    }

    /** Sends a move and checks that BOTH players receive the same new board. */
    private static void move(GameConnection player, int cell, Recorder a, Recorder b, String expectedState)
            throws InterruptedException {
        player.sendMove(cell);
        assertEquals("STATE " + expectedState, a.expect("STATE"));
        assertEquals("STATE " + expectedState, b.expect("STATE"));
    }

    // ------------------------------------------------------------------ helpers

    private static GameConnection connect(Recorder r, JoinTicket t) throws IOException {
        GameConnection c = new GameConnection(r);
        c.connect("127.0.0.1", t.getTcpPort(), t.getToken());
        return c;
    }

    private static RoomInfo find(LobbyClient client, String roomId) throws Exception {
        for (RoomInfo r : client.listRooms()) {
            if (r.getId().equals(roomId)) {
                return r;
            }
        }
        return null;
    }

    private static void waitUntilRoomGone(LobbyClient client, String roomId) throws Exception {
        long end = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < end) {
            if (find(client, roomId) == null) {
                return;
            }
            Thread.sleep(50);
        }
        fail("room " + roomId + " still listed");
    }

    private interface LobbyCall {
        void run() throws Exception;
    }

    private static void expectLobbyError(LobbyCall call, String fragment) throws Exception {
        try {
            call.run();
            fail("expected LobbyException containing '" + fragment + "'");
        } catch (LobbyException e) {
            assertTrue("message was: " + e.getMessage(), e.getMessage().contains(fragment));
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    /**
     * Records every event of a {@link GameConnection} as text, e.g. "STATE X-------- O".
     */
    static final class Recorder implements GameListener {
        private final BlockingQueue<String> events = new LinkedBlockingQueue<>();

        /** Waits for the next event that starts with {@code prefix}; earlier events are skipped. */
        String expect(String prefix) throws InterruptedException {
            long end = System.currentTimeMillis() + 5000;
            while (true) {
                long left = end - System.currentTimeMillis();
                String e = left <= 0 ? null : events.poll(left, TimeUnit.MILLISECONDS);
                if (e == null) {
                    fail("no event starting with '" + prefix + "'");
                }
                if (e.startsWith(prefix)) {
                    return e;
                }
            }
        }

        /** Asserts that no event at all arrives during {@code ms}. */
        void expectSilence(long ms) throws InterruptedException {
            String e = events.poll(ms, TimeUnit.MILLISECONDS);
            assertNull("unexpected event " + e, e);
        }

        @Override
        public void onWelcome(Symbol s, String roomId, String roomName) {
            events.add("WELCOME " + s + " " + roomId + " " + roomName);
        }

        @Override
        public void onWaiting() {
            events.add("WAITING");
        }

        @Override
        public void onStart(String x, String o, Symbol first) {
            events.add("START " + x + " " + o + " " + first);
        }

        @Override
        public void onState(String board, Symbol turn) {
            events.add("STATE " + board + " " + (turn == null ? "-" : turn));
        }

        @Override
        public void onResult(Symbol winner, int[] line) {
            events.add(winner == null ? "RESULT DRAW"
                    : "RESULT WIN " + winner + " " + line[0] + "," + line[1] + "," + line[2]);
        }

        @Override
        public void onServerError(String message) {
            events.add("ERROR " + message);
        }

        @Override
        public void onRematchVote(String playerName) {
            events.add("REMATCH_VOTE " + playerName);
        }

        @Override
        public void onOpponentLeft(String playerName) {
            events.add("OPPONENT_LEFT " + playerName);
        }

        @Override
        public void onDisconnected(String reason, boolean expected) {
            events.add("DISCONNECTED " + expected + " " + reason);
        }
    }
}
