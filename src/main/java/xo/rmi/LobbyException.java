package xo.rmi;

/**
 * Business error of the lobby (room full, name taken, ...).
 * <p>
 * It is a checked exception declared on the remote methods, so RMI transmits it
 * to the client, which can show {@link #getMessage()} to the user.
 */
public class LobbyException extends Exception {

    private static final long serialVersionUID = 1L;

    public LobbyException(String message) {
        super(message);
    }
}
