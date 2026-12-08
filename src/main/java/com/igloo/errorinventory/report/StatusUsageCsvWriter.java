
package com.igloo.errorinventory.report;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.igloo.errorinventory.model.StatusUsageEntry;

public class StatusUsageCsvWriter {

    public void write(
            List<StatusUsageEntry> entries,
            Path outputDirectory) throws IOException {

        Files.createDirectories(outputDirectory);

        String repositoryName = outputDirectory.getFileName().toString();
        Path csvFile = outputDirectory.resolve(
                repositoryName + "_status_usage.csv"
        );

        // Group by repository and HTTP status.
        Map<String, Map<String, Integer>> counts = new TreeMap<>();

        for (StatusUsageEntry entry : entries) {

            counts.computeIfAbsent(
                    entry.getRepo(),
                    key -> new TreeMap<>()
            ).merge(
                    entry.getStatusValue(),
                    1,
                    Integer::sum
            );
        }

        try (BufferedWriter writer = Files.newBufferedWriter(
                csvFile,
                StandardCharsets.UTF_8)) {

            writer.write("repo,status_value,count");
            writer.newLine();

            for (Map.Entry<String, Map<String, Integer>> repoEntry :
                    counts.entrySet()) {

                for (Map.Entry<String, Integer> statusEntry :
                        repoEntry.getValue().entrySet()) {

                    writer.write(
                            escapeCsv(repoEntry.getKey()) + ","
                            + escapeCsv(statusEntry.getKey()) + ","
                            + statusEntry.getValue()
                    );

                    writer.newLine();
                }
            }
        }
    }

    private String escapeCsv(String value) {

        if (value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r")) {

            value = value.replace("\"", "\"\"");
            return "\"" + value + "\"";
        }

        return value;
    }
}
