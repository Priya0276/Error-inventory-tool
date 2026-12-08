
package com.igloo.errorinventory.scanner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public class JavaFileScanner {

    public List<Path> findJavaFiles(Path sourcePath) throws IOException {

        try (Stream<Path> paths = Files.walk(sourcePath)) {

            return paths
                    .filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList();
        }
    }
}
