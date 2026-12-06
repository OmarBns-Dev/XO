package xo.network;

import java.util.Arrays;

/**
 * Text protocol used on the TCP game socket.
 * <p>
 * Each message is one line of UTF-8 text. Fields are separated by {@code |}.
 * <pre>
 * Client -> Server                 Server -> Client
 * HELLO|token                      WELCOME|symbol|roomId|roomName
 * MOVE|cell                        WAITING
 * RESTART                          START|xName|oName|firstSymbol
 * LEAVE                            STATE|board|turn          (board = "XO-X-O--X")
 * PING                             RESULT|WIN|symbol|a,b,c   or   RESULT|DRAW
 *                                  ERROR|message
 *                                  REMATCH_VOTE|playerName
 *                                  OPPONENT_LEFT|playerName
 *                                  PONG
 *                                  BYE|reason
 * </pre>
 * A line protocol is easy to read in logs and to explain, and it is enough
 * for a turn-based game.
 */
public final class Protocol {

    public static final String SEPARATOR = "|";

    // client -> server
    public static final String HELLO = "HELLO";
    public static final String MOVE = "MOVE";
    public static final String RESTART = "RESTART";
    public static final String LEAVE = "LEAVE";
    public static final String PING = "PING";

    // server -> client
    public static final String WELCOME = "WELCOME";
    public static final String WAITING = "WAITING";
    public static final String START = "START";
    public static final String STATE = "STATE";
    public static final String RESULT = "RESULT";
    public static final String ERROR = "ERROR";
    public static final String REMATCH_VOTE = "REMATCH_VOTE";
    public static final String OPPONENT_LEFT = "OPPONENT_LEFT";
    public static final String PONG = "PONG";
    public static final String BYE = "BYE";

    public static final String WIN = "WIN";
    public static final String DRAW = "DRAW";

    /** Client sends PING at this interval so both sides can detect dead connections. */
    public static final int PING_INTERVAL_MS = 5_000;
    /** A connection silent for longer than this is considered lost. */
    public static final int READ_TIMEOUT_MS = 20_000;

    private Protocol() {
    }

    /** Builds a line from a command and its arguments ({@code |} inside arguments is replaced). */
    public static String format(String command, Object... args) {
        StringBuilder sb = new StringBuilder(command);
        for (Object arg : args) {
            sb.append(SEPARATOR).append(String.valueOf(arg).replace(SEPARATOR, "/").replace('\n', ' '));
        }
        return sb.toString();
    }

    /** Splits a received line into command + arguments. */
    public static Message parse(String line) {
        String[] parts = line.split("\\|", -1);
        return new Message(parts[0], Arrays.copyOfRange(parts, 1, parts.length));
    }

    /** A parsed protocol line. */
    public static final class Message {
        private final String command;
        private final String[] args;

        public Message(String command, String[] args) {
            this.command = command;
            this.args = args;
        }

        public String command() {
            return command;
        }

        public int argCount() {
            return args.length;
        }

        /** @return argument {@code i}, or an empty string if it is missing. */
        public String arg(int i) {
            return i < args.length ? args[i] : "";
        }

        @Override
        public String toString() {
            return command + (args.length == 0 ? "" : SEPARATOR + String.join(SEPARATOR, args));
        }
    }
}
