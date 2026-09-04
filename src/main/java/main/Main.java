package main;

import client.bootstrap.OnlineDesktopApplication;
import offline.bootstrap.OfflineDesktopApplication;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        OfflineDesktopApplication.launch(OnlineDesktopApplication::launch);
    }
}
