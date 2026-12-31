// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import com.sun.security.auth.module.UnixSystem;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.access.Names;
import dev.ocelle.kiblet.server.access.Passwords;
import dev.ocelle.kiblet.store.sqlite.Backup;
import dev.ocelle.kiblet.store.sqlite.BadFileName;
import dev.ocelle.kiblet.store.sqlite.DatabaseRefused;
import dev.ocelle.kiblet.store.sqlite.Restore;
import dev.ocelle.kiblet.store.sqlite.SqliteAccessStore;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.function.LongSupplier;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.util.PlaceholderResolutionException;

/** The commands of the operator. They start no server. */
final class Commands {

    private static final String USAGE = """
            java -jar kiblet-server.jar
            java -jar kiblet-server.jar backup <database> <backup>
            java -jar kiblet-server.jar restore <backup> <database>
            java -jar kiblet-server.jar make-owner
            java -jar kiblet-server.jar new-password""";

    private final Terminal terminal;
    private final LongSupplier account;
    private final Passwords passwords;

    /** {@code account} is the number of the account that runs this process. It is asked only on POSIX. */
    Commands(Terminal terminal, LongSupplier account, Passwords passwords) {
        this.terminal = terminal;
        this.account = account;
        this.passwords = passwords;
    }

    static Commands ofThisComputer() {
        return new Commands(Terminal.ofThisComputer(), () -> new UnixSystem().getUid(),
                new Passwords(Passwords.STRENGTH));
    }

    /** Returns the exit code: 0 done, 1 refused with one line on {@code err}, 2 wrong use. */
    int run(String[] args, PrintStream out, PrintStream err) {
        var rest = Arrays.copyOfRange(args, 1, args.length);
        var isRightUse = switch (args[0]) {
            case "backup", "restore" -> rest.length == 2;
            case "make-owner", "new-password" ->
                    Arrays.stream(rest).allMatch(setting -> setting.startsWith("--"));
            default -> false;
        };
        if (!isRightUse) {
            err.println(USAGE);
            return 2;
        }
        try {
            switch (args[0]) {
                case "backup" -> backup(rest, out);
                case "restore" -> restore(rest, out);
                case "make-owner" -> makeOwner(rest, out);
                default -> newPassword(rest, out);
            }
            return 0;
        } catch (DatabaseRefused | BadFileName | CommandRefused e) {
            err.println(e.getMessage());
            return 1;
        } catch (StoreFailed e) {
            err.println(AccessFile.explained(e));
            return 1;
        }
    }

    private static void backup(String[] args, PrintStream out) {
        var from = BadFileName.path(args[0]);
        var to = BadFileName.path(args[1]);
        Backup.make(from, to);
        out.println("Backup made: " + to);
    }

    private static void restore(String[] args, PrintStream out) {
        var from = BadFileName.path(args[0]);
        var to = BadFileName.path(args[1]);
        var last = Restore.from(from, to);
        out.println("Restored: " + to);
        out.println(last.map(at -> "The last change in it was made at " + at + " (UTC).")
                .orElse("There is no change in it yet."));
        out.println("Everything after this backup is undone. Rules that were withdrawn or replaced can be in "
                + "force again, exceptions that were taken back or had ended can count again, and projects can be "
                + "public or private as they were then. Check all of this before anyone uses them.");
    }

    private void makeOwner(String[] settings, PrintStream out) {
        var file = accessFile(settings);
        needTerminal("make-owner");
        var isNew = !Files.exists(file);
        if (!isNew) {
            needSameAccount(file);
            if (SqliteAccessStore.open(file).owner().isPresent()) {
                throw ownerIsThere(file);
            }
        }
        out.println("Access file: " + file + (isNew ? " (a new one)" : ""));
        var name = askName();
        var hash = askNewPassword();
        var store = SqliteAccessStore.open(file);
        var holder = holder(file);
        if (!store.makeOwner(new OwnerAccount(name, hash, Instant.now()))) {
            throw ownerIsThere(file);
        }
        out.println("The owner account is made: " + file);
        if (isNew) {
            out.println("This file belongs to the account " + holder
                    + ". The server must run under the same one.");
        }
    }

    private void newPassword(String[] settings, PrintStream out) {
        var file = accessFile(settings);
        needTerminal("new-password");
        // Opening would make it.
        if (!Files.exists(file)) {
            throw noOwner(file);
        }
        needSameAccount(file);
        var hash = askNewPassword();
        var store = SqliteAccessStore.open(file);
        // Asked first, because a change that finds no owner still writes to the file.
        if (store.owner().isEmpty() || !store.newPassword(hash, Instant.now())) {
            throw noOwner(file);
        }
        out.println("The new password is set, and all sign-ins have ended: " + file);
    }

    /** As the server reads its settings, but without a web server and without beans. */
    private static Path accessFile(String[] settings) {
        try (var context = new SpringApplicationBuilder(Object.class).web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF).logStartupInfo(false).run(settings)) {
            return AccessFile.path(context.getEnvironment());
        } catch (PlaceholderResolutionException e) {
            throw new CommandRefused(e.getMessage());
        }
    }

    private void needTerminal(String command) {
        if (!terminal.isThere()) {
            throw new CommandRefused("The password is asked on a terminal, and there is none here. In a container, "
                    + "open one, for example with: docker exec -it <container> java -jar kiblet-server.jar "
                    + command);
        }
    }

    /** Otherwise the server could no longer use what this command makes beside the file. */
    private void needSameAccount(Path file) {
        try {
            if (file.getFileSystem().supportedFileAttributeViews().contains("unix")
                    && Integer.toUnsignedLong((int) Files.getAttribute(file, "unix:uid")) != account.getAsLong()) {
                throw new CommandRefused(file + ": this file belongs to the account " + holder(file)
                        + ". Run the command under that one.");
            }
        } catch (IOException e) {
            throw new CommandRefused(e.toString());
        }
    }

    private static String holder(Path file) {
        try {
            return Files.getOwner(file).getName();
        } catch (IOException e) {
            throw new CommandRefused(e.toString());
        }
    }

    private String askName() {
        var name = terminal.ask("Name of the owner: ");
        needReadable(name);
        try {
            Names.check(name);
            return name;
        } catch (Refused e) {
            throw new CommandRefused(switch (e.reason()) {
                case Reason.TooLong tooLong -> "The name is longer than " + tooLong.limit() + " characters.";
                case Reason.BadCharacter bad -> "The name has a character that cannot be used: U+%04X at position %d."
                        .formatted(bad.codePoint(), bad.position());
                default -> "The name has nothing in it that can be seen.";
            });
        }
    }

    private String askNewPassword() {
        var rule = "at least " + Passwords.MIN_CHARACTERS + " characters and at most " + Passwords.MAX_BYTES
                + " bytes";
        var password = terminal.askHidden("New password, " + rule + ": ");
        needReadable(password.text());
        if (!passwords.isAllowed(password)) {
            throw new CommandRefused("The password needs " + rule + ".");
        }
        if (!terminal.askHidden("The same password again: ").equals(password)) {
            throw new CommandRefused("The two passwords are not the same. Type the same one twice.");
        }
        return passwords.hash(password);
    }

    /** Without a UTF-8 character set Java gives U+FFFD for each byte of a letter such as one with an accent. */
    private static void needReadable(String typed) {
        if (typed.indexOf('\uFFFD') >= 0) {
            throw new CommandRefused("Not every letter that was typed could be read. Set a UTF-8 character set, for "
                    + "example LC_ALL=C.UTF-8, and in a container: docker exec -it -e LC_ALL=C.UTF-8 <container> "
                    + "...");
        }
    }

    private static CommandRefused ownerIsThere(Path file) {
        return new CommandRefused(file + ": there is an owner account already. new-password sets a new password.");
    }

    private static CommandRefused noOwner(Path file) {
        return new CommandRefused(file + ": there is no owner account here. Check the settings kiblet.access-file and "
                + "kiblet.database, or make the account with make-owner.");
    }

    /** The message is finished, for the operator. */
    private static final class CommandRefused extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private CommandRefused(String message) {
            super(message);
        }
    }
}
