package xo.client;

import xo.ui.MainFrame;
import xo.ui.Theme;

import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.UIManager;

/**
 * Entry point of the X O client (one window = one player).
 * <p>
 * Usage: {@code java -cp xo.jar xo.client.XOClient [--host 192.168.1.10] [--rmi-port 1099] [--name Alice]}
 */
public final class XOClient {

    private XOClient() {
    }

    public static void main(String[] args) {
        // fail fast instead of freezing when the server address is wrong
        System.setProperty("sun.rmi.transport.proxy.connectTimeout", "5000");
        System.setProperty("sun.rmi.transport.tcp.responseTimeout", "10000");

        ClientConfig config = ClientConfig.load(args);
        SwingUtilities.invokeLater(() -> {
            applyDarkDefaults();
            ClientController controller = new ClientController(config);
            MainFrame frame = new MainFrame(controller);
            frame.setVisible(true);
        });
    }

    /** Dark colors for the few standard Swing components we keep (scroll bars, tooltips). */
    static void applyDarkDefaults() {
        UIManager.put("ScrollBar.thumb", Theme.BORDER);
        UIManager.put("ScrollBar.track", Theme.SURFACE);
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ToolTip.background", Theme.SURFACE_HIGH);
        UIManager.put("ToolTip.foreground", Theme.TEXT);
        UIManager.put("Separator.foreground", Theme.BORDER);
        UIManager.put("List.selectionBackground", Theme.SURFACE);
        ToolTipManager.sharedInstance().setInitialDelay(300);
    }
}
