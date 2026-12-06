package xo.client;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Client settings: where the server is and an optional default username.
 * <p>
 * Read from {@code config/client.properties}, then from the command line
 * ({@code --host 192.168.1.10 --rmi-port 1099 --name Alice}). The values only
 * pre-fill the main menu: the player can still change them before connecting.
 */
public class ClientConfig {

    private String host = "127.0.0.1";
    private int rmiPort = 1099;
    private String defaultName = "";

    public static ClientConfig load(String[] args) {
        ClientConfig c = new ClientConfig();
        Path file = Paths.get("config", "client.properties");
        if (Files.exists(file)) {
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(file)) {
                p.load(in);
                c.host = p.getProperty("server.host", c.host).trim();
                c.rmiPort = Integer.parseInt(p.getProperty("rmi.port", String.valueOf(c.rmiPort)).trim());
                c.defaultName = p.getProperty("player.name", "").trim();
            } catch (IOException | NumberFormatException e) {
                System.err.println("Cannot read " + file + ": " + e.getMessage());
            }
        }
        for (int i = 0; i + 1 < args.length; i += 2) {
            switch (args[i]) {
                case "--host":
                    c.host = args[i + 1];
                    break;
                case "--rmi-port":
                    c.rmiPort = Integer.parseInt(args[i + 1]);
                    break;
                case "--name":
                    c.defaultName = args[i + 1];
                    break;
                default:
                    System.err.println("Ignoring unknown option " + args[i]);
            }
        }
        return c;
    }

    public static ClientConfig of(String host, int rmiPort, String name) {
        ClientConfig c = new ClientConfig();
        c.host = host;
        c.rmiPort = rmiPort;
        c.defaultName = name;
        return c;
    }

    public String getHost() {
        return host;
    }

    public int getRmiPort() {
        return rmiPort;
    }

    public String getDefaultName() {
        return defaultName;
    }
}
