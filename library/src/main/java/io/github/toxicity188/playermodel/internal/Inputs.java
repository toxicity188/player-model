package io.github.toxicity188.playermodel.internal;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import org.jetbrains.annotations.ApiStatus;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/**
 * Reads bounded compiler inputs.
 *
 * @hidden
 */
@ApiStatus.Internal
public final class Inputs {
    public static final int LIMIT = 8 * 1024 * 1024;
    private static final Gson GSON = new Gson();

    private Inputs() {}

    public static byte[] read(InputStream source, int limit) throws IOException {
        var bytes = source.readNBytes(limit + 1);
        if (bytes.length > limit) throw new IOException("Input exceeds " + limit + " bytes");
        return bytes;
    }

    public static <T> T json(byte[] bytes, Class<T> type) {
        return bind(json(bytes), type);
    }

    public static <T> T bind(JsonObject input, Class<T> type) {
        return GSON.fromJson(input, type);
    }

    public static JsonObject json(byte[] bytes) {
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

    public static void rejectNulls(JsonObject object, String... names) {
        for (var name : names) {
            if (object.has(name) && object.get(name).isJsonNull()) {
                throw new IllegalArgumentException("Invalid " + name);
            }
        }
    }

    public static JsonObject preset(String path) {
        try (var input = Objects.requireNonNull(Inputs.class.getResourceAsStream("/io/github/toxicity188/playermodel/" + path), path)) {
            return json(read(input, LIMIT));
        } catch (IOException e) {
            throw new UncheckedIOException(path, e);
        }
    }

    public static BufferedImage image(byte[] bytes) {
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

    public static byte[] png(BufferedImage image) {
        var bytes = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", bytes);
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
