package xo.ui;

import xo.client.ClientController;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;

/**
 * Screen 1 - main menu: username, server address, connect, create / join.
 */
public class MainMenuPanel extends JPanel {

    private final ClientController controller;
    private final JTextField usernameField;
    private final JTextField hostField;
    private final JTextField portField;
    private final RoundedButton connectButton = new RoundedButton("Connect");
    private final RoundedButton createButton = new RoundedButton("Create Game");
    private final RoundedButton joinButton = new RoundedButton("Join Game", RoundedButton.Style.SECONDARY);
    private final StatusIndicator status = new StatusIndicator();
    private final JLabel message = UiFactory.label(" ", Theme.SMALL, Theme.DANGER);

    public MainMenuPanel(ClientController controller) {
        super(new GridBagLayout());
        this.controller = controller;
        setBackground(Theme.BACKGROUND);

        usernameField = UiFactory.roundedField(controller.getConfig().getDefaultName(), 16);
        hostField = UiFactory.roundedField(controller.getConfig().getHost(), 14);
        portField = UiFactory.roundedField(String.valueOf(controller.getConfig().getRmiPort()), 5);

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));

        LogoMark logo = new LogoMark(64);
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);
        column.add(logo);
        column.add(Box.createVerticalStrut(14));
        column.add(centered(UiFactory.label("X O", Theme.TITLE, Theme.TEXT)));
        column.add(Box.createVerticalStrut(4));
        column.add(centered(UiFactory.label("Distributed Tic-Tac-Toe  ·  Java RMI + TCP", Theme.BODY, Theme.TEXT_MUTED)));
        column.add(Box.createVerticalStrut(28));
        column.add(buildCard());

        add(column, new GridBagConstraints());

        connectButton.addActionListener(e -> doConnect());
        usernameField.addActionListener(e -> doConnect());
        createButton.addActionListener(e -> controller.quickCreate());
        joinButton.addActionListener(e -> controller.openLobby());
        setDisconnected();
    }

    private JComponent buildCard() {
        RoundedPanel card = new RoundedPanel(new GridBagLayout(), 22);
        card.setBorder(UiFactory.padding(26, 28));
        card.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.setMaximumSize(new Dimension(440, 520));

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 6, 0);

        c.gridy = 0;
        card.add(UiFactory.caption("Username"), c);
        c.gridy = 1;
        c.insets = new Insets(0, 0, 16, 0);
        card.add(usernameField, c);

        c.gridy = 2;
        c.gridwidth = 1;
        c.insets = new Insets(0, 0, 6, 10);
        card.add(UiFactory.caption("Server address"), c);
        c.gridx = 1;
        c.weightx = 0;
        c.insets = new Insets(0, 0, 6, 0);
        card.add(UiFactory.caption("RMI port"), c);

        c.gridy = 3;
        c.gridx = 0;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 18, 10);
        card.add(hostField, c);
        c.gridx = 1;
        c.weightx = 0;
        c.insets = new Insets(0, 0, 18, 0);
        portField.setPreferredSize(new Dimension(90, hostField.getPreferredSize().height));
        card.add(portField, c);

        c.gridx = 0;
        c.gridwidth = 2;
        c.weightx = 1;
        c.gridy = 4;
        c.insets = new Insets(0, 0, 12, 0);
        card.add(connectButton, c);

        c.gridy = 5;
        JPanel statusRow = new JPanel(new BorderLayout());
        statusRow.setOpaque(false);
        statusRow.add(status, BorderLayout.WEST);
        card.add(statusRow, c);

        c.gridy = 6;
        c.insets = new Insets(4, 0, 16, 0);
        JSeparator sep = new JSeparator();
        sep.setForeground(Theme.BORDER);
        sep.setBackground(Theme.SURFACE);
        card.add(sep, c);

        c.gridy = 7;
        c.insets = new Insets(0, 0, 10, 0);
        JPanel actions = new JPanel(new GridLayout(1, 2, 10, 0));
        actions.setOpaque(false);
        actions.add(createButton);
        actions.add(joinButton);
        card.add(actions, c);

        c.gridy = 8;
        c.insets = new Insets(0, 0, 0, 0);
        card.add(message, c);
        return card;
    }

    private static JComponent centered(JComponent comp) {
        comp.setAlignmentX(Component.CENTER_ALIGNMENT);
        return comp;
    }

    private void doConnect() {
        message.setText(" ");
        controller.connect(usernameField.getText(), hostField.getText(), portField.getText());
    }

    // ------------------------------------------------------------------ state updates (EDT)

    public void setConnecting(String host, int port) {
        status.setStatus(StatusIndicator.State.CONNECTING, "Connecting to " + host + ":" + port + " ...");
        connectButton.setEnabled(false);
        createButton.setEnabled(false);
        joinButton.setEnabled(false);
    }

    /** @param server "host:port", or {@code null} to keep the current text */
    public void setConnected(String player, String server) {
        String text = server == null ? status.getText() : "Connected as " + player + " to " + server;
        if (status.getState() != StatusIndicator.State.ONLINE || server != null) {
            status.setStatus(StatusIndicator.State.ONLINE, text);
        }
        connectButton.setText("Reconnect");
        connectButton.setEnabled(true);
        createButton.setEnabled(true);
        joinButton.setEnabled(true);
        message.setText(" ");
    }

    public void setConnectionFailed(String error) {
        status.setStatus(StatusIndicator.State.ERROR, "Not connected");
        connectButton.setText("Connect");
        connectButton.setEnabled(true);
        createButton.setEnabled(false);
        joinButton.setEnabled(false);
        showError(error);
    }

    public void setDisconnected() {
        status.setStatus(StatusIndicator.State.OFFLINE, "Not connected");
        connectButton.setText("Connect");
        connectButton.setEnabled(true);
        createButton.setEnabled(false);
        joinButton.setEnabled(false);
    }

    public void showError(String text) {
        message.setForeground(Theme.DANGER);
        message.setText("<html><div style='width:330px'>" + escape(text) + "</div></html>");
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // used by the automated GUI test
    public JTextField usernameField() {
        return usernameField;
    }

    public JTextField hostField() {
        return hostField;
    }

    public JTextField portField() {
        return portField;
    }

    public RoundedButton connectButton() {
        return connectButton;
    }

    public RoundedButton createButton() {
        return createButton;
    }

    public RoundedButton joinButton() {
        return joinButton;
    }

    public StatusIndicator status() {
        return status;
    }
}
