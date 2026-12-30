// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;

/**
 * The table "Sent again" of the file: whether what the core refused is stored already, exactly as it was asked for.
 * Ask only after a refusal of the core. After a failed store nobody may be told that something is stored.
 *
 * <p>What is looked at here never changes again once it is there, so it does not matter that the refusal and the
 * look are not from the same moment.
 */
final class Repeats {

    private Repeats() {}

    static boolean ofWriting(OwnerDesk desk, Reason refusal, VersionId id, Written written) {
        if (!(refusal instanceof Reason.VersionExists)) {
            return false;
        }
        var look = desk.look(id);
        var version = look.version();
        var isOfTheRule = written.rule().map(look.rule()::equals).orElse(version.number() == 1);
        // A version of the owner can also have been proposed only, by a program that uses the core.
        return isOfTheRule && version.proposer().kind() == Identity.Kind.PERSON
                && version.answer().filter(Answer::yes).isPresent() && version.content().equals(written.content())
                && isShownAsAsked(version, written.shownPublic());
    }

    static boolean ofApproval(OwnerDesk desk, Reason refusal, VersionId id, boolean shownPublic) {
        return refusal instanceof Reason.AlreadyAnswered(var answer, _) && answer.yes()
                && isShownAsAsked(desk.look(id).version(), shownPublic);
    }

    private static boolean isShownAsAsked(Version version, boolean shownPublic) {
        return !shownPublic || version.publicPermission().isPresent();
    }

    static boolean ofRejection(Reason refusal) {
        return refusal instanceof Reason.AlreadyAnswered(var answer, _) && !answer.yes();
    }

    /** The answer can be there although the record has changed since: the core says so first. */
    static boolean ofAnswer(Reason refusal, boolean yes) {
        return refusal instanceof Reason.QuestionAnswered(var answer) && answer.yes() == yes;
    }

    /** The yes is stored also if it was taken back or the request ended since: the state in the reply says so. */
    static boolean ofExceptionYes(Reason refusal) {
        return refusal instanceof Reason.ExceptionAnswered(var answer, _) && answer.yes();
    }

    static boolean ofExceptionNo(Reason refusal) {
        return refusal instanceof Reason.ExceptionAnswered(var answer, _) && !answer.yes();
    }

    static boolean ofExceptionWithdrawal(Reason refusal) {
        return refusal instanceof Reason.ExceptionAnswered(_, var withdrawn) && withdrawn;
    }

    static boolean ofWithdrawal(OwnerDesk desk, Reason refusal, VersionId id) {
        return refusal instanceof Reason.NotTheVersionInForce && desk.look(id).version().state() == State.WITHDRAWN;
    }

    /** The version can have it and be in force no longer, so there are two refusals. */
    static boolean ofPublicApproval(OwnerDesk desk, Reason refusal, VersionId id) {
        return refusal instanceof Reason.AlreadyAllowed
                || refusal instanceof Reason.NotInForce && desk.look(id).version().publicPermission().isPresent();
    }
}
