
package com.igloo.errorinventory.extractor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.ArrayInitializerExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MemberValuePair;
import com.igloo.errorinventory.model.HandlerEntry;

public class HandlerExtractor {

    public List<HandlerEntry> extract(
            CompilationUnit compilationUnit,
            String repo,
            Path javaFile,
            Path repositoryPath) {

        List<HandlerEntry> handlerEntries = new ArrayList<>();

        String packageName = compilationUnit.getPackageDeclaration()
                .map(declaration -> declaration.getNameAsString())
                .orElse("");

        for (ClassOrInterfaceDeclaration classDeclaration :
                compilationUnit.findAll(ClassOrInterfaceDeclaration.class)) {

            if (!classDeclaration.getNameAsString()
                    .endsWith("ControllerAdvisory")) {
                continue;
            }

            String advisoryClass = classDeclaration.getNameAsString();

            for (MethodDeclaration method : classDeclaration.getMethods()) {

                for (AnnotationExpr annotation : method.getAnnotations()) {

                    if (!annotation.getNameAsString()
                            .endsWith("ExceptionHandler")) {
                        continue;
                    }

                    if (annotation.isSingleMemberAnnotationExpr()) {

                        extractExceptionClasses(
                                annotation.asSingleMemberAnnotationExpr()
                                        .getMemberValue(),
                                compilationUnit,
                                packageName,
                                repo,
                                advisoryClass,
                                handlerEntries
                        );

                    } else if (annotation.isNormalAnnotationExpr()) {

                        for (MemberValuePair pair :
                                annotation.asNormalAnnotationExpr().getPairs()) {

                            if (pair.getNameAsString().equals("value")) {

                                extractExceptionClasses(
                                        pair.getValue(),
                                        compilationUnit,
                                        packageName,
                                        repo,
                                        advisoryClass,
                                        handlerEntries
                                );
                            }
                        }
                    }
                }
            }
        }

        return handlerEntries;
    }

    private void extractExceptionClasses(
            Expression expression,
            CompilationUnit compilationUnit,
            String packageName,
            String repo,
            String advisoryClass,
            List<HandlerEntry> handlerEntries) {

        if (expression.isClassExpr()) {

            String exceptionName = expression.asClassExpr()
                    .getType().asString();

            String resolvedName = exceptionName;
            boolean externalCandidate = false;
            boolean foundImport = false;

            // Fully qualified class reference.
            if (exceptionName.contains(".")) {

                externalCandidate = true;

            } else {

                // Check explicit imports.
                for (var importDeclaration : compilationUnit.getImports()) {

                    if (importDeclaration.isAsterisk()) {
                        continue;
                    }

                    String importedName =
                            importDeclaration.getNameAsString();

                    if (importedName.endsWith("." + exceptionName)) {

                        resolvedName = importedName;
                        externalCandidate = true;
                        foundImport = true;
                        break;
                    }
                }

                // Check java.lang classes.
                if (!foundImport && isJavaLangClass(exceptionName)) {

                    resolvedName = "java.lang." + exceptionName;
                    externalCandidate = true;
                }

                // Otherwise, assume it belongs to the current package.
                if (!foundImport && !externalCandidate
                        && !packageName.isBlank()) {

                    resolvedName = packageName + "." + exceptionName;
                }

                // Wildcard imports are ambiguous without type resolution.
                if (!foundImport && !externalCandidate
                        && compilationUnit.getImports().stream()
                                .anyMatch(importDeclaration ->
                                        importDeclaration.isAsterisk())) {

                    externalCandidate = true;
                }
            }

            handlerEntries.add(new HandlerEntry(
                    repo,
                    advisoryClass,
                    resolvedName,
                    externalCandidate
            ));

        } else if (expression.isArrayInitializerExpr()) {

            ArrayInitializerExpr arrayExpr =
                    expression.asArrayInitializerExpr();

            for (Expression value : arrayExpr.getValues()) {

                extractExceptionClasses(
                        value,
                        compilationUnit,
                        packageName,
                        repo,
                        advisoryClass,
                        handlerEntries
                );
            }
        }
    }

    private boolean isJavaLangClass(String className) {

        try {
            Class.forName("java.lang." + className);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
