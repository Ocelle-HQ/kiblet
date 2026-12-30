// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.test.context.TestPropertySource;

/**
 * The one server for tests that make projects or need sources: other tests count the projects of theirs. At the
 * addresses of the sources is nothing, so each is read once, in vain.
 *
 * <p>A test makes the public project that it needs itself, for no longer than it runs: another one makes them private.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@TestPropertySource(properties = {
        "made-up.server=projects",
        "kiblet.source-copies=build/tmp/source-copies",
        "kiblet.sources[0].name=team",
        "kiblet.sources[0].address=/made-up/team",
        "kiblet.sources[0].branch=main",
        "kiblet.sources[0].folder=adr",
        "kiblet.sources[0].project=all",
        "kiblet.sources[0].every=1000d",
        "kiblet.sources[1].name=own",
        "kiblet.sources[1].address=/made-up/own",
        "kiblet.sources[1].branch=main",
        "kiblet.sources[1].folder=adr",
        "kiblet.sources[1].project=test",
        "kiblet.sources[1].every=1000d"})
public @interface ServerWithProjects {}
