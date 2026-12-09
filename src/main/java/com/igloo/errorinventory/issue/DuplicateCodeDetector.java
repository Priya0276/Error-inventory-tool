
package com.igloo.errorinventory.issue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import com.igloo.errorinventory.model.ErrorCodeEntry;
import com.igloo.errorinventory.model.IssueEntry;

public class DuplicateCodeDetector {

    private static final String DIFFERENT_ERROR_CODES_SAME_MESSAGE =
            "DIFFERENT_ERROR_CODES_SAME_MESSAGE";

    private static final String SAME_ERROR_CODE_DIFFERENT_MESSAGES =
            "SAME_ERROR_CODE_DIFFERENT_MESSAGES";

    private static final Comparator<String> NULLABLE_STRING_ORDER =
            Comparator.nullsFirst(Comparator.naturalOrder());

    public List<IssueEntry> detect(List<ErrorCodeEntry> entries) {

        List<IssueEntry> issues = new ArrayList<>();

        Map<String, Map<String, List<ErrorCodeEntry>>> entriesByMessage =
                new TreeMap<>();
        Map<String, Map<String, List<ErrorCodeEntry>>> entriesByCode =
                new TreeMap<>(NULLABLE_STRING_ORDER);

        for (ErrorCodeEntry entry : entries) {

            String originalMessage = entry.getErrorMessage();

            if (originalMessage == null || originalMessage.isBlank()) {
                continue;
            }

            String normalizedMessage = originalMessage.strip();
            String codeValue = entry.getCodeValue();

            entriesByMessage.computeIfAbsent(
                    normalizedMessage,
                    key -> new TreeMap<>(NULLABLE_STRING_ORDER)
            ).computeIfAbsent(
                    codeValue,
                    key -> new ArrayList<>()
            ).add(entry);

            entriesByCode.computeIfAbsent(
                    codeValue,
                    key -> new TreeMap<>()
            ).computeIfAbsent(
                    normalizedMessage,
                    key -> new ArrayList<>()
            ).add(entry);
        }

        detectDifferentCodesForSameMessage(entriesByMessage, issues);
        detectDifferentMessagesForSameCode(entriesByCode, issues);

        return issues;
    }

    private void detectDifferentCodesForSameMessage(
            Map<String, Map<String, List<ErrorCodeEntry>>> entriesByMessage,
            List<IssueEntry> issues) {

        for (Map.Entry<String, Map<String, List<ErrorCodeEntry>>> messageGroup :
                entriesByMessage.entrySet()) {

            if (messageGroup.getValue().size() < 2) {
                continue;
            }

            List<String> mappings = new ArrayList<>();
            List<ErrorCodeEntry> contributingEntries = new ArrayList<>();

            for (Map.Entry<String, List<ErrorCodeEntry>> codeGroup :
                    messageGroup.getValue().entrySet()) {

                mappings.add(
                        "code " + display(codeGroup.getKey())
                                + " at "
                                + sourceDetails(codeGroup.getValue())
                );
                contributingEntries.addAll(codeGroup.getValue());
            }

            String details =
                    "Error message after trimming "
                    + display(messageGroup.getKey())
                    + " is associated with different error-code values: "
                    + String.join("; ", mappings);

            issues.add(createIssue(
                    DIFFERENT_ERROR_CODES_SAME_MESSAGE,
                    details,
                    contributingEntries
            ));
        }
    }

    private void detectDifferentMessagesForSameCode(
            Map<String, Map<String, List<ErrorCodeEntry>>> entriesByCode,
            List<IssueEntry> issues) {

        for (Map.Entry<String, Map<String, List<ErrorCodeEntry>>> codeGroup :
                entriesByCode.entrySet()) {

            if (codeGroup.getValue().size() < 2) {
                continue;
            }

            List<String> mappings = new ArrayList<>();
            List<ErrorCodeEntry> contributingEntries = new ArrayList<>();

            for (Map.Entry<String, List<ErrorCodeEntry>> messageGroup :
                    codeGroup.getValue().entrySet()) {

                mappings.add(
                        "message after trimming "
                                + display(messageGroup.getKey())
                                + " at "
                                + sourceDetails(messageGroup.getValue())
                );
                contributingEntries.addAll(messageGroup.getValue());
            }

            String details =
                    "Error-code value " + display(codeGroup.getKey())
                            + " is associated with different non-empty "
                            + "error messages: "
                            + String.join("; ", mappings);

            issues.add(createIssue(
                    SAME_ERROR_CODE_DIFFERENT_MESSAGES,
                    details,
                    contributingEntries
            ));
        }
    }

    private IssueEntry createIssue(
            String issueType,
            String details,
            List<ErrorCodeEntry> entries) {

        ErrorCodeEntry representative = entries.stream()
                .min(Comparator
                        .comparing(
                                ErrorCodeEntry::getRepo,
                                NULLABLE_STRING_ORDER
                        )
                        .thenComparing(
                                ErrorCodeEntry::getFile,
                                NULLABLE_STRING_ORDER
                        ))
                .orElseThrow();

        return new IssueEntry(
                representative.getRepo(),
                issueType,
                details,
                representative.getFile()
        );
    }

    private String sourceDetails(List<ErrorCodeEntry> entries) {

        TreeSet<String> sources = new TreeSet<>();

        for (ErrorCodeEntry entry : entries) {
            sources.add(
                    "repository " + display(entry.getRepo())
                            + ", file " + display(entry.getFile())
                            + ", original message "
                            + display(entry.getErrorMessage())
            );
        }

        return String.join(", ", sources);
    }

    private String display(String value) {
        return "\"" + (value == null ? "null" : value) + "\"";
    }
}
