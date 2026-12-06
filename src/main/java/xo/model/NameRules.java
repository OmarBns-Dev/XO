package xo.model;

/**
 * Validation rules for player and room names, shared by client and server.
 * The server always re-checks them: it never trusts the client.
 */
public final class NameRules {

    public static final int MAX_PLAYER_NAME = 16;
    public static final int MAX_ROOM_NAME = 24;

    private NameRules() {
    }

    /**
     * @return {@code null} if the name is valid, otherwise an error message
     */
    public static String checkPlayerName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "Please enter a username.";
        }
        String n = name.trim();
        if (n.length() < 2) {
            return "The username needs at least 2 characters.";
        }
        if (n.length() > MAX_PLAYER_NAME) {
            return "The username can have at most " + MAX_PLAYER_NAME + " characters.";
        }
        for (char c : n.toCharArray()) {
            if (!(Character.isLetterOrDigit(c) || c == ' ' || c == '_' || c == '-' || c == '.')) {
                return "Use only letters, digits, spaces, '_', '-' or '.'.";
            }
        }
        return null;
    }

    /** Trims a room name, removes forbidden characters and applies a default when empty. */
    public static String cleanRoomName(String roomName, String playerName) {
        String n = roomName == null ? "" : roomName.trim().replace("|", " ").replace('\n', ' ');
        if (n.isEmpty()) {
            n = playerName + "'s room";
        }
        if (n.length() > MAX_ROOM_NAME) {
            n = n.substring(0, MAX_ROOM_NAME).trim();
        }
        return n;
    }
}
