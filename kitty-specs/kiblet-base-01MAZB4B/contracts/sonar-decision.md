# Sonar decision

Inputs: the event name and event file from GitHub, the actor, the repository name, `SONAR_ENABLED`, and `SONAR_TOKEN_PRESENT` (`true` or `false`). Rows are tried from top to bottom.

| # | Case | Result | Job |
|---|---|---|---|
| 1 | Pull request, draft | nothing to do | not changed |
| 2 | Pull request, ready, untrusted: head repository missing or different, or author or actor is `dependabot[bot]` | notice: this pull request cannot receive the token; `main` is analysed later | green |
| 3 | `SONAR_ENABLED` is not exactly `true`, pull request | notice: Sonar is not enabled yet | green |
| 4 | `SONAR_ENABLED` is not exactly `true`, `main` | nothing to do | green |
| 5 | Token missing | error | red |
| 6 | Otherwise | analyse, then check the gate | red unless zero new issues |

A missing or unreadable event file, or an event that is neither a pull request nor a push, is an error (red).

"Notice" means: a GitHub notice and a line in the job summary, both starting with "Sonar did not run". The result is written as `analyse=true` or `analyse=false` to the step output.

## Gate

Reads `.scannerwork/report-task.txt`, asks SonarQube Cloud for the analysis of that task, then for its gate. Passes only if the gate status is `OK` and it has the condition `new_violations` with status `OK` and value `0`. Every other answer, a missing file and a failed request are red. The token is never printed.
