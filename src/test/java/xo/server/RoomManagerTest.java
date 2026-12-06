package xo.server;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import xo.model.JoinTicket;
import xo.model.RoomStatus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Tests the clean-up of seats reserved through RMI whose TCP connection never arrives.
 */
public class RoomManagerTest {

    private RoomManager manager;

    @Before
    public void setUp() throws Exception {
        ServerLog.setQuiet(true);
        manager = new RoomManager(5555);
        manager.connectPlayer("Host");
        manager.connectPlayer("Guest");
    }

    @After
    public void tearDown() {
        manager.shutdown();
    }

    @Test
    public void guestSeatIsReleasedWhenGuestNeverConnects() throws Exception {
        JoinTicket host = manager.createRoom("r", "Host");
        JoinTicket guest = manager.joinRoom(host.getRoomId(), "Guest");
        GameRoom room = manager.findRoomByToken(host.getToken());
        assertFalse(room.isAvailable());

        // pretend the host is connected, then let the guest ticket expire
        room.attach(new ClientHandler(new java.net.Socket(), manager), xo.model.Symbol.X);
        long later = System.currentTimeMillis() + GameRoom.TICKET_TIMEOUT_MS + 1000;
        assertFalse(room.expireUnusedTickets(later));
        assertTrue(room.isAvailable());
        assertEquals(RoomStatus.WAITING, room.toInfo().getStatus());
        assertNull(room.symbolForToken(guest.getToken()));
    }

    @Test
    public void roomIsRemovedWhenCreatorNeverConnects() throws Exception {
        JoinTicket host = manager.createRoom("r", "Host");
        GameRoom room = manager.findRoomByToken(host.getToken());
        long later = System.currentTimeMillis() + GameRoom.TICKET_TIMEOUT_MS + 1000;
        assertTrue(room.expireUnusedTickets(later));
    }
}
