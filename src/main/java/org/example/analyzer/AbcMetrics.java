package org.example.analyzer;

public record AbcMetrics(long assignments, long branches, long conditions) {

    public double value() {
        return Math.sqrt((double) assignments * assignments
                + (double) branches * branches
                + (double) conditions * conditions);
    }
}
