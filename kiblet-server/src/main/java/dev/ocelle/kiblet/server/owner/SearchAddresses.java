// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Look;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.server.problem.Problem;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner finds rules by words. */
@RestController
class SearchAddresses {

    private static final int MOST_CHARACTERS = 500;

    /** A rule that was found, with the versions that wait or are in force, or else the newest. */
    record Found(UUID rule, List<VersionBody> versions) {}

    /** @param place counted from 1, so it is also how many hits the next page passes over */
    private record Hit(long place, List<Look.Named> versions) {}

    @GetMapping(path = "/owner/search", produces = MediaType.APPLICATION_JSON_VALUE)
    Page<Found> search(OwnerDesk desk, @RequestParam(defaultValue = "") String words,
            @RequestParam(required = false) String after, @RequestParam(required = false) String limit) {
        if (words.codePointCount(0, words.length()) > MOST_CHARACTERS) {
            throw Problem.badRequest();
        }
        var page = Page.<Hit>cut(VersionBody.list("search", words),
                (last, most) -> hits(desk, words, last.map(Page.Place::number).orElse(0L), most),
                hit -> new Page.Place(hit.place(), ""),
                hit -> hit.versions().stream().mapToLong(VersionBody::characters).sum(), after, limit);
        var projects = VersionBody.projects(desk);
        return page.map(hit -> new Found(hit.versions().getFirst().rule().value(),
                hit.versions().stream().map(named -> VersionBody.of(named, projects)).toList()));
    }

    private static List<Hit> hits(OwnerDesk desk, String words, long sent, int most) {
        // Nothing stops a person from making a mark with a place before the first.
        var passed = Math.max(0, sent);
        var rules = desk.search(words, passed, most);
        return IntStream.range(0, rules.size()).mapToObj(index -> new Hit(passed + index + 1,
                rules.get(index).versions().reversed().stream()
                        .map(version -> new Look.Named(rules.get(index).id(), version)).toList())).toList();
    }
}
