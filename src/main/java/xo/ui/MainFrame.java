package xo.ui;

import xo.client.ClientController;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.WindowConstants;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Main window. A {@link CardLayout} switches between the four screens.
 */
public class MainFrame extends JFrame {

    static final String MENU = "menu";
    static final String LOBBY = "lobby";
    static final String GAME = "game";
    static final String RESULT = "result";

    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final MainMenuPanel menu;
    private final LobbyPanel lobby;
    private final GamePanel game;
    private final ResultPanel result;
    private String current = MENU;

    public MainFrame(ClientController controller) {
        super("X O");
        controller.attach(this);
        menu = new MainMenuPanel(controller);
        lobby = new LobbyPanel(controller);
        game = new GamePanel(controller);
        result = new ResultPanel(controller);

        root.setBackground(Theme.BACKGROUND);
        root.add(menu, MENU);
        root.add(lobby, LOBBY);
        root.add(game, GAME);
        root.add(result, RESULT);
        setContentPane(root);

        setIconImage(AppIcon.create(64));
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                controller.shutdown();
                dispose();
            }
        });
        setMinimumSize(new Dimension(760, 640));
        setSize(900, 720);
        setLocationByPlatform(true);
    }

    private void show(String name) {
        current = name;
        cards.show(root, name);
    }

    public void showMenu() {
        show(MENU);
    }

    public void showLobby() {
        show(LOBBY);
    }

    public void showGame() {
        show(GAME);
    }

    public void showResult() {
        show(RESULT);
    }

    public boolean isShowingGame() {
        return GAME.equals(current);
    }

    public boolean isShowingResult() {
        return RESULT.equals(current);
    }

    public String currentScreen() {
        return current;
    }

    public MainMenuPanel menu() {
        return menu;
    }

    public LobbyPanel lobby() {
        return lobby;
    }

    public GamePanel game() {
        return game;
    }

    public ResultPanel result() {
        return result;
    }
}
