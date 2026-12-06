# X O — Distributed Multiplayer Tic-Tac-Toe

**X O** is a desktop Tic-Tac-Toe game for two players on two computers. Players log in to a central server, meet in a lobby, and play in real time. It was built for the course *Développement d'applications réparties* (Faculté des Sciences de Sfax, LSI 3, 2026–2027).

The project combines two distributed technologies, each used for what it does best:

* **Java RMI** — the lobby: login, list / create / join rooms, room availability.
* **TCP sockets** — the match: moves, real-time board synchronization, results, disconnections.
* **Java Swing** — a modern dark user interface.

![Game screen](docs/screenshots/05_game_in_progress.png)

---

## Contents

1. [Objectives](#objectives)
2. [Features](#features)
3. [Technologies](#technologies)
4. [TCP socket implementation](#tcp-socket-implementation)
5. [RMI implementation](#rmi-implementation)
6. [Distributed architecture](#distributed-architecture)
7. [Project structure](#project-structure)
8. [Prerequisites](#prerequisites)
9. [Installation and compilation](#installation-and-compilation)
10. [Running the server and two clients](#running-the-server-and-two-clients)
11. [Playing on two different computers](#playing-on-two-different-computers)
12. [How to play](#how-to-play)
13. [Screenshots](#screenshots)
14. [Tests and verification status](#tests-and-verification-status)
15. [Suggested demo for the video (2–3 min)](#suggested-demo-for-the-video-23-min)

---

## Objectives

* Design a real distributed application with a clear separation of roles between client and server.
* Use **two** technologies from the course (Socket, RMI) for **different** purposes, and make them cooperate.
* Keep the server authoritative: clients display, the server decides.
* Handle several clients and threads safely, and survive disconnections.
* Offer an ergonomic graphical interface instead of a console.

## Features

**Player**
* Username with validation (2–16 characters, unique among online players).
* Configurable server IP and RMI port, connection indicator.
* Assigned symbol shown everywhere (X for the room creator, O for the player who joins).

**Lobby (RMI)**
* Create a room (optional name), list rooms with players, `1/2` or `2/2`, and status (*Open*, *Starting*, *In game*, *Match finished*).
* Join an open room (double-click or button); full rooms cannot be joined.
* Waiting screen until the opponent arrives, with *Cancel*.
* List of online players, automatic refresh every 2 s.

**Gameplay (TCP)**
* 3×3 board that scales with the window; hover preview of your symbol.
* Turn indicator, player cards, TCP connection status.
* Moves validated **by the server**: wrong turn, occupied cell, invalid cell and moves after the end are refused.
* Both players always see the board computed by the server.
* Win detection on rows, columns and both diagonals (animated winning line), draw detection.

**Results**
* *Victory*, *Defeat*, *Draw* or *Opponent left* screen with the final board.
* Session score (wins / losses / draws) during the rematches of a room.
* *Play again* (rematch when both agree; the first player alternates) and *Return to Lobby*.
* *Restart* during a match (also requires the opponent's agreement).

**Robustness**
* Opponent leaving, closing the window or crashing → the other player is informed.
* Silent connections detected (ping every 5 s, timeout 20 s).
* Seats reserved through RMI but never connected are freed after 30 s.
* An error in one connection never stops the server; new players can connect at any time.

## Technologies

| Technology | Use in X O |
|---|---|
| Java 17+ | Language (compiled with `--release 17`; tested on JDK 21). |
| Java Swing | Four screens, custom-painted components (rounded buttons, board, player cards). |
| Java RMI | Remote lobby service `LobbyService`, RMI Registry on port 1099. |
| TCP sockets | Game server on port 5555, one thread per player, text protocol. |
| Multithreading | Thread pool, synchronized rooms, background network thread on the client. |
| Maven | Build, dependency management (JUnit for tests only). |

No framework, no database, no external service: the application only needs a JDK.

## TCP socket implementation

* **Server** — `xo.server.GameServer` opens a `ServerSocket` on port 5555. An accept thread hands each new connection to a `ClientHandler` running in a thread pool (one thread per player).
* **Client** — `xo.network.GameConnection` opens a `Socket`, starts a *reader thread* (incoming messages) and a *ping thread*.
* **Protocol** — one line of text per message (`xo.network.Protocol`), for example:

  ```
  C→S  HELLO|3f2a...   (ticket token obtained through RMI)
  S→C  WELCOME|X|R001|Friday night
  S→C  START|Alice|Bob|X
  C→S  MOVE|4
  S→C  STATE|----X----|O        (sent to BOTH players)
  S→C  RESULT|WIN|X|2,4,6
  S→C  OPPONENT_LEFT|Bob
  ```
* **Authoritative server** — a click only sends `MOVE`; the board is redrawn when `STATE` arrives. `xo.game.Match` checks the turn, the cell and the end of game. Every public method of `GameRoom` is `synchronized`, so moves of one room are applied one at a time and broadcast in the same order to both players.

## RMI implementation

* **Remote interface** — `xo.rmi.LobbyService extends Remote`: `connect`, `heartbeat`, `disconnect`, `listRooms`, `getOnlinePlayers`, `createRoom`, `joinRoom`, `isRoomAvailable`, `getRoomInfo`.
* **Implementation** — `xo.server.LobbyServiceImpl extends UnicastRemoteObject`, delegating to the thread-safe `RoomManager`.
* **Registry** — `XOServer` creates the registry with `LocateRegistry.createRegistry(1099)` (or reuses one already running) and binds the service as `XOLobbyService`.
* **Client calls** — `xo.client.LobbyClient` performs `LocateRegistry.getRegistry(host, port).lookup("XOLobbyService")` and calls the stub. Calls run on a background thread so the UI never freezes.
* **Serializable data** — `RoomInfo` and `JoinTicket` travel by value; business errors are a checked `LobbyException` displayed to the user.
* **Starting a match** — when `joinRoom` reserves the second seat, both players hold a ticket; the match starts on the server as soon as both TCP connections presented their ticket.

## Distributed architecture

```
 ┌──────────── Client 1 (Swing) ───────────┐          ┌──────────────── X O Server ────────────────┐
 │ MainMenu / Lobby / Game / Results       │   RMI    │ RMI Registry :1099                         │
 │ ClientController ── LobbyClient (stub) ─┼─────────▶│   └─ LobbyServiceImpl ──▶ RoomManager      │
 │                 └── GameConnection ─────┼─────────▶│ GameServer :5555                           │
 └─────────────────────────────────────────┘   TCP    │   ├─ ClientHandler 1 ─┐                    │
 ┌──────────── Client 2 (Swing) ───────────┐          │   └─ ClientHandler 2 ─┴▶ GameRoom + Match  │
 │ ... same ...                            │─────────▶│        (authoritative board, validation)   │
 └─────────────────────────────────────────┘          └────────────────────────────────────────────┘
```

**How the two technologies interact:** RMI decides *who plays where* and returns a `JoinTicket` (room id, symbol, TCP port, one-time token). The client then opens the TCP game socket and sends `HELLO|token`; the server uses the token to attach the socket to the right seat of the right room. RMI is used for request/response operations; TCP is used where the server must **push** updates to both players instantly.

Detailed diagrams (Mermaid), the thread model and the error handling table are in **[docs/architecture.md](docs/architecture.md)**.

## Project structure

```
XO/
├── pom.xml                      Maven build (produces target/xo.jar)
├── README.md
├── .gitignore
├── config/
│   ├── server.properties        server IP (or "auto"), RMI and TCP ports
│   └── client.properties        default server IP, port, username
├── scripts/
│   ├── build.bat / build.sh     build target/xo.jar (Maven, or javac if Maven is missing)
│   ├── start-server.bat / .sh   start the server
│   ├── start-client.bat / .sh   start one client
│   └── start-two-clients.bat    open two clients (local demo)
├── docs/
│   ├── architecture.md          architecture, workflows, threads, errors
│   ├── screenshots/             real screenshots of the application
│   └── presentation/
│       └── XO_Presentation.pptx French presentation (11 slides)
└── src/
    ├── main/java/xo/
    │   ├── model/    Symbol, RoomInfo, RoomStatus, JoinTicket, NameRules
    │   ├── game/     Board, Match, MoveResult             (rules only)
    │   ├── rmi/      LobbyService (remote interface), LobbyException
    │   ├── network/  Protocol, GameConnection, GameListener (TCP client side)
    │   ├── server/   XOServer, LobbyServiceImpl, RoomManager, GameRoom,
    │   │             GameServer, ClientHandler, ServerConfig, ServerLog
    │   ├── client/   XOClient, ClientController, LobbyClient, ClientConfig
    │   └── ui/       MainFrame, MainMenuPanel, LobbyPanel, GamePanel, ResultPanel,
    │                 BoardPanel, PlayerChip, Theme, RoundedButton, ...
    └── test/java/xo/
        ├── game/     BoardTest, MatchTest
        ├── server/   NetworkIntegrationTest, RoomManagerTest
        └── ui/       GuiSmokeTest
```

## Prerequisites

* **JDK 17 or newer** (`java -version` and `javac -version` must work in a terminal).
* **Maven 3.8+** (optional: the scripts fall back to `javac` + `jar` when Maven is not installed). Maven downloads its plugins and JUnit from the internet the first time.
* Windows 10/11, Linux or macOS. Scripts are provided for Windows (`.bat`) and Linux/macOS (`.sh`).

## Installation and compilation

1. Extract the ZIP and open the `XO` folder (IntelliJ: *File → Open*, select `pom.xml` and open as project; VS Code: open the folder with the *Extension Pack for Java*).
2. Build:

   ```bat
   :: Windows
   scripts\build.bat
   ```
   ```sh
   # Linux / macOS
   sh scripts/build.sh
   ```
   or directly with Maven:
   ```sh
   mvn package            # compiles, runs the tests, creates target/xo.jar
   mvn -DskipTests package
   ```

The launch scripts build the jar automatically if `target/xo.jar` does not exist.

**From the IDE:** run `xo.server.XOServer` once, then run `xo.client.XOClient` twice (in IntelliJ, enable *Allow multiple instances* in the run configuration of the client).

## Running the server and two clients

On one computer (local demo):

```bat
scripts\start-server.bat
scripts\start-two-clients.bat
```

or start each client separately (`scripts\start-client.bat`, twice). On Linux/macOS: `sh scripts/start-server.sh` and `sh scripts/start-client.sh` in two more terminals.

The server prints a banner with its address, the ports and all the IPv4 addresses of the machine. When Windows asks whether Java may communicate on the network, allow it on **private networks**.

Command-line options:

```
xo.server.XOServer  [--host <IP for clients>] [--rmi-port 1099] [--tcp-port 5555]
xo.client.XOClient  [--host <server IP>]      [--rmi-port 1099] [--name <username>]
```

## Playing on two different computers

1. Connect both computers to the **same network** (same Wi-Fi or switch).
2. On the server computer, find its IP (`ipconfig` on Windows, look for *IPv4 Address*, e.g. `192.168.1.10`).
3. Start the server with this IP:
   ```bat
   scripts\start-server.bat --host 192.168.1.10
   ```
   (or set `server.host=192.168.1.10` in `config/server.properties`). The `--host` value is passed to RMI (`java.rmi.server.hostname`) so the remote stub contains an address the other computer can reach. Without it, the server picks a LAN address automatically and prints it, but on machines with VirtualBox/Hyper-V/VPN adapters it is safer to give it explicitly.
4. Open the ports **1099** (RMI) and **5555** (TCP) in the server's firewall, or accept the Windows Firewall prompt for Java on private networks.
5. On each player's computer, start the client and type the server IP in *Server address* (or use `scripts\start-client.bat --host 192.168.1.10`, or set it in `config/client.properties`). The server computer can also run a client with `127.0.0.1`.

## How to play

1. **Main menu** — type a username, check the server address and port, click **Connect**. The indicator turns green.
2. **Create Game** creates a room named “*&lt;you&gt;'s room*” and waits for an opponent; **Join Game** opens the lobby.
3. **Lobby** — type an optional room name and click **Create room**, or select an *Open* room and click **Join selected room** (or double-click it).
4. **Game** — the creator plays **X**, the other player **O**; X starts the first match. Click an empty cell on your turn. The top cards and the label under them show whose turn it is.
5. **Results** — *Victory*, *Defeat* or *Draw* appears with the final board. **Play again** starts a rematch when both players clicked it (the first player alternates). **Return to Lobby** leaves the room.
6. If your opponent leaves or loses the connection, you see *Opponent left* and can go back to the lobby.

## Screenshots

All screenshots are real captures of the application, taken automatically by `GuiSmokeTest` while two client windows played a match against a real server (other rooms in the lobby are real clients created by the test).

| Main menu | Lobby |
|---|---|
| ![](docs/screenshots/02_main_menu_connected.png) | ![](docs/screenshots/03_lobby_rooms.png) |
| **Waiting for an opponent** | **Game** |
| ![](docs/screenshots/04_lobby_waiting.png) | ![](docs/screenshots/05_game_in_progress.png) |
| **Victory** | **Opponent left** |
| ![](docs/screenshots/07_result_victory.png) | ![](docs/screenshots/09_opponent_left.png) |

To capture your own screenshots on Windows, use `Win + Shift + S` and save them in `docs/screenshots/`.

## Tests and verification status

### Automated tests (17 tests, all passing)

| Test class | What it checks |
|---|---|
| `BoardTest` (7) | Every winning line: 3 rows, 3 columns, 2 diagonals; mixed lines; draw; occupied and out-of-range cells; board encoding. |
| `MatchTest` (3) | Turn order, wrong-turn / occupied / invalid moves refused, win ends the match, draw. |
| `RoomManagerTest` (2) | A seat reserved via RMI but never connected is freed; a room whose creator never connects is removed. |
| `NetworkIntegrationTest` (4) | Real server (RMI Registry + TCP) and real clients on localhost: login rules, duplicate names, create / list / join, availability, full room refused; complete match with both boards compared after **every** move; out-of-turn and occupied-cell moves refused; win `0,1,2`; no move after the end; rematch with alternating first player; complete draw; brutal socket close → `OPPONENT_LEFT` and room removed, then the server still accepts new rooms; invalid TCP ticket refused. |
| `GuiSmokeTest` (1) | Two real Swing windows against a real server: connect, create, join, out-of-turn click ignored, full match by clicking the board, Victory / Defeat screens, rematch, opponent closing its window → *Opponent left*. Runs only with `-Dxo.guiTest=true` because it opens windows. |

Run them with:

```sh
mvn test                                         # 16 tests (GUI test skipped)
mvn test -Dxo.guiTest=true -Dtest=GuiSmokeTest   # GUI test, needs a screen
```

### What was verified before delivery

The project was developed and verified on **Linux with OpenJDK 21** (compiled with `--release 17`):

* ✅ All sources compile without errors.
* ✅ The 16 non-GUI tests and the GUI test above pass.
* ✅ The server started with `scripts/start-server.sh` printed its banner, created the RMI Registry, bound the service and opened the TCP port.
* ✅ Two players running in **two separate JVM processes** played a complete match through that server, using the machine's network IP (not only `localhost`) and `--host`.
* ✅ The client application starts as a separate process and opens its window (virtual display).
* ✅ `scripts/build.sh` (javac fallback) produced a working `target/xo.jar`; `mvn validate` succeeds on `pom.xml`.

### Not verified in the development environment — please check

* ⚠️ **`mvn package` / `mvn test` were not executed**: the development machine had no internet access, so Maven could not download its plugins. The same sources and tests were compiled and run with `javac` and JUnit 4.13.2 directly. The first Maven build on your machine needs internet access.
* ⚠️ **The Windows `.bat` scripts were not executed** (no Windows machine available). Their logic mirrors the `.sh` scripts, which were tested.
* ⚠️ **Two physical computers** were not tested. The LAN set-up was tested only with the network IP of a single machine.
* ⚠️ Not tested automatically: server killed during a match (client should return to the lobby with “Game connection lost”), unplugged network cable (20 s timeout), running on a Java **17** runtime (only Java 21 was available; the code is compiled for Java 17 and uses no newer API).
* ⚠️ Appearance on Windows: screenshots were captured on Linux with the *Inter* font. On Windows the UI uses *Segoe UI*, so text widths differ slightly.

## Suggested demo for the video (2–3 min)

1. *(20 s)* Show the architecture slide: RMI for the lobby, TCP for the game, server authoritative.
2. *(15 s)* Start the server, point at the log lines “RMI Registry created”, “Service bound”, “Game server listening”.
3. *(30 s)* Start two clients, connect Alice and Bob, Alice creates a room, Bob sees it in the lobby (RMI) and joins.
4. *(40 s)* Play: try an out-of-turn click and an occupied cell, show the server log validating moves, finish with a win.
5. *(20 s)* Play again, then close one window: the other shows *Opponent left*.
6. *(20 s)* Show the test results and conclude.

---

Faculté des Sciences de Sfax — Département d'Informatique et des Communications — *Développement d'applications réparties* — 2026–2027.
