// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Reads {@link LongText}, and nothing else. All other content keeps its limit in application.properties. */
@Component
final class LongTexts implements HttpMessageConverter<LongText> {

    private static final int MOST = 262_144;
    /** Doubled four times, it has room for one byte more than the most, so the last byte needs no larger array. */
    private static final int FIRST = MOST / 16 + 1;

    /** Whatever the type is: otherwise Spring's own converter takes its place and fills the record from JSON. */
    @Override
    public boolean canRead(Class<?> type, MediaType sent) {
        return type == LongText.class;
    }

    @Override
    public boolean canWrite(Class<?> type, MediaType wanted) {
        return false;
    }

    @Override
    public List<MediaType> getSupportedMediaTypes() {
        return List.of(MediaType.APPLICATION_JSON);
    }

    @Override
    public LongText read(Class<? extends LongText> type, HttpInputMessage message) throws IOException {
        var sent = message.getHeaders().getContentType();
        if (!MediaType.APPLICATION_JSON.equalsTypeAndSubtype(sent)
                || sent.getCharset() != null && !StandardCharsets.UTF_8.equals(sent.getCharset())) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        }
        var content = message.getBody();
        var bytes = new byte[FIRST];
        var count = 0;
        for (var more = 0; more >= 0; more = content.read(bytes, count, bytes.length - count)) {
            count += more;
            if (count > MOST) {
                throw new HttpMessageNotReadableException("too long", message);
            }
            if (count == bytes.length) {
                bytes = Arrays.copyOf(bytes, 2 * count);
            }
        }
        // A decoder that is given to the reader throws at broken bytes. Nothing is kept of what it reads.
        try (var text = new InputStreamReader(new ByteArrayInputStream(bytes, 0, count),
                StandardCharsets.UTF_8.newDecoder())) {
            text.transferTo(Writer.nullWriter());
        } catch (CharacterCodingException e) {
            throw new HttpMessageNotReadableException("not UTF-8", e, message);
        }
        return new LongText(new AtomicReference<>(ByteBuffer.wrap(bytes, 0, count)));
    }

    @Override
    public void write(LongText text, MediaType wanted, HttpOutputMessage message) {
        throw new UnsupportedOperationException();
    }
}
