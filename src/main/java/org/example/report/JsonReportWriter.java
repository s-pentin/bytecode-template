package org.example.report;

import com.fasterxml.jackson.core.JsonEncoding;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import org.example.analyzer.AbcMetrics;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class JsonReportWriter {
    public void write(ProjectReport report, Path outputPath) throws IOException {
        Path parent = outputPath.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        try (OutputStream output = Files.newOutputStream(outputPath);
             JsonGenerator json = new JsonFactory().createGenerator(output, JsonEncoding.UTF8)) {
            json.useDefaultPrettyPrinter();
            json.writeStartObject();
            json.writeStringField("jar", report.jar());
            writeSummary(json, report.summary());
            json.writeArrayFieldStart("classes");
            for (ClassReport clazz : report.classes()) {
                writeClass(json, clazz);
            }
            json.writeEndArray();
            json.writeEndObject();
        }
    }

    private void writeSummary(JsonGenerator json, ProjectSummary summary) throws IOException {
        json.writeObjectFieldStart("summary");
        json.writeNumberField("classCount", summary.classCount());
        json.writeNumberField("maxInheritanceDepth", summary.maxInheritanceDepth());
        json.writeNumberField("averageInheritanceDepth", summary.averageInheritanceDepth());
        json.writeNumberField("averageOverriddenMethods", summary.averageOverriddenMethods());
        json.writeNumberField("averageFieldCount", summary.averageFieldCount());
        writeAbc(json, summary.abc());
        json.writeEndObject();
    }

    private void writeClass(JsonGenerator json, ClassReport clazz) throws IOException {
        json.writeStartObject();
        json.writeStringField("name", displayName(clazz.name()));
        if (clazz.superName() == null) {
            json.writeNullField("superName");
        } else {
            json.writeStringField("superName", displayName(clazz.superName()));
        }
        json.writeArrayFieldStart("interfaces");
        for (String name : clazz.interfaces()) {
            json.writeString(displayName(name));
        }
        json.writeEndArray();
        json.writeNumberField("inheritanceDepth", clazz.inheritanceDepth());
        json.writeNumberField("overriddenMethods", clazz.overriddenMethods());
        json.writeNumberField("fieldCount", clazz.fieldCount());
        writeAbc(json, clazz.abc());
        json.writeEndObject();
    }

    private void writeAbc(JsonGenerator json, AbcMetrics abc) throws IOException {
        json.writeObjectFieldStart("abc");
        json.writeNumberField("assignments", abc.assignments());
        json.writeNumberField("branches", abc.branches());
        json.writeNumberField("conditions", abc.conditions());
        json.writeNumberField("value", abc.value());
        json.writeEndObject();
    }

    private String displayName(String internalName) {
        return internalName.replace('/', '.');
    }
}
