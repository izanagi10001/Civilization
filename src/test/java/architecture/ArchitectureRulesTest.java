package architecture;

import com.sun.source.tree.NewClassTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreeScanner;
import main.Main;
import org.junit.jupiter.api.Test;
import support.architecture.ClassDependency;
import support.architecture.CompiledDependencies;

import javax.tools.ToolProvider;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArchitectureRulesTest {
    @Test
    void compiledMainClassesRespectDependencyBoundaries() throws Exception {
        Path classes = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        List<ClassDependency> dependencies = CompiledDependencies.scan(classes);
        List<String> violations = dependencies.stream()
                .flatMap(dependency -> PackageBoundaries.violation(dependency).stream()).sorted().toList();

        assertFalse(dependencies.isEmpty());
        assertTrue(dependencies.stream().anyMatch(dependency -> dependency.source().equals("main.Main")
                && dependency.target().equals("offline.bootstrap.OfflineDesktopApplication")));
        assertTrue(dependencies.stream().anyMatch(dependency -> dependency.source().equals("main.Main")
                && dependency.target().equals("client.bootstrap.OnlineDesktopApplication")));
        assertTrue(violations.isEmpty(), () -> String.join(System.lineSeparator(), violations));
    }

    @Test
    void domainAndServerCannotDependOnPresentation() {
        assertForbidden("model.game.GameState", "javax.swing.JPanel");
        assertForbidden("model.game.GameState", "view.MainFrame");
        assertForbidden("model.game.GameState", "controller.TurnController");
        assertForbidden("server.game.Match", "client.network.TcpClient");
        assertForbidden("server.game.Match", "controller.audio.AudioController");
        assertForbidden("server.game.Match", "controller.session.LocalGameSession");
        assertForbidden("server.game.Match", "util.GameSaveManager");
        assertForbidden("server.game.Match", "util.save.GameSaveService");
        assertForbidden("server.game.Match", "java.awt.Image");
        assertForbidden("controller.session.LocalGameSession", "util.GameSaveManager");
        assertAllowed("offline.bootstrap.OfflineDesktopApplication", "util.GameSaveManager");
        assertAllowed("offline.bootstrap.OfflineDesktopApplication", "controller.session.LocalGameSessionFactory");
        assertAllowed("offline.bootstrap.OfflineDesktopApplication", "view.MainFrame");
        assertForbidden("client.bootstrap.OnlineDesktopApplication", "util.GameSaveManager");
        assertForbidden("client.bootstrap.OnlineDesktopApplication", "controller.session.LocalGameSession");
        assertForbidden("client.bootstrap.OnlineDesktopApplication", "view.MainFrame");
        assertForbidden("server.bootstrap.LobbyServerApplication", "util.GameSaveManager");
        assertForbidden("server.bootstrap.LobbyServerApplication", "client.network.TcpClient");
        assertForbidden("server.bootstrap.LobbyServerApplication", "controller.session.LocalGameSession");
        assertForbidden("server.persistence.FileMatchSaveStore", "util.save.GameSaveService");
        assertForbidden("server.visibility.MatchStateProjector", "view.multiplayer.MatchPanel");
        assertForbidden("server.visibility.MatchStateProjector", "client.state.ClientState");
        assertForbidden("server.map.MultiplayerMapCatalog", "model.generator.MapGenerator");
        assertForbidden("server.map.MultiplayerMapCatalog", "offline.bootstrap.OfflineDesktopApplication");
    }

    @Test
    void protocolAndRemoteClientCannotCarryMutableDomainState() {
        assertForbidden("protocol.message.StateUpdateBroadcast", "model.game.GameState");
        assertForbidden("protocol.message.ActionRequest", "server.game.Match");
        assertForbidden("protocol.message.ActionRequest", "client.network.TcpClient");
        assertForbidden("protocol.message.StateUpdateBroadcast", "javax.swing.Icon");
        assertForbidden("client.state.ClientState", "model.map.Hex");
        assertForbidden("client.state.ClientState", "controller.session.LocalGameSession");
        assertForbidden("client.network.TcpClient", "view.MainFrame");
        assertForbidden("client.network.TcpClient", "javax.swing.SwingUtilities");
        assertForbidden("client.controller.LobbyController", "java.net.Socket");
        assertForbidden("client.controller.LobbyController", "javax.swing.JPanel");
        assertForbidden("client.lobby.LobbyViewState", "model.game.GameState");
        assertForbidden("client.lobby.LobbyViewState", "javax.swing.JComponent");
        assertForbidden("client.match.MatchViewState", "model.game.GameState");
        assertForbidden("client.match.MatchStateParser", "model.map.GameMap");
        assertForbidden("protocol.message.BattleReportBroadcast", "model.game.GameState");
        assertForbidden("client.combat.BattleReportView", "model.game.GameState");
        assertForbidden("client.combat.BattleReportView", "java.net.Socket");
        assertForbidden("client.match.RemoteAllianceRequest", "model.game.GameState");
        assertForbidden("client.match.RemoteTradeOffer", "model.game.GameState");
        assertForbidden("client.match.RemoteProductionState", "model.item.PlayerItemInventory");
        assertForbidden("client.match.RemoteItemState", "model.item.ConsumableItem");
        assertForbidden("client.match.RemoteActionOption", "server.item.ServerApothecaryService");
        assertForbidden("view.multiplayer.MatchPanel", "model.game.GameState");
        assertForbidden("view.multiplayer.MatchPanel", "view.MainFrame");
        assertForbidden("view.multiplayer.MatchPanel", "client.bootstrap.OnlineDesktopApplication");
        assertForbidden("view.multiplayer.MatchPanel", "offline.bootstrap.OfflineDesktopApplication");
        assertForbidden("view.multiplayer.ConnectionPanel", "client.network.TcpClient");
        assertForbidden("view.multiplayer.LobbyPanel", "client.network.TcpClient");
        assertForbidden("view.multiplayer.ChatPanel", "client.network.TcpClient");
        assertForbidden("view.multiplayer.DiplomacyPanel", "client.network.TcpClient");
        assertForbidden("view.multiplayer.TradePanel", "client.network.TcpClient");
        assertForbidden("view.multiplayer.ApothecaryPanel", "client.network.TcpClient");
        assertForbidden("view.multiplayer.EconomyPanel", "model.game.GameState");
        assertForbidden("server.visibility.ApothecaryStateProjector", "client.match.RemoteItemState");
        assertForbidden("client.controller.ChatController", "java.net.Socket");
        assertForbidden("client.controller.SessionController", "java.net.Socket");
        assertForbidden("server.chat.ChatService", "javax.swing.JPanel");
        assertForbidden("server.session.SessionResumeService", "client.network.TcpClient");
        assertForbidden("server.combat.ServerPvpCombatService", "client.network.TcpClient");
        assertForbidden("server.combat.ServerPvpCombatService", "javax.swing.JPanel");
        assertForbidden("server.diplomacy.PlayerDiplomacy", "javax.swing.JPanel");
        assertForbidden("server.diplomacy.MatchDiplomacyActionFactory", "client.network.TcpClient");
        assertForbidden("server.trade.MatchTradeActionFactory", "client.network.TcpClient");
        assertForbidden("server.trade.PlayerTradeLedger", "javax.swing.JPanel");
        assertForbidden("server.item.ServerItemUseService", "client.network.TcpClient");
        assertForbidden("server.item.ServerItemUseService", "javax.swing.JPanel");
        assertForbidden("server.cheat.ServerCheatService", "client.network.TcpClient");
        assertForbidden("server.cheat.ServerCheatService", "javax.swing.JPanel");
    }

    @Test
    void socketDependenciesAreConfinedToNetworkAdapters() {
        for (String type : List.of("java.net.Socket", "java.net.ServerSocket", "java.net.DatagramPacket",
                "javax.net.ssl.SSLSocket", "java.nio.channels.SocketChannel")) {
            assertForbidden("model.game.GameState", type);
            assertForbidden("view.multiplayer.MatchPanel", type);
            assertForbidden("client.controller.MatchController", type);
            assertForbidden("server.game.MatchService", type);
            assertAllowed("client.network.TcpClient", type);
            assertAllowed("server.network.ClientConnection", type);
        }
        assertAllowed("audio.ClipBackgroundMusicService", "java.net.URL");
        assertForbidden("audio.ClipBackgroundMusicService", "java.net.Socket");
    }

    @Test
    void intendedDependencyDirectionsRemainAvailable() {
        assertAllowed("server.game.Match", "model.game.GameState");
        assertAllowed("server.game.Match", "controller.combat.CombatController");
        assertAllowed("server.game.Match", "protocol.message.ActionRequest");
        assertAllowed("client.controller.MatchController", "protocol.message.ActionRequest");
        assertAllowed("client.controller.LobbyController", "protocol.message.LobbyCreateRequest");
        assertAllowed("client.controller.ChatController", "protocol.message.ChatSendRequest");
        assertAllowed("client.controller.SessionController", "protocol.message.SessionResumeRequest");
        assertAllowed("view.multiplayer.LobbyPanel", "client.controller.LobbyUiActions");
        assertAllowed("client.bootstrap.OnlineDesktopApplication", "view.multiplayer.OnlineWindow");
        assertAllowed("view.multiplayer.MatchPanel", "client.controller.MatchController");
        assertAllowed("view.multiplayer.MatchPanel", "client.controller.MatchUiActions");
        assertAllowed("server.visibility.MatchStateProjector", "protocol.message.StateUpdateBroadcast");
        assertAllowed("view.multiplayer.MatchPanel", "javax.swing.JPanel");
        assertAllowed("controller.session.LocalGameSession", "util.save.GameSaveService");
        assertAllowed("view.settings.AudioSettingsDialog", "audio.AudioSettings");
        assertForbidden("view.settings.AudioSettingsDialog", "audio.ClipBackgroundMusicService");
        assertAllowed("protocol.json.MessageCodec", "com.google.gson.Gson");
        assertAllowed("server.network.TcpServer", "java.net.ServerSocket");
        assertAllowed("client.network.TcpClient", "java.net.Socket");
        assertAllowed("server.network.UdpServer", "java.net.DatagramSocket");
        assertAllowed("client.network.UdpClient", "java.net.DatagramPacket");
        assertForbidden("protocol.transport.MessageFrameReader", "java.net.Socket");
        assertForbidden("protocol.transport.RealtimeDatagramCodec", "java.net.DatagramPacket");
        assertForbidden("server.concurrent.AuthoritativeMatchCoordinator", "java.net.Socket");
        assertForbidden("client.network.TcpClient", "javax.swing.SwingUtilities");
        assertForbidden("client.controller.RemoteActionController", "java.net.Socket");
        assertForbidden("protocol.message.ActionRequest", "com.google.gson.Gson");
        assertForbidden("protocol.message.ActionRequest", "model.entity.OwnerId");
        assertForbidden("protocol.message.LobbyStateBroadcast", "model.entity.OwnerId");
        assertAllowed("server.action.ServerActionService", "server.identity.ConnectionIdentityRegistry");
        assertAllowed("server.action.ServerActionService", "protocol.message.ActionRequest");
        assertAllowed("server.lobby.LobbyService", "server.identity.ConnectionIdentityRegistry");
        assertAllowed("server.lobby.LobbyService", "protocol.message.LobbyMessage");
        assertAllowed("main.ServerMain", "server.bootstrap.LobbyServerApplication");
        assertForbidden("server.lobby.Lobby", "java.net.Socket");
        assertForbidden("server.validation.AuthenticatedAction", "client.network.TcpClient");
        assertForbidden("unclassified.NetworkManager", "java.lang.Object");
    }

    @Test
    void viewsDoNotConstructGameplayOrInfrastructureServices() throws Exception {
        var compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "Architecture tests require a full JDK");
        List<String> violations = new ArrayList<>();
        Path views = CompiledDependencies.sourceRoot().resolve("view");
        List<Path> sources = CompiledDependencies.sourceFiles().stream()
                .filter(path -> path.startsWith(views)).toList();
        Set<String> infrastructure = Set.of("GameInitializer", "EvaluationScenarioFactory", "LocalGameSession",
                "LocalGameSessionFactory", "AutosaveSystem", "TurnEventBus", "GameSaveManager",
                "ClipBackgroundMusicService", "PreferencesAudioSettingsStore");
        assertFalse(sources.isEmpty());
        try (var fileManager = compiler.getStandardFileManager(null, Locale.ROOT, StandardCharsets.UTF_8)) {
            JavacTask task = (JavacTask) compiler.getTask(null, fileManager, null,
                    List.of("-proc:none"), null, fileManager.getJavaFileObjectsFromPaths(sources));
            for (var unit : task.parse()) {
                new TreeScanner<Void, Void>() {
                    @Override
                    public Void visitNewClass(NewClassTree node, Void unused) {
                        String type = node.getIdentifier().toString().replaceAll("<.*>", "");
                        String name = type.substring(type.lastIndexOf('.') + 1);
                        if (name.endsWith("Controller") || infrastructure.contains(name)) {
                            violations.add(unit.getSourceFile().getName() + " constructs " + type);
                        }
                        return super.visitNewClass(node, unused);
                    }
                }.scan(unit, null);
            }
        }
        assertTrue(violations.isEmpty(), () -> String.join(System.lineSeparator(), violations));
    }

    private static void assertAllowed(String source, String target) {
        var violation = PackageBoundaries.violation(new ClassDependency(source, target, "test"));
        assertTrue(violation.isEmpty(), () -> violation.orElseThrow());
    }

    private static void assertForbidden(String source, String target) {
        assertTrue(PackageBoundaries.violation(new ClassDependency(source, target, "test")).isPresent(),
                () -> "The guard accepted " + source + " -> " + target);
    }
}
