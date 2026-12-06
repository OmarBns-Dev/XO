package xo.ui;

import xo.client.ClientController;
import xo.model.RoomInfo;
import xo.model.RoomStatus;
import xo.model.Symbol;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * Screen 2 - lobby: list of rooms (obtained through RMI), create / join, online players
 * and the "waiting for an opponent" state.
 */
public class LobbyPanel extends JPanel {

    private final ClientController controller;
    private final DefaultListModel<RoomInfo> roomModel = new DefaultListModel<>();
    private final JList<RoomInfo> roomList = new JList<>(roomModel);
    private final DefaultListModel<String> playerModel = new DefaultListModel<>();
    private final JTextField roomNameField = UiFactory.roundedField("", 14);
    private final RoundedButton createButton = new RoundedButton("Create room");
    private final RoundedButton joinButton = new RoundedButton("Join selected room");
    private final RoundedButton refreshButton = new RoundedButton("Refresh", RoundedButton.Style.SECONDARY);
    private final RoundedButton backButton = new RoundedButton("Disconnect", RoundedButton.Style.SECONDARY);
    private final RoundedButton cancelButton = new RoundedButton("Cancel", RoundedButton.Style.DANGER);
    private final StatusIndicator serverStatus = new StatusIndicator();
    private final JLabel playerLabel = UiFactory.label("", Theme.BODY_BOLD, Theme.TEXT);
    private final JLabel serverLabel = UiFactory.label("", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel message = UiFactory.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel emptyLabel = UiFactory.label("No room yet. Create one and invite a friend!", Theme.BODY, Theme.TEXT_MUTED);
    private final JLabel roomCount = UiFactory.label("", Theme.SMALL, Theme.TEXT_MUTED);

    private final CardLayout sideCards = new CardLayout();
    private final JPanel side = new JPanel(sideCards);
    private final JPanel roomArea = new JPanel(new CardLayout());
    private final JLabel waitingTitle = UiFactory.label("Waiting for an opponent", Theme.HEADING, Theme.TEXT);
    private final JLabel waitingRoom = UiFactory.label("", Theme.BODY, Theme.TEXT_MUTED);
    private final JLabel waitingSymbol = UiFactory.label("", Theme.BODY_BOLD, Theme.X_COLOR);
    private final PulseDots pulse = new PulseDots();

    public LobbyPanel(ClientController controller) {
        super(new BorderLayout(0, 18));
        this.controller = controller;
        setBackground(Theme.BACKGROUND);
        setBorder(UiFactory.padding(24, 28));

        add(buildHeader(), BorderLayout.NORTH);

        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.gridx = 0;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 0, 18);
        body.add(buildRoomsCard(), c);
        c.gridx = 1;
        c.weightx = 0;
        c.insets = new Insets(0, 0, 0, 0);
        body.add(buildSide(), c);
        add(body, BorderLayout.CENTER);

        add(message, BorderLayout.SOUTH);

        createButton.addActionListener(e -> controller.createRoom(roomNameField.getText()));
        roomNameField.addActionListener(e -> controller.createRoom(roomNameField.getText()));
        joinButton.addActionListener(e -> controller.joinRoom(roomList.getSelectedValue()));
        refreshButton.addActionListener(e -> controller.refreshLobby());
        backButton.addActionListener(e -> controller.disconnectLobby());
        cancelButton.addActionListener(e -> controller.cancelWaiting());
        roomList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    controller.joinRoom(roomList.getSelectedValue());
                }
            }
        });
        roomList.addListSelectionListener(e -> updateJoinButton());
        setRooms(List.of());
    }

    private JComponent buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        left.setOpaque(false);
        left.add(new LogoMark(26));
        left.add(Box.createHorizontalStrut(12));
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(UiFactory.label("Lobby", Theme.HEADING, Theme.TEXT));
        titles.add(UiFactory.label("Rooms are managed by the server through Java RMI", Theme.SMALL, Theme.TEXT_MUTED));
        left.add(titles);
        header.add(left, BorderLayout.WEST);

        RoundedPanel me = new RoundedPanel(new BorderLayout(12, 0), 16);
        me.setBorder(UiFactory.padding(8, 14));
        JPanel who = new JPanel();
        who.setOpaque(false);
        who.setLayout(new BoxLayout(who, BoxLayout.Y_AXIS));
        who.add(playerLabel);
        who.add(serverLabel);
        me.add(who, BorderLayout.CENTER);
        JPanel right = new JPanel(new BorderLayout(10, 0));
        right.setOpaque(false);
        right.add(serverStatus, BorderLayout.CENTER);
        right.add(backButton, BorderLayout.EAST);
        me.add(right, BorderLayout.EAST);
        header.add(me, BorderLayout.EAST);
        return header;
    }

    private JComponent buildRoomsCard() {
        RoundedPanel card = new RoundedPanel(new BorderLayout(0, 14), 20);
        card.setBorder(UiFactory.padding(18, 18));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UiFactory.label("Available rooms", Theme.BODY_BOLD, Theme.TEXT), BorderLayout.WEST);
        top.add(roomCount, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        roomList.setOpaque(false);
        roomList.setBackground(Theme.SURFACE);
        roomList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roomList.setCellRenderer(new RoomRenderer());
        roomList.setFixedCellHeight(66);
        JScrollPane scroll = new JScrollPane(roomList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getViewport().setBackground(Theme.SURFACE);

        JPanel empty = new JPanel(new GridBagLayout());
        empty.setOpaque(false);
        empty.add(emptyLabel);
        roomArea.setOpaque(false);
        roomArea.add(scroll, "list");
        roomArea.add(empty, "empty");
        card.add(roomArea, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(refreshButton);
        buttons.add(joinButton);
        card.add(buttons, BorderLayout.SOUTH);
        card.setPreferredSize(new Dimension(460, 380));
        return card;
    }

    private JComponent buildSide() {
        side.setOpaque(false);
        side.setPreferredSize(new Dimension(290, 380));

        // normal state: create room + online players
        JPanel normal = new JPanel(new BorderLayout(0, 18));
        normal.setOpaque(false);

        RoundedPanel create = new RoundedPanel(new GridBagLayout(), 20);
        create.setBorder(UiFactory.padding(18, 18));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.gridy = 0;
        c.insets = new Insets(0, 0, 12, 0);
        create.add(UiFactory.label("Create a room", Theme.BODY_BOLD, Theme.TEXT), c);
        c.gridy = 1;
        c.insets = new Insets(0, 0, 6, 0);
        create.add(UiFactory.caption("Room name (optional)"), c);
        c.gridy = 2;
        c.insets = new Insets(0, 0, 12, 0);
        create.add(roomNameField, c);
        c.gridy = 3;
        c.insets = new Insets(0, 0, 0, 0);
        create.add(createButton, c);
        normal.add(create, BorderLayout.NORTH);

        RoundedPanel players = new RoundedPanel(new BorderLayout(0, 10), 20);
        players.setBorder(UiFactory.padding(18, 18));
        players.add(UiFactory.label("Players online", Theme.BODY_BOLD, Theme.TEXT), BorderLayout.NORTH);
        JList<String> playerList = new JList<>(playerModel);
        playerList.setOpaque(false);
        playerList.setBackground(Theme.SURFACE);
        playerList.setForeground(Theme.TEXT_MUTED);
        playerList.setFont(Theme.BODY);
        playerList.setFocusable(false);
        playerList.setCellRenderer((list, value, index, selected, focus) -> {
            JLabel l = UiFactory.label("●  " + value, Theme.BODY, Theme.TEXT_MUTED);
            l.setBorder(UiFactory.padding(3, 0));
            if (value.equalsIgnoreCase(controller.getUsername())) {
                l.setText("●  " + value + "  (you)");
                l.setForeground(Theme.TEXT);
            }
            return l;
        });
        JScrollPane ps = new JScrollPane(playerList);
        ps.setBorder(BorderFactory.createEmptyBorder());
        ps.setOpaque(false);
        ps.getViewport().setOpaque(false);
        players.add(ps, BorderLayout.CENTER);
        normal.add(players, BorderLayout.CENTER);

        // waiting state
        RoundedPanel waiting = new RoundedPanel(new GridBagLayout(), 20);
        waiting.setColors(Theme.SURFACE, Theme.alpha(Theme.ACCENT, 160));
        waiting.setBorder(UiFactory.padding(22, 20));
        JPanel w = new JPanel();
        w.setOpaque(false);
        w.setLayout(new BoxLayout(w, BoxLayout.Y_AXIS));
        for (JComponent comp : new JComponent[]{pulse, waitingTitle, waitingRoom, waitingSymbol}) {
            comp.setAlignmentX(Component.CENTER_ALIGNMENT);
        }
        w.add(pulse);
        w.add(Box.createVerticalStrut(16));
        w.add(waitingTitle);
        w.add(Box.createVerticalStrut(8));
        w.add(waitingRoom);
        w.add(Box.createVerticalStrut(6));
        w.add(waitingSymbol);
        w.add(Box.createVerticalStrut(22));
        cancelButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        w.add(cancelButton);
        waiting.add(w);

        side.add(normal, "normal");
        side.add(waiting, "waiting");
        return side;
    }

    // ------------------------------------------------------------------ state updates (EDT)

    public void setPlayer(String name, String server) {
        playerLabel.setText(name);
        serverLabel.setText("Server " + server);
    }

    public void setServerStatus(StatusIndicator.State state, String text) {
        serverStatus.setStatus(state, text);
    }

    public void setRooms(List<RoomInfo> rooms) {
        String selectedId = roomList.getSelectedValue() == null ? null : roomList.getSelectedValue().getId();
        roomModel.clear();
        int available = 0;
        for (RoomInfo r : rooms) {
            roomModel.addElement(r);
            if (r.isAvailable()) {
                available++;
            }
        }
        if (selectedId != null) {
            for (int i = 0; i < roomModel.size(); i++) {
                if (roomModel.get(i).getId().equals(selectedId)) {
                    roomList.setSelectedIndex(i);
                }
            }
        }
        roomCount.setText(rooms.size() + " room(s) · " + available + " open");
        ((CardLayout) roomArea.getLayout()).show(roomArea, rooms.isEmpty() ? "empty" : "list");
        updateJoinButton();
    }

    public void setOnlinePlayers(List<String> players) {
        playerModel.clear();
        players.forEach(playerModel::addElement);
    }

    /**
     * Shows the waiting card.
     *
     * @param joining true while the second player is still connecting
     */
    public void showWaiting(String roomName, Symbol symbol, boolean joining) {
        waitingTitle.setText(joining ? "Joining the room" : "Waiting for an opponent");
        waitingRoom.setText("Room \"" + roomName + "\"");
        waitingSymbol.setText("You play " + symbol);
        waitingSymbol.setForeground(Theme.colorOf(symbol));
        sideCards.show(side, "waiting");
        pulse.start();
        createButton.setEnabled(false);
        joinButton.setEnabled(false);
    }

    public void hideWaiting() {
        sideCards.show(side, "normal");
        pulse.stop();
        createButton.setEnabled(true);
        updateJoinButton();
    }

    public boolean isWaiting() {
        return pulse.isRunning();
    }

    public void setBusy(boolean busy) {
        createButton.setEnabled(!busy && !isWaiting());
        joinButton.setEnabled(!busy && !isWaiting() && roomList.getSelectedValue() != null);
    }

    public void showMessage(String text, boolean error) {
        message.setForeground(error ? Theme.DANGER : Theme.TEXT_MUTED);
        message.setText(text);
    }

    public void clearMessage() {
        message.setText(" ");
    }

    private void updateJoinButton() {
        RoomInfo r = roomList.getSelectedValue();
        joinButton.setEnabled(r != null && r.isAvailable() && !isWaiting());
    }

    // used by the automated GUI test
    public JList<RoomInfo> roomList() {
        return roomList;
    }

    public RoundedButton joinButton() {
        return joinButton;
    }

    public JTextField roomNameField() {
        return roomNameField;
    }

    public RoundedButton createButton() {
        return createButton;
    }

    // ------------------------------------------------------------------ renderers

    /** Draws one room as a rounded row: name, host, players 1/2, status pill. */
    private static final class RoomRenderer extends JComponent implements ListCellRenderer<RoomInfo> {
        private RoomInfo room;
        private boolean selected;

        @Override
        public Component getListCellRendererComponent(JList<? extends RoomInfo> list, RoomInfo value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            this.room = value;
            this.selected = isSelected;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            int w = getWidth();
            int h = getHeight() - 8;
            g2.setColor(selected ? Theme.alpha(Theme.ACCENT, 45) : Theme.SURFACE_HIGH);
            g2.fillRoundRect(0, 0, w - 1, h, 14, 14);
            g2.setColor(selected ? Theme.ACCENT : Theme.BORDER);
            g2.drawRoundRect(0, 0, w - 1, h, 14, 14);

            g2.setFont(Theme.BODY_BOLD);
            g2.setColor(Theme.TEXT);
            g2.drawString(room.getName(), 16, 24);
            g2.setFont(Theme.SMALL);
            g2.setColor(Theme.TEXT_MUTED);
            String players = room.getHostName() + " (X)"
                    + (room.getGuestName() == null ? "  ·  free seat (O)" : "  vs  " + room.getGuestName() + " (O)");
            g2.drawString(players + "  ·  " + room.getId(), 16, 44);

            // status pill
            boolean open = room.isAvailable();
            String pill = open ? "OPEN  " + room.getPlayerCount() + "/2" : room.getStatus().label().toUpperCase() + "  2/2";
            g2.setFont(Theme.LABEL);
            int pw = g2.getFontMetrics().stringWidth(pill) + 20;
            int px = w - pw - 14;
            int py = h / 2 - 12;
            java.awt.Color color = open ? Theme.SUCCESS
                    : room.getStatus() == RoomStatus.IN_GAME ? Theme.O_COLOR : Theme.WARNING;
            g2.setColor(Theme.alpha(color, 40));
            g2.fillRoundRect(px, py, pw, 24, 24, 24);
            g2.setColor(color);
            g2.drawString(pill, px + 10, py + 16);
            g2.dispose();
        }
    }

    /** Three dots that pulse while waiting for an opponent. */
    private static final class PulseDots extends JComponent {
        private final Timer timer;
        private int phase;

        PulseDots() {
            setPreferredSize(new Dimension(80, 24));
            setMaximumSize(new Dimension(80, 24));
            timer = new Timer(350, e -> {
                phase = (phase + 1) % 3;
                repaint();
            });
        }

        void start() {
            timer.start();
        }

        void stop() {
            timer.stop();
        }

        boolean isRunning() {
            return timer.isRunning();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            int d = 12;
            int x0 = (getWidth() - (3 * d + 2 * 10)) / 2;
            for (int i = 0; i < 3; i++) {
                g2.setColor(i == phase ? Theme.ACCENT : Theme.alpha(Theme.ACCENT, 70));
                g2.fillOval(x0 + i * (d + 10), (getHeight() - d) / 2, d, d);
            }
            g2.dispose();
        }
    }
}
