package xo.server;

import xo.model.Symbol;
import xo.network.GameListener;

/**
 * Helpers shared by the tests.
 */
public final class NetworkIntegrationTestSupport {

    private NetworkIntegrationTestSupport() {
    }

    /** Listener that ignores every event (for extra players that only fill the lobby). */
    public static final class SilentListener implements GameListener {
        @Override
        public void onWelcome(Symbol mySymbol, String roomId, String roomName) {
        }

        @Override
        public void onWaiting() {
        }

        @Override
        public void onStart(String xName, String oName, Symbol firstPlayer) {
        }

        @Override
        public void onState(String board, Symbol turn) {
        }

        @Override
        public void onResult(Symbol winner, int[] winningLine) {
        }

        @Override
        public void onServerError(String message) {
        }

        @Override
        public void onRematchVote(String playerName) {
        }

        @Override
        public void onOpponentLeft(String playerName) {
        }

        @Override
        public void onDisconnected(String reason, boolean expected) {
        }
    }
}
