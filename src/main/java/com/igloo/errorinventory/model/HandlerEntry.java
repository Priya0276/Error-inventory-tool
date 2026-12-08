
package com.igloo.errorinventory.model;

public class HandlerEntry {

    private final String repo;
    private final String advisoryClass;
    private final String exceptionClass;
    private final boolean externalCandidate;

    public HandlerEntry(
            String repo,
            String advisoryClass,
            String exceptionClass,
            boolean externalCandidate) {

        this.repo = repo;
        this.advisoryClass = advisoryClass;
        this.exceptionClass = exceptionClass;
        this.externalCandidate = externalCandidate;
    }

    public String getRepo() {
        return repo;
    }

    public String getAdvisoryClass() {
        return advisoryClass;
    }

    public String getExceptionClass() {
        return exceptionClass;
    }

    public boolean isExternalCandidate() {
        return externalCandidate;
    }
}
