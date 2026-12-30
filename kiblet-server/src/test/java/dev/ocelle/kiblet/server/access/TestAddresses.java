// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.owner.Problem;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.reflect.Type;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

/** Addresses for tests behind the doors, one without a door, and a clock that the test sets. */
@TestConfiguration(proxyBeanMethods = false)
public class TestAddresses {

    /** How often the code of an address of this class ran. */
    static final AtomicInteger RUNS = new AtomicInteger();

    /** A clock that stands still. */
    public static final class TestClock implements InstantSource {

        public static final Instant START = Instant.parse("2030-01-01T00:00:00Z");

        private volatile Instant now = START;

        @Override
        public Instant instant() {
            return now;
        }

        public void set(Instant instant) {
            now = instant;
        }
    }

    @Bean
    @Primary
    TestClock testClock() {
        return new TestClock();
    }

    record Sent(Secret secret, Integer number) {}

    /** One permit for each request whose content the server begins to read. */
    static final Semaphore READING = new Semaphore(0);

    /** One permit for each request that is behind the doors and goes to an address whose content can be missing. */
    static final Semaphore ENTERED = new Semaphore(0);

    @Bean
    WebMvcConfigurer entering() {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object code) {
                        ENTERED.release();
                        return true;
                    }
                }).addPathPatterns("/owner/test/optional", "/owner/test/long");
            }
        };
    }

    @ControllerAdvice
    static class Reading extends RequestBodyAdviceAdapter {

        @Override
        public boolean supports(MethodParameter parameter, Type type,
                Class<? extends HttpMessageConverter<?>> converter) {
            return true;
        }

        @Override
        public HttpInputMessage beforeBodyRead(HttpInputMessage message, MethodParameter parameter, Type type,
                Class<? extends HttpMessageConverter<?>> converter) {
            READING.release();
            return message;
        }
    }

    @RestController
    static class AtTheDoors {

        @GetMapping("/owner/test/asker")
        String owner(Asker.Owner asker, Asker any, OwnerDesk desk) {
            RUNS.incrementAndGet();
            return asker.identity() + " " + any.equals(asker) + " " + desk.projects().size();
        }

        @PostMapping("/owner/test/content")
        int content(@RequestBody Sent sent) {
            RUNS.incrementAndGet();
            return sent.secret().text().length();
        }

        @PostMapping("/owner/test/optional")
        boolean optionalContent(@RequestBody(required = false) Sent sent) {
            RUNS.incrementAndGet();
            return sent == null;
        }

        /** Does not wait long for its turn. */
        @PostMapping("/owner/test/long")
        String longContent(@RequestBody(required = false) LongText content) {
            RUNS.incrementAndGet();
            return content == null ? "nothing"
                    : content.with(Duration.ofMillis(100), text -> text.length() + " characters");
        }

        @PostMapping("/owner/test/form")
        int form(@RequestParam String secret) {
            RUNS.incrementAndGet();
            return secret.length();
        }

        @PostMapping("/owner/test/text")
        int text(@RequestBody String content) {
            return content.length();
        }

        @PostMapping("/owner/test/bytes")
        int bytes(@RequestBody byte[] content) {
            return content.length;
        }

        /** Literal, so that it goes before the real address with {project}. */
        @PostMapping("/owner/projects/test/keys")
        String withProof() {
            RUNS.incrementAndGet();
            return "done";
        }

        @PostMapping("/owner/projects/content/keys")
        int contentWithProof(@RequestBody Sent sent) {
            return content(sent);
        }

        @DeleteMapping("/owner/projects/test/public")
        String alsoWithProof() {
            return withProof();
        }

        @PutMapping("/owner/projects/test/public")
        String withoutProof() {
            return withProof();
        }

        @GetMapping("/owner/test/visitor")
        String visitor(HttpServletRequest request) {
            return request.getRemoteAddr();
        }

        @GetMapping("/owner/test/cookies")
        int cookies(HttpServletRequest request) {
            return request.getCookies() == null ? 0 : request.getCookies().length;
        }

        @GetMapping("/owner/test/fails/{how}")
        String fails(@PathVariable String how, HttpServletResponse response) throws IOException {
            switch (how) {
                case "wait" -> throw Problem.waiting(7);
                case "core" -> throw new Refused(new Reason.TooLong(Reason.Field.PROJECT_NAME, 5));
                case "storage" -> throw new StoreFailed("made to fail", false, null);
                case "mistake" -> throw new IllegalStateException("made-up-cause");
                case "refusal" -> throw new AccessDeniedException("made-up-cause");
                default -> response.sendError(Integer.parseInt(how), "made-up-cause");
            }
            return "";
        }

        @GetMapping("/owner/test/wrong-desk")
        String wrongDesk(ProjectDesk desk) {
            return desk.toString();
        }

        @GetMapping("/agents/{project}/test/wrong-desk")
        String wrongDesk(OwnerDesk desk) {
            return desk.toString();
        }

        @GetMapping("/agents/{project}/test/asker")
        Map<String, String> agent(@PathVariable String project, ProjectDesk desk, Asker asker) {
            RUNS.incrementAndGet();
            return Map.of("address", project, "desk", desk.project().id().value(), "asker", asker.identity().name());
        }

        @PostMapping("/agents/{project}/test/content")
        int agentContent(@RequestBody Sent sent) {
            return content(sent);
        }

        @PostMapping("/agents/{project}/test/long")
        String agentLongContent(@RequestBody LongText content) {
            return longContent(content);
        }

        @RequestMapping("/test-without-a-door")
        String withoutADoor() {
            RUNS.incrementAndGet();
            return "open";
        }
    }
}
