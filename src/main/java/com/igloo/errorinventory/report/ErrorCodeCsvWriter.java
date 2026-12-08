
package com.igloo.errorinventory.report;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.igloo.errorinventory.model.ErrorCodeEntry;

public class ErrorCodeCsvWriter {

    public void write(List<ErrorCodeEntry> entries, Path outputDirectory)
            throws IOException {

        Files.createDirectories(outputDirectory);

        String repositoryName = outputDirectory.getFileName().toString();
        Path csvFile = outputDirectory.resolve(
                repositoryName + "_error_codes.csv"
        );

        try (BufferedWriter writer = Files.newBufferedWriter(
                csvFile, StandardCharsets.UTF_8)) {

            writer.write(
                    "repo,enum_class,file,entry_name,code_value,error_message"
            );
            writer.newLine();

            for (ErrorCodeEntry entry : entries) {
                writer.write(
                        escapeCsv(entry.getRepo()) + ","
                        + escapeCsv(entry.getEnumClass()) + ","
                        + escapeCsv(entry.getFile()) + ","
                        + escapeCsv(entry.getEntryName()) + ","
                        + escapeCsv(entry.getCodeValue()) + ","
                        + escapeCsv(entry.getErrorMessage())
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

            value = value.replace("\"", "\"\"");
            return "\"" + value + "\"";
        }

        return value;
    }
}
