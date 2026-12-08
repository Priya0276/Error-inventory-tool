package com.igloo.errorinventory.model;

public class StatusUsageEntry {

    private final String repo;
    private final String statusValue;

    public StatusUsageEntry(String repo, String statusValue) {
        this.repo = repo;
        this.statusValue = statusValue;
    }

    public String getRepo() {
        return repo;
    }

    public String getStatusValue() {
        return statusValue;
    }
}
