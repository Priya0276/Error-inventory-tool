
package com.igloo.errorinventory.issue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import com.igloo.errorinventory.model.ErrorCodeEntry;
import com.igloo.errorinventory.model.IssueEntry;

public class DuplicateCodeDetector {

    public List<IssueEntry> detect(List<ErrorCodeEntry> entries) {

        List<IssueEntry> issues = new ArrayList<>();

        Map<String, List<ErrorCodeEntry>> groupedEntries =
                new TreeMap<>();

        for (ErrorCodeEntry entry : entries) {

            String groupKey = entry.getRepo() + "\0"
                    + entry.getEnumClass() + "\0"
                    + entry.getCodeValue();

            groupedEntries.computeIfAbsent(
                    groupKey,
                    key -> new ArrayList<>()
            ).add(entry);
        }

        for (List<ErrorCodeEntry> group : groupedEntries.values()) {

            TreeSet<String> entryNames = new TreeSet<>();

            for (ErrorCodeEntry entry : group) {
                entryNames.add(entry.getEntryName());
            }

            if (entryNames.size() > 1) {

                ErrorCodeEntry example = group.get(0);

                String details =
                        "Code value " + example.getCodeValue()
                        + " is used by multiple entries: "
                        + String.join(", ", entryNames);

                issues.add(new IssueEntry(
                        example.getRepo(),
                        "DUPLICATE_CODE",
                        details,
                        example.getFile()
                ));
            }
        }

        return issues;
    }
}
