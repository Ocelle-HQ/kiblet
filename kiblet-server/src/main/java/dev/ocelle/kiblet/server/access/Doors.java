// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.access.AccessStore;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AllRequiredFactorsAuthorizationManager;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.AuthenticationFilter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** The table of rules: who may come to which address. What no rule opens is closed. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication
public class Doors {

    /** Method and address of everything that asks the owner for a fresh proof. */
    public static final List<String> NEED_PROOF = List.of(
            "DELETE /owner/projects/{project}/public",
            "POST /owner/projects/{project}/keys",
            "PUT /owner/versions/{version}",
            "PUT /owner/versions/{version}/approval",
            "PUT /owner/versions/{version}/public-approval",
            "PUT /owner/questions/{question}/accepted",
            "PUT /owner/exceptions/{exception}/approval");

    public static final Duration PROOF_COUNTS = Duration.ofMinutes(10);
    private static final String HEALTH = "/actuator/health";

    private final Refusal refusal = new Refusal();

    /** Before everything else, also before the secret is looked at. */
    @Bean
    @Order(1)
    SecurityFilterChain foreignPages(HttpSecurity http, PathPatternRequestMatcher.Builder paths, Origins origins) {
        var withoutPages = new OrRequestMatcher(paths.matcher(HEALTH), paths.matcher("/agents/**"));
        return withoutState(http).securityMatcher(request -> origins.refuses(request, withoutPages))
                .authorizeHttpRequests(rules -> rules.anyRequest().denyAll())
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain ownerAndAgents(HttpSecurity http, PathPatternRequestMatcher.Builder paths, Origins origins,
            Desks desks, AccessStore access, InstantSource clock) {
        var health = paths.matcher(HttpMethod.GET, HEALTH);
        var signIn = paths.matcher(HttpMethod.POST, "/owner/sign-ins");
        var askers = new Askers(access, clock);
        // Not a bean: Spring Boot would also put it before every request on its own.
        var secrets = new AuthenticationFilter(askers, Askers::secretIn);
        // An app may send an ended sign-in with every request, also with these two.
        secrets.setRequestMatcher(new NegatedRequestMatcher(new OrRequestMatcher(health, signIn)));
        // By itself it redirects.
        secrets.setSuccessHandler((request, response, visitor) -> {});
        secrets.setFailureHandler(refusal);
        origins.forNamedPages().ifPresent(allowed -> http.cors(cors -> cors.configurationSource(request -> allowed)));
        return withoutState(http).addFilterAt(secrets, BasicAuthenticationFilter.class)
                // A browser never adds this header by itself, so no page can use it unseen.
                .csrf(csrf -> csrf.ignoringRequestMatchers(signIn,
                        request -> request.getHeader(HttpHeaders.AUTHORIZATION) != null))
                .authorizeHttpRequests(rules -> {
                    rules.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                            .requestMatchers(health).permitAll()
                            .requestMatchers(signIn).access((visitor, at) ->
                                    new AuthorizationDecision(askers.isThereAnOwner()));
                    NEED_PROOF.stream().map(address -> address.split(" "))
                            .map(address -> paths.matcher(HttpMethod.valueOf(address[0]), address[1]))
                            .forEach(address -> rules.requestMatchers(address).access(ownerWithFreshProof(clock)));
                    rules.requestMatchers(paths.matcher("/owner/**")).hasRole(Askers.OWNER)
                            .requestMatchers(paths.matcher("/agents/{project}/**")).access((visitor, at) ->
                                    new AuthorizationDecision(
                                            desks.isOpenTo(visitor.get(), at.getVariables().get("project"))))
                            .anyRequest().denyAll();
                })
                .build();
    }

    /** The owner first: nobody else may learn that an address needs a proof. */
    private static AuthorizationManager<RequestAuthorizationContext> ownerWithFreshProof(InstantSource clock) {
        var freshProof = AllRequiredFactorsAuthorizationManager.<RequestAuthorizationContext>builder()
                .requireFactor(factor -> factor.passwordAuthority().validDuration(PROOF_COUNTS)).build();
        freshProof.setClock(clock.withZone(ZoneOffset.UTC));
        return AuthorizationManagers.allOf(AuthorityAuthorizationManager.hasRole(Askers.OWNER), freshProof);
    }

    private HttpSecurity withoutState(HttpSecurity http) {
        return http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // It is there by default, and would answer POST /logout with a redirect.
                .logout(AbstractHttpConfigurer::disable)
                .csrf(csrf -> csrf.csrfTokenRepository(new NoTokens()).csrfTokenRequestHandler(new NeverReadsContent()))
                .exceptionHandling(failed -> failed.authenticationEntryPoint(refusal).accessDeniedHandler(refusal));
    }

    /** For the firewall. */
    @Bean
    Refusal refusal() {
        return refusal;
    }

    @Bean
    Origins origins(Environment settings, InstantSource clock) {
        return Origins.from(settings, clock);
    }

    @Bean
    Desks desks(Kiblet kiblet, ObjectProvider<DoorAgain> door) {
        return new Desks(kiblet, door);
    }

    @Bean
    StoreHealth storeHealth(Kiblet kiblet, AccessStore access, InstantSource clock) {
        return new StoreHealth(kiblet, access, clock);
    }

    @Bean
    WebMvcConfigurer desksAsParameters(Desks desks) {
        return new WebMvcConfigurer() {
            @Override
            public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
                resolvers.add(desks);
            }
        };
    }

    /** Tomcat has an answer of its own to TRACE. This way the firewall refuses it like everything else. */
    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> traceIsRefusedHere() {
        return server -> server.addConnectorCustomizers(connector -> connector.setAllowTrace(true));
    }

    /** Hands out no token, so no request has a valid one. The others in Spring Security set a cookie. */
    private static final class NoTokens implements CsrfTokenRepository {

        @Override
        public CsrfToken generateToken(HttpServletRequest request) {
            return new DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", UUID.randomUUID().toString());
        }

        @Override
        public void saveToken(CsrfToken token, HttpServletRequest request, HttpServletResponse response) {
            // Nothing is kept.
        }

        @Override
        public CsrfToken loadToken(HttpServletRequest request) {
            return null;
        }
    }

    /** By default the token is also looked for in a form, which would read the content before the door. */
    private static final class NeverReadsContent extends CsrfTokenRequestAttributeHandler {

        @Override
        public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken token) {
            return null;
        }
    }
}
