package client.bootstrap;

import javax.swing.SwingUtilities;

public final class OnlineDesktopApplication {
    private OnlineDesktopApplication() {
    }

    public static void launch() {
        SwingUtilities.invokeLater(() -> new OnlineClientCoordinator().show());
    }
}
