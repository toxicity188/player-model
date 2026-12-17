/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.internal;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.MalformedJsonException;
import org.jetbrains.annotations.ApiStatus;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * Reads bounded compiler inputs.
 *
 * @hidden
 */
@ApiStatus.Internal
public final class AssetReader {
    /**
     * Maximum bytes accepted for one model, image or metadata document.
     * @hidden
     */
    public static final int LIMIT = 8 * 1024 * 1024;
    /** Maximum combined nesting depth of JSON arrays and objects. */
    private static final int MAX_JSON_DEPTH = 128;
    /** Maximum PNG width or height in pixels, checked before decoding. */
    private static final int MAX_PNG_SIZE = 2048;
    public static final Gson DEFAULT_GSON = new GsonBuilder().disableHtmlEscaping().create();

    private AssetReader() {}

    public static byte[] read(InputStream source, int limit) throws IOException {
        var bytes = source.readNBytes(limit + 1);
        if (bytes.length > limit) throw new IOException("Input exceeds " + limit + " bytes");
        return bytes;
    }

    public static Gson schema(Gson gson) {
        return gson.newBuilder()
            .setFieldNamingPolicy(FieldNamingPolicy.IDENTITY)
            .setStrictness(Strictness.STRICT)
            .create();
    }

    public static JsonObject json(byte[] bytes) {
        if (bytes.length > LIMIT) throw new IllegalArgumentException("Oversized JSON");
        try (var reader = new BoundedReader(bytes)) {
            reader.setStrictness(Strictness.STRICT);
            var result = JsonParser.parseReader(reader).getAsJsonObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("Trailing JSON");
            }
            return result;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Minecraft 1.21.4 ships Gson 2.11, before JsonReader.setNestingLimit.
    private static final class BoundedReader extends JsonReader {
        private int depth;

        private BoundedReader(byte[] bytes) {
            super(new StringReader(new String(bytes, StandardCharsets.UTF_8)));
        }

        private void enter() throws MalformedJsonException {
            if (++depth > MAX_JSON_DEPTH) throw new MalformedJsonException("JSON nesting limit reached at " + getPath());
        }

        @Override
        public void beginArray() throws IOException {
            enter();
            super.beginArray();
        }

        @Override
        public void beginObject() throws IOException {
            enter();
            super.beginObject();
        }

        @Override
        public void endArray() throws IOException {
            super.endArray();
            depth--;
        }

        @Override
        public void endObject() throws IOException {
            super.endObject();
            depth--;
        }
    }

    public static void rejectNulls(JsonObject object, String... names) {
        for (var name : names) {
            if (object.has(name) && object.get(name).isJsonNull()) {
                throw new IllegalArgumentException("Invalid " + name);
            }
        }
    }

    public static BufferedImage decodePng(byte[] bytes) {
        if (bytes.length > LIMIT) throw new IllegalArgumentException("Oversized PNG");
        var reader = ImageIO.getImageReadersByFormatName("png").next();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            reader.setInput(input);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if (width < 1 || height < 1 || width > MAX_PNG_SIZE || height > MAX_PNG_SIZE) {
                throw new IllegalArgumentException("Invalid PNG dimensions " + width + "x" + height);
            }
            return reader.read(0);
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid PNG", e);
        } finally {
            reader.dispose();
        }
    }

    public static byte[] encodePng(BufferedImage image) {
        var bytes = new ByteArrayOutputStream();
        try (var output = new MemoryCacheImageOutputStream(bytes)) {
            ImageIO.write(image, "png", output);
            output.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
