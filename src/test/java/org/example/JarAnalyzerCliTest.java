package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JarAnalyzerCliTest {
    @TempDir
    Path tempDir;

    @Test
    void printsSummaryAndWritesJsonToSpecifiedPath() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        Path jsonPath = tempDir.resolve("nested/sample.json");

        int status = JarAnalyzerCli.run(new String[]{"src/main/resources/sample.jar", jsonPath.toString()},
                new PrintStream(output), new PrintStream(errors));

        assertEquals(0, status);
        String printed = output.toString(StandardCharsets.UTF_8);
        assertTrue(printed.lines().anyMatch(line -> line.startsWith("class P3 extends X")
                && line.contains("depth=1") && line.contains("overrides=1")
                && line.contains("fields=") && line.contains("ABC=")));
        assertTrue(printed.lines().anyMatch(line -> line.equals("interface Y")));
        assertTrue(printed.contains("classes=8"));
        assertTrue(printed.contains("maxDepth=1"));
        assertTrue(printed.contains("avgDepth=0.625"));
        assertTrue(printed.contains("JSON report: " + jsonPath));
        assertEquals("", errors.toString(StandardCharsets.UTF_8));

        JsonNode json = new ObjectMapper().readTree(jsonPath.toFile());
        assertEquals(8, json.path("summary").path("classCount").asInt());
        assertEquals(8, json.path("classes").size());
    }

    @Test
    void writesDefaultReportWhenOnlyJarIsGiven() throws IOException {
        Path jar = tempDir.resolve("one-argument.jar");
        Files.copy(Path.of("src/main/resources/sample.jar"), jar);
        Path expectedReport = Path.of("build/reports/bytecode/one-argument.json");

        int status = JarAnalyzerCli.run(new String[]{jar.toString()},
                new PrintStream(new ByteArrayOutputStream()), new PrintStream(new ByteArrayOutputStream()));

        assertEquals(0, status);
        JsonNode json = new ObjectMapper().readTree(expectedReport.toFile());
        assertEquals(jar.toString(), json.path("jar").asText());
    }

    @Test
    void explainsMissingArgument() {
        ByteArrayOutputStream errors = new ByteArrayOutputStream();

        int status = JarAnalyzerCli.run(new String[0], new PrintStream(new ByteArrayOutputStream()),
                new PrintStream(errors));

        assertEquals(2, status);
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("Usage:"));
    }

    @Test
    void reportsUnreadableJar() {
        ByteArrayOutputStream errors = new ByteArrayOutputStream();

        int status = JarAnalyzerCli.run(new String[]{"missing.jar"},
                new PrintStream(new ByteArrayOutputStream()), new PrintStream(errors));

        assertEquals(1, status);
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("missing.jar"));
    }

    @Test
    void reportsJsonWriteFailure() throws IOException {
        Path directory = tempDir.resolve("directory.json");
        Files.createDirectory(directory);
        ByteArrayOutputStream errors = new ByteArrayOutputStream();

        int status = JarAnalyzerCli.run(new String[]{"src/main/resources/sample.jar", directory.toString()},
                new PrintStream(new ByteArrayOutputStream()), new PrintStream(errors));

        assertEquals(1, status);
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("Cannot write JSON report"));
    }

    @Test
    void reportsDirectoryInputWithoutCrashing() {
        ByteArrayOutputStream errors = new ByteArrayOutputStream();

        int status = JarAnalyzerCli.run(new String[]{Path.of("/").toString()},
                new PrintStream(new ByteArrayOutputStream()), new PrintStream(errors));

        assertEquals(1, status);
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("Cannot analyze JAR"));
    }

    @Test
    void doesNotOverwriteInputJarThroughHardLink() throws IOException {
        Path jar = tempDir.resolve("source.jar");
        Path reportAlias = tempDir.resolve("report.json");
        Files.copy(Path.of("src/main/resources/sample.jar"), jar);
        Files.createLink(reportAlias, jar);
        long originalSize = Files.size(jar);

        int status = JarAnalyzerCli.run(new String[]{jar.toString(), reportAlias.toString()},
                new PrintStream(new ByteArrayOutputStream()), new PrintStream(new ByteArrayOutputStream()));

        assertEquals(2, status);
        assertEquals(originalSize, Files.size(jar));
    }

    @Test
    void doesNotOverwriteInputJarWithReport() throws IOException {
        Path jar = tempDir.resolve("same-path.jar");
        Files.copy(Path.of("src/main/resources/sample.jar"), jar);
        long originalSize = Files.size(jar);

        int status = JarAnalyzerCli.run(new String[]{jar.toString(), jar.toString()},
                new PrintStream(new ByteArrayOutputStream()), new PrintStream(new ByteArrayOutputStream()));

        assertEquals(2, status);
        assertEquals(originalSize, Files.size(jar));
    }

    @Test
    void writesSameReportWithVisitorFlag() throws IOException {
        String jar = "src/main/resources/sample.jar";
        Path treeReport = tempDir.resolve("tree.json");
        Path visitorReport = tempDir.resolve("visitor.json");
        PrintStream output = new PrintStream(new ByteArrayOutputStream());

        assertEquals(0, JarAnalyzerCli.run(new String[]{jar, treeReport.toString()}, output, output));
        assertEquals(0, JarAnalyzerCli.run(new String[]{"--visitor", jar, visitorReport.toString()}, output, output));

        assertEquals(-1L, Files.mismatch(treeReport, visitorReport));
    }
}
