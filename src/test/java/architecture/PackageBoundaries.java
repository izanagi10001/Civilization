package architecture;

import support.architecture.ClassDependency;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

final class PackageBoundaries {
    private PackageBoundaries() {
    }

    static Optional<String> violation(ClassDependency dependency) {
        Layer source = layerOf(dependency.source());
        if (source == null) return Optional.of("Unclassified source: " + dependency.source());
        if (isNetworkApi(dependency.target()) && !isNetworkAdapter(dependency.source())
                && !(source == Layer.AUDIO && dependency.target().equals("java.net.URL"))) {
            return Optional.of("Network API outside a network adapter: " + dependency);
        }
        if (source == Layer.MULTIPLAYER_VIEW
                && dependency.target().equals("client.network.TcpClient")) {
            return Optional.of("Multiplayer view depends on a concrete TCP adapter: " + dependency);
        }
        if ((dependency.targetModule().equals("java.desktop") || isDesktopApi(dependency.target()))
                && !source.allowsDesktop()) {
            return Optional.of("Desktop dependency in a non-UI layer: " + dependency);
        }
        if (belongsTo(dependency.target(), "java") || belongsTo(dependency.target(), "javax")) {
            return Optional.empty();
        }
        if (source == Layer.LOCAL_VIEW && dependency.target().equals("audio.AudioSettings")) {
            return Optional.empty();
        }
        if (belongsTo(dependency.source(), "protocol.json")
                && (belongsTo(dependency.target(), "com.google.gson")
                || belongsTo(dependency.target(), "com.fasterxml.jackson"))) {
            return Optional.empty();
        }
        Layer target = layerOf(dependency.target());
        if (target == null || !source.dependencies().contains(target)) {
            return Optional.of("Forbidden layer dependency: " + dependency);
        }
        if (source == Layer.GAMEPLAY && target == Layer.PERSISTENCE
                && !belongsTo(dependency.target(), "util.save")) {
            return Optional.of("Gameplay depends on a concrete persistence adapter: " + dependency);
        }
        if (source == Layer.SERVER && belongsTo(dependency.target(), "controller.session")) {
            return Optional.of("Server depends on an offline session: " + dependency);
        }
        if (source == Layer.SERVER && target == Layer.PERSISTENCE) {
            return Optional.of("Server depends on offline persistence: " + dependency);
        }
        if (belongsTo(dependency.source(), "server.map")
                && belongsTo(dependency.target(), "model.generator")) {
            return Optional.of("Online map catalog depends on the offline map generator: " + dependency);
        }
        return Optional.empty();
    }

    private static Layer layerOf(String name) {
        return Arrays.stream(Layer.values()).filter(layer -> belongsTo(name, layer.prefix))
                .findFirst().orElse(null);
    }

    private static boolean belongsTo(String name, String prefix) {
        return name.equals(prefix) || name.startsWith(prefix + ".") || name.startsWith(prefix + "$");
    }

    private static boolean isNetworkApi(String name) {
        return belongsTo(name, "java.net") || belongsTo(name, "javax.net")
                || Set.of("java.nio.channels.SocketChannel", "java.nio.channels.ServerSocketChannel",
                "java.nio.channels.DatagramChannel", "java.nio.channels.Selector").contains(name);
    }

    private static boolean isNetworkAdapter(String name) {
        return belongsTo(name, "client.network") || belongsTo(name, "server.network");
    }

    private static boolean isDesktopApi(String name) {
        return Set.of("java.awt", "java.beans", "javax.swing", "javax.imageio", "javax.sound")
                .stream().anyMatch(prefix -> belongsTo(name, prefix));
    }

    private enum Layer {
        AUDIO_CONTROL("controller.audio"),
        GAMEPLAY("controller"),
        DOMAIN("model"),
        PROTOCOL("protocol"),
        SERVER("server"),
        OFFLINE_BOOTSTRAP("offline.bootstrap"),
        CLIENT_BOOTSTRAP("client.bootstrap"),
        CLIENT("client"),
        MULTIPLAYER_VIEW("view.multiplayer"),
        LOCAL_VIEW("view"),
        AUDIO("audio"),
        PERSISTENCE("util"),
        ENTRY("main");

        private final String prefix;

        Layer(String prefix) {
            this.prefix = prefix;
        }

        private boolean allowsDesktop() {
            return this == OFFLINE_BOOTSTRAP || this == CLIENT_BOOTSTRAP
                    || this == LOCAL_VIEW || this == MULTIPLAYER_VIEW || this == AUDIO;
        }

        private Set<Layer> dependencies() {
            return switch (this) {
                case DOMAIN -> Set.of(DOMAIN);
                case PROTOCOL -> Set.of(PROTOCOL);
                case SERVER -> Set.of(SERVER, DOMAIN, GAMEPLAY, PROTOCOL);
                case CLIENT -> Set.of(CLIENT, PROTOCOL);
                case OFFLINE_BOOTSTRAP -> Set.of(OFFLINE_BOOTSTRAP, LOCAL_VIEW, AUDIO, AUDIO_CONTROL,
                        GAMEPLAY, PERSISTENCE);
                case CLIENT_BOOTSTRAP -> Set.of(CLIENT_BOOTSTRAP, CLIENT, PROTOCOL, MULTIPLAYER_VIEW,
                        AUDIO, AUDIO_CONTROL);
                case MULTIPLAYER_VIEW -> Set.of(MULTIPLAYER_VIEW, CLIENT, PROTOCOL);
                case LOCAL_VIEW -> Set.of(LOCAL_VIEW, DOMAIN, GAMEPLAY, AUDIO_CONTROL, PERSISTENCE);
                case AUDIO_CONTROL -> Set.of(AUDIO_CONTROL, AUDIO);
                case AUDIO -> Set.of(AUDIO);
                case GAMEPLAY -> Set.of(GAMEPLAY, DOMAIN, PERSISTENCE);
                case PERSISTENCE -> Set.of(PERSISTENCE, DOMAIN);
                case ENTRY -> Set.of(ENTRY, OFFLINE_BOOTSTRAP, CLIENT_BOOTSTRAP, SERVER);
            };
        }
    }
}
