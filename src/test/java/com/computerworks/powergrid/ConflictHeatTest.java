package com.computerworks.powergrid;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

class ConflictHeatTest {
    @Test
    void conflictHeatsAndAGlitchDoesNot() throws Exception {
        String classpath = System.getProperty("computerworks.networkProbeClasspath");
        assertTrue(classpath != null && !classpath.isBlank(), "network probe classpath was not provided");
        Process process = new ProcessBuilder(
                ProcessHandle.current().info().command().orElse("java"),
                "-cp",
                classpath,
                "com.computerworks.powergrid.ConflictHeatProbe"
        ).redirectErrorStream(true).start();
        String output;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            output = reader.lines().reduce("", (left, right) -> left + right + "\n");
        }
        assertTrue(process.waitFor(90, TimeUnit.SECONDS), "heat probe timed out\n" + output);
        System.out.print(output);
        assertTrue(process.exitValue() == 0, output);
        assertTrue(output.contains("BURN_TICK="), output);
    }
}
