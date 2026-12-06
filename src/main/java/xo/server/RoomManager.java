package xo.server;

import xo.model.JoinTicket;
import xo.model.NameRules;
import xo.model.RoomInfo;
import xo.model.Symbol;
import xo.rmi.LobbyException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Central registry of rooms and online players.
 * <p>
 * Shared by the RMI lobby (RMI threads) and the TCP game server (one thread per client),
 * so it uses thread-safe collections. A background thread removes players that stopped
 * sending heartbeats and frees seats whose TCP connection never arrived.
 */
public class RoomManager {

    static final int MAX_ROOMS = 50;
    static final long PLAYER_TIMEOUT_MS = 15_000;

    private final Map<String, GameRoom> rooms = new ConcurrentHashMap<>();
    /** key = lower-case name, value = display name. */
    private final Map<String, String> playerNames = new ConcurrentHashMap<>();
    /** key = lower-case name, value = last heartbeat time. */
    private final Map<String, Long> lastSeen = new ConcurrentHashMap<>();
    private final AtomicInteger roomCounter = new AtomicInteger();
    private final int tcpPort;
    private final ScheduledExecutorService cleaner;

    public RoomManager(int tcpPort) {
        this.tcpPort = tcpPort;
        this.cleaner = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "xo-cleaner");
            t.setDaemon(true);
            return t;
        });
        cleaner.scheduleAtFixedRate(this::cleanUp, 5, 5, TimeUnit.SECONDS);
    }

    // ------------------------------------------------------------------ players

    public String connectPlayer(String playerName) throws LobbyException {
        String error = NameRules.checkPlayerName(playerName);
        if (error != null) {
            throw new LobbyException(error);
        }
        String name = playerName.trim();
        String key = name.toLowerCase();
        Long seen = lastSeen.get(key);
        if (seen != null && System.currentTimeMillis() - seen < PLAYER_TIMEOUT_MS) {
            throw new LobbyException("The name \"" + name + "\" is already used by an online player.");
        }
        playerNames.put(key, name);
        lastSeen.put(key, System.currentTimeMillis());
        ServerLog.info("LOBBY", name + " connected (" + playerNames.size() + " online)");
        return "Welcome " + name + "! " + rooms.size() + " room(s) open.";
    }

    public void heartbeat(String playerName) {
        if (playerName == null) {
            return;
        }
        String key = playerName.trim().toLowerCase();
        if (playerNames.containsKey(key)) {
            lastSeen.put(key, System.currentTimeMillis());
        }
    }

    public void disconnectPlayer(String playerName) {
        if (playerName == null) {
            return;
        }
        String key = playerName.trim().toLowerCase();
        if (playerNames.remove(key) != null) {
            lastSeen.remove(key);
            ServerLog.info("LOBBY", playerName + " disconnected from the lobby");
        }
    }

    public List<String> onlinePlayers() {
        List<String> list = new ArrayList<>(playerNames.values());
        list.sort(String.CASE_INSENSITIVE_ORDER);
        return list;
    }

    private void requireConnected(String playerName) throws LobbyException {
        if (playerName == null || !playerNames.containsKey(playerName.trim().toLowerCase())) {
            throw new LobbyException("You are not connected. Please connect again.");
        }
        heartbeat(playerName);
    }

    // ------------------------------------------------------------------ rooms

    public JoinTicket createRoom(String roomName, String playerName) throws LobbyException {
        requireConnected(playerName);
        String player = playerName.trim();
        if (findRoomOf(player) != null) {
            throw new LobbyException("You are already in a room.");
        }
        if (rooms.size() >= MAX_ROOMS) {
            throw new LobbyException("The server is full (" + MAX_ROOMS + " rooms).");
        }
        String id = String.format("R%03d", roomCounter.incrementAndGet());
        GameRoom room = new GameRoom(id, NameRules.cleanRoomName(roomName, player), player, this);
        rooms.put(id, room);
        ServerLog.info("LOBBY", player + " created room " + id + " \"" + room.getName() + "\"");
        return new JoinTicket(id, room.getName(), room.getHostToken(), Symbol.X, tcpPort);
    }

    public JoinTicket joinRoom(String roomId, String playerName) throws LobbyException {
        requireConnected(playerName);
        String player = playerName.trim();
        GameRoom room = roomId == null ? null : rooms.get(roomId);
        if (room == null) {
            throw new LobbyException("This room no longer exists.");
        }
        if (findRoomOf(player) != null) {
            throw new LobbyException("You are already in a room.");
        }
        String token = room.reserveGuestSeat(player);
        if (token == null) {
            throw new LobbyException("This room is full.");
        }
        ServerLog.info("LOBBY", player + " joined room " + roomId);
        return new JoinTicket(roomId, room.getName(), token, Symbol.O, tcpPort);
    }

    public boolean isRoomAvailable(String roomId) {
        GameRoom room = roomId == null ? null : rooms.get(roomId);
        return room != null && room.isAvailable();
    }

    public RoomInfo getRoomInfo(String roomId) {
        GameRoom room = roomId == null ? null : rooms.get(roomId);
        return room == null ? null : room.toInfo();
    }

    public List<RoomInfo> listRooms() {
        List<RoomInfo> list = new ArrayList<>();
        for (GameRoom room : rooms.values()) {
            list.add(room.toInfo());
        }
        list.sort(Comparator.comparing(RoomInfo::getId));
        return list;
    }

    /** Finds the room whose ticket matches the token presented on a TCP connection. */
    public GameRoom findRoomByToken(String token) {
        for (GameRoom room : rooms.values()) {
            if (room.symbolForToken(token) != null) {
                return room;
            }
        }
        return null;
    }

    void removeRoom(String roomId) {
        rooms.remove(roomId);
    }

    private GameRoom findRoomOf(String playerName) {
        for (GameRoom room : rooms.values()) {
            if (room.hasPlayer(playerName)) {
                return room;
            }
        }
        return null;
    }

    private void cleanUp() {
        try {
            long now = System.currentTimeMillis();
            lastSeen.forEach((key, time) -> {
                if (now - time > PLAYER_TIMEOUT_MS) {
                    lastSeen.remove(key);
                    String name = playerNames.remove(key);
                    ServerLog.info("LOBBY", name + " timed out (no heartbeat)");
                }
            });
            rooms.values().removeIf(room -> room.expireUnusedTickets(now));
        } catch (RuntimeException e) {
            ServerLog.error("CLEAN", "Clean-up failed: " + e);
        }
    }

    public void shutdown() {
        cleaner.shutdownNow();
    }
}
