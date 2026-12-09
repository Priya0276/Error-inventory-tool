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
- [Quick Start](#quick-start)
- [Build Instructions](#build-instructions)
- [JAR Packaging and Distribution](#jar-packaging-and-distribution)
- [Execution Instructions](#execution-instructions)
- [VS Code Launch Configuration](#vs-code-launch-configuration)
- [CLI Arguments](#cli-arguments)
- [Output Directory Structure](#output-directory-structure)
- [Troubleshooting](#troubleshooting)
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

Each repository folder must be a direct child of the directory supplied through `--repos-root`.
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
| Maven Shade Plugin | 3.6.0 |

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

The output directory and each repository-specific output folder are created as reports are written. The writers create the needed directory path automatically; the application does not need a pre-existing output folder. Report files with the same names are overwritten when a subsequent scan writes into the same location.

Open the CSV reports in a spreadsheet or text editor and the Markdown summary in a Markdown viewer or text editor. The reports contain:

| Report | What it contains |
|---|---|
| `_error_codes.csv` | Extracted error-code entries, their source enum/file, code value, and matching message (empty if no mapping was found). |
| `_exceptions.csv` | Locally declared exception classes and their source files. |
| `_handlers.csv` | Exception types referenced by discovered advisory handlers. |
| `_status_usage.csv` | HTTP status values and their occurrence counts. |
| `_issues.csv` | Detected issues, category, representative repository/source file, and details. Cross-repository error-code details may name contributors from other repositories. |
| `_summary.md` | Repository scan/extraction totals and counts for each of the four issue categories. |

An all-repository run attempts each of the five approved names. Missing repository folders are warned about and skipped; reports are written for repositories selected for scanning.

## Prerequisites

- JDK 17 for compiling and running the application
- Maven, available as `mvn` in PowerShell
- Git, if you will clone the project or the service repositories
- Access to this project and the five approved Igloo repository checkouts
- VS Code with Java support, if you will use Run and Debug

## Quick Start

### 1. Obtain the project and service repositories

Get the Error Inventory Tool project from the source-control location provided by your organization, or use the checkout you already have. Obtain the five Igloo repositories from their authorized source-control locations as well. Their URLs are not recorded in this project, so use the URLs and access method provided by your organization; the tool does not clone them.

### 2. Arrange the folders

The tool project and the service-repository parent may be in different locations. Set the repository-root environment variable to the parent directory that directly contains all five checkout folders:

```text
<your workspace>\
├── error-inventory-tool\
│   ├── pom.xml
│   └── output\                    (created when reports are written)
└── <repository-parent>\            <-- IGLOO_REPOS_ROOT points here
    ├── igloo-benefits-management-service\
    ├── igloo-non-cde-card-management-service\
    ├── igloo-cde-card-management-service\
    ├── igloo-settlement-management-service\
    └── igloo-member-plan-management-service\
```

Each service folder must be a direct child of the repository parent and use the exact name shown. The tool reads Java files under each repository's `src/main/java` and reads its `src/main/resources/error_messages.properties`.

### 3. Configure the repository root on Windows

Configure `IGLOO_REPOS_ROOT` locally for your Windows account. Replace the placeholder with your own absolute path to the parent directory, not a path to one of the service folders:

```powershell
[Environment]::SetEnvironmentVariable(
  'IGLOO_REPOS_ROOT',
  '<absolute path to your repository parent>',
  'User'
)
```

To set it only for the current PowerShell window, use `$env:IGLOO_REPOS_ROOT = '<absolute path to your repository parent>'`. Check it before running:

```powershell
if ([string]::IsNullOrWhiteSpace($env:IGLOO_REPOS_ROOT)) {
  throw 'Set IGLOO_REPOS_ROOT to the parent of the five service repositories.'
}
$expectedRepositories = @(
  'igloo-benefits-management-service',
  'igloo-non-cde-card-management-service',
  'igloo-cde-card-management-service',
  'igloo-settlement-management-service',
  'igloo-member-plan-management-service'
)
$expectedRepositories | ForEach-Object {
  if (-not (Test-Path (Join-Path $env:IGLOO_REPOS_ROOT $_))) {
    throw "Repository folder missing: $_"
  }
}
```

Restart VS Code after changing the persistent user environment variable so VS Code inherits it. Each developer must configure their own value; no personal repository path belongs in project files.

### 4. Open, build, and launch

```powershell
cd <path to the Error Inventory Tool project>
mvn test
mvn package
```

Open the Error Inventory Tool project folder (the folder containing `pom.xml`) in VS Code. Select JDK 17 for the project, let the Java extension import the Maven project, then open **Run and Debug** and select **Main**. The launch uses `IGLOO_REPOS_ROOT` and writes reports beneath the workspace's `output` directory. It omits `--repo`, so the application scans every approved repository folder it finds.

The same build produces `target/error-inventory-tool-1.0-SNAPSHOT.jar`. The JAR can be run from PowerShell as described in [Execution Instructions](#execution-instructions).

### 5. Open the reports

The output directory is created automatically. Open `output\<repository-name>\` for that repository's six reports. Start with `<repository-name>_issues.csv` for finding details and `<repository-name>_summary.md` for scan and issue totals. See [Generated Reports](#generated-reports) for the full list and schemas.

## Build Instructions

Run these commands from the project root, using JDK 17:

```powershell
mvn test
mvn package
```

The Maven compiler is configured with Java release 17. The `package` lifecycle runs the tests and creates:

```text
target/error-inventory-tool-1.0-SNAPSHOT.jar
```

`mvn test` runs the unit tests without packaging. `mvn package` runs the tests and packages the application.

## JAR Packaging and Distribution

The Maven Shade Plugin 3.6.0 runs during the `package` phase and creates `target/error-inventory-tool-1.0-SNAPSHOT.jar`. This is a shaded executable JAR: it contains the application classes and runtime dependencies, and its manifest declares `com.igloo.errorinventory.Main` as `Main-Class`.

The runtime dependencies declared in `pom.xml` are:

| Dependency | Version | Purpose |
|---|---:|---|
| JavaParser Core (`com.github.javaparser:javaparser-core`) | 3.27.1 | Parses Java source |
| Picocli (`info.picocli:picocli`) | 4.7.7 | Parses CLI options |

JUnit Jupiter 5.11.4 is test-scoped and is not bundled as a runtime dependency. Maven resolves the runtime dependencies from the configured artifact repositories during the build. No separate dependency classpath is needed when running the resulting shaded JAR.

For distribution, provide `target/error-inventory-tool-1.0-SNAPSHOT.jar`. The recipient needs a Java 17-compatible runtime, but does not need Maven or a separately assembled dependency classpath to execute the JAR.

## Execution Instructions

The application entry point is `com.igloo.errorinventory.Main`. After building with `mvn package`, run the shaded JAR in Windows PowerShell. Ensure `IGLOO_REPOS_ROOT` is configured first:

```powershell
java -jar .\target\error-inventory-tool-1.0-SNAPSHOT.jar `
  --repos-root "$env:IGLOO_REPOS_ROOT" `
  --output ".\output\final-validation"
```

Choose a new output directory when you need to preserve previous reports; files with matching names in an existing output directory are overwritten. The parent passed to `--repos-root` must directly contain the approved repository folders. CLI help is available without scan arguments:

```powershell
java -jar .\target\error-inventory-tool-1.0-SNAPSHOT.jar --help
```

### Scan One Repository

```powershell
java -jar .\target\error-inventory-tool-1.0-SNAPSHOT.jar `
  --repos-root "$env:IGLOO_REPOS_ROOT" `
  --output ".\output\one-repository" `
  --repo igloo-benefits-management-service
```

### Run Tests

```powershell
mvn test
```

## VS Code Launch Configuration

Open the Error Inventory Tool project folder in VS Code, configure `IGLOO_REPOS_ROOT` in the environment inherited by VS Code, and use **Run and Debug** > **Main**. The `Main` configuration in `.vscode/launch.json` uses:

| Setting | Configured value |
|---|---|
| Main class | `com.igloo.errorinventory.Main` |
| Project | `error-inventory-tool` |
| Classpath | `$Auto` for the imported Maven project and its dependencies |
| `--repos-root` | `${env:IGLOO_REPOS_ROOT}` |
| `--output` | `${workspaceFolder}/output` |
| `--repo` | Omitted; all available approved repositories are scanned |

The Maven project targets Java 17. Ensure VS Code uses a JDK 17 runtime and has completed Maven project import/dependency resolution before launching. The separate **Current File** and **App** entries are not the full inventory scan; choose **Main**.

## CLI Arguments

| Argument | Requirement | Description |
|---|---|---|
| `--repos-root` | Required | Parent directory that contains repository folders. |
| `--output` | Required | Directory under which repository report folders are created. |
| `--repo` | Optional | Approved repository name to scan. When omitted, the tool attempts all five approved repositories. |
| `--help` | Optional | Prints usage and exits without requiring scan arguments. |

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

## Troubleshooting

| Problem | What to check |
|---|---|
| Java version or compiler errors | Use JDK 17 for both Maven and the VS Code Java project. Check `java -version` and `mvn -version`; the latter also shows which Java runtime Maven uses. If Maven reports an invalid `JAVA_HOME`, set it to the JDK installation root (not its `bin` folder). |
| Maven cannot resolve dependencies | Confirm Maven can reach the configured artifact repositories and that any required proxy or repository settings are present in Maven settings. Retry `mvn package` after connectivity is restored. |
| `IGLOO_REPOS_ROOT` is empty or not visible in VS Code | Check `$env:IGLOO_REPOS_ROOT` in PowerShell and verify that it names the parent of the five service folders. If you set a persistent user variable while VS Code was open, restart VS Code so it inherits the updated environment. |
| Repository folders are reported missing | Check spelling and ensure each checkout is a direct child of `--repos-root`, with one of the five exact approved names. In all-repository mode, missing folders are skipped with a warning; if none are found, there is nothing to scan. |
| Repository-root path is incorrect | Set `--repos-root` to the parent directory containing the five service folders, not to the tool project or a service folder. Confirm that the directory exists. |
| `error_messages.properties` is missing or unreadable | Check for `src/main/resources/error_messages.properties` in that service checkout. The scan warns and continues with empty message values; entries without mappings are excluded from error-code comparisons. |
| Java files fail to parse | Review the warning for the affected file. The parser is configured for Java 17; an unsupported syntax level, malformed/unreadable file, or source I/O issue can cause that file to be skipped while scanning continues. |
| Runtime dependency/class-not-found error | Rebuild with `mvn clean verify` and confirm the Shade Plugin completed successfully. The generated JAR bundles JavaParser 3.27.1 and Picocli 4.7.7. In VS Code, confirm Maven project import/dependency resolution. |
| VS Code launch does not resolve its project or classpath | Select the **Main** configuration, use JDK 17, and wait for Maven project import/dependency resolution. The launch uses `$Auto` for the project classpath and requires `IGLOO_REPOS_ROOT` in the VS Code process environment. |
| Output cannot be created or overwritten | Choose an output path where your account has write permission. Close report files that may be held open by another application before running again. |
| OneDrive or another sync client reports a file lock | Close open reports and allow synchronization to finish; use a writable local output directory if needed. If a lock prevents Maven from cleaning `target`, try `mvn package` without cleaning or build from a separate local project copy. |

## Functional Validation Results

The historical functional validation from 2026-12-08 is retained below. The packaged-JAR validation performed on 2026-12-09 is recorded separately so the earlier results are not overwritten.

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

### Packaged JAR Validation (2026-12-09)

The shaded JAR was built and run against the five repositories under the repository root already configured by the **Main** launch entry. The CLI run omitted `--repo`. Reports were written to a new directory, `output/packaged-validation-2026-12-09`, so existing reports were preserved.

| Check | Result |
|---|---|
| JAR | `target/error-inventory-tool-1.0-SNAPSHOT.jar` |
| Packaging | JDK 17; manifest contains `Main-Class: com.igloo.errorinventory.Main`; application classes, JavaParser, and Picocli confirmed in the JAR |
| `java -jar ... --help` | Passed; usage printed and process exited successfully |
| Full packaged-JAR scan | 5 repositories processed; no `--repo` argument |
| Java files | 507 identified and parsed; 0 parse failures |
| Error-message files | Loaded for all five repositories |
| Runtime errors / repository warnings | 0 / 0 |
| Reports | 30 files: six report types for each repository |
| Missing error-message mappings | 26 |
| Issue counts | 8 `DIFFERENT_ERROR_CODES_SAME_MESSAGE`; 47 `SAME_ERROR_CODE_DIFFERENT_MESSAGES`; 1 `EXCEPTION_WITHOUT_HANDLER`; 0 `HANDLER_EXCEPTION_UNDEFINED` (56 total) |
| Tests | 15 passed, 0 failures, 0 errors (`AppTest`: 2; `IssueDetectorTest`: 13) |
| Maven verification | `mvn verify` succeeded in the workspace; `mvn clean verify` succeeded from a temporary copy. The workspace clean phase could not remove a locked `target\classes` directory. |
| VS Code launch | The existing `Main` launch paths and full-scan arguments were preserved. The Java debugger build did not complete in this environment, so an actual VS Code launch remains unverified; the equivalent packaged-JAR run using the configured repository root completed successfully. |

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
