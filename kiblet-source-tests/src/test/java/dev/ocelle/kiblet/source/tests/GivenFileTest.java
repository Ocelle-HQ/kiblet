// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import dev.ocelle.kiblet.source.tests.SourceContract.Given.File;
import org.junit.jupiter.api.Test;

class GivenFileTest {

    @Test
    void theBytesAreComparedAndNotTheArray() {
        var file = new File("a.md", new byte[] {1, 2});
        var same = new File("a.md", new byte[] {1, 2});

        assertEquals(file, same);
        assertEquals(file.hashCode(), same.hashCode());
        assertNotEquals(file, new File("a.md", new byte[] {1, 3}));
        assertNotEquals(file, new File("b.md", new byte[] {1, 2}));
        assertNotEquals(file, new Object());
        assertEquals("File[path=a.md, 2 bytes]", file.toString());
    }
}
