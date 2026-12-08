
package com.igloo.errorinventory.extractor;

import java.util.ArrayList;
import java.util.List;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.stmt.ReturnStmt;
import com.igloo.errorinventory.model.StatusUsageEntry;

public class StatusUsageExtractor {

    public List<StatusUsageEntry> extract(
            CompilationUnit compilationUnit,
            String repo) {

        List<StatusUsageEntry> entries = new ArrayList<>();

        boolean importsHttpStatus = hasHttpStatusImport(compilationUnit);

        for (ClassOrInterfaceDeclaration classDeclaration :
                compilationUnit.findAll(ClassOrInterfaceDeclaration.class)) {

            if (!classDeclaration.getNameAsString()
                    .endsWith("ControllerAdvisory")) {
                continue;
            }

            for (MethodDeclaration method : classDeclaration.getMethods()) {

                if (!isExceptionHandlerMethod(method)) {
                    continue;
                }

                // Examine return statements inside the handler method.
                for (ReturnStmt returnStmt : method.findAll(ReturnStmt.class)) {

                    if (returnStmt.getExpression().isEmpty()) {
                        continue;
                    }

                    Expression returnExpression =
                            returnStmt.getExpression().get();

                    // Case 1: HttpStatus.BAD_REQUEST
                    for (FieldAccessExpr fieldAccess :
                            returnExpression.findAll(FieldAccessExpr.class)) {

                        String scope = fieldAccess.getScope().toString();

                        boolean isHttpStatusReference =
                                scope.equals("org.springframework.http.HttpStatus")
                                || (scope.equals("HttpStatus")
                                        && importsHttpStatus);

                        if (isHttpStatusReference) {

                            entries.add(new StatusUsageEntry(
                                    repo,
                                    fieldAccess.getNameAsString()
                            ));
                        }
                    }

                    // Case 2: Statically imported BAD_REQUEST
                    for (NameExpr nameExpr :
                            returnExpression.findAll(NameExpr.class)) {

                        String statusName = nameExpr.getNameAsString();

                        if (hasStaticHttpStatusImport(
                                compilationUnit,
                                statusName)) {

                            entries.add(new StatusUsageEntry(
                                    repo,
                                    statusName
                            ));
                        }
                    }
                }
            }
        }

        return entries;
    }

    private boolean isExceptionHandlerMethod(MethodDeclaration method) {

        for (AnnotationExpr annotation : method.getAnnotations()) {

            if (annotation.getNameAsString()
                    .endsWith("ExceptionHandler")) {
                return true;
            }
        }

        return false;
    }

    private boolean hasHttpStatusImport(
            CompilationUnit compilationUnit) {

        for (ImportDeclaration importDeclaration :
                compilationUnit.getImports()) {

            if (importDeclaration.isStatic()) {
                continue;
            }

            String importName = importDeclaration.getNameAsString();

            if (importName.equals("org.springframework.http.HttpStatus")
                    || (importDeclaration.isAsterisk()
                            && importName.equals("org.springframework.http"))) {
                return true;
            }
        }

        return false;
    }

    private boolean hasStaticHttpStatusImport(
            CompilationUnit compilationUnit,
            String statusName) {

        for (ImportDeclaration importDeclaration :
                compilationUnit.getImports()) {

            if (!importDeclaration.isStatic()) {
                continue;
            }

            String importName = importDeclaration.getNameAsString();

            // Explicit static import:
            // import static org.springframework.http.HttpStatus.BAD_REQUEST;
            if (importName.equals(
                    "org.springframework.http.HttpStatus." + statusName)) {
                return true;
            }

            // Wildcard static import:
            // import static org.springframework.http.HttpStatus.*;
            if (importDeclaration.isAsterisk()
                    && importName.equals(
                            "org.springframework.http.HttpStatus")) {
                return true;
            }
        }

        return false;
    }
}
