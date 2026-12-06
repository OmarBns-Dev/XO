package xo.ui;

import xo.client.ClientController;
import xo.game.Board;
import xo.model.Symbol;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;

/**
 * Screen 3 - the match: both players, whose turn it is, the board and the actions.
 */
public class GamePanel extends JPanel {

    private final PlayerChip xChip = new PlayerChip(Symbol.X);
    private final PlayerChip oChip = new PlayerChip(Symbol.O);
    private final BoardPanel board = new BoardPanel();
    private final JLabel turnLabel = UiFactory.label(" ", Theme.HEADING, Theme.TEXT);
    private final JLabel roomLabel = UiFactory.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel message = UiFactory.label(" ", Theme.BODY, Theme.TEXT_MUTED);
    private final StatusIndicator connection = new StatusIndicator();
    private final RoundedButton restartButton = new RoundedButton("Restart", RoundedButton.Style.SECONDARY);
    private final RoundedButton lobbyButton = new RoundedButton("Return to Lobby", RoundedButton.Style.SECONDARY);
    private Symbol mySymbol = Symbol.X;
    private String xName = "";
    private String oName = "";

    public GamePanel(ClientController controller) {
        super(new BorderLayout(0, 16));
        setBackground(Theme.BACKGROUND);
        setBorder(UiFactory.padding(22, 28));

        // top: room + connection, then the two players and the turn
        JPanel top = new JPanel(new BorderLayout(0, 14));
        top.setOpaque(false);
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brand.setOpaque(false);
        brand.add(new LogoMark(22));
        brand.add(roomLabel);
        bar.add(brand, BorderLayout.WEST);
        bar.add(connection, BorderLayout.EAST);
        top.add(bar, BorderLayout.NORTH);

        JPanel players = new JPanel(new GridBagLayout());
        players.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        players.add(xChip, c);
        c.weightx = 0;
        c.insets = new Insets(0, 14, 0, 14);
        players.add(UiFactory.label("vs", Theme.BODY_BOLD, Theme.TEXT_FAINT), c);
        c.weightx = 1;
        c.insets = new Insets(0, 0, 0, 0);
        players.add(oChip, c);
        top.add(players, BorderLayout.CENTER);

        turnLabel.setHorizontalAlignment(SwingConstants.CENTER);
        top.add(turnLabel, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        // center: the board grows with the window and stays square
        add(board, BorderLayout.CENTER);

        // bottom: message + actions
        JPanel bottom = new JPanel(new BorderLayout(0, 12));
        bottom.setOpaque(false);
        message.setHorizontalAlignment(SwingConstants.CENTER);
        bottom.add(message, BorderLayout.NORTH);
        JPanel actions = new JPanel(new GridLayout(1, 2, 12, 0));
        actions.setOpaque(false);
        actions.add(restartButton);
        actions.add(lobbyButton);
        JPanel actionsWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        actionsWrap.setOpaque(false);
        actionsWrap.add(actions);
        bottom.add(actionsWrap, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        board.setMoveHandler(controller::playCell);
        restartButton.addActionListener(e -> controller.requestRestart());
        lobbyButton.addActionListener(e -> controller.returnToLobby());
    }

    public void startMatch(String xName, String oName, Symbol mySymbol, String roomName) {
        this.mySymbol = mySymbol;
        this.xName = xName;
        this.oName = oName;
        xChip.setPlayer(xName, mySymbol == Symbol.X);
        oChip.setPlayer(oName, mySymbol == Symbol.O);
        roomLabel.setText("Room \"" + roomName + "\"   ·   you play " + mySymbol);
        board.setWinningLine(null);
    }

    /**
     * Displays the authoritative board received from the server.
     *
     * @param turn whose turn it is, or {@code null} when the match is over
     */
    public void update(Board newBoard, Symbol turn, int[] winningLine) {
        board.setBoard(newBoard);
        board.setInteractive(turn == mySymbol, mySymbol);
        if (winningLine != null) {
            board.setWinningLine(winningLine);
        }
        xChip.setActive(turn == Symbol.X);
        oChip.setActive(turn == Symbol.O);
        if (turn == null) {
            turnLabel.setForeground(Theme.TEXT);
            turnLabel.setText("Match over");
        } else if (turn == mySymbol) {
            turnLabel.setForeground(Theme.colorOf(turn));
            turnLabel.setText("Your turn");
        } else {
            turnLabel.setForeground(Theme.TEXT_MUTED);
            turnLabel.setText((turn == Symbol.X ? xName : oName) + "'s turn");
        }
    }

    public void setMessage(String text, boolean error) {
        message.setForeground(error ? Theme.DANGER : Theme.TEXT_MUTED);
        message.setText(text);
    }

    public void setConnectionStatus(StatusIndicator.State state, String text) {
        connection.setStatus(state, text);
    }

    // used by the automated GUI test
    public BoardPanel board() {
        return board;
    }

    public JLabel turnLabel() {
        return turnLabel;
    }
}
