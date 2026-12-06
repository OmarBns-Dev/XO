package xo.ui;

import xo.client.ClientController;
import xo.game.Board;
import xo.model.Symbol;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;

/**
 * Screen 4 - results: victory / defeat / draw / opponent left, final board,
 * session score, "Play again" and "Return to lobby".
 */
public class ResultPanel extends JPanel {

    private final JLabel headline = UiFactory.label(" ", Theme.font(java.awt.Font.BOLD, 40), Theme.TEXT);
    private final JLabel subtitle = UiFactory.label(" ", Theme.BODY, Theme.TEXT_MUTED);
    private final JLabel score = UiFactory.label(" ", Theme.BODY_BOLD, Theme.TEXT);
    private final JLabel message = UiFactory.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final BoardPanel miniBoard = new BoardPanel();
    private final RoundedButton playAgainButton = new RoundedButton("Play again");
    private final RoundedButton lobbyButton = new RoundedButton("Return to Lobby", RoundedButton.Style.SECONDARY);

    public ResultPanel(ClientController controller) {
        super(new GridBagLayout());
        setBackground(Theme.BACKGROUND);

        RoundedPanel card = new RoundedPanel(new GridBagLayout(), 26);
        card.setBorder(UiFactory.padding(30, 40));
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));

        miniBoard.setPreferredSize(new Dimension(200, 200));
        miniBoard.setMaximumSize(new Dimension(200, 200));
        miniBoard.setEnabled(false);

        JPanel actions = new JPanel(new GridLayout(1, 2, 12, 0));
        actions.setOpaque(false);
        actions.add(playAgainButton);
        actions.add(lobbyButton);
        actions.setMaximumSize(new Dimension(360, 42));

        for (JComponent comp : new JComponent[]{headline, subtitle, miniBoard, score, actions, message}) {
            comp.setAlignmentX(Component.CENTER_ALIGNMENT);
        }
        col.add(headline);
        col.add(Box.createVerticalStrut(6));
        col.add(subtitle);
        col.add(Box.createVerticalStrut(22));
        col.add(miniBoard);
        col.add(Box.createVerticalStrut(18));
        col.add(score);
        col.add(Box.createVerticalStrut(22));
        col.add(actions);
        col.add(Box.createVerticalStrut(14));
        col.add(message);
        card.add(col);
        add(card, new GridBagConstraints());

        playAgainButton.addActionListener(e -> controller.playAgain());
        lobbyButton.addActionListener(e -> controller.returnToLobby());
    }

    /**
     * @param iWon {@code true} victory, {@code false} defeat, {@code null} draw
     */
    public void showResult(Boolean iWon, String opponent, Symbol mySymbol, Board board, int[] line,
                           int wins, int losses, int draws) {
        if (iWon == null) {
            headline.setText("Draw");
            headline.setForeground(Theme.WARNING);
            subtitle.setText("The board is full. Nobody wins this time.");
        } else if (iWon) {
            headline.setText("Victory!");
            headline.setForeground(Theme.SUCCESS);
            subtitle.setText("You beat " + opponent + " with three " + mySymbol + " in a row.");
        } else {
            headline.setText("Defeat");
            headline.setForeground(Theme.DANGER);
            subtitle.setText(opponent + " completed a line. Ask for a rematch!");
        }
        miniBoard.setBoard(board);
        miniBoard.setWinningLine(line);
        setScore(wins, losses, draws, opponent);
        playAgainButton.setEnabled(true);
        message.setText(" ");
    }

    public void showOpponentLeft(String opponent, Board board, int wins, int losses, int draws) {
        headline.setText("Opponent left");
        headline.setForeground(Theme.WARNING);
        subtitle.setText(opponent + " disconnected. The room has been closed.");
        miniBoard.setBoard(board);
        miniBoard.setWinningLine(null);
        setScore(wins, losses, draws, opponent);
        playAgainButton.setEnabled(false);
        message.setText("Return to the lobby to start a new match.");
    }

    public void setWaitingForRematch() {
        playAgainButton.setEnabled(false);
        message.setText("Waiting for your opponent to accept the rematch...");
    }

    public void setMessage(String text) {
        message.setText(text);
    }

    private void setScore(int wins, int losses, int draws, String opponent) {
        score.setText("Session score   You " + wins + "  –  " + losses + " " + opponent
                + "   ·   " + draws + " draw" + (draws == 1 ? "" : "s"));
    }

    // used by the automated GUI test
    public JLabel headline() {
        return headline;
    }

    public RoundedButton playAgainButton() {
        return playAgainButton;
    }
}
