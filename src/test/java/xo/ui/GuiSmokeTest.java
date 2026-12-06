package xo.ui;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import xo.client.ClientConfig;
import xo.client.ClientController;
import xo.client.LobbyClient;
import xo.model.JoinTicket;
import xo.network.GameConnection;
import xo.server.NetworkIntegrationTestSupport;
import xo.server.ServerConfig;
import xo.server.ServerLog;
import xo.server.XOServer;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.image.MultiResolutionImage;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Drives two real client windows against a real server: connect, create a room,
 * join it, play a full match by clicking the board, rematch, and handle the
 * opponent closing its window.
 * <p>
 * Runs only with {@code -Dxo.guiTest=true} (it opens windows) and is skipped on
 * machines without a display. When the system property
 * {@code xo.screenshots} is set to a folder, the screens are saved there as PNG files.
 */
public class GuiSmokeTest {

    private static XOServer server;
    private static int rmiPort;
    private static File shots;

    @BeforeClass
    public static void start() throws IOException {
        Assume.assumeTrue("GUI test disabled (run with -Dxo.guiTest=true)", Boolean.getBoolean("xo.guiTest"));
        Assume.assumeFalse("no display available", GraphicsEnvironment.isHeadless());
        ServerLog.setQuiet(true);
        rmiPort = freePort();
        server = new XOServer(ServerConfig.of("127.0.0.1", rmiPort, freePort()));
        server.start();
        String dir = System.getProperty("xo.screenshots");
        if (dir != null) {
            shots = new File(dir);
            shots.mkdirs();
        }
    }

    @AfterClass
    public static void stop() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    public void twoWindowsPlayACompleteMatch() throws Exception {
        MainFrame alice = openWindow("Alice", 40);
        MainFrame bob = openWindow("Bob", 980);

        shot(alice, "01_main_menu");
        onEdt(() -> alice.menu().connectButton().doClick());
        onEdt(() -> bob.menu().connectButton().doClick());
        waitFor("Alice connected", () -> alice.menu().status().getState() == StatusIndicator.State.ONLINE);
        waitFor("Bob connected", () -> bob.menu().status().getState() == StatusIndicator.State.ONLINE);
        shot(alice, "02_main_menu_connected");

        // other real players, so the lobby shows several rooms in different states
        LobbyClient carol = LobbyClient.connect("127.0.0.1", rmiPort, "Carol");
        LobbyClient dan = LobbyClient.connect("127.0.0.1", rmiPort, "Dan");
        LobbyClient eve = LobbyClient.connect("127.0.0.1", rmiPort, "Eve");
        JoinTicket ct = carol.createRoom("Practice room");
        GameConnection cc = new GameConnection(new NetworkIntegrationTestSupport.SilentListener());
        cc.connect("127.0.0.1", ct.getTcpPort(), ct.getToken());
        JoinTicket dt = dan.createRoom("Ranked #1");
        GameConnection dc = new GameConnection(new NetworkIntegrationTestSupport.SilentListener());
        dc.connect("127.0.0.1", dt.getTcpPort(), dt.getToken());
        JoinTicket et = eve.joinRoom(dt.getRoomId());
        GameConnection ec = new GameConnection(new NetworkIntegrationTestSupport.SilentListener());
        ec.connect("127.0.0.1", et.getTcpPort(), et.getToken());

        // Alice creates a room from the lobby
        onEdt(() -> alice.menu().joinButton().doClick());
        waitFor("Alice in lobby", () -> "lobby".equals(alice.currentScreen()));
        onEdt(() -> {
            alice.lobby().roomNameField().setText("Friday night");
            alice.lobby().createButton().doClick();
        });
        waitFor("Alice waiting", () -> alice.lobby().isWaiting());

        // Bob opens the lobby and selects Alice's room
        onEdt(() -> bob.menu().joinButton().doClick());
        waitFor("Bob sees 3 rooms", () -> bob.lobby().roomList().getModel().getSize() == 3);
        onEdt(() -> {
            for (int i = 0; i < bob.lobby().roomList().getModel().getSize(); i++) {
                if (bob.lobby().roomList().getModel().getElementAt(i).getName().equals("Friday night")) {
                    bob.lobby().roomList().setSelectedIndex(i);
                }
            }
        });
        Thread.sleep(2300);   // let both lobbies refresh once (online players)
        shot(bob, "03_lobby_rooms");
        shot(alice, "04_lobby_waiting");

        onEdt(() -> bob.lobby().joinButton().doClick());
        waitFor("Alice in game", () -> "game".equals(alice.currentScreen()));
        waitFor("Bob in game", () -> "game".equals(bob.currentScreen()));
        assertEquals("Your turn", get(() -> alice.game().turnLabel().getText()));
        assertEquals("Alice's turn", get(() -> bob.game().turnLabel().getText()));

        // Bob tries to play out of turn: refused locally, board unchanged
        click(bob, 0);
        Thread.sleep(200);
        assertTrue(get(() -> bob.game().board().getBoard().isEmpty(0)));

        // X: 4, O: 0, X: 2, O: 8, X: 6 -> Alice wins on the anti-diagonal
        play(alice, 4, alice, bob, "----X----");
        play(bob, 0, alice, bob, "O---X----");
        play(alice, 2, alice, bob, "O-X-X----");
        play(bob, 8, alice, bob, "O-X-X---O");
        shot(alice, "05_game_in_progress");
        play(alice, 6, alice, bob, "O-X-X-X-O");
        Thread.sleep(500);
        shot(bob, "06_game_winning_line");

        waitFor("Alice result", () -> "result".equals(alice.currentScreen()));
        waitFor("Bob result", () -> "result".equals(bob.currentScreen()));
        assertEquals("Victory!", get(() -> alice.result().headline().getText()));
        assertEquals("Defeat", get(() -> bob.result().headline().getText()));
        Thread.sleep(600);   // let the winning-line animation finish
        shot(alice, "07_result_victory");
        shot(bob, "08_result_defeat");

        // rematch: both click "Play again"
        onEdt(() -> bob.result().playAgainButton().doClick());
        Thread.sleep(300);
        assertEquals("result", get(alice::currentScreen));
        onEdt(() -> alice.result().playAgainButton().doClick());
        waitFor("rematch Alice", () -> "game".equals(alice.currentScreen()));
        waitFor("rematch Bob", () -> "game".equals(bob.currentScreen()));
        assertEquals("Your turn", get(() -> bob.game().turnLabel().getText()));   // O starts the rematch

        // Bob closes his window in the middle of the match
        play(bob, 4, alice, bob, "----O----");
        onEdt(() -> bob.dispatchEvent(new WindowEvent(bob, WindowEvent.WINDOW_CLOSING)));
        waitFor("Alice informed", () -> "result".equals(alice.currentScreen())
                && alice.result().headline().getText().equals("Opponent left"));
        assertFalse(get(() -> alice.result().playAgainButton().isEnabled()));
        shot(alice, "09_opponent_left");

        onEdt(() -> alice.dispatchEvent(new WindowEvent(alice, WindowEvent.WINDOW_CLOSING)));
        cc.leave();
        dc.leave();
        ec.leave();
        carol.disconnect();
        dan.disconnect();
        eve.disconnect();
    }

    // ------------------------------------------------------------------ helpers

    private static MainFrame openWindow(String name, int x) throws Exception {
        AtomicReference<MainFrame> ref = new AtomicReference<>();
        onEdt(() -> {
            MainFrame f = new MainFrame(new ClientController(ClientConfig.of("127.0.0.1", rmiPort, name)));
            f.setLocation(x, 20);
            f.setSize(900, 720);
            f.setVisible(true);
            ref.set(f);
        });
        return ref.get();
    }

    /** Clicks a cell like a user would, then waits until both windows show the expected board. */
    private static void play(MainFrame player, int cell, MainFrame a, MainFrame b, String expected)
            throws Exception {
        click(player, cell);
        waitFor("board " + expected, () -> a.game().board().getBoard().encode().equals(expected)
                && b.game().board().getBoard().encode().equals(expected));
    }

    private static void click(MainFrame frame, int cell) throws Exception {
        onEdt(() -> {
            BoardPanel board = frame.game().board();
            Point p = board.cellCenter(cell);
            long now = System.currentTimeMillis();
            board.dispatchEvent(new MouseEvent(board, MouseEvent.MOUSE_MOVED, now, 0, p.x, p.y, 0, false));
            board.dispatchEvent(new MouseEvent(board, MouseEvent.MOUSE_CLICKED, now, 0, p.x, p.y, 1, false,
                    MouseEvent.BUTTON1));
        });
    }

    private static void shot(MainFrame frame, String name) throws Exception {
        if (shots == null) {
            return;
        }
        // real screen capture of the window content (with -Dsun.java2d.uiScale=2 this is a HiDPI image)
        AtomicReference<Rectangle> bounds = new AtomicReference<>();
        onEdt(() -> {
            frame.toFront();
            Point p = frame.getRootPane().getLocationOnScreen();
            bounds.set(new Rectangle(p.x, p.y, frame.getRootPane().getWidth(), frame.getRootPane().getHeight()));
        });
        Thread.sleep(250);
        MultiResolutionImage capture = new Robot().createMultiResolutionScreenCapture(bounds.get());
        Image best = capture.getResolutionVariants().get(capture.getResolutionVariants().size() - 1);
        BufferedImage img = new BufferedImage(best.getWidth(null), best.getHeight(null), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.drawImage(best, 0, 0, null);
        g.dispose();
        ImageIO.write(img, "png", new File(shots, name + ".png"));
    }

    private static void waitFor(String what, Supplier<Boolean> condition) throws Exception {
        long end = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < end) {
            if (get(condition)) {
                return;
            }
            Thread.sleep(50);
        }
        fail("timeout waiting for: " + what);
    }

    private static <T> T get(Supplier<T> supplier) throws Exception {
        AtomicReference<T> ref = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> ref.set(supplier.get()));
        return ref.get();
    }

    private static void onEdt(Runnable r) throws Exception {
        SwingUtilities.invokeAndWait(r);
    }

    private static int freePort() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }
}
