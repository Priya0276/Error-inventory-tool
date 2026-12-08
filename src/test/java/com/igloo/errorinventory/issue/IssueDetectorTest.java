
package com.igloo.errorinventory.issue;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.igloo.errorinventory.model.ErrorCodeEntry;
import com.igloo.errorinventory.model.ExceptionEntry;
import com.igloo.errorinventory.model.HandlerEntry;
import com.igloo.errorinventory.model.IssueEntry;

class IssueDetectorTest {

    private final IssueDetector detector = new IssueDetector();

    // ---------------------------------------------------------
    // TEST 1: No issues for empty input.
    // ---------------------------------------------------------

    @Test
    void shouldReturnNoIssuesForEmptyInput() {

        List<IssueEntry> issues = detector.detectAll(
                List.of(),
                List.of(),
                List.of()
        );

        assertTrue(issues.isEmpty());
    }

    // ---------------------------------------------------------
    // TEST 2: Duplicate code values within the same enum.
    // ---------------------------------------------------------

    @Test
    void shouldDetectDuplicateCodeValuesWithinSameEnum() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "BALANCE_ERROR",
                        "IMS001"
                ),
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "ACCOUNT_ERROR",
                        "IMS001"
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                errorCodes,
                List.of(),
                List.of()
        );

        List<IssueEntry> duplicates =
                issuesOfType(issues, "DUPLICATE_CODE");

        assertEquals(1, duplicates.size());
        assertEquals("benefits", duplicates.get(0).getRepo());
        assertTrue(
                duplicates.get(0).getDetails().contains("IMS001")
        );
        assertTrue(
                duplicates.get(0).getDetails().contains("BALANCE_ERROR")
        );
        assertTrue(
                duplicates.get(0).getDetails().contains("ACCOUNT_ERROR")
        );
    }

    // ---------------------------------------------------------
    // TEST 3: Same entry name with different values across repos.
    // ---------------------------------------------------------

    @Test
    void shouldDetectEntryValueMismatchAcrossRepositories() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "BALANCE_ERROR",
                        "IMS001"
                ),
                errorCode(
                        "settlement",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "BALANCE_ERROR",
                        "IMS002"
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                errorCodes,
                List.of(),
                List.of()
        );

        List<IssueEntry> mismatches =
                issuesOfType(issues, "ENTRY_VALUE_MISMATCH");

        assertEquals(2, mismatches.size());

        assertTrue(
                mismatches.stream().anyMatch(
                        issue -> issue.getRepo().equals("benefits")
                )
        );

        assertTrue(
                mismatches.stream().anyMatch(
                        issue -> issue.getRepo().equals("settlement")
                )
        );
    }

    // ---------------------------------------------------------
    // TEST 4: Same enum with different entry sets across repos.
    // ---------------------------------------------------------

    @Test
    void shouldDetectDifferentEnumEntrySetsAcrossRepositories() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "BALANCE_ERROR",
                        "IMS001"
                ),
                errorCode(
                        "settlement",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "SETTLEMENT_ERROR",
                        "IMS002"
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                errorCodes,
                List.of(),
                List.of()
        );

        List<IssueEntry> mismatches =
                issuesOfType(issues, "ENUM_ENTRY_SET_MISMATCH");

        assertEquals(2, mismatches.size());
    }

    // ---------------------------------------------------------
    // TEST 5: Error codes that do not follow the dominant pattern.
    // ---------------------------------------------------------

    @Test
    void shouldDetectNonConformingCodePatterns() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "ERROR_ONE",
                        "IMS001"
                ),
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "ERROR_TWO",
                        "IMS002"
                ),
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "ERROR_THREE",
                        "IMS003"
                ),
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes.java",
                        "BenefitsErrorCodes.java",
                        "ERROR_FOUR",
                        "ABC1"
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                errorCodes,
                List.of(),
                List.of()
        );

        List<IssueEntry> patternIssues =
                issuesOfType(
                        issues,
                        "NON_CONFORMING_CODE_PATTERN"
                );

        assertEquals(1, patternIssues.size());

        assertTrue(
                patternIssues.get(0).getDetails().contains("ABC1")
        );
    }

    // ---------------------------------------------------------
    // TEST 6: Inconsistent naming styles within the same enum.
    // ---------------------------------------------------------

    @Test
    void shouldDetectInconsistentEnumNamingStyles() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "BALANCE_ERROR",
                        "IMS001"
                ),
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "ACCOUNT_ERROR",
                        "IMS002"
                ),
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "CUSTOMER_ERROR",
                        "IMS003"
                ),
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "balanceError",
                        "IMS004"
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                errorCodes,
                List.of(),
                List.of()
        );

        List<IssueEntry> namingIssues =
                issuesOfType(
                        issues,
                        "INCONSISTENT_ENUM_NAMING"
                );

        assertEquals(1, namingIssues.size());

        assertTrue(
                namingIssues.get(0).getDetails()
                        .contains("balanceError")
        );
    }

    // ---------------------------------------------------------
    // TEST 7: Locally defined exception without a handler.
    // ---------------------------------------------------------

    @Test
    void shouldDetectExceptionWithoutHandler() {

        List<ExceptionEntry> exceptions = List.of(
                new ExceptionEntry(
                        "benefits",
                        "BalanceException",
                        "BalanceException.java"
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                List.of(),
                exceptions,
                List.of()
        );

        List<IssueEntry> exceptionIssues =
                issuesOfType(
                        issues,
                        "EXCEPTION_WITHOUT_HANDLER"
                );

        assertEquals(1, exceptionIssues.size());

        assertEquals(
                "benefits",
                exceptionIssues.get(0).getRepo()
        );

        assertTrue(
                exceptionIssues.get(0).getDetails()
                        .contains("BalanceException")
        );

        assertEquals(
                "BalanceException.java",
                exceptionIssues.get(0).getFile()
        );
    }

    // ---------------------------------------------------------
    // TEST 8: Handler references an undefined local exception.
    // ---------------------------------------------------------

    @Test
    void shouldDetectHandlerReferencingUndefinedException() {

        List<HandlerEntry> handlers = List.of(
                new HandlerEntry(
                        "benefits",
                        "GlobalExceptionHandler",
                        "MissingException",
                        false
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                List.of(),
                List.of(),
                handlers
        );

        List<IssueEntry> undefinedIssues =
                issuesOfType(
                        issues,
                        "HANDLER_EXCEPTION_UNDEFINED"
                );

        assertEquals(1, undefinedIssues.size());

        assertTrue(
                undefinedIssues.get(0).getDetails()
                        .contains("MissingException")
        );
    }

    // ---------------------------------------------------------
    // TEST 9: A matching exception and handler should not be flagged.
    // ---------------------------------------------------------

    @Test
    void shouldNotReportExceptionWhenMatchingHandlerExists() {

        List<ExceptionEntry> exceptions = List.of(
                new ExceptionEntry(
                        "benefits",
                        "BalanceException",
                        "BalanceException.java"
                )
        );

        List<HandlerEntry> handlers = List.of(
                new HandlerEntry(
                        "benefits",
                        "GlobalExceptionHandler",
                        "BalanceException",
                        false
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                List.of(),
                exceptions,
                handlers
        );

        assertFalse(
                issues.stream().anyMatch(
                        issue ->
                                issue.getIssueType().equals(
                                        "EXCEPTION_WITHOUT_HANDLER"
                                )
                                || issue.getIssueType().equals(
                                        "HANDLER_EXCEPTION_UNDEFINED"
                                )
                )
        );
    }

    // ---------------------------------------------------------
    // TEST 10: Known external exceptions should not be flagged.
    // ---------------------------------------------------------

    @Test
    void shouldNotReportKnownExternalExceptionsAsUndefined() {

        List<HandlerEntry> handlers = List.of(
                new HandlerEntry(
                        "benefits",
                        "GlobalExceptionHandler",
                        "IllegalArgumentException",
                        true
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                List.of(),
                List.of(),
                handlers
        );

        assertTrue(
                issuesOfType(
                        issues,
                        "HANDLER_EXCEPTION_UNDEFINED"
                ).isEmpty()
        );
    }

    // ---------------------------------------------------------
    // HELPER METHODS
    // ---------------------------------------------------------

    private ErrorCodeEntry errorCode(
            String repo,
            String enumClass,
            String file,
            String entryName,
            String codeValue) {

        return new ErrorCodeEntry(
                repo,
                enumClass,
                file,
                entryName,
                codeValue
        );
    }

    private List<IssueEntry> issuesOfType(
            List<IssueEntry> issues,
            String issueType) {

        return issues.stream()
                .filter(issue ->
                        issueType.equals(issue.getIssueType()))
                .toList();
    }
}
