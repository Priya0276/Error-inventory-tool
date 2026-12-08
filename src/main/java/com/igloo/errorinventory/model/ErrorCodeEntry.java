
package com.igloo.errorinventory.model;

public class ErrorCodeEntry {

    private final String repo;
    private final String enumClass;
    private final String file;
    private final String entryName;
    private final String codeValue;
    private final String errorMessage;

    // Retains compatibility with existing code and tests.
    public ErrorCodeEntry(
            String repo,
            String enumClass,
            String file,
            String entryName,
            String codeValue) {

        this(repo, enumClass, file, entryName, codeValue, "");
    }

    // Constructor including the error message.
    public ErrorCodeEntry(
            String repo,
            String enumClass,
            String file,
            String entryName,
            String codeValue,
            String errorMessage) {

        this.repo = repo;
        this.enumClass = enumClass;
        this.file = file;
        this.entryName = entryName;
        this.codeValue = codeValue;
        this.errorMessage = errorMessage == null ? "" : errorMessage;
    }

    public String getRepo() {
        return repo;
    }

    public String getEnumClass() {
        return enumClass;
    }

    public String getFile() {
        return file;
    }

    public String getEntryName() {
        return entryName;
    }

    public String getCodeValue() {
        return codeValue;
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}
