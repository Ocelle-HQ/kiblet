// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.problem;

import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;

/** An answer that is not a success: its status, its code, and data that belongs to the code. It holds nothing sent. */
public final class Problem extends RuntimeException {

    static final String RETRY_AFTER_SECONDS = "retryAfterSeconds";
    private static final String FIELD = "field";
    private static final String LIMIT = "limit";
    private static final String VERSION = "version";
    private static final String NEWEST = "newest";

    private static final long serialVersionUID = 1L;

    private final HttpStatus status;
    private final transient Map<String, Object> data;

    private Problem(HttpStatus status, String code, Map<String, Object> data) {
        super(code);
        this.status = status;
        this.data = data;
    }

    private Problem(HttpStatus status, String code) {
        this(status, code, Map.of());
    }

    public static Problem wrongPassword() {
        return new Problem(HttpStatus.FORBIDDEN, "wrong-password");
    }

    public static Problem proxySetting() {
        return new Problem(HttpStatus.FORBIDDEN, "proxy-setting", Map.of("detail",
                "This request came through a proxy that Kiblet does not know. The setting kiblet.proxies must name the "
                        + "address of the proxy, and the proxy must send X-Forwarded-For."));
    }

    public static Problem waiting(long seconds) {
        return new Problem(HttpStatus.TOO_MANY_REQUESTS, "wait", Map.of(RETRY_AFTER_SECONDS, seconds));
    }

    public static Problem badRequest() {
        return new Problem(HttpStatus.BAD_REQUEST, "bad-request");
    }

    /** @param field its name as it was sent */
    public static Problem badIdentifier(String field) {
        return new Problem(HttpStatus.UNPROCESSABLE_CONTENT, "bad-identifier", Map.of(FIELD, field));
    }

    /** @param field its name as it was sent */
    public static Problem endNotLater(String field) {
        return new Problem(HttpStatus.UNPROCESSABLE_CONTENT, "end-not-later", Map.of(FIELD, field));
    }

    public static Problem unknownSignIn() {
        return new Problem(HttpStatus.NOT_FOUND, "unknown-sign-in");
    }

    public static Problem unknownKey() {
        return new Problem(HttpStatus.NOT_FOUND, "unknown-key");
    }

    /** For an identifier in the address that no project can have. The next six are the same for other things. */
    public static Problem unknownProject() {
        return new Problem(HttpStatus.NOT_FOUND, "unknown-project");
    }

    public static Problem unknownRule() {
        return new Problem(HttpStatus.NOT_FOUND, "unknown-rule");
    }

    public static Problem unknownVersion() {
        return new Problem(HttpStatus.NOT_FOUND, "unknown-version");
    }

    public static Problem unknownQuestion() {
        return new Problem(HttpStatus.NOT_FOUND, "unknown-question");
    }

    public static Problem unknownReport() {
        return new Problem(HttpStatus.NOT_FOUND, "unknown-report");
    }

    public static Problem unknownItem() {
        return new Problem(HttpStatus.NOT_FOUND, "unknown-item");
    }

    public static Problem unknownCharter() {
        return new Problem(HttpStatus.NOT_FOUND, "unknown-charter");
    }

    public static Problem unknownExceptionRequest() {
        return new Problem(HttpStatus.NOT_FOUND, "unknown-exception-request");
    }

    /** @param field its name as it was sent */
    public static Problem tooMany(String field, int limit) {
        return new Problem(HttpStatus.UNPROCESSABLE_CONTENT, "too-many", Map.of(FIELD, field, LIMIT, limit));
    }

    public static Problem storageFailed() {
        return new Problem(HttpStatus.SERVICE_UNAVAILABLE, "storage-failed");
    }

    static Problem failed() {
        return new Problem(HttpStatus.INTERNAL_SERVER_ERROR, "failed");
    }

    /** For a status that Spring or Tomcat chose. */
    static Problem of(int status) {
        return switch (status) {
            case 404 -> new Problem(HttpStatus.NOT_FOUND, "not-found");
            case 405 -> new Problem(HttpStatus.METHOD_NOT_ALLOWED, "method-not-allowed");
            case 406 -> new Problem(HttpStatus.NOT_ACCEPTABLE, "not-acceptable");
            case 415 -> new Problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "unsupported-content");
            default -> status >= 400 && status < 500 ? badRequest() : failed();
        };
    }

    /** What the core refuses. The code is the name of the reason. */
    public static Problem of(Reason reason) {
        var status = switch (reason) {
            case Reason.UnknownProject _, Reason.UnknownRule _, Reason.UnknownVersion _, Reason.UnknownReport _,
                    Reason.UnknownSource _, Reason.UnknownQuestion _, Reason.UnknownExceptionRequest _ ->
                    HttpStatus.NOT_FOUND;
            case Reason.ProjectExists _, Reason.QuestionAnswered _, Reason.RecordChanged _, Reason.VersionExists _,
                    Reason.NeedsSeparateYes _, Reason.NotInForce _, Reason.NotTheVersionInForce _,
                    Reason.AlreadyAnswered _, Reason.NotNewest _, Reason.RuleWithdrawn _, Reason.RuleReplaced _,
                    Reason.ExceptionAnswered _, Reason.ExceptionEnded _, Reason.ExceptionNotApproved _ ->
                    HttpStatus.CONFLICT;
            default -> HttpStatus.UNPROCESSABLE_CONTENT;
        };
        var code = reason.getClass().getSimpleName().replaceAll("(?<!^)(?=[A-Z])", "-").toLowerCase(Locale.ROOT);
        return new Problem(status, code, switch (reason) {
            case Reason.BadCharacter bad -> Map.of(FIELD, nameOf(bad.field()), "position", bad.position());
            case Reason.TooLong tooLong -> Map.of(FIELD, nameOf(tooLong.field()), LIMIT, tooLong.limit());
            case Reason.TooMany tooMany -> Map.of(FIELD, nameOf(tooMany.field()), LIMIT, tooMany.limit());
            case Reason.ProposalTooLong(var limit) -> Map.of(LIMIT, limit);
            case Reason.Blank blank -> Map.of(FIELD, nameOf(blank.field()));
            case Reason.QuestionAnswered(var answer) ->
                    Map.of("yes", answer.yes(), "by", answer.by().name(), "at", answer.at());
            case Reason.ExceptionAnswered(var answer, var withdrawn) -> Map.of("yes", answer.yes(),
                    "by", answer.by().name(), "at", answer.at(), "withdrawn", withdrawn);
            case Reason.UnknownKinds(var kinds) ->
                    Map.of("kinds", kinds.stream().map(WorkKind::value).sorted().toList());
            case Reason.NotInForce(var version) -> Map.of(VERSION, version.value());
            case Reason.ReachNotCovered(var version) -> Map.of(VERSION, version.value());
            case Reason.NotTheVersionInForce(var inForce) -> orNull("inForce", inForce);
            case Reason.NotNewest(var newest) -> Map.of(NEWEST, newest.value());
            case Reason.AlreadyAnswered(var answer, var newest) -> {
                var data = orNull(NEWEST, newest);
                data.put("answer", Map.of("approved", answer.yes(), "by", answer.by().name(), "at", answer.at()));
                yield data;
            }
            default -> Map.of();
        });
    }

    /** An app finds the field also when there is no version. */
    private static Map<String, Object> orNull(String name, Optional<VersionId> version) {
        var data = new HashMap<String, Object>();
        data.put(name, version.map(VersionId::value).orElse(null));
        return data;
    }

    private static String nameOf(Reason.Field field) {
        return switch (field) {
            case PROJECT_NAME, IDENTITY_NAME -> "name";
            default -> field.name().toLowerCase(Locale.ROOT);
        };
    }

    /** The same, for an address where the field has another name than usual. */
    public Problem inField(String name) {
        var changed = new HashMap<>(data);
        changed.put(FIELD, name);
        return new Problem(status, getMessage(), changed);
    }

    HttpStatus status() {
        return status;
    }

    Map<String, Object> data() {
        return data;
    }

    /** The whole answer, also for an address that names several of them in one success. */
    public Map<String, Object> content() {
        var content = new LinkedHashMap<String, Object>();
        content.put("type", "about:blank");
        content.put("title", status.getReasonPhrase());
        content.put("status", status.value());
        content.put("code", getMessage());
        content.putAll(data);
        return content;
    }
}
