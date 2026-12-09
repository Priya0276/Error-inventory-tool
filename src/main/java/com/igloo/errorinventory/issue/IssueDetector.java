 package com.igloo.errorinventory.issue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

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

        issues.addAll(new DuplicateCodeDetector().detect(errorCodes));

        detectExceptionHandlerConsistency(
                exceptions,
                handlers,
                issues
        );

        issues.sort(
                Comparator.comparing(IssueEntry::getRepo)
                        .thenComparing(IssueEntry::getIssueType)
                        .thenComparing(IssueEntry::getFile)
                        .thenComparing(IssueEntry::getDetails)
        );

        return issues;
    }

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
