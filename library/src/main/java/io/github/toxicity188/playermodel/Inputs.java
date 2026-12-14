package io.github.toxicity188.playermodel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

final class Inputs {
    static final int LIMIT = 8 * 1024 * 1024;

    private Inputs() {}

    static byte[] read(InputStream source, int limit) throws IOException {
        var bytes = source.readNBytes(limit + 1);
        if (bytes.length > limit) throw new IOException("Input exceeds " + limit + " bytes");
        return bytes;
    }

    static JsonObject json(byte[] bytes) {
        if (bytes.length > LIMIT) throw new IllegalArgumentException("Oversized JSON");
        try (var reader = new JsonReader(new StringReader(new String(bytes, StandardCharsets.UTF_8)))) {
            reader.setStrictness(Strictness.STRICT);
            reader.setNestingLimit(128);
            var result = JsonParser.parseReader(reader).getAsJsonObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("Trailing JSON");
            }
            return result;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static JsonObject preset(String path) {
        try (var input = Objects.requireNonNull(Inputs.class.getResourceAsStream(path), path)) {
            return json(read(input, LIMIT));
        } catch (IOException e) {
            throw new UncheckedIOException(path, e);
        }
    }

    static BufferedImage image(byte[] bytes) {
        if (bytes.length > LIMIT) throw new IllegalArgumentException("Oversized PNG");
        var reader = ImageIO.getImageReadersByFormatName("png").next();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            reader.setInput(input);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if (width < 1 || height < 1 || width > 2048 || height > 2048) {
                throw new IllegalArgumentException("Invalid PNG dimensions " + width + "x" + height);
            }
            return reader.read(0);
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid PNG", e);
        } finally {
            reader.dispose();
        }
    }

    static byte[] png(BufferedImage image) {
        var bytes = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", bytes);
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
