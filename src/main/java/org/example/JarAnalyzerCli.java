package org.example;

import org.example.analyzer.ClassInfo;
import org.example.analyzer.JarClassScanner;
import org.example.report.ConsoleReportPrinter;
import org.example.report.JsonReportWriter;
import org.example.report.ProjectReport;
import org.example.report.ProjectReportBuilder;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.InvalidPathException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class JarAnalyzerCli {

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) {
            System.exit(status);
        }
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length < 1 || args.length > 2 || args[0].isBlank()
                || (args.length == 2 && args[1].isBlank())) {
            err.println("Usage: <jar-file> [report.json]");
            return 2;
        }

        Path jarPath;
        Path reportPath;
        try {
            jarPath = Path.of(args[0]);
            reportPath = args.length == 2 ? Path.of(args[1]) : defaultReportPath(jarPath);
        } catch (InvalidPathException e) {
            err.println("Invalid path: " + e.getMessage());
            return 2;
        }
        if (jarPath.toAbsolutePath().normalize().equals(reportPath.toAbsolutePath().normalize())) {
            err.println("JSON report path must differ from input JAR path");
            return 2;
        }

        List<ClassInfo> classes;
        ProjectReport report;
        try {
            classes = new JarClassScanner().scan(jarPath);
            report = new ProjectReportBuilder().build(jarPath, classes);
        } catch (IOException | IllegalArgumentException e) {
            err.println("Cannot analyze JAR " + jarPath + ": " + e.getMessage());
            return 1;
        }

        try {
            if (Files.exists(reportPath) && Files.isSameFile(jarPath, reportPath)) {
                err.println("JSON report path must differ from input JAR path");
                return 2;
            }
            new JsonReportWriter().write(report, reportPath);
        } catch (IOException e) {
            err.println("Cannot write JSON report " + reportPath + ": " + e.getMessage());
            return 1;
        }

        new ConsoleReportPrinter().print(classes, report, out);
        out.println("JSON report: " + reportPath);
        return 0;
    }

    private static Path defaultReportPath(Path jarPath) {
        Path name = jarPath.getFileName();
        String fileName = name == null ? "report" : name.toString();
        String baseName = fileName.endsWith(".jar")
                ? fileName.substring(0, fileName.length() - 4) : fileName;
        return Path.of("build", "reports", "bytecode", baseName + ".json");
    }
}
