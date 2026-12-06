# X O — Architecture

This document explains how the distributed parts of X O fit together: who talks to whom, with which technology, on which thread, and what happens when something goes wrong.

## 1. Overall distributed architecture

X O is a **client–server** system. One server process holds the truth (rooms and boards). Each player runs a client process, possibly on another computer of the same network.

Two distributed technologies are used, each for what it does best:

| Concern | Technology | Why |
|---|---|---|
| Lobby: login, list / create / join rooms, availability | **Java RMI** | Request/response operations. Calling `lobby.createRoom(...)` like a local method keeps the code short and type-safe (`RoomInfo`, `JoinTicket` are sent as serialized objects). |
| Gameplay: moves, board updates, results, disconnections | **TCP sockets** | A permanent, two-way connection. The server can **push** an update to both players the moment a move is played, which RMI cannot do without callbacks. |
| User interface | **Java Swing** | Desktop UI, four screens in a `CardLayout`. |

```mermaid
flowchart LR
    subgraph C1["Client 1 (Swing)"]
        UI1[Screens] --> CC1[ClientController]
        CC1 --> LC1[LobbyClient<br/>RMI stub]
        CC1 --> GC1[GameConnection<br/>TCP socket]
    end
    subgraph C2["Client 2 (Swing)"]
        UI2[Screens] --> CC2[ClientController]
        CC2 --> LC2[LobbyClient<br/>RMI stub]
        CC2 --> GC2[GameConnection<br/>TCP socket]
    end
    subgraph S["X O Server"]
        REG[(RMI Registry<br/>:1099)]
        LS[LobbyServiceImpl]
        GS[GameServer<br/>:5555]
        CH1[ClientHandler 1]
        CH2[ClientHandler 2]
        RM[RoomManager]
        GR[GameRoom + Match<br/>authoritative board]
        REG --- LS
        LS --> RM
        GS --> CH1 & CH2
        CH1 & CH2 --> GR
        RM --> GR
    end
    LC1 -- "RMI calls" --> LS
    LC2 -- "RMI calls" --> LS
    GC1 <-- "TCP lines" --> CH1
    GC2 <-- "TCP lines" --> CH2
```

### Packages

| Package | Content |
|---|---|
| `xo.model` | Data shared by client and server: `Symbol`, `RoomInfo`, `RoomStatus`, `JoinTicket`, `NameRules`. |
| `xo.game` | Pure game rules, no network: `Board` (win/draw detection), `Match` (turns, validation), `MoveResult`. |
| `xo.rmi` | The remote interface `LobbyService` and `LobbyException`. |
| `xo.network` | TCP protocol (`Protocol`), client socket (`GameConnection`), events (`GameListener`). |
| `xo.server` | `XOServer` (main), `LobbyServiceImpl`, `RoomManager`, `GameRoom`, `GameServer`, `ClientHandler`, `ServerConfig`, `ServerLog`. |
| `xo.client` | `XOClient` (main), `ClientController`, `LobbyClient`, `ClientConfig`. |
| `xo.ui` | Swing screens and components: `MainFrame`, `MainMenuPanel`, `LobbyPanel`, `GamePanel`, `ResultPanel`, `BoardPanel`, theme and rounded widgets. |

## 2. Client–server communication

1. **RMI first.** The client asks the RMI Registry of the server for the stub named `XOLobbyService`, then calls `connect(name)`, `listRooms()`, `createRoom(...)` or `joinRoom(...)`.
2. **The ticket links RMI and TCP.** `createRoom` and `joinRoom` return a `JoinTicket` containing the room id, the assigned symbol (X for the creator, O for the joiner), the TCP port and a **random one-time token** (UUID).
3. **TCP next.** The client opens a socket to the game server and sends `HELLO|<token>`. The server finds the room that issued the token and attaches the socket to the right seat. Without a valid ticket, the TCP server refuses the connection (`BYE`).

This way the lobby decides *who may play where*, and the game socket only carries the match.

## 3. TCP socket workflow

The protocol is text, one message per line, fields separated by `|`:

| Direction | Message | Meaning |
|---|---|---|
| C → S | `HELLO|token` | Attach this socket to the seat of the ticket |
| C → S | `MOVE|cell` | Play cell 0–8 |
| C → S | `RESTART` | Ask for a new match (needs both players) |
| C → S | `LEAVE` | Leave the room |
| C → S | `PING` | Keep-alive every 5 s |
| S → C | `WELCOME|symbol|roomId|roomName` | Ticket accepted |
| S → C | `WAITING` | Waiting for the second player |
| S → C | `START|xName|oName|first` | A match starts |
| S → C | `STATE|board|turn` | Authoritative board, e.g. `STATE|XO-X-O--X|O` |
| S → C | `RESULT|WIN|X|0,4,8` / `RESULT|DRAW` | End of the match |
| S → C | `ERROR|message` | Move or action refused |
| S → C | `REMATCH_VOTE|name` | The opponent wants to play again |
| S → C | `OPPONENT_LEFT|name` | The opponent left or lost the connection |
| S → C | `PONG`, `BYE|reason` | Keep-alive answer, connection refused |

## 4. RMI workflow

```java
public interface LobbyService extends Remote {
    String connect(String playerName) throws RemoteException, LobbyException;
    void heartbeat(String playerName) throws RemoteException;
    void disconnect(String playerName) throws RemoteException;
    List<RoomInfo> listRooms() throws RemoteException;
    List<String> getOnlinePlayers() throws RemoteException;
    JoinTicket createRoom(String roomName, String playerName) throws RemoteException, LobbyException;
    JoinTicket joinRoom(String roomId, String playerName) throws RemoteException, LobbyException;
    boolean isRoomAvailable(String roomId) throws RemoteException;
    RoomInfo getRoomInfo(String roomId) throws RemoteException;
}
```

* **Server side.** `XOServer` calls `LocateRegistry.createRegistry(1099)` (or reuses a running registry), creates `LobbyServiceImpl` (a `UnicastRemoteObject`, exported on the same port so only one port is needed) and binds it with `registry.rebind("XOLobbyService", ...)`.
* **Client side.** `LobbyClient.connect` calls `LocateRegistry.getRegistry(host, port).lookup("XOLobbyService")` and then invokes the methods on the stub.
* `java.rmi.server.hostname` is set to the configured server IP so the stub sent to clients points to an address reachable from other computers.
* Business errors (name taken, room full, unknown room) are a checked `LobbyException` that RMI transmits to the client, which displays the message.
* The lobby screen calls `listRooms()` and `getOnlinePlayers()` every 2 s; the client calls `heartbeat()` every 5 s. Players silent for 15 s are removed from the online list.

## 5. How a match is created and started

```mermaid
sequenceDiagram
    participant A as Client A (Alice)
    participant S as Server
    participant B as Client B (Bob)
    A->>S: RMI connect("Alice")
    A->>S: RMI createRoom("Friday night")
    S-->>A: JoinTicket(R001, X, token A, port 5555)
    A->>S: TCP HELLO|tokenA
    S-->>A: WELCOME|X|R001|Friday night
    S-->>A: WAITING
    B->>S: RMI connect("Bob")
    B->>S: RMI listRooms()
    S-->>B: [R001 Friday night, Alice, 1/2, WAITING]
    B->>S: RMI isRoomAvailable(R001), joinRoom(R001)
    S-->>B: JoinTicket(R001, O, token B, port 5555)
    B->>S: TCP HELLO|tokenB
    S-->>B: WELCOME|O|R001|Friday night
    S-->>A: START|Alice|Bob|X
    S-->>B: START|Alice|Bob|X
    S-->>A: STATE|---------|X
    S-->>B: STATE|---------|X
```

Room states (`RoomStatus`): `WAITING` (one player, joinable) → `STARTING` (second seat reserved through RMI) → `IN_GAME` → `FINISHED` (rematch possible). When a player leaves, the room is closed and removed.

## 6. How moves are synchronized

```mermaid
sequenceDiagram
    participant A as Alice (X)
    participant S as Server (GameRoom)
    participant B as Bob (O)
    A->>S: MOVE|4
    Note over S: synchronized: Match.play(X, 4)<br/>turn? cell valid? cell free?
    S-->>A: STATE|----X----|O
    S-->>B: STATE|----X----|O
    B->>S: MOVE|4
    S-->>B: ERROR|This cell is already taken.
    B->>S: MOVE|0
    S-->>A: STATE|O---X----|X
    S-->>B: STATE|O---X----|X
```

* Clients **never** change their board on click. They only send `MOVE`; the board is redrawn when the server answers with `STATE`. Both players therefore always display the board computed by the server.
* The server validates every move in `Match.play`: match not over, correct turn, cell 0–8, cell empty. Refused moves get an `ERROR` to the sender only.
* After each accepted move the server checks the 8 winning lines (3 rows, 3 columns, 2 diagonals) and a full board (draw), then broadcasts `RESULT`.
* Rematch: each player sends `RESTART`; when both did, a new `Match` starts and the first player alternates (X, then O, then X…).

## 7. Thread management

**Server**

| Thread | Role |
|---|---|
| `main` | Starts the registry, the RMI service and the TCP server. |
| RMI threads (managed by the JVM) | Execute the remote lobby calls. |
| `xo-tcp-accept` | `serverSocket.accept()` loop; gives each socket to the pool. |
| `xo-client-*` (cached pool) | One `ClientHandler` per connected player: reads its lines, calls the room. |
| `xo-cleaner` | Every 5 s: removes silent players and frees seats whose TCP connection never arrived (30 s). |

Shared data is protected:

* `RoomManager` uses `ConcurrentHashMap`s (rooms, players).
* Every public method of `GameRoom` is `synchronized`: two moves of the same room are never processed at the same time, and both players receive updates in the same order.
* `ClientHandler.send` is `synchronized`, because the handler of the *other* player also writes to this socket when it broadcasts.
* No method holds a handler lock while calling the room, so there is no lock-order deadlock.

**Client**

| Thread | Role |
|---|---|
| Swing EDT | All UI code and all `ClientController` methods. |
| `xo-network` | Executes blocking RMI calls and the TCP connect; results return to the EDT with `SwingUtilities.invokeLater`. |
| `xo-game-reader` | Blocks on the socket, converts each line to a `GameListener` event, forwarded to the EDT. |
| `xo-game-ping` | Sends `PING` every 5 s. |

The UI never freezes during network calls and Swing components are only touched on the EDT.

## 8. Error and disconnection handling

| Situation | Detection | Reaction |
|---|---|---|
| Player clicks “Return to Lobby” or closes the window | `LEAVE` message | Room closed, opponent receives `OPPONENT_LEFT`, sees the “Opponent left” screen. |
| Client crashes / socket closed brutally | `readLine()` returns `null` or throws | Same as above. |
| Network cable unplugged (silent connection) | No data for 20 s (`soTimeout`, pings every 5 s) | Same as above, on both sides. |
| Server stops | Client reader gets end of stream / timeout | Client goes back to the lobby with “Game connection lost”. Lobby shows “Lobby unreachable”. |
| Invalid or reused ticket on TCP | Token unknown | `BYE` + connection closed. |
| RMI seat reserved but TCP never opened | Cleaner thread, 30 s | Seat freed (room back to `WAITING`) or room removed if its creator never connected. |
| Wrong turn, occupied cell, game over, bad input | `Match.play` / parsing | `ERROR` to that player only; game continues. |
| Wrong server IP or server down at login | RMI `RemoteException` (connect timeout 5 s) | Red status on the main menu with an explanation. |
| Exception inside one client handler | `catch` in `ClientHandler.run` | Only that connection ends; the server keeps running for everyone else. |

After a match ends or a room closes, players return to the lobby and can create or join new rooms; new players can connect at any time.
