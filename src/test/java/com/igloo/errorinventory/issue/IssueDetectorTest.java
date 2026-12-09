package com.igloo.errorinventory.issue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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

    @Test
    void shouldReturnNoIssuesForEmptyInput() {

        List<IssueEntry> issues = detector.detectAll(
                List.of(),
                List.of(),
                List.of()
        );

        assertTrue(issues.isEmpty());
    }

    @Test
    void shouldDetectSameMessageForDifferentCodesAcrossRepositories() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BalanceCodes.java",
                        "BALANCE_ERROR",
                        "IMS001",
                        "Shared message"
                ),
                errorCode(
                        "settlement",
                        "SettlementErrorCodes",
                        "SettlementCodes.java",
                        "ACCOUNT_ERROR",
                        "IMS002",
                        "Shared message"
                )
        );

        List<IssueEntry> findings = issuesOfType(
                detector.detectAll(errorCodes, List.of(), List.of()),
                "DIFFERENT_ERROR_CODES_SAME_MESSAGE"
        );

        assertEquals(1, findings.size());
        assertTrue(findings.get(0).getDetails().contains("IMS001"));
        assertTrue(findings.get(0).getDetails().contains("IMS002"));
        assertTrue(findings.get(0).getDetails().contains("benefits"));
        assertTrue(findings.get(0).getDetails().contains("settlement"));
        assertTrue(findings.get(0).getDetails().contains("BalanceCodes.java"));
        assertTrue(findings.get(0).getDetails().contains("SettlementCodes.java"));
    }

    @Test
    void shouldDetectSameCodeWithDifferentMessagesAcrossRepositories() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "BALANCE_ERROR",
                        "IMS001",
                        "Balance unavailable"
                ),
                errorCode(
                        "settlement",
                        "SettlementErrorCodes",
                        "SettlementErrorCodes.java",
                        "SETTLEMENT_ERROR",
                        "IMS001",
                        "Settlement unavailable"
                )
        );

        List<IssueEntry> findings = issuesOfType(
                detector.detectAll(errorCodes, List.of(), List.of()),
                "SAME_ERROR_CODE_DIFFERENT_MESSAGES"
        );

        assertEquals(1, findings.size());
        assertTrue(findings.get(0).getDetails().contains("IMS001"));
        assertTrue(findings.get(0).getDetails().contains("Balance unavailable"));
        assertTrue(findings.get(0).getDetails().contains("Settlement unavailable"));
        assertTrue(findings.get(0).getDetails().contains("benefits"));
        assertTrue(findings.get(0).getDetails().contains("settlement"));
    }

    @Test
    void shouldIgnoreEntryAndEnumNamesWhenCodeAndMessageMatch() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "BALANCE_ERROR",
                        "IMS001",
                        "Shared message"
                ),
                errorCode(
                        "settlement",
                        "SettlementErrorCodes",
                        "SettlementErrorCodes.java",
                        "SETTLEMENT_FAILURE",
                        "IMS001",
                        "Shared message"
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                errorCodes,
                List.of(),
                List.of()
        );

        assertNoErrorCodeIssues(issues);
    }

    @Test
    void shouldNotFlagDifferentCodesWithDifferentMessages() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "BALANCE_ERROR",
                        "IMS001",
                        "Balance unavailable"
                ),
                errorCode(
                        "settlement",
                        "SettlementErrorCodes",
                        "SettlementErrorCodes.java",
                        "SETTLEMENT_ERROR",
                        "IMS002",
                        "Settlement unavailable"
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                errorCodes,
                List.of(),
                List.of()
        );

        assertNoErrorCodeIssues(issues);
    }

    @Test
    void shouldIgnoreBlankAndMissingMessages() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "EMPTY_MESSAGE",
                        "IMS001",
                        ""
                ),
                errorCode(
                        "settlement",
                        "SettlementErrorCodes",
                        "SettlementErrorCodes.java",
                        "WHITESPACE_MESSAGE",
                        "IMS002",
                        " \t "
                ),
                errorCode(
                        "member",
                        "MemberErrorCodes",
                        "MemberErrorCodes.java",
                        "MISSING_MESSAGE",
                        "IMS003",
                        null
                )
        );

        List<IssueEntry> issues = detector.detectAll(
                errorCodes,
                List.of(),
                List.of()
        );

        assertNoErrorCodeIssues(issues);
    }

    @Test
    void shouldTrimMessagesForComparisonAndPreserveOriginalText() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode(
                        "benefits",
                        "BenefitsErrorCodes",
                        "BenefitsErrorCodes.java",
                        "FIRST_ERROR",
                        "IMS001",
                        "\u2003Shared message\u2003"
                ),
                errorCode(
                        "settlement",
                        "SettlementErrorCodes",
                        "SettlementErrorCodes.java",
                        "SECOND_ERROR",
                        "IMS002",
                        "Shared message "
                )
        );

        List<IssueEntry> findings = issuesOfType(
                detector.detectAll(errorCodes, List.of(), List.of()),
                "DIFFERENT_ERROR_CODES_SAME_MESSAGE"
        );

        assertEquals(1, findings.size());
        assertTrue(findings.get(0).getDetails()
                .contains("original message \"\u2003Shared message\u2003\""));
        assertTrue(findings.get(0).getDetails()
                .contains("original message \"Shared message \""));
    }

    @Test
    void shouldNotDuplicateFindingsForMappingsRepeatedAcrossRepositories() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode("repo-a", "EnumA", "A.java", "ONE", "IMS001", "Message one"),
                errorCode("repo-b", "EnumB", "B.java", "ONE_ALT", "IMS001", "Message one"),
                errorCode("repo-c", "EnumC", "C.java", "ONE_OTHER", "IMS001", "Message one"),
                errorCode("repo-a", "EnumA", "A.java", "TWO", "IMS001", "Message two"),
                errorCode("repo-b", "EnumB", "B.java", "TWO_ALT", "IMS001", "Message two"),
                errorCode("repo-c", "EnumC", "C.java", "TWO_OTHER", "IMS001", "Message two")
        );

        List<IssueEntry> findings = issuesOfType(
                detector.detectAll(errorCodes, List.of(), List.of()),
                "SAME_ERROR_CODE_DIFFERENT_MESSAGES"
        );

        assertEquals(1, findings.size());
        assertTrue(findings.get(0).getDetails().contains("repo-a"));
        assertTrue(findings.get(0).getDetails().contains("repo-b"));
        assertTrue(findings.get(0).getDetails().contains("repo-c"));
    }

    @Test
    void shouldOnlyEmitTheTwoApprovedErrorCodeIssueCategories() {

        List<ErrorCodeEntry> errorCodes = List.of(
                errorCode("repo-a", "EnumA", "A.java", "NAME_A", "IMS001", "Message one"),
                errorCode("repo-b", "EnumB", "B.java", "NAME_B", "IMS002", "Message one"),
                errorCode("repo-c", "EnumC", "C.java", "NAME_C", "IMS001", "Message two")
        );

        Set<String> issueTypes = detector.detectAll(
                        errorCodes,
                        List.of(),
                        List.of()
                ).stream()
                .map(IssueEntry::getIssueType)
                .collect(Collectors.toSet());

        assertEquals(
                Set.of(
                        "DIFFERENT_ERROR_CODES_SAME_MESSAGE",
                        "SAME_ERROR_CODE_DIFFERENT_MESSAGES"
                ),
                issueTypes
        );
    }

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
                issuesOfType(issues, "EXCEPTION_WITHOUT_HANDLER");

        assertEquals(1, exceptionIssues.size());
        assertEquals("benefits", exceptionIssues.get(0).getRepo());
        assertTrue(exceptionIssues.get(0).getDetails()
                .contains("BalanceException"));
        assertEquals("BalanceException.java", exceptionIssues.get(0).getFile());
    }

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
                issuesOfType(issues, "HANDLER_EXCEPTION_UNDEFINED");

        assertEquals(1, undefinedIssues.size());
        assertTrue(undefinedIssues.get(0).getDetails()
                .contains("MissingException"));
    }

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

    private ErrorCodeEntry errorCode(
            String repo,
            String enumClass,
            String file,
            String entryName,
            String codeValue,
            String errorMessage) {

        return new ErrorCodeEntry(
                repo,
                enumClass,
                file,
                entryName,
                codeValue,
                errorMessage
        );
    }

    private void assertNoErrorCodeIssues(List<IssueEntry> issues) {
        assertTrue(
                issues.stream().noneMatch(issue ->
                        issue.getIssueType().equals(
                                "DIFFERENT_ERROR_CODES_SAME_MESSAGE"
                        )
                        || issue.getIssueType().equals(
                                "SAME_ERROR_CODE_DIFFERENT_MESSAGES"
                        )
                )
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
