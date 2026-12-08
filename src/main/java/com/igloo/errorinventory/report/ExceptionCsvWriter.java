
package com.igloo.errorinventory.report;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.igloo.errorinventory.model.ExceptionEntry;

public class ExceptionCsvWriter {

    public void write(List<ExceptionEntry> entries, Path outputDirectory)
            throws IOException {

        Files.createDirectories(outputDirectory);

        String repositoryName = outputDirectory.getFileName().toString();
        Path csvFile = outputDirectory.resolve(
                repositoryName + "_exceptions.csv"
        );

        try (BufferedWriter writer = Files.newBufferedWriter(
                csvFile, StandardCharsets.UTF_8)) {

            writer.write("repo,exception_class,file");
            writer.newLine();

            for (ExceptionEntry entry : entries) {

                writer.write(
                        escapeCsv(entry.getRepo()) + ","
                        + escapeCsv(entry.getExceptionClass()) + ","
                        + escapeCsv(entry.getFile())
                );

                writer.newLine();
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
