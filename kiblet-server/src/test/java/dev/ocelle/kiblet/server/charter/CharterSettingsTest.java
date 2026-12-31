// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.server.access.BadSetting;
import java.net.URI;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

/** FR-002 of the specification; story 5.2. */
class CharterSettingsTest {

    /** Stands for a token that was written in the wrong place. In the form of a project identifier. */
    private static final String SECRET = "made-up-secret-0123456789";
    private static final String ADDRESS = "kiblet.charter.address";
    private static final String TOKEN_FILE = "kiblet.charter.token-file";
    private static final String PROJECTS = "kiblet.charter.projects";

    /** With the value of the setting, or without the setting if there is none. */
    private static Map<String, Object> with(String name, Object value) {
        var all = new HashMap<String, Object>(Map.of(ADDRESS, "https://charter.example", TOKEN_FILE,
                "/run/secrets/charter", PROJECTS, "shop,docs"));
        all.remove(name);
        if (value != null) {
            all.put(name, value);
        }
        return all;
    }

    private static Optional<CharterSettings> read(Map<String, Object> variables, Map<String, Object> settings) {
        var environment = new StandardEnvironment();
        var sources = environment.getPropertySources();
        sources.remove("systemProperties");
        sources.replace("systemEnvironment", new SystemEnvironmentPropertySource("systemEnvironment", variables));
        sources.addLast(new MapPropertySource("test", settings));
        ConfigurationPropertySources.attach(environment);
        return CharterSettings.read(environment);
    }

    private static CharterSettings read(Map<String, Object> settings) {
        return read(Map.of(), settings).orElseThrow();
    }

    private static void refused(Map<String, Object> settings, String message) {
        var refused = assertThrows(BadSetting.class, () -> read(settings));
        assertTrue(refused.getMessage().startsWith(message), refused.getMessage());
        assertFalse(refused.getMessage().contains(SECRET), refused.getMessage());
        assertNull(refused.getCause());
    }

    private static List<ProjectId> projects(String... names) {
        return List.of(names).stream().map(ProjectId::new).toList();
    }

    @Test
    void withoutASettingItIsOff() {
        assertEquals(Optional.empty(), read(Map.of(), Map.of()));
        assertEquals(Optional.empty(), read(Map.of(), Map.of("kiblet.database", "x", "kiblet.charter", "")));
    }

    @Test
    void allThreeAreRead() {
        assertEquals(new CharterSettings(URI.create("https://charter.example"), Path.of("/run/secrets/charter"),
                projects("shop", "docs")), read(with(PROJECTS, "shop, docs")));
    }

    @Test
    void numberedProjectsStayInTheirOrder() {
        var all = with(PROJECTS, null);
        List.of("z", "a", "m").forEach(name -> all.put(PROJECTS + "[" + (all.size() - 2) + "]", name));
        assertEquals(projects("z", "a", "m"), read(all).projects());
    }

    @Test
    void environmentVariablesWork() {
        var settings = read(Map.of("KIBLET_CHARTER_ADDRESS", "http://localhost:8080", "KIBLET_CHARTER_TOKEN_FILE", "t",
                "KIBLET_CHARTER_PROJECTS_0", "shop", "KIBLET_CHARTER_PROJECTS_1", "docs"), Map.of());
        assertEquals(new CharterSettings(URI.create("http://localhost:8080"), Path.of("t"), projects("shop", "docs")),
                settings.orElseThrow());
        assertEquals(projects("other"),
                read(Map.of("KIBLET_CHARTER_PROJECTS", "other"), with("", null)).orElseThrow().projects());
    }

    @ParameterizedTest
    @ValueSource(strings = {ADDRESS, TOKEN_FILE, PROJECTS})
    void eachIsNeededOnceOneIsThere(String name) {
        refused(with(name, null), name + " is missing.");
        refused(with(name, " "), name + (name.equals(PROJECTS) ? ", entry 1," : " is missing."));
        refused(with(name, ""), name + " is missing.");
        // One alone, also without a value.
        assertThrows(BadSetting.class, () -> read(Map.of(name, SECRET)));
        assertThrows(BadSetting.class, () -> read(Map.of(name, "")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://charter.example", "HTTPS://charter.example:8443/a/b/", "https://192.0.2.7",
            "https://[2001:db8::1]:1", "http://localhost", "http://LOCALHOST:65535/", "http://127.0.0.1:18080/charter",
            "http://127.255.0.99", "HTTP://[::1]:80"})
    void theseAddressesAreTaken(String address) {
        assertEquals(URI.create(address), read(with(ADDRESS, address)).address());
    }

    /** No name is looked up, so a name of this computer is refused too. */
    @ParameterizedTest
    @ValueSource(strings = {"http://charter.example", "http://localhost.example", "http://127.0.0.1.example",
            "http://128.0.0.1", "http://127.0.0.256", "http://127.1", "http://0.0.0.0", "http://[::2]",
            "http://[::ffff:127.0.0.1]", "http://localhost.", "https://SECRET@charter.example",
            "https://user:SECRET@charter.example", "https://@charter.example", "https://charter.example?token=SECRET",
            "https://charter.example?", "https://charter.example/#SECRET", "https://charter.example#", "SECRET",
            "charter.example", "ftp://localhost", "https:SECRET", "https:///SECRET", "https://", "https://a b/SECRET",
            "https://charter_example", "https://charter.example:SECRET", "https://charter.example:65536",
            "https://charter.example:0", "http://localhost:0"})
    void theseAddressesAreRefused(String address) {
        refused(with(ADDRESS, address.replace("SECRET", SECRET)), ADDRESS + " must be ");
    }

    @Test
    void aNameOfAFileThatThisComputerCannotUseIsRefused() {
        refused(with(TOKEN_FILE, SECRET + "\0"), TOKEN_FILE + " must be the name of a file.");
    }

    /** It is read at each publication, not here. */
    @Test
    void aTokenFileThatIsNotThereIsNoWrongSetting() {
        assertEquals(Path.of("no/such/file"), read(with(TOKEN_FILE, "no/such/file")).tokenFile());
    }

    @ParameterizedTest
    @CsvSource({"'shop,Made_up-secret-0123456789', 2", "'shop,,docs', 2", "'shop,docs,', 3", "'-shop', 1",
            "'shop;docs', 1"})
    void aWrongIdentifierIsNamedByItsPlace(String projects, int place) {
        refused(with(PROJECTS, projects), PROJECTS + ", entry " + place + ", must be a project identifier: 1 to 63 ");
    }

    @Test
    void aProjectIsNamedOnce() {
        refused(with(PROJECTS, SECRET + ",docs," + SECRET), PROJECTS + ", entry 3, is there twice.");
    }

    @Test
    void bothFormsOfTheListAtOnceAreRefused() {
        var both = with("", null);
        both.put(PROJECTS + "[0]", SECRET);
        refused(both, PROJECTS + " is there as one list and with numbers.");
        // Also in two places.
        var refused = assertThrows(BadSetting.class,
                () -> read(Map.of("KIBLET_CHARTER_PROJECTS_0", "other"), with("", null)));
        assertTrue(refused.getMessage().startsWith(PROJECTS + " is there as one list and with numbers."));
    }

    /** Spring takes the list of one place only, and the project "docs" would be gone without a word. */
    @Test
    void numbersInTwoPlacesAreRefused() {
        var file = with(PROJECTS, null);
        file.put(PROJECTS + "[0]", "shop");
        file.put(PROJECTS + "[1]", "docs");

        var refused = assertThrows(BadSetting.class, () -> read(Map.of("KIBLET_CHARTER_PROJECTS_0", SECRET), file));

        assertTrue(refused.getMessage().startsWith(PROJECTS + " has numbers in two places."), refused.getMessage());
        assertFalse(refused.getMessage().contains(SECRET), refused.getMessage());
        // A whole list in the place that goes first is a usual thing.
        assertEquals(projects("a", "b"), read(Map.of("KIBLET_CHARTER_PROJECTS_0", "a", "KIBLET_CHARTER_PROJECTS_1", "b"),
                file).orElseThrow().projects());
    }

    @ParameterizedTest
    @CsvSource({"kiblet.charter.tokenFile, kiblet.charter.token-file", "kiblet.charter.ADDRESS, kiblet.charter.address",
            "kiblet.charter.Projects, kiblet.charter.projects"})
    void twoSpellingsOfOneAreRefused(String other, String name) {
        var twice = with("", null);
        twice.put(other, SECRET);
        refused(twice, name + " is set under two spellings.");
    }

    @Test
    void twoSpellingsOfOneNumberAreRefused() {
        var twice = with(PROJECTS, null);
        twice.put(PROJECTS + "[0]", SECRET);
        twice.put("kiblet.charter.Projects[0]", "docs");
        refused(twice, PROJECTS + "[0] is set under two spellings.");
    }

    /** Neither is the name shown: it can be the token. */
    @ParameterizedTest
    @ValueSource(strings = {"SECRET", "tokenfile.SECRET", "address.more", "projects0", "projects[0].name",
            "projects[SECRET]", "project", "projects.1.2", "port", "address.port"})
    void anUnknownNameIsRefused(String name) {
        var wrong = with("", null);
        wrong.put("kiblet.charter." + name.replace("SECRET", SECRET), "x");
        refused(wrong, "kiblet.charter has a setting with a name that Kiblet does not know.");
        assertThrows(BadSetting.class, () -> read(Map.of("kiblet.charter." + name, "x")));
    }

    /** Kubernetes writes these for a Service named kiblet-charter or kiblet-charter-service; they are no settings. */
    @Test
    void theVariablesOfAKubernetesServiceAreNoSettings() {
        var variables = new HashMap<String, Object>();
        for (var service : List.of("KIBLET_CHARTER_", "KIBLET_CHARTER_SERVICE_")) {
            variables.put(service + "SERVICE_HOST", "10.0.0.7");
            variables.put(service + "SERVICE_PORT", "80");
            variables.put(service + "SERVICE_PORT_HTTP", "80");
            variables.put(service + "PORT", "tcp://10.0.0.7:80");
            variables.put(service + "PORT_80_TCP", "tcp://10.0.0.7:80");
            variables.put(service + "PORT_80_TCP_PROTO", "tcp");
            variables.put(service + "PORT_80_TCP_PORT", "80");
            variables.put(service + "PORT_80_TCP_ADDR", "10.0.0.7");
            variables.put(service + "PORT_53_UDP", "udp://10.0.0.7:53");
            variables.put(service + "PORT_9_SCTP_ADDR", "10.0.0.7");
        }

        assertEquals(Optional.empty(), read(variables, Map.of()));
        assertEquals(read(with("", null)), read(variables, with("", null)).orElseThrow());
        var misspelt = with("", null);
        misspelt.put("kiblet.charter.tokenfil", "x");
        var refused = assertThrows(BadSetting.class, () -> read(variables, misspelt));
        assertTrue(refused.getMessage().startsWith("kiblet.charter has a setting with a name"), refused.getMessage());
    }

    @Test
    void aValueForTheWholeGroupIsRefused() {
        refused(Map.of("kiblet.charter", SECRET), "kiblet.charter must not have a value of its own.");
        refused(with("kiblet.charter", SECRET), "kiblet.charter must not have a value of its own.");
    }

    @Test
    void whatSpringCannotReadIsRefused() {
        refused(with(ADDRESS, SECRET + "${" + ADDRESS + "}"), "kiblet.charter cannot be read.");
        refused(Map.of("kiblet.charter", SECRET + "${kiblet.charter}"), "kiblet.charter cannot be read.");
        var gap = with(PROJECTS, null);
        gap.put(PROJECTS + "[0]", "shop");
        gap.put(PROJECTS + "[2]", SECRET);
        refused(gap, PROJECTS + " cannot be read. ");
    }
}
