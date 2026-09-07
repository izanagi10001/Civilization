package support;

import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.engine.discovery.PackageNameFilter;
import org.junit.platform.launcher.Launcher;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;

import java.nio.file.Path;
import java.util.Set;

public final class JUnitLauncher {
    private JUnitLauncher() {
    }

    public static void main(String[] args) throws Exception {
        Path testClasses = Path.of(JUnitLauncher.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI());
        LauncherDiscoveryRequestBuilder builder = LauncherDiscoveryRequestBuilder.request()
                .selectors(DiscoverySelectors.selectClasspathRoots(Set.of(testClasses)));
        if (args.length > 0) builder.filters(PackageNameFilter.includePackageNames(args));
        LauncherDiscoveryRequest request = builder.build();
        Launcher launcher = LauncherFactory.create();
        SummaryGeneratingListener summaryListener = new SummaryGeneratingListener();
        launcher.registerTestExecutionListeners(summaryListener);
        launcher.execute(request);
        var summary = summaryListener.getSummary();
        summary.getFailures().forEach(failure -> failure.getException().printStackTrace());
        boolean successful = summary.getTestsSucceededCount() > 0 && summary.getTotalFailureCount() == 0
                && summary.getTestsAbortedCount() == 0 && summary.getContainersAbortedCount() == 0;
        System.out.println((successful ? "JUNIT_REGRESSION_OK: " : "JUNIT_REGRESSION_FAILED: ")
                + summary.getTestsSucceededCount()
                + " tests passed, " + summary.getTestsFailedCount() + " failed");
        if (!successful) {
            throw new AssertionError("JUnit regression failed or did not complete");
        }
    }
}
