---
affected_files: []
cycle_number: 1
mission_slug: kiblet-access-01MAZQMQ
reproduction_command:
reviewed_at: '2026-12-29T10:24:50Z'
reviewer_agent: user
wp_id: WP04
---

# Review of WP04: changes requested

## Blocking

1. **Without a UTF-8 locale the commands store another password than the one typed, and accept one that is too short (FR-002).** `Terminal.java` (`ask`, `askHidden`), `Commands.askNewPassword`, `Commands.askName`. In the POSIX locale (no `LANG`/`LC_ALL`, usual in a container with `docker exec -it`) the console turns each byte that is not ASCII into U+FFFD. Shown with the jar on a real terminal, environment with only PATH and HOME:
   - 8 Cyrillic letters, typed twice: exit 0, account made. The stored hash matches U+FFFD 16 times and not the letters typed. With `LC_ALL=C.UTF-8` the same input is refused as too short. Every password of 8 such two-byte letters is the same one.
   - `fäke password one`: exit 0, and the real password does not match the stored hash. The owner is locked out and the command reported success.
   - The name `Zoë` is stored as `Zo` and U+FFFD twice; it goes into the history of the rules.

   Wanted: input that holds U+FFFD is refused, for the name and the password, before the file is opened, with a message that tells how to set the character set (as `BadFileName` does). A test for each, with an unchanged folder.

2. **`Passwords.matches` normalises text of any length before it looks at the length.** `Passwords.java`, `matches`/`isAllowed`/`oneForm`. Java's NFC takes quadratic time for many combining marks. `"a" + "\u0315".repeat(65000) + "\u0316".repeat(65000)` is 260,000 bytes, fits the planned JSON limit of 262,144, and took 13 seconds here for one check that ends in "not allowed" (64,000 marks: 2.1 s). A stranger can send that when signing in; it holds one of the two open checks for that time. Wanted: a text far too long is refused before NFC (a plain limit on `length()`, generous enough that no text whose NFC form fits in 72 bytes is refused), with a test.

## Not blocking, but cheap to do now

- `STRENGTH = 4` leaves all tests of the server green. One assertion that the commands use 12 would keep FR-002 ("slow").
- Unpaired surrogates all become `?` in UTF-8, so `...\uD800` matches a password with `?` there, and `\uD800` matches `\uDFFF`. No easier guessing, but two texts match. Refusing them in the rule closes it together with point 1.
- `logging.file.name` in the settings: a refused command also makes that log file, under the account that ran it, before the account is compared. The server may then be unable to write it. Say so in the guide or switch the log file off for the commands.
- A setting that cannot be read (`--kiblet.access-file=${nope}`) ends with a stack trace instead of one line. Nothing is changed.
- An empty `kiblet.database` makes `-access.db` in the current folder.
- Rounding up in `Waits.begin` has no test for a wait with a part of a second above one.
