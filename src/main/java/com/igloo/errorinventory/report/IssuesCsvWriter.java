
package com.igloo.errorinventory.report;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.igloo.errorinventory.model.IssueEntry;

public class IssuesCsvWriter {

    public void write(
            List<IssueEntry> issues,
            Path outputDirectory) throws IOException {

        Files.createDirectories(outputDirectory);

        String repositoryName = outputDirectory.getFileName().toString();
        Path csvFile = outputDirectory.resolve(
                repositoryName + "_issues.csv"
        );

        List<IssueEntry> sortedIssues = new ArrayList<>(issues);

        sortedIssues.sort(
                Comparator.comparing(IssueEntry::getRepo)
                        .thenComparing(IssueEntry::getIssueType)
                        .thenComparing(IssueEntry::getFile)
                        .thenComparing(IssueEntry::getDetails)
        );

        try (BufferedWriter writer = Files.newBufferedWriter(
                csvFile,
                StandardCharsets.UTF_8)) {

            writer.write("repo,issue_type,details,file");
            writer.newLine();

            for (IssueEntry issue : sortedIssues) {

                writer.write(
                        escapeCsv(issue.getRepo()) + ","
                        + escapeCsv(issue.getIssueType()) + ","
                        + escapeCsv(issue.getDetails()) + ","
                        + escapeCsv(issue.getFile())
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
