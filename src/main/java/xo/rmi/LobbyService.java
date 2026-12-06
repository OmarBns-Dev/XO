package xo.rmi;

import xo.model.JoinTicket;
import xo.model.RoomInfo;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/**
 * Remote interface of the lobby (Java RMI).
 * <p>
 * The server registers an implementation of this interface in the RMI Registry
 * under {@link #BINDING_NAME}. Clients look it up and call these methods as if
 * the object were local; RMI sends the call over the network.
 * <p>
 * RMI is used for everything that happens <b>before and around</b> a match:
 * players, rooms, availability. The match itself runs over TCP sockets.
 */
public interface LobbyService extends Remote {

    /** Name under which the service is bound in the RMI Registry. */
    String BINDING_NAME = "XOLobbyService";

    /**
     * Registers a player name on the server.
     *
     * @return a short welcome message
     * @throws LobbyException if the name is invalid or already used by an online player
     */
    String connect(String playerName) throws RemoteException, LobbyException;

    /** Tells the server the player is still online (called every few seconds). */
    void heartbeat(String playerName) throws RemoteException;

    /** Removes the player from the list of online players. */
    void disconnect(String playerName) throws RemoteException;

    /** @return every room currently open on the server. */
    List<RoomInfo> listRooms() throws RemoteException;

    /** @return names of the players currently online. */
    List<String> getOnlinePlayers() throws RemoteException;

    /**
     * Creates a room. The creator plays X.
     *
     * @param roomName   display name (a default is used when blank)
     * @param playerName creator
     * @return a ticket to present on the TCP game connection
     */
    JoinTicket createRoom(String roomName, String playerName) throws RemoteException, LobbyException;

    /**
     * Reserves the second seat of a room. The player who joins plays O.
     *
     * @throws LobbyException if the room does not exist or is not available
     */
    JoinTicket joinRoom(String roomId, String playerName) throws RemoteException, LobbyException;

    /** @return true if the room exists and waits for a second player. */
    boolean isRoomAvailable(String roomId) throws RemoteException;

    /** @return the room, or {@code null} if it does not exist. */
    RoomInfo getRoomInfo(String roomId) throws RemoteException;
}
