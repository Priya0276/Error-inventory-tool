
package com.igloo.errorinventory.report;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.igloo.errorinventory.model.HandlerEntry;

public class HandlerCsvWriter {

    public void write(List<HandlerEntry> entries, Path outputDirectory)
            throws IOException {

        Files.createDirectories(outputDirectory);

        String repositoryName = outputDirectory.getFileName().toString();
        Path outputFile = outputDirectory.resolve(
                repositoryName + "_handlers.csv"
        );

        try (BufferedWriter writer = Files.newBufferedWriter(
                outputFile, StandardCharsets.UTF_8)) {

            writer.write("repo,advisory_class,exception_class");
            writer.newLine();

            for (HandlerEntry entry : entries) {

                writer.write(
                        escapeCsv(entry.getRepo()) + ","
                        + escapeCsv(entry.getAdvisoryClass()) + ","
                        + escapeCsv(entry.getExceptionClass())
                );

                writer.newLine();
            }
        }
    }

    private String escapeCsv(String value) {

        if (value == null) {
            return "";
        }

        if (value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r")) {

            return "\"" + value.replace("\"", "\"\"") + "\"";
        }

        return value;
    }
}
