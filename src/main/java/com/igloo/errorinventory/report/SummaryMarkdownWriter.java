
package com.igloo.errorinventory.report;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.igloo.errorinventory.model.IssueEntry;

public class SummaryMarkdownWriter {

    public void write(
            String repositoryName,
            int javaFilesScanned,
            int successfullyParsed,
            int failedToParse,
            int errorCodeEntries,
            int exceptions,
            int handlers,
            int httpStatusUsages,
            List<IssueEntry> issues,
            Path outputDirectory) throws IOException {

        StringBuilder summary = new StringBuilder();

        summary.append("# Error Inventory Summary\n\n");

        summary.append("## Repository\n");
        summary.append(repositoryName).append("\n\n");

        summary.append("## Scan Statistics\n");
        summary.append("- Java files scanned: ")
                .append(javaFilesScanned).append("\n");
        summary.append("- Successfully parsed: ")
                .append(successfullyParsed).append("\n");
        summary.append("- Failed to parse: ")
                .append(failedToParse).append("\n\n");

        summary.append("## Extraction Statistics\n");
        summary.append("- Error-code entries: ")
                .append(errorCodeEntries).append("\n");
        summary.append("- Exceptions: ")
                .append(exceptions).append("\n");
        summary.append("- Exception handlers: ")
                .append(handlers).append("\n");
        summary.append("- HTTP status usages: ")
                .append(httpStatusUsages).append("\n\n");

        summary.append("## Issue Summary\n");
        appendIssueCount(summary, issues,
                "DUPLICATE_CODE", "Duplicate codes");
        appendIssueCount(summary, issues,
                "ENTRY_VALUE_MISMATCH", "Entry value mismatches");
        appendIssueCount(summary, issues,
                "ENUM_ENTRY_SET_MISMATCH", "Enum entry-set mismatches");
        appendIssueCount(summary, issues,
                "NON_CONFORMING_CODE_PATTERN",
                "Non-conforming code patterns");
        appendIssueCount(summary, issues,
                "INCONSISTENT_ENUM_NAMING",
                "Inconsistent enum naming");
        appendIssueCount(summary, issues,
                "EXCEPTION_WITHOUT_HANDLER",
                "Exceptions without handlers");
        appendIssueCount(summary, issues,
                "HANDLER_EXCEPTION_UNDEFINED",
                "Undefined handler exceptions");

        Files.createDirectories(outputDirectory);

        String repositoryFolderName =
                outputDirectory.getFileName().toString();

        Path summaryFile = outputDirectory.resolve(
                repositoryFolderName + "_summary.md"
        );

        Files.writeString(
                summaryFile,
                summary.toString(),
                StandardCharsets.UTF_8
        );
    }

    private void appendIssueCount(
            StringBuilder summary,
            List<IssueEntry> issues,
            String issueType,
            String label) {

        long count = issues.stream()
                .filter(issue ->
                        issueType.equals(issue.getIssueType()))
                .count();

        summary.append("- ")
                .append(label)
                .append(": ")
                .append(count)
                .append("\n");
    }
}
