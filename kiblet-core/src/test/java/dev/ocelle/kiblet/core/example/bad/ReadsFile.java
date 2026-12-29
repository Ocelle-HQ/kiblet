// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.example.bad;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Bad example for the architecture test: file access in the core. */
public class ReadsFile {

    public String read(Path file) throws IOException {
        return Files.readString(file);
    }
}
