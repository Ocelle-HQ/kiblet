# Research

Throwaway programs outside the repository, 29 December 2026. Java 25.0.5, Spring Boot 4.2.1, which brings Spring Security 7.2.1, Spring Framework 7.1.1, Tomcat 11.0.30, Jackson 3.1.9. Requests went over a real port; status, headers and content were compared as bytes. Each result that a decision rests on becomes a test.

| # | Question | Result | Used in |
|---|---|---|---|
| R-1 | Spring's `AuthenticationFilter` for own secrets | Works. Its success handler sends a redirect and its failure answer has no `WWW-Authenticate`: replace both. As a bean it is registered twice: keep it a local object. Without `STATELESS` a refused request gets a session cookie | PD-4 |
| R-2 | `opaqueToken` of the resource server instead | Accepts two `Authorization` headers and uses the first; 6 more jars | PD-4 |
| R-3 | One refusal for 18 kinds of wrong visit | The same bytes, when one class answers for the entry point, access denied, a failed secret and the firewall. The firewall's answer needs Spring's four header writers. With an empty origin list CORS must not be configured, or `Vary` differs | PD-5 |
| R-4 | Addresses in unusual form | `%61` is read as `a` by the rule and by the code alike. No form reached another project. `;`, `//`, `..`, `%2e` are stopped by the firewall; `%2f`, `%5c`, `%00` and a bad host by Tomcat, the same with and without a key | PD-5 |
| R-5 | Errors after the door | Without a rule each 400, 404, 405, 429 and 500 turns into 401. `dispatcherTypeMatchers(ERROR).permitAll()` gives the true status; a direct call of `/error` stays closed | PD-4 |
| R-6 | CSRF protection without switching it off | Works when requests with an `Authorization` header and the sign-in are left out, because a browser never adds that header itself. The built-in repositories set a cookie; one that keeps nothing does not | PD-4 |
| R-7 | Own protection by origin in Spring Security 7.2.1 | None | PD-6 |
| R-8 | A page that pretends to be Kiblet's own address | Spring's CORS filter lets it pass (200). A first filter chain that refuses every origin not named stops it, and also `null`, empty and doubled headers | PD-6 |
| R-9 | A named page | Preflight and headers right, also on 401, 403, 404 and 429; `Retry-After` readable; no credentials header | PD-6 |
| R-10 | Spring's factor with a valid time | Allowed until 10 minutes minus 1 ns, refused at 10 minutes and with a sign-in only. A proof from the future is accepted: do not hand it over | PD-7 |
| R-11 | List of all addresses | All `HandlerMapping` beans, with a failure for an unknown kind, plus servlets. `DispatcherServlet` itself knows its list only after the first request. A separate management port is not in the list, but the same doors guard it, also with every endpoint switched on | PD-5 |
| R-12 | Visitor's address behind a proxy | Spring Boot's `native` trusts all private networks: a client there chose its own address. With only the proxy named it did not. `framework` can always be fooled | PD-8 |
| R-13 | BCrypt strength 12 | 285 to 370 ms for a check here. More than 72 bytes: refused when made, but only the first 72 compared when checked. NFC and NFD forms of one text do not match | PD-3 |
| R-14 | Secrets in the log | At the default level Spring warns with the refused value of a validation and with text of unreadable JSON. At `DEBUG` it writes request and answer objects with their `toString`, at `TRACE` the `Authorization` header; Tomcat writes the raw request at `TRACE` | PD-9 |
| R-15 | Sign-in with an old secret in the header | 401, unless the filter leaves that address out | PD-4 |
| R-16 | Visitor in a functional route, as MCP servers use | There, on the request's thread | not used now |
| R-17 | A connection of its own for each look-up in SQLite | 0.2 ms. With 8 threads beside another process that made 2,253 changes in 4 s: 13,578 look-ups, none failed, slowest 0.9 s | PD-2 |
| R-18 | Four processes claim at the same moment | One made it, three refused (`BEGIN IMMEDIATE`) | PD-2 |
| R-19 | The file is removed while the server runs | The next look-up fails; no new file is made (opened without `CREATE`) | PD-2 |
| R-20 | Checks of the OpenAPI file | `oasdiff` 1.46.0: 19 of 19 trial changes right (13 harmful, 6 harmless), for 3.0 and 3.1; 0.05 s. `openapi-diff-core` 2.1.8: 18 for 3.0, 15 for 3.1, 55 jars | PD-10 |
| R-21 | Is the file valid? | `oasdiff validate --fail-on INFO` finds examples that do not fit; at its default they pass. It misses values under `examples:` in a schema: use `example:` there | PD-10 |
| R-22 | Do answers fit the file? | `com.networknt:json-schema-validator` 3.0.9 (Jackson 3, 1.1 MB more) finds missing fields, wrong types and times. An extra field passes unless the test closes the schemas | PD-10 |
| R-23 | What the landed core changes for the plan | `Lock.HELD` refuses at once inside one process; `checkHeader`, `lock` and `connect` are also used by `Backup` and `Restore`; `Layout.shipped` and the build's list know one folder; `Commands.run` takes exactly three arguments | PD-2, PD-12 |
| R-24 | What a store check costs and finds | All projects and rules: 1.2 ms with 100 rules, 5 ms with 1,000. With one page of the file overwritten it noticed 68 of 79 cases at 1,000 rules; asking for one project noticed 1 | PD-18 |
| R-25 | What the health address says in Spring Boot 4.2.1 | By default also `"groups":["liveness","readiness"]`, and `/actuator/health/liveness` answers `UP` while health is `DOWN`. With `management.endpoint.health.probes.enabled=false` only the status, and nothing below. The cause is never in the answer | PD-18 |

Not tried: an MCP server, answers that stream, TLS, IPv6, a real proxy product, CodeQL on the new code, `oasdiff` on macOS.

**Supply chain**

| What | Version | Where | Checked by |
|---|---|---|---|
| `spring-boot-starter-security` | from the version list of Spring Boot 4.2.1 | server | lock file |
| `com.networknt:json-schema-validator` | 3.0.9, Apache-2.0 | tests of the server | lock file |
| ArchUnit (`archunit-junit6`) | 1.5.1, the version the core already uses | tests of the server | lock file |
| `oasdiff` | 1.46.0, Apache-2.0, one program without dependencies, 7 MB | build only | SHA-256 in the build, one for each system, from the release's `checksums.txt` |
