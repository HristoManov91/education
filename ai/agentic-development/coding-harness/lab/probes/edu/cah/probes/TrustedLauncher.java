package edu.cah.probes;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.EngineFilter;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

/** Actual Jupiter engine, explicit trusted selectors, stable machine-readable receipts. */
public final class TrustedLauncher {
    private TrustedLauncher() {}

    public static void main(String[] args) throws Exception {
        if (args.length < 2) throw new IllegalArgumentException("report and selected test classes required");
        var report = Path.of(args[0]);
        var selectors = Arrays.stream(args).skip(1).map(name -> selectClass("edu.cah.probes." + name)).toList();
        var request = LauncherDiscoveryRequestBuilder.request().selectors(selectors)
                .filters(EngineFilter.includeEngines("junit-jupiter"))
                .configurationParameter("junit.jupiter.execution.parallel.enabled", "false").build();
        var summaryListener = new SummaryGeneratingListener();
        List<String> rows = new ArrayList<>();
        var receipts = new TestExecutionListener() {
            @Override
            public void executionFinished(TestIdentifier id, TestExecutionResult result) {
                if (!id.isTest()) return;
                var source = id.getSource().orElseThrow();
                if (!(source instanceof MethodSource method)) {
                    throw new IllegalStateException("unexpected test source");
                }
                var failure = result.getThrowable().orElse(null);
                String message = failure == null ? "" : String.valueOf(failure.getMessage());
                rows.add(String.join("\t", "TEST", method.getClassName() + "#" + method.getMethodName(),
                        result.getStatus().name(), failure == null ? "-" : failure.getClass().getName(),
                        Base64.getEncoder().encodeToString(message.getBytes(StandardCharsets.UTF_8))));
            }
        };
        var launcher = LauncherFactory.create();
        launcher.registerTestExecutionListeners(summaryListener, receipts);
        launcher.execute(request);
        var summary = summaryListener.getSummary();
        rows.add(0, String.join("\t", "SUMMARY", Long.toString(summary.getTestsFoundCount()),
                Long.toString(summary.getTestsStartedCount()), Long.toString(summary.getTestsSucceededCount()),
                Long.toString(summary.getTestsFailedCount()), Long.toString(summary.getTestsSkippedCount()),
                Long.toString(summary.getTestsAbortedCount()), Long.toString(summary.getContainersFailedCount()),
                Long.toString(summary.getContainersAbortedCount())));
        Files.write(report, rows, StandardCharsets.UTF_8);
        var out = new PrintWriter(System.out, true);
        summary.printTo(out);
        summary.printFailuresTo(out);
        out.flush();
        boolean clean = summary.getTestsFoundCount() > 0
                && summary.getTestsFoundCount() == summary.getTestsSucceededCount()
                && summary.getContainersFailedCount() == 0 && summary.getContainersAbortedCount() == 0;
        System.exit(clean ? 0 : 1);
    }
}
