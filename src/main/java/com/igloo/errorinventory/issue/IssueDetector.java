
package com.igloo.errorinventory.issue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.igloo.errorinventory.model.ErrorCodeEntry;
import com.igloo.errorinventory.model.ExceptionEntry;
import com.igloo.errorinventory.model.HandlerEntry;
import com.igloo.errorinventory.model.IssueEntry;

public class IssueDetector {

    public List<IssueEntry> detectAll(
            List<ErrorCodeEntry> errorCodes,
            List<ExceptionEntry> exceptions,
            List<HandlerEntry> handlers) {

        List<IssueEntry> issues = new ArrayList<>();

        // Rule 1: Duplicate code values within the same enum.
        issues.addAll(new DuplicateCodeDetector().detect(errorCodes));

        // Rule 2: Same entry name mapped to different values across repos.
        detectEntryNameConflicts(errorCodes, issues);

        // Rule 3: Same enum class with different entry sets across repos.
        detectEnumDifferences(errorCodes, issues);

        // Rule 4: Error codes that do not follow the dominant pattern.
        detectCodePatterns(errorCodes, issues);

        // Rule 5: Inconsistent naming styles within an enum.
        detectNamingStyles(errorCodes, issues);

        // Rule 6: Exception-handler consistency.
        detectExceptionHandlerConsistency(
                exceptions,
                handlers,
                issues
        );

        // Ensure deterministic output.
        issues.sort(
                Comparator.comparing(IssueEntry::getRepo)
                        .thenComparing(IssueEntry::getIssueType)
                        .thenComparing(IssueEntry::getFile)
                        .thenComparing(IssueEntry::getDetails)
        );

        return issues;
    }

    // ---------------------------------------------------------
    // RULE 2: Same entry name mapped to different values
    // across repositories.
    // ---------------------------------------------------------

    private void detectEntryNameConflicts(
            List<ErrorCodeEntry> entries,
            List<IssueEntry> issues) {

        Map<String, Map<String, Set<String>>> grouped =
                new TreeMap<>();

        Map<String, Map<String, String>> files =
                new TreeMap<>();

        for (ErrorCodeEntry entry : entries) {

            grouped.computeIfAbsent(
                    entry.getEntryName(),
                    key -> new TreeMap<>()
            ).computeIfAbsent(
                    entry.getRepo(),
                    key -> new TreeSet<>()
            ).add(entry.getCodeValue());

            files.computeIfAbsent(
                    entry.getEntryName(),
                    key -> new TreeMap<>()
            ).putIfAbsent(
                    entry.getRepo(),
                    entry.getFile()
            );
        }

        for (Map.Entry<String, Map<String, Set<String>>> group :
                grouped.entrySet()) {

            Map<String, Set<String>> repoValues = group.getValue();

            if (repoValues.size() < 2) {
                continue;
            }

            Set<String> allValues = new TreeSet<>();

            for (Set<String> values : repoValues.values()) {
                allValues.addAll(values);
            }

            if (allValues.size() <= 1) {
                continue;
            }

            StringBuilder details = new StringBuilder();

            for (Map.Entry<String, Set<String>> repoEntry :
                    repoValues.entrySet()) {

                if (details.length() > 0) {
                    details.append("; ");
                }

                details.append(repoEntry.getKey())
                        .append(" = ")
                        .append(repoEntry.getValue());
            }

            for (String repository : repoValues.keySet()) {

                issues.add(new IssueEntry(
                        repository,
                        "ENTRY_VALUE_MISMATCH",
                        "Entry " + group.getKey()
                                + " has different code values across repositories: "
                                + details,
                        files.get(group.getKey()).get(repository)
                ));
            }
        }
    }

    // ---------------------------------------------------------
    // RULE 3: Same enum class with different entry sets
    // across repositories.
    // ---------------------------------------------------------

    private void detectEnumDifferences(
            List<ErrorCodeEntry> entries,
            List<IssueEntry> issues) {

        Map<String, Map<String, Set<String>>> grouped =
                new TreeMap<>();

        Map<String, Map<String, String>> files =
                new TreeMap<>();

        for (ErrorCodeEntry entry : entries) {

            grouped.computeIfAbsent(
                    entry.getEnumClass(),
                    key -> new TreeMap<>()
            ).computeIfAbsent(
                    entry.getRepo(),
                    key -> new TreeSet<>()
            ).add(entry.getEntryName());

            files.computeIfAbsent(
                    entry.getEnumClass(),
                    key -> new TreeMap<>()
            ).putIfAbsent(
                    entry.getRepo(),
                    entry.getFile()
            );
        }

        for (Map.Entry<String, Map<String, Set<String>>> group :
                grouped.entrySet()) {

            Map<String, Set<String>> repoEntries = group.getValue();

            if (repoEntries.size() < 2) {
                continue;
            }

            Set<String> distinctEntrySets = new TreeSet<>();

            for (Set<String> entriesForRepo : repoEntries.values()) {
                distinctEntrySets.add(entriesForRepo.toString());
            }

            if (distinctEntrySets.size() <= 1) {
                continue;
            }

            StringBuilder details = new StringBuilder();

            for (Map.Entry<String, Set<String>> repoEntry :
                    repoEntries.entrySet()) {

                if (details.length() > 0) {
                    details.append("; ");
                }

                details.append(repoEntry.getKey())
                        .append(" = ")
                        .append(repoEntry.getValue());
            }

            for (String repository : repoEntries.keySet()) {

                issues.add(new IssueEntry(
                        repository,
                        "ENUM_ENTRY_SET_MISMATCH",
                        "Enum " + group.getKey()
                                + " has different entry sets across repositories: "
                                + details,
                        files.get(group.getKey()).get(repository)
                ));
            }
        }
    }

    // ---------------------------------------------------------
    // RULE 4: Error-code pattern consistency.
    // ---------------------------------------------------------

    private void detectCodePatterns(
            List<ErrorCodeEntry> entries,
            List<IssueEntry> issues) {

        Map<String, Integer> patternCounts = new TreeMap<>();

        Map<ErrorCodeEntry, String> entryPatterns =
                new java.util.IdentityHashMap<>();

        for (ErrorCodeEntry entry : entries) {

            String pattern = getCodePattern(entry.getCodeValue());

            if (pattern == null) {
                continue;
            }

            entryPatterns.put(entry, pattern);

            patternCounts.merge(
                    pattern,
                    1,
                    Integer::sum
            );
        }

        if (patternCounts.isEmpty()) {
            return;
        }

        int highestCount = 0;
        String dominantPattern = null;
        boolean tied = false;

        for (Map.Entry<String, Integer> pattern :
                patternCounts.entrySet()) {

            if (pattern.getValue() > highestCount) {

                highestCount = pattern.getValue();
                dominantPattern = pattern.getKey();
                tied = false;

            } else if (pattern.getValue() == highestCount) {

                tied = true;
            }
        }

        // Do not report deviations if there is no unique dominant pattern.
        if (tied) {
            return;
        }

        for (Map.Entry<ErrorCodeEntry, String> entry :
                entryPatterns.entrySet()) {

            if (!entry.getValue().equals(dominantPattern)) {

                ErrorCodeEntry codeEntry = entry.getKey();

                issues.add(new IssueEntry(
                        codeEntry.getRepo(),
                        "NON_CONFORMING_CODE_PATTERN",
                        "Code value " + codeEntry.getCodeValue()
                                + " follows pattern " + entry.getValue()
                                + " instead of dominant pattern "
                                + dominantPattern,
                        codeEntry.getFile()
                ));
            }
        }
    }

    private String getCodePattern(String code) {

        if (code == null || code.isBlank()) {
            return null;
        }

        // Example: IMS010 -> IMS + 3 digits
        Matcher matcher = Pattern.compile(
                "^([A-Za-z]+)([0-9]+)$"
        ).matcher(code);

        if (matcher.matches()) {

            return matcher.group(1).toUpperCase()
                    + "_"
                    + matcher.group(2).length()
                    + "_DIGITS";
        }

        // General fallback for other formats.
        return code
                .replaceAll("[A-Za-z]+", "LETTERS")
                .replaceAll("[0-9]+", "DIGITS")
                .replaceAll("[^A-Za-z0-9]+", "SEPARATOR");
    }

    // ---------------------------------------------------------
    // RULE 5: Naming-style consistency within an enum.
    // ---------------------------------------------------------

    private void detectNamingStyles(
            List<ErrorCodeEntry> entries,
            List<IssueEntry> issues) {

        Map<String, Map<String, List<ErrorCodeEntry>>> grouped =
                new TreeMap<>();

        for (ErrorCodeEntry entry : entries) {

            String enumKey = entry.getRepo() + "\0"
                    + entry.getEnumClass();

            grouped.computeIfAbsent(
                    enumKey,
                    key -> new TreeMap<>()
            ).computeIfAbsent(
                    getNamingStyle(entry.getEntryName()),
                    key -> new ArrayList<>()
            ).add(entry);
        }

        for (Map<String, List<ErrorCodeEntry>> styles :
                grouped.values()) {

            if (styles.size() < 2) {
                continue;
            }

            int highestCount = 0;
            String dominantStyle = null;
            boolean tied = false;

            for (Map.Entry<String, List<ErrorCodeEntry>> style :
                    styles.entrySet()) {

                int count = style.getValue().size();

                if (count > highestCount) {

                    highestCount = count;
                    dominantStyle = style.getKey();
                    tied = false;

                } else if (count == highestCount) {

                    tied = true;
                }
            }

            if (tied) {
                continue;
            }

            for (Map.Entry<String, List<ErrorCodeEntry>> style :
                    styles.entrySet()) {

                if (!style.getKey().equals(dominantStyle)) {

                    for (ErrorCodeEntry entry : style.getValue()) {

                        issues.add(new IssueEntry(
                                entry.getRepo(),
                                "INCONSISTENT_ENUM_NAMING",
                                "Entry " + entry.getEntryName()
                                        + " follows " + style.getKey()
                                        + " naming, while the dominant style is "
                                        + dominantStyle,
                                entry.getFile()
                        ));
                    }
                }
            }
        }
    }

    private String getNamingStyle(String name) {

        if (name.matches("^[A-Z][A-Z0-9]*(_[A-Z0-9]+)*$")) {
            return "UPPER_SNAKE_CASE";
        }

        if (name.matches("^[a-z][a-zA-Z0-9]*$")) {
            return "LOWER_CAMEL_CASE";
        }

        if (name.matches("^[A-Z][a-zA-Z0-9]*$")) {
            return "PASCAL_CASE";
        }

        return "OTHER";
    }

    // ---------------------------------------------------------
    // RULE 6: Exception-handler consistency.
    // ---------------------------------------------------------



private void detectExceptionHandlerConsistency(
        List<ExceptionEntry> exceptions,
        List<HandlerEntry> handlers,
        List<IssueEntry> issues) {

    Map<String, Set<String>> definedExceptions =
            new TreeMap<>();

    Map<String, Map<String, String>> exceptionFiles =
            new TreeMap<>();

    Map<String, Set<String>> handledExceptions =
            new TreeMap<>();

    // Collect locally defined exception classes.
    for (ExceptionEntry exception : exceptions) {

        String className =
                simpleName(exception.getExceptionClass());

        definedExceptions.computeIfAbsent(
                exception.getRepo(),
                key -> new TreeSet<>()
        ).add(className);

        exceptionFiles.computeIfAbsent(
                exception.getRepo(),
                key -> new TreeMap<>()
        ).putIfAbsent(
                className,
                exception.getFile()
        );
    }

    // Collect exception classes referenced by handlers.
    for (HandlerEntry handler : handlers) {

        String exceptionName =
                simpleName(handler.getExceptionClass());

        handledExceptions.computeIfAbsent(
                handler.getRepo(),
                key -> new TreeSet<>()
        ).add(exceptionName);
    }

    Set<String> repositories = new TreeSet<>();
    repositories.addAll(definedExceptions.keySet());
    repositories.addAll(handledExceptions.keySet());

    Set<String> externalExceptions = Set.of(
            "ConstraintViolationException",
            "IllegalArgumentException",
            "MethodArgumentNotValidException"
    );

    for (String repository : repositories) {

        Set<String> defined = definedExceptions.getOrDefault(
                repository,
                new TreeSet<>()
        );

        Set<String> handled = handledExceptions.getOrDefault(
                repository,
                new TreeSet<>()
        );

        // Rule: Locally defined exceptions without handlers.
        for (String exceptionName : defined) {

            if (!handled.contains(exceptionName)) {

                issues.add(new IssueEntry(
                        repository,
                        "EXCEPTION_WITHOUT_HANDLER",
                        "Exception " + exceptionName
                                + " is defined but is not referenced "
                                + "by an exception handler",
                        exceptionFiles
                                .get(repository)
                                .get(exceptionName)
                ));
            }
        }

        // Rule: Handlers referencing undefined local exceptions.
        for (String exceptionName : handled) {

            if (!defined.contains(exceptionName)
                    && !externalExceptions.contains(exceptionName)) {

                issues.add(new IssueEntry(
                        repository,
                        "HANDLER_EXCEPTION_UNDEFINED",
                        "Handler references " + exceptionName
                                + ", but no matching exception class "
                                + "was found in the repository",
                        ""
                ));
            }
        }
    }
}



    private String simpleName(String className) {

        if (className == null) {
            return "";
        }

        int dotIndex = className.lastIndexOf('.');
        int dollarIndex = className.lastIndexOf('$');

        int lastIndex = Math.max(dotIndex, dollarIndex);

        return className.substring(lastIndex + 1);
    }
}
