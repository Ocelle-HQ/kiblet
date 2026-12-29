// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.FileAt.TextFile;
import dev.ocelle.kiblet.core.source.Standing.How;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Runs with {@code -Precords=<folder>} and holds NFR-001: few questions, no wrong answer. */
@EnabledIfSystemProperty(named = "records", matches = ".+")
class RealRecordsTest {

    @Test
    void fewRecordsWaitAndNoneIsWronglyOffered() throws IOException {
        var folder = Path.of(System.getProperty("records"));
        var files = new ArrayList<FileAt>();
        try (var paths = Files.walk(folder)) {
            for (var path : paths.filter(p -> p.toString().endsWith(".md") && Files.isRegularFile(p)).toList()) {
                files.add(new TextFile(folder.relativize(path).toString(), Files.readString(path)));
            }
        }
        var standings = Standings.of(new FolderAt("now", files));
        assertFalse(standings.records().isEmpty(), "no record in " + folder);

        var groups = new TreeMap<String, List<Integer>>();
        standings.records().forEach((number, found) -> {
            var stands = Standings.stand(found.adr(), found.reasons(), Optional.empty());
            groups.computeIfAbsent(group(stands), g -> new ArrayList<>()).add(number);
            var status = found.adr().status().getFirst().text();
            if (status.startsWith("Proposed") || status.startsWith("Superseded")) {
                assertTrue(stands.stream().noneMatch(s -> s.how() == How.COUNTS), "wrongly offered: " + number);
            }
            stands.forEach(s -> s.reasons().forEach(cause -> System.out.println(number + " " + s.point().decision()
                    + " " + s.how() + " " + cause)));
        });
        groups.forEach((group, numbers) -> System.out.println(group + ": " + numbers.size() + " " + numbers));
        System.out.println("fault: " + standings.messages().size() + " " + standings.messages());
        int waiting = groups.getOrDefault("waits in part", List.of()).size()
                + groups.getOrDefault("waits as a whole", List.of()).size();
        assertTrue(waiting <= 20, waiting + " wait");
    }

    private static String group(List<Standing> stands) {
        return switch (stands.getFirst().how()) {
            case WAITS, LEFT_OUT -> "waits as a whole";
            case NOT_ACCEPTED_YET -> "not accepted yet";
            case NO_LONGER_COUNTS -> "no longer counts";
            case COUNTS -> stands.stream().anyMatch(s -> s.how() == How.WAITS) ? "waits in part" : "clean";
        };
    }
}
