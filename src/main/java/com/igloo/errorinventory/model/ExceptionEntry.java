
package com.igloo.errorinventory.model;

public class ExceptionEntry {

    private final String repo;
    private final String exceptionClass;
    private final String file;

    public ExceptionEntry(
            String repo,
            String exceptionClass,
            String file) {

        this.repo = repo;
        this.exceptionClass = exceptionClass;
        this.file = file;
    }

    public String getRepo() {
        return repo;
    }

    public String getExceptionClass() {
        return exceptionClass;
    }

    public String getFile() {
        return file;
    }
}
