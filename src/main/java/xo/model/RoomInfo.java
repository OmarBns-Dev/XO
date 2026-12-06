package xo.model;

import java.io.Serializable;

/**
 * Read-only snapshot of a room, sent to clients through RMI.
 * <p>
 * It is {@link Serializable} because RMI transfers it by value.
 */
public final class RoomInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String id;
    private final String name;
    private final String hostName;
    private final String guestName;
    private final RoomStatus status;

    public RoomInfo(String id, String name, String hostName, String guestName, RoomStatus status) {
        this.id = id;
        this.name = name;
        this.hostName = hostName;
        this.guestName = guestName;
        this.status = status;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    /** Player who created the room (plays X). */
    public String getHostName() {
        return hostName;
    }

    /** Second player (plays O), or {@code null} if the seat is free. */
    public String getGuestName() {
        return guestName;
    }

    public RoomStatus getStatus() {
        return status;
    }

    /** Number of players currently in the room (1 or 2). */
    public int getPlayerCount() {
        return guestName == null ? 1 : 2;
    }

    /** A room can be joined only while it waits for a second player. */
    public boolean isAvailable() {
        return status == RoomStatus.WAITING && guestName == null;
    }

    @Override
    public String toString() {
        return name + " [" + id + "] " + getPlayerCount() + "/2 " + status;
    }
}
