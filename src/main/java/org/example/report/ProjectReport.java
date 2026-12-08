package org.example.report;

import java.util.List;

public record ProjectReport(String jar, ProjectSummary summary, List<ClassReport> classes) {
    public ProjectReport {
        classes = List.copyOf(classes);
    }
}
