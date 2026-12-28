# Kiblet charter

## Policy Summary

- Only rules a human approved, in the version that human saw, count. No agent key can approve.
- Keep the core free of Spring, storage and other I/O. Choose adapters through configuration.
- Work test first. One shared conformance suite per port. At least 90 percent line and branch coverage.
- Keep CI light. Draft PRs within five minutes, ready PRs within twelve, slow checks weekly.
- This repository is public. No private rules, customer names, keys or private plans.

## Project intent

Kiblet gives coding agents the rules a human approved, and remembers what happens to those rules. It proposes, a human approves, and only approved rules in force count. Kiblet is generic. It works with any project and agent tool that can use its open interfaces, and assumes no other product.

## Languages and frameworks

Use Java 25, Gradle and Spring Boot. Apply hexagonal architecture. Keep the core free of Spring, storage and other I/O. Reach storage, sources, access and agents through ports. Choose adapters through configuration, including adapters built outside this repository. Start with SQLite as the source of truth. Call no language model.

## Testing

Test first. Test invariants with deterministic time, example and property tests. Share one conformance suite per port, so every adapter proves the same behavior. Exercise crashes, duplicates, concurrency and access across projects. Add a regression test for every defect. Use mutation tests as diagnostics only.

## Quality gates

Require passing CI, automatic checks of the architecture and at least 90 percent line and branch coverage. Require the SonarQube Cloud gate with zero new issues once it is configured. No blanket suppression, silent acceptance or gate weakening.

## Review

Require focused review before merge. Review the approval path, access between projects, storage migrations, public interfaces, dependencies and CI cost for relevant changes.

## CI budget

Target five minutes elapsed for draft PRs and twelve minutes for ready PRs, with one required job for build and tests. Move slow checks to a weekly run. Cancel superseded PR runs. Add a check to PRs only when it catches defects the others miss and fits the budget.

## Building and running

Build independently from public inputs under EUPL-1.2. Run as one small server without other services. Listen on loopback only unless the operator configures more.

## Documentation

Keep public interfaces and their examples in this repository. Update the documentation in the same change as the behavior.

## Boundaries

No agent key can approve a rule. Never reveal that a private rule was left out. Never mix rules, proposals or corrections of projects. Keep private rules, customer names, keys and private plans out of this repository. Never pass secrets to untrusted builds.

## Changing this charter

Propose charter changes by pull request with a reason. Regenerate and validate the bundle. Obtain maintainer review before adoption.

## Exceptions

Require a documented reason, narrow scope, owner and expiry for exceptions. Do not waive genuine new issues to merge.
