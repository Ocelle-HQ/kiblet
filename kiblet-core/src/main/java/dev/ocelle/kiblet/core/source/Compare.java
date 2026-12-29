// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/** What differs between two texts of a record, after the normal form of section 4 of the contract. */
public final class Compare {

    private Compare() {}

    /**
     * Nothing is said here about how decisions stand. A text that cannot be read differs from every other.
     * Sections are in the order of {@code now}, then those that are gone.
     */
    public static Report.Differs pages(Page before, Page now) {
        if (before.text().equals(now.text())) {
            return new Report.Differs(false, false, List.of(), List.of(), List.of());
        }
        var one = before.adr();
        var other = now.adr();
        boolean unread = one.isEmpty() || other.isEmpty();
        return new Report.Differs(
                unread || !Sentences.normal(one.get().title()).equals(Sentences.normal(other.get().title())),
                unread || one.get().docStatus() != other.get().docStatus(),
                differing(sections(other), sections(one), unread),
                differing(decisions(other), decisions(one), unread).stream().sorted().toList(),
                List.of());
    }

    /** Sections of the same name are compared together. */
    private static Map<String, List<String>> sections(Optional<RecordReader.Adr> adr) {
        return adr.map(RecordReader.Adr::sections).orElse(List.of()).stream()
                .collect(Collectors.groupingBy(RecordReader.Section::name, LinkedHashMap::new,
                        Collectors.mapping(RecordReader.Section::text, Collectors.toList())));
    }

    private static Map<Integer, String> decisions(Optional<RecordReader.Adr> adr) {
        return adr.map(RecordReader.Adr::decisions).orElse(List.of()).stream()
                .collect(Collectors.toMap(RecordReader.Decision::number, RecordReader.Decision::text,
                        (a, b) -> a, LinkedHashMap::new));
    }

    private static <K> List<K> differing(Map<K, ?> one, Map<K, ?> other, boolean all) {
        var keys = new LinkedHashSet<K>(one.keySet());
        keys.addAll(other.keySet());
        return keys.stream().filter(k -> all || !Objects.equals(one.get(k), other.get(k))).toList();
    }
}
