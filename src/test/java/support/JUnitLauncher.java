package support;

import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.Launcher;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;

public final class JUnitLauncher {
    private JUnitLauncher() {
    }

    public static void main(String[] args) {
        LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
                .selectors(DiscoverySelectors.selectPackage("controller"),
                        DiscoverySelectors.selectPackage("model"))
                .build();
        Launcher launcher = LauncherFactory.create();
        SummaryGeneratingListener summaryListener = new SummaryGeneratingListener();
        launcher.registerTestExecutionListeners(summaryListener);
        launcher.execute(request);
        var summary = summaryListener.getSummary();
        summary.getFailures().forEach(failure -> failure.getException().printStackTrace());
        System.out.println("JUNIT_REGRESSION_OK: " + summary.getTestsSucceededCount()
                + " tests passed, " + summary.getTestsFailedCount() + " failed");
        if (summary.getTestsFailedCount() > 0) throw new AssertionError("JUnit regression failed");
    }
}
