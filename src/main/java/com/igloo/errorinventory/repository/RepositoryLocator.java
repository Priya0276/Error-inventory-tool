
package com.igloo.errorinventory.repository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class RepositoryLocator {

    private static final List<String> ALLOWED_REPOSITORIES = List.of(
            "igloo-benefits-management-service",
            "igloo-non-cde-card-management-service",
            "igloo-cde-card-management-service",
            "igloo-settlement-management-service",
            "igloo-member-plan-management-service"
    );

    public Path findRepository(Path reposRoot, String repoName) {

        if (!ALLOWED_REPOSITORIES.contains(repoName)) {
            throw new IllegalArgumentException(
                    "Repository is not in the approved list: " + repoName
            );
        }

        if (!Files.isDirectory(reposRoot)) {
            throw new IllegalArgumentException(
                    "Repository root does not exist: " + reposRoot
            );
        }

        Path repositoryPath = reposRoot.resolve(repoName).normalize();

        if (!Files.isDirectory(repositoryPath)) {
            throw new IllegalArgumentException(
                    "Repository folder not found: " + repositoryPath
            );
        }

        return repositoryPath;
    }
}
