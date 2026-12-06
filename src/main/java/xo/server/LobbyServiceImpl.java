package xo.server;

import xo.model.JoinTicket;
import xo.model.RoomInfo;
import xo.rmi.LobbyException;
import xo.rmi.LobbyService;

import java.rmi.RemoteException;
import java.rmi.server.RemoteServer;
import java.rmi.server.ServerNotActiveException;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;

/**
 * Server-side implementation of the RMI remote interface {@link LobbyService}.
 * <p>
 * Extending {@link UnicastRemoteObject} exports the object: RMI opens a port and
 * creates the stub that clients receive from the Registry. Each remote call runs on
 * an RMI thread; the work is delegated to the thread-safe {@link RoomManager}.
 */
public class LobbyServiceImpl extends UnicastRemoteObject implements LobbyService {

    private static final long serialVersionUID = 1L;

    private final transient RoomManager rooms;

    /**
     * @param rooms shared room registry
     * @param port  port used to export the object (same as the registry port is allowed)
     */
    public LobbyServiceImpl(RoomManager rooms, int port) throws RemoteException {
        super(port);
        this.rooms = rooms;
    }

    @Override
    public String connect(String playerName) throws LobbyException {
        ServerLog.info("RMI", "connect(" + playerName + ") from " + caller());
        return rooms.connectPlayer(playerName);
    }

    @Override
    public void heartbeat(String playerName) {
        rooms.heartbeat(playerName);
    }

    @Override
    public void disconnect(String playerName) {
        ServerLog.info("RMI", "disconnect(" + playerName + ")");
        rooms.disconnectPlayer(playerName);
    }

    @Override
    public List<RoomInfo> listRooms() {
        return rooms.listRooms();
    }

    @Override
    public List<String> getOnlinePlayers() {
        return rooms.onlinePlayers();
    }

    @Override
    public JoinTicket createRoom(String roomName, String playerName) throws LobbyException {
        ServerLog.info("RMI", "createRoom(" + roomName + ", " + playerName + ")");
        return rooms.createRoom(roomName, playerName);
    }

    @Override
    public JoinTicket joinRoom(String roomId, String playerName) throws LobbyException {
        ServerLog.info("RMI", "joinRoom(" + roomId + ", " + playerName + ")");
        return rooms.joinRoom(roomId, playerName);
    }

    @Override
    public boolean isRoomAvailable(String roomId) {
        return rooms.isRoomAvailable(roomId);
    }

    @Override
    public RoomInfo getRoomInfo(String roomId) {
        return rooms.getRoomInfo(roomId);
    }

    private static String caller() {
        try {
            return RemoteServer.getClientHost();
        } catch (ServerNotActiveException e) {
            return "local";
        }
    }
}
