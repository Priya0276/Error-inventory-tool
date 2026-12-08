
package com.igloo.errorinventory.model;

public class IssueEntry {

    private final String repo;
    private final String issueType;
    private final String details;
    private final String file;

    public IssueEntry(
            String repo,
            String issueType,
            String details,
            String file) {

        this.repo = repo;
        this.issueType = issueType;
        this.details = details;
        this.file = file;
    }

    public String getRepo() {
        return repo;
    }

    public String getIssueType() {
        return issueType;
    }

    public String getDetails() {
        return details;
    }

    public String getFile() {
        return file;
    }
}
