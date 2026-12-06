package xo.server;

import xo.rmi.LobbyService;

import java.io.IOException;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.ExportException;
import java.rmi.server.UnicastRemoteObject;

/**
 * Entry point of the X O server.
 * <p>
 * Starts, in this order:
 * <ol>
 *   <li>the shared {@link RoomManager};</li>
 *   <li>the <b>RMI Registry</b> (created on the RMI port, or reused if one is already running);</li>
 *   <li>the remote object {@link LobbyServiceImpl}, bound as {@value LobbyService#BINDING_NAME};</li>
 *   <li>the <b>TCP game server</b> ({@link GameServer}).</li>
 * </ol>
 * Usage: {@code java -cp xo.jar xo.server.XOServer [--host IP] [--rmi-port 1099] [--tcp-port 5555]}
 */
public class XOServer {

    private final ServerConfig config;
    private RoomManager rooms;
    private Registry registry;
    private boolean ownRegistry;
    private LobbyServiceImpl lobby;
    private GameServer gameServer;

    public XOServer(ServerConfig config) {
        this.config = config;
    }

    public void start() throws IOException {
        // Stubs created by RMI contain this host name: clients on other machines use it to call us.
        System.setProperty("java.rmi.server.hostname", config.getHost());

        rooms = new RoomManager(config.getTcpPort());

        // 1) RMI registry: create it, or connect to an existing one (e.g. started with "rmiregistry")
        int lobbyPort;
        try {
            registry = LocateRegistry.createRegistry(config.getRmiPort());
            ownRegistry = true;
            lobbyPort = config.getRmiPort();   // export the service on the same port: one port to open
            ServerLog.info("RMI", "RMI Registry created on port " + config.getRmiPort());
        } catch (ExportException e) {
            registry = LocateRegistry.getRegistry(config.getRmiPort());
            lobbyPort = 0;
            ServerLog.info("RMI", "Using the RMI Registry already running on port " + config.getRmiPort());
        }

        // 2) remote object + binding
        lobby = new LobbyServiceImpl(rooms, lobbyPort);
        registry.rebind(LobbyService.BINDING_NAME, lobby);
        ServerLog.info("RMI", "Service bound as \"" + LobbyService.BINDING_NAME + "\"");

        // 3) TCP game server
        gameServer = new GameServer(config.getTcpPort(), rooms);
        gameServer.start();
        ServerLog.info("TCP", "Game server listening on port " + gameServer.getPort());
    }

    public void stop() {
        if (gameServer != null) {
            gameServer.stop();
        }
        try {
            if (registry != null) {
                registry.unbind(LobbyService.BINDING_NAME);
            }
        } catch (RemoteException | NotBoundException ignored) {
            // already unbound
        }
        try {
            if (lobby != null) {
                UnicastRemoteObject.unexportObject(lobby, true);
            }
            if (registry != null && ownRegistry) {
                UnicastRemoteObject.unexportObject(registry, true);
            }
        } catch (RemoteException ignored) {
            // already unexported
        }
        if (rooms != null) {
            rooms.shutdown();
        }
        ServerLog.info("MAIN", "Server stopped");
    }

    public ServerConfig getConfig() {
        return config;
    }

    public static void main(String[] args) {
        ServerConfig config;
        try {
            config = ServerConfig.load(args);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
            return;
        }

        XOServer server = new XOServer(config);
        try {
            server.start();
        } catch (IOException e) {
            ServerLog.error("MAIN", "Cannot start the server: " + e.getMessage());
            ServerLog.error("MAIN", "Is another server already running on these ports?");
            System.exit(1);
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop, "xo-shutdown"));

        System.out.println();
        System.out.println("  ==============================================");
        System.out.println("   X O server is running");
        System.out.println("   Address for clients : " + config.getHost());
        System.out.println("   RMI (lobby)         : port " + config.getRmiPort());
        System.out.println("   TCP (gameplay)      : port " + config.getTcpPort());
        System.out.println("   IPv4 addresses of this computer:");
        for (String[] ip : ServerConfig.listIpv4Addresses()) {
            System.out.println("     " + ip[0] + "   (" + ip[1] + ")");
        }
        System.out.println("   If clients cannot connect, restart with --host <the right IP>.");
        System.out.println("   Press Ctrl+C to stop.");
        System.out.println("  ==============================================");
        System.out.println();
    }
}
