
package com.igloo.errorinventory.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.EnumConstantDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.igloo.errorinventory.extractor.HandlerExtractor;
import com.igloo.errorinventory.extractor.StatusUsageExtractor;
import com.igloo.errorinventory.issue.IssueDetector;
import com.igloo.errorinventory.model.ErrorCodeEntry;
import com.igloo.errorinventory.model.ExceptionEntry;
import com.igloo.errorinventory.model.HandlerEntry;
import com.igloo.errorinventory.model.IssueEntry;
import com.igloo.errorinventory.model.StatusUsageEntry;
import com.igloo.errorinventory.parser.JavaSourceParser;
import com.igloo.errorinventory.report.ErrorCodeCsvWriter;
import com.igloo.errorinventory.report.ExceptionCsvWriter;
import com.igloo.errorinventory.report.HandlerCsvWriter;
import com.igloo.errorinventory.report.IssuesCsvWriter;
import com.igloo.errorinventory.report.StatusUsageCsvWriter;
import com.igloo.errorinventory.report.SummaryMarkdownWriter;
import com.igloo.errorinventory.repository.JavaSourceLocator;
import com.igloo.errorinventory.repository.RepositoryLocator;
import com.igloo.errorinventory.scanner.JavaFileScanner;

import picocli.CommandLine;
import picocli.CommandLine.Option;

@CommandLine.Command(
        name = "error-inventory",
        description = "Scans Igloo repositories and generates error inventory reports."
)
public class InventoryCommand implements Runnable {

    private static final List<String> REPOSITORY_NAMES = List.of(
            "igloo-benefits-management-service",
            "igloo-non-cde-card-management-service",
            "igloo-cde-card-management-service",
            "igloo-settlement-management-service",
            "igloo-member-plan-management-service"
    );

    @Option(
            names = "--repos-root",
            description = "Parent folder containing all five repositories",
            required = true
    )
    private String reposRoot;

    @Option(
            names = "--output",
            description = "Folder where reports will be generated",
            required = true
    )
    private String output;

    @Option(
            names = "--repo",
            description = "Optional repository name to scan"
    )
    private String repo;

    @Override
    public void run() {

        System.out.println("Error Inventory Tool");

        try {

            Path reposRootPath = Path.of(reposRoot);
            Path outputPath = Path.of(output);

            RepositoryLocator locator = new RepositoryLocator();

            List<Path> repositoriesToScan = new ArrayList<>();

            // STEP 1: Identify repositories to scan

            if (repo != null && !repo.isBlank()) {

                // Scan only the repository supplied through --repo
                repositoriesToScan.add(
                        locator.findRepository(reposRootPath, repo)
                );

            } else {

                // No --repo supplied: scan all five repositories
                for (String repositoryName : REPOSITORY_NAMES) {

                    Path candidatePath =
                            reposRootPath.resolve(repositoryName);

                    if (!Files.isDirectory(candidatePath)) {

                        System.out.println(
                                "WARNING: Repository not found, skipping: "
                                        + repositoryName
                        );

                        continue;
                    }

                    repositoriesToScan.add(
                            locator.findRepository(
                                    reposRootPath,
                                    repositoryName
                            )
                    );
                }
            }

            if (repositoriesToScan.isEmpty()) {

                System.err.println(
                        "No repositories available to scan."
                );

                return;
            }


            // STEP 2: Prepare shared extractors and result lists

        List<ErrorCodeEntry> errorCodeEntries = new ArrayList<>();
        List<ExceptionEntry> exceptionEntries = new ArrayList<>();
        List<HandlerEntry> handlerEntries = new ArrayList<>();
        List<StatusUsageEntry> statusUsageEntries = new ArrayList<>();

            int totalJavaFiles = 0;
            int successfullyParsed = 0;
            int failedToParse = 0;

            int classCount = 0;
            int interfaceCount = 0;
            int enumCount = 0;
            int recordCount = 0;
            int annotationCount = 0;

            Map<String, RepositoryScanStatistics> repositoryStatistics = new LinkedHashMap<>();
            JavaSourceLocator sourceLocator = new JavaSourceLocator();
            JavaFileScanner fileScanner = new JavaFileScanner();
            JavaSourceParser sourceParser = new JavaSourceParser();
            HandlerExtractor handlerExtractor = new HandlerExtractor();
            StatusUsageExtractor statusUsageExtractor = new StatusUsageExtractor();

            // STEP 3: Scan each repository

            for (Path repositoryPath : repositoriesToScan) {
                String statsRepositoryName =
                repositoryPath.getFileName().toString();

                RepositoryScanStatistics repositoryStats =
                new RepositoryScanStatistics();

                repositoryStatistics.put(
                statsRepositoryName,
                repositoryStats
                );

                System.out.println("\n================================");
                System.out.println(
                        "Scanning repository: "
                                + repositoryPath.getFileName()
                );
                System.out.println("================================");

                try {

                    Path sourcePath =
                            sourceLocator.findJavaSourceDirectory(
                                    repositoryPath
                            );

                // Load error-code-to-message mappings for this repository
                Properties errorMessages = loadErrorMessages(repositoryPath);

                    System.out.println(
                            "Java source directory found: " + sourcePath
                    );

                    List<Path> javaFiles =
                            fileScanner.findJavaFiles(sourcePath);
                    repositoryStats.javaFilesScanned = javaFiles.size();

                    totalJavaFiles += javaFiles.size();

                    System.out.println(
                            "Total Java files found: " + javaFiles.size()
                    );

                    // Parse each Java file once
                    for (Path javaFile : javaFiles) {

                        try {

                            CompilationUnit compilationUnit =
                                    sourceParser.parseFile(javaFile);

                            successfullyParsed++;
                            repositoryStats.successfullyParsed++;

                            // Count top-level Java declarations
                            for (TypeDeclaration<?> type :
                                    compilationUnit.getTypes()) {

                                if (type.isClassOrInterfaceDeclaration()) {

                                    if (type.asClassOrInterfaceDeclaration()
                                            .isInterface()) {

                                        interfaceCount++;

                                    } else {

                                        classCount++;
                                    }

                                } else if (type.isEnumDeclaration()) {

                                    enumCount++;

                                } else if (type.isRecordDeclaration()) {

                                    recordCount++;

                                } else if (type.isAnnotationDeclaration()) {

                                    annotationCount++;
                                }
                            }

                            String repositoryName =
                                    repositoryPath.getFileName().toString();

                            // Extract exception handlers
                            handlerEntries.addAll(
                                    handlerExtractor.extract(
                                            compilationUnit,
                                            repositoryName,
                                            javaFile,
                                            repositoryPath
                                    )
                            );

                            // Extract HTTP status constants from exception handlers
                                statusUsageEntries.addAll(
                                        statusUsageExtractor.extract(
                                                compilationUnit,
                                                repositoryName
                                        )
                                );

                            // Extract exception classes
                            for (ClassOrInterfaceDeclaration classDeclaration :
                                    compilationUnit.findAll(
                                            ClassOrInterfaceDeclaration.class
                                    )) {

                                if (!classDeclaration.isInterface()
                                        && classDeclaration.getNameAsString()
                                                .endsWith("Exception")) {

                                    String exceptionClassName =
        compilationUnit.getPackageDeclaration()
                .map(packageDeclaration ->
                        packageDeclaration.getNameAsString()
                                + "."
                                + classDeclaration.getNameAsString())
                .orElse(classDeclaration.getNameAsString());

exceptionEntries.add(
        new ExceptionEntry(
                repositoryName,
                exceptionClassName,
                repositoryPath.relativize(javaFile).toString()
        )
);
                                }
                            }

                            // Extract error-code enum entries
                            for (EnumDeclaration enumDeclaration :
                                    compilationUnit.findAll(
                                            EnumDeclaration.class
                                    )) {

                                for (EnumConstantDeclaration entry :
                                        enumDeclaration.getEntries()) {

                                    if (enumDeclaration.getNameAsString()
                                            .endsWith("ErrorCodes")
                                            && !entry.getArguments().isEmpty()
                                            && entry.getArgument(0)
                                                    .isStringLiteralExpr()) {

                                        String codeValue = entry.getArgument(0)
                                                .asStringLiteralExpr()
                                                .asString();

                                        String errorMessage = errorMessages.getProperty(codeValue, "");  

                                        errorCodeEntries.add(
                                                new ErrorCodeEntry(
                                                        repositoryName,
                                                        enumDeclaration.getNameAsString(),
                                                        repositoryPath.relativize(javaFile).toString(),
                                                        entry.getNameAsString(),
                                                        codeValue,
                                                        errorMessage
                                                )
                                        );
                                    }
                                }
                            }

                        } catch (IOException | IllegalArgumentException e) {

                            failedToParse++;
                            repositoryStats.failedToParse++;

                            System.out.println(
                                    "WARNING: Could not parse: "
                                            + javaFile
                                            + " - "
                                            + e.getMessage()
                            );
                        }
                    }

                } catch (IOException | IllegalArgumentException e) {

                    System.out.println(
                            "WARNING: Could not scan repository: "
                                    + repositoryPath.getFileName()
                                    + " - "
                                    + e.getMessage()
                    );
                }
            }

            // STEP 3.5: Detect issues across scanned repositories

System.out.println("\n--- Issue Detection ---");

List<IssueEntry> issueEntries =
        new IssueDetector().detectAll(
                errorCodeEntries,
                exceptionEntries,
                handlerEntries
        );

System.out.println(
        "Total issues detected: " + issueEntries.size()
);

// STEP 4: Generate separate reports for each repository

System.out.println("\n--- Report Generation ---");

for (Path repositoryPath : repositoriesToScan) {

    String currentRepositoryName =
            repositoryPath.getFileName().toString();

    // Create a separate output folder for this repository
    Path repositoryOutputPath =
            outputPath.resolve(currentRepositoryName);

    // Collect error-code entries for this repository
    List<ErrorCodeEntry> repositoryErrorCodeEntries =
            new ArrayList<>();

    for (ErrorCodeEntry entry : errorCodeEntries) {
        if (entry.getRepo().equals(currentRepositoryName)) {
            repositoryErrorCodeEntries.add(entry);
        }
    }

    // Collect exception entries for this repository
    List<ExceptionEntry> repositoryExceptionEntries =
            new ArrayList<>();

    for (ExceptionEntry entry : exceptionEntries) {
        if (entry.getRepo().equals(currentRepositoryName)) {
            repositoryExceptionEntries.add(entry);
        }
    }

    // Collect handler entries for this repository
    List<HandlerEntry> repositoryHandlerEntries =
            new ArrayList<>();

    for (HandlerEntry entry : handlerEntries) {
        if (entry.getRepo().equals(currentRepositoryName)) {
            repositoryHandlerEntries.add(entry);
        }
    }

    // Collect HTTP status usages for this repository
List<StatusUsageEntry> repositoryStatusUsageEntries =
        new ArrayList<>();

for (StatusUsageEntry entry : statusUsageEntries) {

    if (entry.getRepo().equals(currentRepositoryName)) {
        repositoryStatusUsageEntries.add(entry);
    }
}

// Collect issues belonging to this repository
List<IssueEntry> repositoryIssueEntries =
        new ArrayList<>();

for (IssueEntry entry : issueEntries) {

    if (entry.getRepo().equals(currentRepositoryName)) {
        repositoryIssueEntries.add(entry);
    }
}

    System.out.println(
            "\nGenerating reports for: " + currentRepositoryName
    );

    try {

        new ErrorCodeCsvWriter().write(
                repositoryErrorCodeEntries,
                repositoryOutputPath
        );

        System.out.println("Error code report generated successfully.");

    } catch (IOException e) {

        System.err.println(
                "Failed to generate error code report: "
                        + e.getMessage()
        );
    }

    try {

        new ExceptionCsvWriter().write(
                repositoryExceptionEntries,
                repositoryOutputPath
        );

        System.out.println("Exception report generated successfully.");

    } catch (IOException e) {

        System.err.println(
                "Failed to generate exception report: "
                        + e.getMessage()
        );
    }

    try {

        new HandlerCsvWriter().write(
                repositoryHandlerEntries,
                repositoryOutputPath
        );

        System.out.println("Handler report generated successfully.");

    } catch (IOException e) {

        System.err.println(
                "Failed to generate handler report: "
                        + e.getMessage()
        );
    }

    try {

    new StatusUsageCsvWriter().write(
            repositoryStatusUsageEntries,
            repositoryOutputPath
    );

    System.out.println(
            "HTTP status usage report generated successfully."
    );

} catch (IOException e) {

    System.err.println(
            "Failed to generate HTTP status usage report: "
                    + e.getMessage()
    );
}

try {

    new IssuesCsvWriter().write(
            repositoryIssueEntries,
            repositoryOutputPath
    );

    System.out.println("Issues report generated successfully.");

} catch (IOException e) {

    System.err.println(
            "Failed to generate issues report: "
                    + e.getMessage()
    );
}
try {

    RepositoryScanStatistics stats =
            repositoryStatistics.get(currentRepositoryName);

    new SummaryMarkdownWriter().write(
            currentRepositoryName,
            stats.javaFilesScanned,
            stats.successfullyParsed,
            stats.failedToParse,
            repositoryErrorCodeEntries.size(),
            repositoryExceptionEntries.size(),
            repositoryHandlerEntries.size(),
            repositoryStatusUsageEntries.size(),
            repositoryIssueEntries,
            repositoryOutputPath
    );

    System.out.println(
            "Summary Markdown report generated successfully."
    );

} catch (IOException e) {

    System.err.println(
            "Failed to generate Summary Markdown report: "
                    + e.getMessage()
    );
}
}


            // STEP 5: Print final analysis

            System.out.println("\n--- Repository Analysis ---");

            System.out.println(
                    "Repositories scanned: " + repositoriesToScan.size()
            );

            System.out.println(
                    "Total Java files: " + totalJavaFiles
            );

            System.out.println(
                    "Successfully parsed: " + successfullyParsed
            );

            System.out.println(
                    "Failed to parse: " + failedToParse
            );

            System.out.println("Classes: " + classCount);
            System.out.println("Interfaces: " + interfaceCount);
            System.out.println("Enums: " + enumCount);
            System.out.println("Records: " + recordCount);
            System.out.println("Annotations: " + annotationCount);

            System.out.println(
                    "Total error-code entries: " + errorCodeEntries.size()
            );

            System.out.println(
                    "Total exceptions: " + exceptionEntries.size()
            );

            System.out.println(
                    "Total handlers: " + handlerEntries.size()
            );

            System.out.println(
        "Total HTTP status usages: " + statusUsageEntries.size()
        );

        System.out.println(
                "Total issues detected: " + issueEntries.size()
        );

                } catch (IllegalArgumentException e) {

            System.err.println("Error: " + e.getMessage());

        }
    }
        // Loads error-code-to-message mappings from a repository's properties file
        private Properties loadErrorMessages(Path repositoryPath) {

        Properties errorMessages = new Properties();

        Path propertiesFile = repositoryPath.resolve(
                "src/main/resources/error_messages.properties"
        );

        if (!Files.isRegularFile(propertiesFile)) {
                System.out.println(
                        "WARNING: error_messages.properties not found: "
                                + propertiesFile
                );
                return errorMessages;
        }

        try (BufferedReader reader = Files.newBufferedReader(
                propertiesFile, StandardCharsets.UTF_8)) {

                errorMessages.load(reader);

                System.out.println(
                        "Loaded " + errorMessages.size()
                                + " error messages from: "
                                + propertiesFile
                );

        } catch (IOException e) {

                System.out.println(
                        "WARNING: Could not load error messages from "
                                + propertiesFile + " - " + e.getMessage()
                );
        }

        return errorMessages;
        }
    // Stores scan statistics separately for each repository
    private static class RepositoryScanStatistics {

        private int javaFilesScanned;
        private int successfullyParsed;
        private int failedToParse;
    }
}