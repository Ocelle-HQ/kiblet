// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.LinkForm;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.server.SourceSettings.Configured;
import dev.ocelle.kiblet.source.git.GitSources;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

@ExtendWith(OutputCaptureExtension.class)
class SourceSettingsTest {

    /** Made up. In the form of a project identifier, so that no check of a form refuses it by chance. */
    private static final String KEY = "made-up-key-0123456789";

    @TempDir
    private Path temp;

    @Test
    void withoutSettingsThereIsNoSourceAndTheDefaultsHold() {
        var settings = read(Map.of());

        assertThat(settings.sources()).isEmpty();
        assertThat(settings.copies()).isEqualTo(Path.of("kiblet-sources"));
        assertThat(settings.fetchSize()).isEqualTo(200L << 20);
        assertThat(settings.fetchTime()).isEqualTo(Duration.ofMinutes(5));
    }

    @Test
    void aSourceWithWhatIsNeededGetsTheDefaults() {
        var source = only(source());

        assertThat(source.source().key())
                .isEqualTo(new SourceKey("team", "/home/kiblet/team", "main", "docs/adr", Optional.empty()));
        assertThat(source.source().publicProjects()).isFalse();
        assertThat(source.source().links().map(LinkForm::form)).isEmpty();
        assertThat(source.secret()).isEmpty();
        assertThat(source.every()).isEqualTo(Duration.ofMinutes(5));
    }

    @Test
    void everySettingIsRead() {
        var all = source();
        all.put(at("address"), "https://git.example.org/team.git");
        all.put(at("project"), "demo");
        all.put(at("public-projects"), "true");
        all.put(at("key"), "  " + KEY + " ");
        all.put(at("links"), "https://git.example.org/{revision}/{file}");
        all.put(at("every"), "1m");
        all.put("kiblet.source-copies", "copies");
        all.put("kiblet.source-fetch.size", "3MB");
        all.put("kiblet.source-fetch.time", "20s");

        var settings = read(all);
        var source = settings.sources().getFirst();

        assertThat(source.source().key().project()).contains(new ProjectId("demo"));
        assertThat(source.source().publicProjects()).isTrue();
        assertThat(source.secret().orElseThrow().get()).isEqualTo(KEY);
        assertThat(source.source().links().map(LinkForm::form)).contains("https://git.example.org/{revision}/{file}");
        assertThat(source.every()).isEqualTo(Duration.ofMinutes(1));
        assertThat(settings.copies()).isEqualTo(Path.of("copies"));
        assertThat(settings.fetchSize()).isEqualTo(3L << 20);
        assertThat(settings.fetchTime()).isEqualTo(Duration.ofSeconds(20));
        assertThat(settings.toString()).doesNotContain(KEY);
    }

    @Test
    void sourcesComeInTheOrderOfTheirNumbers() {
        var two = source();
        source().forEach((name, value) -> two.put(name.replace("[0]", "[10]"), value));
        two.put("kiblet.sources[10].name", "other");
        two.put("kiblet.sources[2].name", "third");
        two.put("kiblet.sources[2].address", "/srv/third");
        two.put("kiblet.sources[2].branch", "main");
        two.put("kiblet.sources[2].folder", ".");
        two.put("kiblet.sources[2].project", "all");

        assertThat(read(two).sources()).extracting(each -> each.source().key().name()).containsExactly("team", "third", "other");
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "address", "branch", "folder", "project"})
    void aNeededSettingIsMissingOrEmpty(String setting) {
        var without = source();
        without.remove(at(setting));
        refused(without, at(setting) + " is missing.");

        var empty = source();
        empty.put(at(setting), "  ");
        refused(empty, at(setting) + " is missing.");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            name            | Team Demo   | must have 1 to 63 characters
            project         | All Of Them | must be all or a project identifier
            public-projects | yes         | must be true or false
            every           | 59s         | must be a time of at least 1 minute
            every           | often       | must be a time of at least 1 minute
            every           | 99999999999999999999d | must be a time of at least 1 minute
            links           | https://x/{file} | must hold {revision} and {file}
            links           | https://x/{revision} | must hold {revision} and {file}
            """)
    void aWrongValueIsRefused(String setting, String value, String reason) {
        var wrong = source();
        wrong.put(at(setting), value);

        refused(wrong, at(setting) + " " + reason);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            kiblet.source-copies     | ''
            kiblet.source-fetch.size | 0
            kiblet.source-fetch.size | -1MB
            kiblet.source-fetch.size | large
            kiblet.source-fetch.size | 8000000000GB
            kiblet.source-fetch.time | 0s
            kiblet.source-fetch.time | long
            """)
    void aWrongSettingOfTheServerIsRefused(String setting, String value) {
        refused(Map.of(setting, value), setting + " must ");
    }

    @Test
    void aNameIsUsedOnce() {
        var twice = source();
        source().forEach((name, value) -> twice.put(name.replace("[0]", "[1]"), value));

        refused(twice, "kiblet.sources[1].name is the name of another source too.");
    }

    @Test
    void anUnknownNameIsRefusedAndNotShown() {
        for (var name : new String[] {at(KEY), at("key." + KEY), "kiblet.sources." + KEY, "kiblet.sources[0]",
                "kiblet.sources." + KEY + ".name"}) {
            var wrong = source();
            wrong.put(name, "x");

            refused(wrong, "Kiblet does not know");
        }
    }

    @Test
    void theSameSettingUnderTwoSpellingsIsRefused() {
        var twice = source();
        twice.put(at("public-projects"), "true");
        twice.put(at("publicProjects"), "true");

        refused(twice, at("public-projects") + " is set under two spellings.");
    }

    @Test
    void aValueForAllSourcesAtOnceIsRefused() {
        refused(Map.of("kiblet.sources", KEY), "kiblet.sources must not have a value of its own");
        var beside = source();
        beside.put("kiblet.sources", KEY);
        refused(beside, "kiblet.sources must not have a value of its own");
    }

    @Test
    void aValueThatSpringCannotReadIsRefused() {
        var circle = source();
        circle.put(at("key"), KEY + "${" + at("key") + "}");

        refused(circle, "kiblet.sources cannot be read");
        refused(Map.of("kiblet.source-copies", KEY + "${kiblet.source-copies}"), "kiblet.source-copies cannot be read");
    }

    @Test
    void environmentVariablesWork() {
        var settings = readEnvironment(Map.of(
                "KIBLET_SOURCES_0_NAME", "team",
                "KIBLET_SOURCES_0_ADDRESS", "https://git.example.org/team",
                "KIBLET_SOURCES_0_BRANCH", "main",
                "KIBLET_SOURCES_0_FOLDER", ".",
                "KIBLET_SOURCES_0_PROJECT", "all",
                "KIBLET_SOURCES_0_PUBLIC_PROJECTS", "true",
                "KIBLET_SOURCES_0_KEY_FILE", temp.resolve("key").toString(),
                "KIBLET_SOURCECOPIES", "copies",
                "KIBLET_SOURCEFETCH_SIZE", "1MB",
                "KIBLET_SOURCEFETCH_TIME", "1m"));

        var source = settings.sources().getFirst();
        assertThat(source.source().publicProjects()).isTrue();
        assertThat(source.secret()).isPresent();
        assertThat(settings.copies()).isEqualTo(Path.of("copies"));
        assertThat(settings.fetchSize()).isEqualTo(1L << 20);
        assertThat(settings.fetchTime()).isEqualTo(Duration.ofMinutes(1));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            https://github.com/example/demo     | https://github.com/example/demo/blob/{revision}/{file}
            https://github.com/example/demo.git | https://github.com/example/demo/blob/{revision}/{file}
            https://GitHub.com/example/demo/    | https://github.com/example/demo/blob/{revision}/{file}
            https://github.com/example/demo.git/ | https://github.com/example/demo/blob/{revision}/{file}
            """)
    void githubHasAFormOfItsOwn(String address, String form) {
        var all = source();
        all.put(at("address"), address);

        assertThat(only(all).source().links()).contains(new LinkForm(form));
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://github.example.org/example/demo", "/srv/github.com/demo", "https://git hub.com/x"})
    void anotherAddressHasNoFormOfItsOwn(String address) {
        var all = source();
        all.put(at("address"), address);

        assertThat(only(all).source().links()).isEmpty();
    }

    @Test
    void onlyOneKeyAndOnlyWithHttps() {
        var here = source();
        here.put(at("key"), KEY);
        refused(here, at("key") + " is only for an address with https://.");

        var file = source();
        file.put(at("key-file"), KEY);
        refused(file, at("key-file") + " is only for an address with https://.");

        var both = remote();
        both.put(at("key"), KEY);
        both.put(at("key-file"), KEY);
        refused(both, at("key-file") + " cannot be set together with " + at("key") + ".");

        var empty = remote();
        empty.put(at("key"), " ");
        refused(empty, at("key") + " is empty.");
    }

    @Test
    void aNameOfAFileThatThisComputerCannotUseIsRefused() {
        var wrong = remote();
        wrong.put(at("key-file"), KEY + "\0");
        refused(wrong, at("key-file") + " must be the name of a file.");
    }

    @Test
    void theKeyFileIsReadAtEveryReading() throws IOException {
        var file = temp.resolve("key");
        var all = remote();
        all.put(at("key-file"), file.toString());
        var secret = only(all).secret().orElseThrow();

        Files.writeString(file, " first\n");
        assertThat(secret.get()).isEqualTo("first");
        Files.writeString(file, "second\r\n");
        assertThat(secret.get()).isEqualTo("second");
        Files.delete(file);
        assertThatThrownBy(secret::get).isInstanceOf(KeyFileNotReadable.class).hasMessage(null).hasNoCause();
        Files.writeString(file, "third");
        assertThat(secret.get()).isEqualTo("third");
    }

    /** A key written where the name of its file belongs. */
    @Test
    void theKeyAsTheNameOfTheKeyFileIsInNoException() {
        var all = remote();
        all.put(at("key-file"), KEY);
        var secret = only(all).secret().orElseThrow();

        var thrown = catchThrowable(secret::get);

        assertThat(thrown).hasNoCause();
        assertThat(thrown.getSuppressed()).isEmpty();
        assertThat(thrown.toString()).doesNotContain(KEY);
    }

    @ParameterizedTest
    @ValueSource(strings = {"--debug", "--server.port=0"})
    void theStartNeverPrintsTheKey(String option, CapturedOutput output) {
        var wrong = Map.of(
                at("unknown"), KEY,
                at(KEY), "",
                at("every"), KEY,
                at("public-projects"), KEY,
                at("key"), KEY + "${" + at("key") + "}",
                "kiblet.sources.key", KEY,
                "kiblet.sources[7].key", KEY,
                "kiblet.sources", KEY);
        wrong.forEach((name, value) -> {
            var settings = source();
            settings.put(name, value);
            var arguments = new ArrayList<String>();
            settings.forEach((each, text) -> arguments.add("--" + each + "=" + text));
            arguments.add(option);

            assertThatThrownBy(() -> new SpringApplicationBuilder(Reads.class)
                    .web(WebApplicationType.NONE)
                    .run(arguments.toArray(String[]::new)))
                    .rootCause()
                    .isInstanceOf(SettingsRefused.class);
        });
        assertThat(output.getAll()).contains("APPLICATION FAILED TO START").doesNotContain(KEY);
    }

    @Test
    void theRefusalOfTheGitModuleIsShownWithItsMessage() {
        var refused = catchThrowable(() -> GitSources.open(temp.resolve("copies"), 1L << 20, Duration.ofMinutes(1),
                Set.of(new SourceKey("team", "relative", "main", ".", Optional.empty()))));

        var analysis = new RefusedStartAnalyzer().analyze(new IllegalStateException(refused));

        assertThat(analysis).isNotNull();
        assertThat(analysis.getDescription()).startsWith("Source team: the address must be");
    }

    /** Reads the settings at the start, as the server does. */
    static class Reads {
        @Bean
        SourceSettings settings(Environment environment) {
            return SourceSettings.read(environment);
        }
    }

    private static String at(String setting) {
        return "kiblet.sources[0]." + setting;
    }

    private static Map<String, String> source() {
        return new HashMap<>(Map.of(
                at("name"), "team",
                at("address"), "/home/kiblet/team",
                at("branch"), "main",
                at("folder"), "docs/adr",
                at("project"), "all"));
    }

    private static Map<String, String> remote() {
        var remote = source();
        remote.put(at("address"), "https://git.example.org/team");
        return remote;
    }

    private static SourceSettings read(Map<String, String> settings) {
        var environment = new StandardEnvironment();
        environment.getPropertySources().remove("systemEnvironment");
        environment.getPropertySources().remove("systemProperties");
        environment.getPropertySources().addLast(new MapPropertySource("test", Map.copyOf(settings)));
        ConfigurationPropertySources.attach(environment);
        return SourceSettings.read(environment);
    }

    private static SourceSettings readEnvironment(Map<String, Object> variables) {
        var environment = new StandardEnvironment();
        environment.getPropertySources().remove("systemProperties");
        environment.getPropertySources()
                .replace("systemEnvironment", new SystemEnvironmentPropertySource("systemEnvironment", variables));
        ConfigurationPropertySources.attach(environment);
        return SourceSettings.read(environment);
    }

    private static Configured only(Map<String, String> settings) {
        var sources = read(settings).sources();
        assertThat(sources).hasSize(1);
        return sources.getFirst();
    }

    private static void refused(Map<String, String> settings, String message) {
        assertThatThrownBy(() -> read(settings))
                .isInstanceOf(SettingsRefused.class)
                .hasNoCause()
                .hasMessageContaining(message)
                .message()
                .doesNotContain(KEY);
    }
}
