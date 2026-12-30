// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.server.problem.Problem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.SimpleCommandLinePropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;

/** The server of this test names no proxy. A server that does is in the tests of signing in. */
class ProxyTest extends RealPort {

    private static final String PROXY_SETTING = "proxy-setting";
    private static final String SIGN_IN = "POST /owner/sign-ins";
    private static final String JSON = "Content-Type: application/json";

    private static Proxies proxies(String setting) {
        return new Proxies(new MockEnvironment().withProperty("kiblet.proxies", setting));
    }

    /** The place of a visitor, or the code of the refusal. */
    private static String place(String setting, String sender, String... headers) {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr(sender);
        for (var header : headers) {
            var parts = header.split(":", 2);
            request.addHeader(parts[0], parts[1].strip());
        }
        try {
            var place = new Visitors(proxies(setting)).visitor(request).place();
            return ((Waits.Place.Address) place).text();
        } catch (Problem problem) {
            return problem.getMessage();
        }
    }

    private static String forwarded(String setting, String sender, String visitor) {
        return place(setting, sender, "X-Forwarded-For: " + visitor);
    }

    // Who is believed

    @Test
    void onlyANamedSenderIsBelieved() throws Exception {
        var visitor = "203.0.113.9";

        assertEquals(visitor, forwarded("192.0.2.7", "192.0.2.7", visitor));
        assertEquals(PROXY_SETTING, forwarded("192.0.2.7", "192.0.2.8", visitor));
        assertEquals(PROXY_SETTING, forwarded("", "192.0.2.7", visitor));
        assertEquals("192.0.2.8", place("192.0.2.7", "192.0.2.8"));
        assertEquals("192.0.2.7", place("", "192.0.2.7"));
        // Others trust these by default.
        for (var sender : new String[] {"127.0.0.1", "10.0.0.7", "192.168.0.7", "172.16.0.7", "169.254.0.7", "::1",
                "fe80::7", "fd00::7"}) {
            assertEquals(PROXY_SETTING, forwarded("192.0.2.7", sender, visitor), sender);
            assertEquals(PROXY_SETTING, forwarded("", sender, visitor), sender);
        }
    }

    @Test
    void theLastAddressThatIsNoNamedProxyCounts() throws Exception {
        assertEquals("10.0.0.7", forwarded("192.0.2.7", "192.0.2.7", "203.0.113.9, 10.0.0.7"));
        assertEquals("203.0.113.9", forwarded("192.0.2.7, 10.0.0.7", "192.0.2.7", "6.6.6.6, 203.0.113.9, 10.0.0.7"));
        assertEquals("203.0.113.9", place("192.0.2.7", "192.0.2.7", "X-Forwarded-For: 6.6.6.6",
                "X-Forwarded-For: 203.0.113.9"));
        assertEquals("203.0.113.9", place("192.0.2.7", "192.0.2.7", "X-Forwarded-For: 203.0.113.9",
                "Forwarded: for=6.6.6.6"));
        assertEquals("10.0.0.7", forwarded("192.0.2.7, 10.0.0.7", "192.0.2.7", "10.0.0.7"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            // A named proxy with a port, and a chain with an entry that the visitor wrote.
            "203.0.113.9, 10.0.0.7:4711|203.0.113.9", "6.6.6.6, 203.0.113.9, [2001:db8::7]:80, 10.0.0.7|203.0.113.9",
            // Behind what is no address, everything can be invented.
            "6.6.6.6, unknown, 10.0.0.7|no address", "6.6.6.6,|no address", "6.6.6.6, , 10.0.0.7|no address",
            ", 203.0.113.9|203.0.113.9",
            // This name leads to a named proxy, but it is not looked up.
            "6.6.6.6, localhost|no address",
            // Only named proxies: the one that is farthest away.
            "127.0.0.1, 10.0.0.7|loopback"})
    void theSearchGoesFromTheRight(String header, String place) {
        assertEquals(place, forwarded("192.0.2.7, 10.0.0.7, 2001:db8::7, 127.0.0.1", "192.0.2.7", header));
    }

    /** So the guide says: name no network that visitors can come from. */
    @Test
    void aVisitorInsideANamedNetworkCanInventItsAddress() {
        assertEquals("6.6.6.6", forwarded("192.0.2.0/24", "192.0.2.7", "6.6.6.6, 192.0.2.50"));
        assertEquals("192.0.2.50", forwarded("192.0.2.7", "192.0.2.7", "6.6.6.6, 192.0.2.50"));
    }

    @Test
    void aHeaderThatIsNotUsedIsNoticed() throws Exception {
        for (var header : new String[] {"Forwarded: for=203.0.113.9", "Forwarded:", "X-Forwarded-For:",
                "X-Forwarded-For: , ,"}) {
            assertEquals(PROXY_SETTING, place("192.0.2.7", "192.0.2.7", header), header);
            assertEquals(PROXY_SETTING, place("192.0.2.7", "192.0.2.8", header), header);
            assertEquals(PROXY_SETTING, place("", "192.0.2.7", header), header);
        }
        assertEquals("192.0.2.7", place("192.0.2.7", "192.0.2.7"));
    }

    // What is one place

    @ParameterizedTest
    @CsvSource({"203.0.113.9:4711, 203.0.113.9", "::ffff:203.0.113.9, 203.0.113.9", "2001:db8:0:1::1, 20010db800000001",
            "2001:db8:0:1:ffff::2, 20010db800000001", "[2001:db8:0:1::1], 20010db800000001",
            "[2001:db8:0:1::1]:4711, 20010db800000001", "2001:db8:0:2::1, 20010db800000002",
            "127.0.0.1, loopback", "127.0.0.2, loopback", "127.255.0.1:80, loopback", "::1, loopback",
            "::ffff:127.0.0.1, loopback", "[::1]:80, loopback",
            "unknown, no address", "_hidden, no address", "203.0.113.999, no address", "1:2:3, no address"})
    void placesByAddress(String visitor, String place) throws Exception {
        assertEquals(place, forwarded("192.0.2.7", "192.0.2.7", visitor));
    }

    // The setting

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"192.0.2.7, 192.0.2.8|192.0.2.8", "192.0.2.0/24|192.0.2.200",
            "192.0.2.7/24|192.0.2.200", "2001:db8::7|2001:db8:0:0:0:0:0:7", "2001:DB8::/32|2001:db8:1:0:0:0:0:7",
            "::1,127.0.0.1|0:0:0:0:0:0:0:1", "::ffff:192.0.2.7|192.0.2.7", "128.0.0.0/1|192.0.2.7"})
    void aRightEntryIsAccepted(String setting, String sender) throws Exception {
        assertEquals("203.0.113.9", forwarded(setting, sender, "203.0.113.9"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.1/16", "10.1", "10", "proxy.example", "localhost", "192.0.2.7/33", "192.0.2.7/-1",
            "192.0.2.7/", "192.0.2.7/x", "192.0.2.256", "192.0.2.7:80", "192.0.2.*", "192\\.0\\.2\\.7",
            "2001:db8::/129", "::ffff:192.0.2.7/128", "[::1]", "fe80::1%7", ":::", "192.0.2.7,", ",",
            "192.0.2.7 192.0.2.8", "*", "0.0.0.0/0", "192.0.2.7/00", "::/0", "2001:db8::7/0"})
    void aWrongEntryStopsTheStart(String setting) {
        var message = assertThrows(BadSetting.class, () -> proxies(setting)).getMessage();

        assertTrue(message.startsWith("kiblet.proxies: '"), message);
    }

    @Test
    void aBrokenPlaceholderIsNamedButNotShown() {
        assertEquals("The setting kiblet.proxies has a ${...} in its value that cannot be replaced.",
                assertThrows(BadSetting.class, () -> proxies("made-up-${nothing}")).getMessage());
    }

    /** With the settings as the server has them: from its command line, and by every spelling of a name. */
    private static Proxies started(String... arguments) {
        var settings = new StandardEnvironment();
        settings.getPropertySources().addFirst(new SimpleCommandLinePropertySource(arguments));
        ConfigurationPropertySources.attach(settings);
        return new Proxies(settings);
    }

    /** Each of them would put what a visitor wrote in the place of its address. */
    @ParameterizedTest
    @ValueSource(strings = {"--server.tomcat.remoteip.remote-ip-header=X-Forwarded-For",
            "--server.tomcat.remoteip.remoteIpHeader=X-Forwarded-For",
            "--server.tomcat.remoteip.protocol-header=X-Forwarded-Proto", "--server.forward-headers-strategy=native",
            "--server.forward-headers-strategy=FRAMEWORK", "--server.forward-headers-strategy="})
    void anotherReaderOfForwardedAddressesStopsTheStart(String setting) {
        started("--server.forward-headers-strategy=none");

        assertEquals("The settings server.tomcat.remoteip.* and server.forward-headers-strategy cannot be used with "
                + "Kiblet. Name your proxies in kiblet.proxies instead.",
                assertThrows(BadSetting.class, () -> started(setting)).getMessage());
    }

    /** The value can be a secret, so it is not shown. */
    @ParameterizedTest
    @ValueSource(strings = {"server.tomcat.remoteip.remote-ip-header", "server.tomcat.remoteip.protocol-header"})
    void aBrokenPlaceholderInASettingOfTomcatIsNamedButNotShown(String setting) {
        assertEquals("The setting " + setting + " has a ${...} in its value that cannot be replaced.",
                assertThrows(BadSetting.class, () -> started("--" + setting + "=made-up-${nothing}")).getMessage());
    }

    // On the real server

    private String content() {
        return "{\"password\":\"" + PASSWORD + "\",\"app\":\"Test app\"}";
    }

    /** More often than wrong passwords are free, and with the wrong one. */
    @Test
    void withoutTheSettingTheFirstSignInThroughAProxyShowsIt() throws Exception {
        for (var header : new String[] {"X-Forwarded-For: 203.0.113.9", "Forwarded: for=203.0.113.9",
                "X-Forwarded-For:", "x-forwarded-for: 127.0.0.1", "X-Forwarded-For: 203.0.113.9"}) {
            var answer = sendWith(content().replace(PASSWORD, "made-up wrong password"), SIGN_IN, JSON, header);

            assertEquals("403 proxy-setting", answer.status() + " " + codeOf(answer), header);
            assertEquals(answer, sendWith("{\"broken", SIGN_IN, JSON, header));
        }
        assertEquals(201, sendWith(content(), SIGN_IN, JSON).status());
    }

    /** Only a sign-in needs the address. */
    @Test
    void everythingElseIsAnswered() throws Exception {
        assertEquals(200, send("GET /owner/sign-ins", bearer(signIn()), "X-Forwarded-For: 203.0.113.9").status());
        assertEquals(200, send("GET /agents/test", bearer(key("test")), "Forwarded: for=203.0.113.9").status());
    }
}
