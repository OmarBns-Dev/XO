package xo.model;

/**
 * The two symbols a player can use on the board.
 */
public enum Symbol {
    X, O;

    /** @return the symbol of the other player. */
    public Symbol opponent() {
        return this == X ? O : X;
    }

    /** Character used on the wire and in the board string ("X" or "O"). */
    public char toChar() {
        return this == X ? 'X' : 'O';
    }

    /**
     * Parses a symbol from text.
     *
     * @throws IllegalArgumentException if the text is not "X" or "O"
     */
    public static Symbol parse(String text) {
        if ("X".equalsIgnoreCase(text)) {
            return X;
        }
        if ("O".equalsIgnoreCase(text)) {
            return O;
        }
        throw new IllegalArgumentException("Unknown symbol: " + text);
    }
}
