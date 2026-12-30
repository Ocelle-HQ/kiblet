// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.HiddenCharacters;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Preview;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import java.util.List;

/** What some public projects get of a version, as the file calls it. */
record PreviewBody(List<String> projects, Given rule, boolean sourceLeftOut, List<LeftOut> leftOut) {

    record Given(String text, String reason, String priority, boolean allProjects, List<String> kinds,
            List<String> paths, List<VersionBody.LinkBody> links, List<String> hiddenCharacters) {}

    record LeftOut(VersionBody.LinkBody link, boolean canAppear) {}

    static PreviewBody of(Preview preview) {
        var content = preview.rule().content();
        return new PreviewBody(preview.projects().stream().map(ProjectId::value).sorted().toList(),
                new Given(content.text(), content.reason(), content.priority().name(),
                        content.reach() instanceof Reach.AllProjects, VersionBody.kinds(content),
                        VersionBody.paths(content), VersionBody.LinkBody.of(content.links()),
                        VersionBody.names(HiddenCharacters.in(content))),
                preview.leftOut().stream().anyMatch(left -> left.link() instanceof Link.ComesFrom),
                preview.leftOut().stream().filter(left -> !(left.link() instanceof Link.ComesFrom))
                        .map(left -> new LeftOut(VersionBody.LinkBody.of(left.link()), left.canAppear())).toList());
    }
}
