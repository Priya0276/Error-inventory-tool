
package com.igloo.errorinventory.parser;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;

import java.io.IOException;
import java.nio.file.Path;

public class JavaSourceParser {

    private final JavaParser parser;

    public JavaSourceParser() {

        ParserConfiguration configuration = new ParserConfiguration();

        configuration.setLanguageLevel(
                ParserConfiguration.LanguageLevel.JAVA_17
        );

        this.parser = new JavaParser(configuration);
    }

    public CompilationUnit parseFile(Path javaFile) throws IOException {

        ParseResult<CompilationUnit> result = parser.parse(javaFile);

        if (result.getResult().isEmpty()) {
            throw new IllegalArgumentException(
                    "Could not parse Java file: " + javaFile
            );
        }

        return result.getResult().get();
    }
}
