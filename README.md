# Error Inventory Tool

A read-only Java command-line application that analyzes Java source code across five Igloo Management Services repositories. It inventories error-code definitions and messages, locally declared exceptions, exception-handler declarations, and HTTP status usages, then generates CSV and Markdown reports.

The tool does not modify the scanned repositories or their source files.

## Table of Contents

- [Overview](#overview)
- [Objectives](#objectives)
- [Repositories Covered](#repositories-covered)
- [Features](#features)
- [Technology Stack](#technology-stack)
- [Architecture and Processing Flow](#architecture-and-processing-flow)
- [Issue Detection Rules](#issue-detection-rules)
- [Generated Reports](#generated-reports)
- [Prerequisites](#prerequisites)
- [Build Instructions](#build-instructions)
- [Execution Instructions](#execution-instructions)
- [CLI Arguments](#cli-arguments)
- [Output Directory Structure](#output-directory-structure)
- [Functional Validation Results](#functional-validation-results)
- [Project Structure](#project-structure)
- [Design Considerations](#design-considerations)

## Overview

Error Inventory Tool reads Java source under `src/main/java` and repository message configuration under `src/main/resources/error_messages.properties`. It uses JavaParser to parse source files and Picocli to process command-line arguments.

For each selected repository, the application produces a repository-specific report folder containing:

- Extracted error-code entries
- Extracted custom exception classes
- Extracted exception handlers
- HTTP status usages
- Detected issues
- A Markdown summary

Cross-repository error-code comparisons use all repository results collected during the current execution.

## Objectives

- Create a source-derived inventory of error codes and messages.
- Identify mismatches between error codes and actual message mappings.
- Identify locally declared exceptions that are not handled.
- Identify handler references that do not resolve to a local exception or approved external exception.
- Inventory HTTP status usages in exception handlers.
- Produce traceable, repository-specific reports.
- Continue scanning remaining repositories and files when individual repositories or files fail.

## Repositories Covered

The application only accepts these approved repository names:

| Repository |
|---|
| `igloo-benefits-management-service` |
| `igloo-non-cde-card-management-service` |
| `igloo-cde-card-management-service` |
| `igloo-settlement-management-service` |
| `igloo-member-plan-management-service` |

Source scanning is limited to `src/main/java`. Test sources and generated `target` directories are outside that source scope.

## Features

- Recursive discovery of `.java` files under `src/main/java`
- Java 17 parsing through JavaParser
- Reuse of each parsed `CompilationUnit` for all extraction steps
- Error-code extraction from enums whose names end in `ErrorCodes`
- Message lookup through `src/main/resources/error_messages.properties`
- Custom-exception discovery for concrete classes whose names end in `Exception`
- Exception-handler discovery in classes whose names end in `ControllerAdvisory`
- HTTP status extraction from exception-handler methods
- Cross-repository error-code comparisons
- Per-repository CSV and Markdown output
- Graceful warnings for missing repositories, missing sources, unreadable messages, and parse failures

## Technology Stack

| Component | Version |
|---|---:|
| Java | 17 |
| JavaParser | 3.27.1 |
| Picocli | 4.7.7 |
| JUnit Jupiter | 5.11.4 |
| Maven Compiler Plugin | 3.13.0 |
| Maven Surefire Plugin | 3.5.2 |

The Maven build does not specify a Maven version requirement.

## Architecture and Processing Flow

1. `Main` creates a Picocli `CommandLine` around `InventoryCommand`.
2. `InventoryCommand` validates `--repos-root`, `--output`, and the optional `--repo`.
3. `RepositoryLocator` verifies that a repository is in the approved list and exists beneath the supplied root.
4. `JavaSourceLocator` resolves `src/main/java`.
5. `JavaFileScanner` recursively discovers sorted `.java` files.
6. `JavaSourceParser` parses each file once as a Java 17 compilation unit.
7. The same compilation unit is used to extract:
   - Error-code enum entries
   - Locally declared exception classes
   - Exception-handler references
   - HTTP status usages
8. `InventoryCommand` loads `src/main/resources/error_messages.properties` for the repository.
9. `IssueDetector` runs error-code comparisons across the combined repository results and exception consistency checks per repository.
10. Report writers create an output subfolder for each scanned repository and write all six report types.

### Package Responsibilities

| Package | Responsibility |
|---|---|
| `com.igloo.errorinventory.cli` | Picocli command options and the scan/report orchestration |
| `com.igloo.errorinventory.repository` | Approved repository discovery and Java source-directory resolution |
| `com.igloo.errorinventory.scanner` | Recursive Java source-file discovery |
| `com.igloo.errorinventory.parser` | JavaParser configuration and file parsing |
| `com.igloo.errorinventory.model` | Extracted entry and issue data structures |
| `com.igloo.errorinventory.extractor` | Handler and HTTP status extraction |
| `com.igloo.errorinventory.issue` | Cross-repository error-code and exception consistency checks |
| `com.igloo.errorinventory.report` | CSV and Markdown report writers |

## Issue Detection Rules

Exactly four issue categories are current.

### Error-Code Detection

Error-code entries are extracted only when:

- The enum declaration name ends in `ErrorCodes`.
- The enum entry has at least one argument.
- The first argument is a Java string literal.

The string literal becomes `code_value`. The application loads `error_messages.properties` and uses that code as the property key. The original message value is preserved in reports.

For issue comparisons:

- Leading and trailing whitespace is ignored through `String.strip()`.
- Null, empty, and whitespace-only messages are excluded.
- Enum entry names and enum class names are not used.
- Enum entry sets and naming conventions are not used.
- Repeated mappings are grouped into one finding.

| Category | Detection rule |
|---|---|
| `DIFFERENT_ERROR_CODES_SAME_MESSAGE` | Different code values are associated with the same non-empty normalized message. |
| `SAME_ERROR_CODE_DIFFERENT_MESSAGES` | The same code value is associated with different non-empty normalized messages. |

### Exception Detection

Locally declared exceptions are concrete class declarations whose names end in `Exception`. Handler references are collected from `@ExceptionHandler` annotations in classes whose names end in `ControllerAdvisory`.

| Category | Detection rule |
|---|---|
| `EXCEPTION_WITHOUT_HANDLER` | A local exception class is not referenced by an explicit handler in the same repository. |
| `HANDLER_EXCEPTION_UNDEFINED` | A handler references an exception that is not declared locally and is not on the external-exception whitelist. |

The external-exception whitelist contains exactly:

- `ConstraintViolationException`
- `IllegalArgumentException`
- `MethodArgumentNotValidException`

The two exception checks remain independent of the two error-code checks.

## Generated Reports

For each repository scanned, the tool creates:

```text
<output>/
└── <repository-name>/
    ├── <repository-name>_error_codes.csv
    ├── <repository-name>_exceptions.csv
    ├── <repository-name>_handlers.csv
    ├── <repository-name>_status_usage.csv
    ├── <repository-name>_issues.csv
    └── <repository-name>_summary.md
```

| Report | CSV columns or content |
|---|---|
| `_error_codes.csv` | `repo,enum_class,file,entry_name,code_value,error_message` |
| `_exceptions.csv` | `repo,exception_class,file` |
| `_handlers.csv` | `repo,advisory_class,exception_class` |
| `_status_usage.csv` | `repo,status_value,count` |
| `_issues.csv` | `repo,issue_type,details,file` |
| `_summary.md` | Repository name, scan statistics, extraction statistics, and counts for the four issue types |

CSV output uses UTF-8 and escapes commas, quotes, and embedded newlines or carriage returns. Existing reports in the selected output directory are overwritten.

Cross-repository error-code findings include all contributing repository and source-file details in `details`. Each finding is attributed to the repository and source file of a representative entry, so it may appear in only that representative repository's `_issues.csv`.

Missing property mappings produce an empty message and are excluded from issue comparisons. They remain visible as empty `error_message` values in the error-code CSV.

## Prerequisites

- JDK 17
- Maven
- A parent directory containing the repository folders to scan
- At least one approved repository checkout

## Build Instructions

Run the following command from the project root:

```powershell
mvn clean package
```

For a clean verification that avoids an existing OneDrive lock, Maven clean may be run on a temporary copy of the source tree. If `mvn clean` encounters a file-lock limitation in the current OneDrive workspace, use:

```powershell
mvn package
```

The Maven configuration sets Java release 17 and produces:

```text
target/error-inventory-tool-1.0-SNAPSHOT.jar
```

This is a normal JAR and is not configured as a shaded/fat JAR. It must be launched with JavaParser and Picocli on the runtime classpath.

## Execution Instructions

The application entry point is `com.igloo.errorinventory.Main`. With Maven dependencies available, a Windows PowerShell example is:

```powershell
$javaparser = "$env:USERPROFILE\.m2\repository\com\github\javaparser\javaparser-core\3.27.1\javaparser-core-3.27.1.jar"
$picocli = "$env:USERPROFILE\.m2\repository\info\picocli\picocli\4.7.7\picocli-4.7.7.jar"

java "-cp" "target\error-inventory-tool-1.0-SNAPSHOT.jar;$javaparser;$picocli" com.igloo.errorinventory.Main `
  --repos-root "C:\work\management-services" `
  --output "C:\work\error-inventory-output"
```

The parent folder passed through `--repos-root` must contain the repository folders directly beneath it.

### Scan One Repository

```powershell
$javaparser = "$env:USERPROFILE\.m2\repository\com\github\javaparser\javaparser-core\3.27.1\javaparser-core-3.27.1.jar"
$picocli = "$env:USERPROFILE\.m2\repository\info\picocli\picocli\4.7.7\picocli-4.7.7.jar"

java "-cp" "target\error-inventory-tool-1.0-SNAPSHOT.jar;$javaparser;$picocli" com.igloo.errorinventory.Main `
  --repos-root "C:\work\management-services" `
  --output "C:\work\error-inventory-output" `
  --repo igloo-benefits-management-service
```

### Run Tests

```powershell
mvn test
```

## CLI Arguments

| Argument | Requirement | Description |
|---|---|---|
| `--repos-root` | Required | Parent directory that contains repository folders. |
| `--output` | Required | Directory under which repository report folders are created. |
| `--repo` | Optional | Approved repository name to scan. When omitted, the tool attempts all five approved repositories. |

An approved repository supplied through `--repo` must exist beneath `--repos-root`. An invalid or missing repository is reported and, for single-repository mode, no reports are generated.

In all-repository mode, missing repository folders are printed as warnings and skipped. Missing source directories and unreadable or unparseable Java files are handled as warnings or parse failures while the remaining scan continues.

## Output Directory Structure

Example with two repositories:

```text
C:\work\error-inventory-output\
├── igloo-benefits-management-service\
│   ├── igloo-benefits-management-service_error_codes.csv
│   ├── igloo-benefits-management-service_exceptions.csv
│   ├── igloo-benefits-management-service_handlers.csv
│   ├── igloo-benefits-management-service_status_usage.csv
│   ├── igloo-benefits-management-service_issues.csv
│   └── igloo-benefits-management-service_summary.md
└── igloo-settlement-management-service\
    ├── igloo-settlement-management-service_error_codes.csv
    ├── igloo-settlement-management-service_exceptions.csv
    ├── igloo-settlement-management-service_handlers.csv
    ├── igloo-settlement-management-service_status_usage.csv
    ├── igloo-settlement-management-service_issues.csv
    └── igloo-settlement-management-service_summary.md
```

## Functional Validation Results

The latest functional validation used all five repositories and preserved its reports under `output/functional-validation-2026-12-08`.

### Repository Scanning

| Metric | Result |
|---|---:|
| Repositories processed | 5 |
| Java files identified | 507 |
| Successfully parsed | 507 |
| Parsing failures | 0 |
| Runtime errors | 0 |
| Repository scanning warnings | 0 |

### Issue Detection

| Category | Findings |
|---|---:|
| `DIFFERENT_ERROR_CODES_SAME_MESSAGE` | 8 |
| `SAME_ERROR_CODE_DIFFERENT_MESSAGES` | 47 |
| `EXCEPTION_WITHOUT_HANDLER` | 1 |
| `HANDLER_EXCEPTION_UNDEFINED` | 0 |
| **Total** | **56** |

The result contains 55 error-code findings and one exception-related finding.

### Missing Error-Message Mappings

Twenty-six extracted error-code entries lacked matching keys in their repository `error_messages.properties` files. These entries were excluded from error-code comparisons.

| Repository | Missing mappings |
|---|---:|
| Benefits Management | 18 |
| Non-CDE Card Management | 1 |
| CDE Card Management | 7 |
| Settlement Management | 0 |
| Member Plan Management | 0 |
| **Total** | **26** |

### Testing and Verification

| Check | Result |
|---|---|
| JUnit 5 tests | 14 passed, 0 failures, 0 errors |
| Maven Surefire source suites | `AppTest`: 1 test; `IssueDetectorTest`: 13 tests |
| `git diff --check` | Passed |
| Functional execution | Completed across all five repositories |
| Build verification | Clean verification succeeded on a temporary copy of the updated sources |
| Working-tree clean phase | Encountered a OneDrive file-lock limitation; validation continued with the clean-phase workaround |

Six report types were generated for each of the five repositories under `output/functional-validation-2026-12-08`.

## Project Structure

```text
src/
├── main/
│   └── java/
│       └── com/
│           └── igloo/
│               └── errorinventory/
│                   ├── Main.java
│                   ├── App.java
│                   ├── cli/
│                   ├── extractor/
│                   ├── issue/
│                   ├── model/
│                   ├── parser/
│                   ├── report/
│                   ├── repository/
│                   └── scanner/
└── test/
    └── java/
        └── com/
            └── igloo/
                └── errorinventory/
```

The test suite is in `src/test/java/com/igloo/errorinventory/` and includes `AppTest` and `issue/IssueDetectorTest`.

## Design Considerations

- The application is read-only with respect to scanned repositories.
- Parsing and extraction use separate components for repository discovery, parsing, extraction, issue detection, and reporting.
- Each Java file is parsed once and the resulting compilation unit is reused.
- Repository and source-file names are retained for traceability.
- Missing and malformed input is reported without stopping an already-running all-repository scan.
- Error-code comparisons use actual property values, not enum names or naming conventions.
- Reports are repository-specific, while issue detection can use results collected across repositories.
- The tool reports potential inconsistencies; it does not automatically change source or configuration.
