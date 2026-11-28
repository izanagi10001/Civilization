# Civ

Civ is a Civilization VI-inspired, turn-based strategy game built in Java with a Swing desktop interface. Start with a Town Hall and a few units, explore a hex map, and build an economy that can support expansion, research, and combat. You can play offline or host a turn-based multiplayer match for 2–4 players.

## What you can play

| Mode | What to expect |
| --- | --- |
| **Offline** | Explore a generated map, expand your territory, build and staff farms and mines, research technologies, and train land and naval units. Trade with tribes, take on quests, fight dice-based battles, and adapt to seasons and natural disasters. Use manual save slots or autosave to continue later. |
| **Online multiplayer** | Create or join a lobby, choose a balanced map, and take turns on a shared board. Declare war, form alliances with shared vision, negotiate resource trades, craft Apothecary items, and chat in the lobby or match. The last civilization standing wins. |
| **Evaluation scenarios** | Open **EVALUATION** for repeatable scenarios that showcase combat, tribal diplomacy, and the turn economy. |
| **Map editor** | Design a custom map in the graphical editor, save it as a `.civmap` file, and start an offline game on it. |

## Quick start

Install a full **JDK 17 or 21** and make sure `java` is on your `PATH`. The project targets Java 17 and includes the Gradle Wrapper. A fresh build needs network access to download Gradle and resolve Gson from Maven Central.

```sh
git clone https://github.com/izanagi10001/civ.git
cd civ
```

Run from the repository root.

**macOS and Linux**

```sh
bash ./gradlew run
```

**Windows PowerShell**

```powershell
.\gradlew.bat run
```

Choose **NEW GAME** to play offline. To feed your starting units, build a farm with a Builder on a food tile inside your territory, then move a Worker onto that tile and select **Station Worker**. The farm starts producing food during turn processing.

## Host a multiplayer match

### 1. Start the server

Open a terminal at the repository root. Build the distribution, then launch the server with its runtime dependencies on the classpath.

**macOS and Linux**

```sh
bash ./gradlew installDist
java -cp "build/install/Civilization6/lib/*" main.ServerMain
```

**Windows PowerShell**

```powershell
.\gradlew.bat installDist
java -cp "build/install/Civilization6/lib/*" main.ServerMain
```

Keep the server running while you play. It listens on TCP port **5050** by default. To use port 6060, append `6060` to the launch command.

### 2. Create or join a lobby

Launch each client from the distribution built in Step 1. Run this command in a separate terminal for each player you want to test on the same computer.

```sh
java -cp "build/install/Civilization6/lib/*" main.OnlineMain
```

Players can also open **ONLINE MULTIPLAYER** from the main menu.

1. Enter a username, the server address, and its port. Use `127.0.0.1` when the client and server share a computer. For clients on the same local network, use the server computer's LAN IP address.
2. Have one player create a lobby and share its lobby ID. The other players use that ID to join.
3. The host selects **Balanced Pangaea**, **Twin Continents**, or **Island Chains**. Once 2–4 players have joined and everyone is ready, the host starts the match.

The server controls turn order, validates actions, and sends each player a view filtered by fog of war. It writes online match data under `online-server-data/matches/` when started from the repository root. Offline saves are managed by the desktop game.

### Run from IntelliJ IDEA

Open the repository root as a Gradle project and sync it. Run `main.Main` for the desktop menu, `main.OnlineMain` to open the online connection screen directly, or `main.ServerMain` to start the server. For the server, use the repository root as the working directory and set an optional port under **Program arguments**.

## Run the tests

```sh
bash ./gradlew test
```

On Windows PowerShell, use `.\gradlew.bat test`. The JUnit suite covers game rules, persistence, package boundaries, and TCP multiplayer behavior. Architecture checks require a full JDK with `javac` and `jdeps`. The HTML report is generated at `build/reports/tests/test/index.html`.

## Project layout

| Path | Responsibility |
| --- | --- |
| [`src/main/java/main/`](src/main/java/main/) | Desktop, online client, and server entry points |
| [`src/main/java/model/`](src/main/java/model/) and [`controller/`](src/main/java/controller/) | Game state, rules, and application services |
| [`src/main/java/view/`](src/main/java/view/) and [`src/main/resources/`](src/main/resources/) | Swing screens and game assets |
| [`src/main/java/client/`](src/main/java/client/), [`server/`](src/main/java/server/), and [`protocol/`](src/main/java/protocol/) | Online client, authoritative server, and versioned JSON messages |
| [`src/test/java/`](src/test/java/) and [`lib/test/`](lib/test/) | Regression and integration tests, plus bundled test libraries |

## Further reading

- [Offline evaluation scenarios](docs/PHASE_2_EVALUATION_GUIDE.md)
- [Multiplayer roadmap and current scope](docs/PHASE_3_ROADMAP.md)
- [Authoritative match state and persistence](docs/PHASE_3_AUTHORITATIVE_MATCH.md)
- [Fog of war and player-specific snapshots](docs/PHASE_3_FILTERED_STATE.md)

