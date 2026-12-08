
package com.igloo.errorinventory.repository;

import java.nio.file.Files;
import java.nio.file.Path;

public class JavaSourceLocator {

    public Path findJavaSourceDirectory(Path repositoryPath) {

        Path sourcePath = repositoryPath
                .resolve("src")
                .resolve("main")
                .resolve("java");

        if (!Files.isDirectory(sourcePath)) {
            throw new IllegalArgumentException(
                    "Java source directory not found: " + sourcePath
            );
        }

        return sourcePath;
    }
}
