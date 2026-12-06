package xo.client;

import xo.model.JoinTicket;
import xo.model.RoomInfo;
import xo.rmi.LobbyException;
import xo.rmi.LobbyService;

import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.List;

/**
 * Client-side access to the RMI lobby.
 * <p>
 * {@link #connect} asks the RMI Registry of the server for the stub of
 * {@link LobbyService}; every other method is a remote call through that stub.
 * These calls block, so the UI runs them on a background thread.
 */
public class LobbyClient {

    private final LobbyService service;
    private final String host;
    private final String playerName;

    private LobbyClient(LobbyService service, String host, String playerName) {
        this.service = service;
        this.host = host;
        this.playerName = playerName;
    }

    /**
     * Looks up the lobby service and registers the player.
     *
     * @return a connected client
     */
    public static LobbyClient connect(String host, int rmiPort, String playerName)
            throws RemoteException, NotBoundException, LobbyException {
        Registry registry = LocateRegistry.getRegistry(host, rmiPort);
        LobbyService service = (LobbyService) registry.lookup(LobbyService.BINDING_NAME);
        service.connect(playerName);
        return new LobbyClient(service, host, playerName.trim());
    }

    public String getHost() {
        return host;
    }

    public String getPlayerName() {
        return playerName;
    }

    public List<RoomInfo> listRooms() throws RemoteException {
        return service.listRooms();
    }

    public List<String> onlinePlayers() throws RemoteException {
        return service.getOnlinePlayers();
    }

    public JoinTicket createRoom(String roomName) throws RemoteException, LobbyException {
        return service.createRoom(roomName, playerName);
    }

    public JoinTicket joinRoom(String roomId) throws RemoteException, LobbyException {
        if (!service.isRoomAvailable(roomId)) {
            throw new LobbyException("This room is no longer available.");
        }
        return service.joinRoom(roomId, playerName);
    }

    public void heartbeat() throws RemoteException {
        service.heartbeat(playerName);
    }

    public void disconnect() {
        try {
            service.disconnect(playerName);
        } catch (RemoteException ignored) {
            // the server will drop us after the heartbeat timeout
        }
    }
}
