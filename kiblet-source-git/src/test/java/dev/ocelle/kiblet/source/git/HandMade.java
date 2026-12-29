// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static java.nio.charset.StandardCharsets.US_ASCII;

import com.sun.net.httpserver.HttpExchange;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/** Packs that no honest server would send: few bytes, much work. */
final class HandMade {

    private static final int BLOB = 3;
    private static final int DELTA = 7;
    private static final int BLOCK = 65_536;

    private HandMade() {}

    static byte[] packWithOneFile(int size) throws IOException {
        var pack = start(1);
        add(pack, BLOB, new byte[0], new byte[size]);
        return end(pack);
    }

    /** Nothing but the claim that so many objects follow. */
    static byte[] header(int objects) {
        return start(objects).toByteArray();
    }

    /** One small file, and differences to it that each make a new file of about 94 MiB. */
    static byte[] packWithLargeResults(int count) throws IOException {
        var pack = start(1 + count);
        var small = new byte[BLOCK];
        add(pack, BLOB, new byte[0], small);
        var sha = sha();
        sha.update(("blob " + BLOCK + "\0").getBytes(US_ASCII));
        var id = sha.digest(small);
        for (var i = 0; i < count; i++) {
            var blocks = 1500;
            var difference = new ByteArrayOutputStream();
            size(difference, BLOCK);
            size(difference, blocks * BLOCK + 4);
            for (var block = 0; block < blocks; block++) {
                // Copies the whole small file.
                difference.write(0x80);
            }
            // Adds four bytes of its own.
            difference.write(4);
            difference.writeBytes(ByteBuffer.allocate(4).putInt(i).array());
            add(pack, DELTA, id, difference.toByteArray());
        }
        return end(pack);
    }

    /** Answers a fetch with this pack. */
    static boolean sendPack(HttpExchange exchange, byte[] pack) throws IOException {
        var answer = new ByteArrayOutputStream();
        answer.writeBytes("000dpackfile\n".getBytes(US_ASCII));
        for (var start = 0; start < pack.length; start += 60_000) {
            var length = Math.min(60_000, pack.length - start);
            answer.writeBytes("%04x\1".formatted(length + 5).getBytes(US_ASCII));
            answer.write(pack, start, length);
        }
        answer.writeBytes("0000".getBytes(US_ASCII));
        return TestServer.send(exchange, 200, answer.toByteArray(), "Content-Type", TestServer.type(exchange));
    }

    private static ByteArrayOutputStream start(int objects) {
        var pack = new ByteArrayOutputStream();
        pack.writeBytes("PACK".getBytes(US_ASCII));
        pack.writeBytes(ByteBuffer.allocate(8).putInt(2).putInt(objects).array());
        return pack;
    }

    private static void add(ByteArrayOutputStream pack, int kind, byte[] base, byte[] data) throws IOException {
        var rest = data.length >>> 4;
        pack.write(kind << 4 | data.length & 15 | (rest > 0 ? 0x80 : 0));
        if (rest > 0) {
            size(pack, rest);
        }
        pack.writeBytes(base);
        var packer = new Deflater(Deflater.BEST_SPEED);
        try (var out = new DeflaterOutputStream(pack, packer)) {
            out.write(data);
        } finally {
            packer.end();
        }
    }

    /** Seven bits in each byte, the lowest first. */
    private static void size(ByteArrayOutputStream out, int value) {
        var rest = value;
        for (; rest >= 128; rest >>>= 7) {
            out.write(rest & 127 | 128);
        }
        out.write(rest);
    }

    private static byte[] end(ByteArrayOutputStream pack) {
        pack.writeBytes(sha().digest(pack.toByteArray()));
        return pack.toByteArray();
    }

    private static MessageDigest sha() {
        try {
            return MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
