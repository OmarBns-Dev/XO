package xo.server;

import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.Properties;

/**
 * Server settings. Values are read, by increasing priority, from:
 * <ol>
 *   <li>defaults (RMI 1099, TCP 5555);</li>
 *   <li>{@code config/server.properties} (if it exists);</li>
 *   <li>command line: {@code --host 192.168.1.10 --rmi-port 1099 --tcp-port 5555}.</li>
 * </ol>
 * {@code host} is the address that clients on the network use to reach this machine.
 * It is given to RMI ({@code java.rmi.server.hostname}) so remote stubs point to the right IP.
 */
public class ServerConfig {

    public static final int DEFAULT_RMI_PORT = 1099;
    public static final int DEFAULT_TCP_PORT = 5555;

    private String host;
    private int rmiPort = DEFAULT_RMI_PORT;
    private int tcpPort = DEFAULT_TCP_PORT;

    public static ServerConfig load(String[] args) {
        ServerConfig config = new ServerConfig();
        Path file = Paths.get("config", "server.properties");
        if (Files.exists(file)) {
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(file)) {
                p.load(in);
                config.applyProperties(p);
            } catch (IOException | NumberFormatException e) {
                ServerLog.error("CONF", "Cannot read " + file + ": " + e.getMessage());
            }
        }
        config.applyArgs(args);
        if (config.host == null || config.host.isBlank()) {
            config.host = detectLanAddress();
        }
        return config;
    }

    void applyProperties(Properties p) {
        String h = p.getProperty("server.host", "").trim();
        if (!h.isEmpty() && !h.equalsIgnoreCase("auto")) {
            host = h;
        }
        rmiPort = Integer.parseInt(p.getProperty("rmi.port", String.valueOf(rmiPort)).trim());
        tcpPort = Integer.parseInt(p.getProperty("tcp.port", String.valueOf(tcpPort)).trim());
    }

    void applyArgs(String[] args) {
        for (int i = 0; i + 1 < args.length; i += 2) {
            String key = args[i];
            String value = args[i + 1];
            switch (key) {
                case "--host":
                    host = value;
                    break;
                case "--rmi-port":
                    rmiPort = Integer.parseInt(value);
                    break;
                case "--tcp-port":
                    tcpPort = Integer.parseInt(value);
                    break;
                default:
                    throw new IllegalArgumentException("Unknown option " + key
                            + " (use --host, --rmi-port, --tcp-port)");
            }
        }
    }

    /**
     * Finds the IPv4 address of this machine on the local network.
     * Real network cards with a private address (192.168.x.x, 10.x.x.x, 172.16-31.x.x) are
     * preferred; adapters of VirtualBox, VMware, Hyper-V, WSL or Docker are used only as a
     * last resort. Falls back to 127.0.0.1.
     */
    static String detectLanAddress() {
        String bestVirtual = null;
        String bestOther = null;
        for (String[] candidate : listIpv4Addresses()) {
            String ip = candidate[0];
            boolean virtual = isVirtualAdapter(candidate[1]);
            boolean privateLan = candidate[2].equals("lan");
            if (privateLan && !virtual) {
                return ip;
            }
            if (virtual && bestVirtual == null) {
                bestVirtual = ip;
            } else if (!virtual && bestOther == null) {
                bestOther = ip;
            }
        }
        if (bestOther != null) {
            return bestOther;
        }
        return bestVirtual != null ? bestVirtual : "127.0.0.1";
    }

    /** @return every IPv4 address that is up and not loopback: {ip, adapter name, "lan"|"other"} */
    public static java.util.List<String[]> listIpv4Addresses() {
        java.util.List<String[]> result = new java.util.ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) {
                    continue;
                }
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address) {
                        result.add(new String[]{addr.getHostAddress(),
                                ni.getDisplayName() == null ? ni.getName() : ni.getDisplayName(),
                                addr.isSiteLocalAddress() ? "lan" : "other"});
                    }
                }
            }
        } catch (SocketException e) {
            ServerLog.error("CONF", "Cannot list network interfaces: " + e.getMessage());
        }
        return result;
    }

    private static boolean isVirtualAdapter(String name) {
        String n = name.toLowerCase();
        for (String word : new String[]{"virtual", "vmware", "vbox", "hyper-v", "vethernet", "wsl",
                "docker", "loopback", "tap", "tun", "veth", "br-"}) {
            if (n.contains(word)) {
                return true;
            }
        }
        return false;
    }

    public String getHost() {
        return host;
    }

    public int getRmiPort() {
        return rmiPort;
    }

    public int getTcpPort() {
        return tcpPort;
    }

    /** Used by tests to create a config without files or arguments. */
    public static ServerConfig of(String host, int rmiPort, int tcpPort) {
        ServerConfig c = new ServerConfig();
        c.host = host;
        c.rmiPort = rmiPort;
        c.tcpPort = tcpPort;
        return c;
    }
}
