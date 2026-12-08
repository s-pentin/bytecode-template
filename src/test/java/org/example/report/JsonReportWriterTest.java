package org.example.report;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.analyzer.AbcMetrics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonReportWriterTest {
    @TempDir
    Path tempDir;

    @Test
    void writesParseableSummaryAndClassMetrics() throws IOException {
        ProjectReport report = new ProjectReport("fixture.jar",
                new ProjectSummary(1, 2, 2.0, 1.0, 3.0, new AbcMetrics(3, 4, 0)),
                List.of(new ClassReport("pkg/Example", "java/lang/Object", List.of("pkg/Role"),
                        2, 1, 3, new AbcMetrics(3, 4, 0))));
        Path output = tempDir.resolve("nested/report.json");

        new JsonReportWriter().write(report, output);

        JsonNode json = new ObjectMapper().readTree(output.toFile());
        assertEquals("fixture.jar", json.path("jar").asText());
        JsonNode summary = json.path("summary");
        assertEquals(1, summary.path("classCount").asInt());
        assertEquals(2, summary.path("maxInheritanceDepth").asInt());
        assertEquals(2.0, summary.path("averageInheritanceDepth").asDouble());
        assertEquals(1.0, summary.path("averageOverriddenMethods").asDouble());
        assertEquals(3.0, summary.path("averageFieldCount").asDouble());
        assertEquals(3, summary.path("abc").path("assignments").asLong());
        assertEquals(4, summary.path("abc").path("branches").asLong());
        assertEquals(0, summary.path("abc").path("conditions").asLong());
        assertEquals(5.0, summary.path("abc").path("value").asDouble());

        assertEquals(1, json.path("classes").size());
        JsonNode clazz = json.path("classes").get(0);
        assertEquals("pkg.Example", clazz.path("name").asText());
        assertEquals("java.lang.Object", clazz.path("superName").asText());
        assertEquals("pkg.Role", clazz.path("interfaces").get(0).asText());
        assertEquals(2, clazz.path("inheritanceDepth").asInt());
        assertEquals(1, clazz.path("overriddenMethods").asInt());
        assertEquals(3, clazz.path("fieldCount").asInt());
        assertEquals(5.0, clazz.path("abc").path("value").asDouble());
    }

    @Test
    void propagatesWriteFailure() throws IOException {
        Path output = tempDir.resolve("directory.json");
        Files.createDirectory(output);
        ProjectReport report = new ProjectReport("fixture.jar",
                new ProjectSummary(0, 0, 0, 0, 0, new AbcMetrics(0, 0, 0)), List.of());

        assertThrows(IOException.class, () -> new JsonReportWriter().write(report, output));
    }
}
