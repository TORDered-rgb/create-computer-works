package com.computerworks.powergrid;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

/**
 * The NeoForge test loader cannot link Power Grid classes with this mod, so the
 * network solve runs in a child JVM that loads both on one classloader.
 */
class OutputNetworkTest {
    @Test
    void bakedHighOutputIntoTenKilohmReachesTheRail() throws Exception {
        String classpath = System.getProperty("computerworks.networkProbeClasspath");
        assertTrue(classpath != null && !classpath.isBlank(), "network probe classpath was not provided");
        Process process = new ProcessBuilder(
                PathOfJava(),
                "-cp",
                classpath,
                "com.computerworks.powergrid.OutputNetworkProbe"
        ).redirectErrorStream(true).start();
        String output;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            output = reader.lines().reduce("", (left, right) -> left + right + "\n");
        }
        assertTrue(process.waitFor(60, TimeUnit.SECONDS), "network probe timed out\n" + output);
        assertTrue(process.exitValue() == 0, output);
        double volts = Double.NaN;
        for (String line : output.split("\n")) {
            if (line.startsWith("VOUT=")) {
                volts = Double.parseDouble(line.substring("VOUT=".length()));
            }
        }
        System.out.print(output);
        assertTrue(volts > 14.5, "high output into 10 kOhm was " + volts + " V\n" + output);
    }

    private static String PathOfJava() {
        return ProcessHandle.current().info().command().orElse("java");
    }
}
