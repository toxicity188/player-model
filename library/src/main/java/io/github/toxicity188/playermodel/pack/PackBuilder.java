/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.pack;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.toxicity188.playermodel.internal.AssetReader;
import io.github.toxicity188.playermodel.internal.CustomModelDataLayout;
import io.github.toxicity188.playermodel.model.DisplayContext;
import org.jetbrains.annotations.ApiStatus;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

/**
 * Allocates resource paths and writes item definitions.
 *
 * @hidden
 */
@ApiStatus.Internal
public final class PackBuilder {
    /**
     * Center of an item model along each axis, in model units.
     * @hidden
     */
    public static final int MODEL_CENTER = 8;
    /**
     * Full texture extent on each Minecraft item face UV axis, independent of PNG resolution.
     * @hidden
     */
    public static final int UV_SIZE = 16;

    public final Gson gson;
    public final boolean omitMinecraftNamespace;
    private final Map<String, PackResource> entries = new TreeMap<>();
    private final String namespace;
    private final PackNaming naming;
    private final List<DisplayContext> displayContexts;

    public PackBuilder(
        String namespace,
        List<DisplayContext> displayContexts,
        PackNaming naming,
        Gson gson,
        boolean omitMinecraftNamespace
    ) {
        this.gson = AssetReader.schema(gson);
        this.omitMinecraftNamespace = omitMinecraftNamespace;
        this.namespace = namespace;
        this.naming = naming;
        this.displayContexts = displayContexts;
    }

    /**
     * Resolves independent paths for a single compilation or a caller-owned pack.
     *
     * @param textures texture path mapper
     * @param models model path mapper
     * @param items item definition path mapper
     * @hidden
     */
    @ApiStatus.Internal
    public record PackNaming(
        UnaryOperator<String> textures,
        UnaryOperator<String> models,
        UnaryOperator<String> items
    ) {
        // BetterModel v3 PackObfuscator.Order uses this exact alphabet and writes low digits first.
        private static final String ALPHABET = "abcdefghijkmnlopqrstuvwxyz0123456789";

        public static PackNaming defaults(boolean obfuscate) {
            if (obfuscate) return new PackNaming(order(), order(), order());
            return new PackNaming(UnaryOperator.identity(), UnaryOperator.identity(), UnaryOperator.identity());
        }

        private static UnaryOperator<String> order() {
            var names = new HashMap<String, String>();
            return path -> names.computeIfAbsent(path, ignored -> name(names.size()));
        }

        private static String name(int index) {
            var result = new StringBuilder();
            do {
                result.append(ALPHABET.charAt(index % ALPHABET.length()));
                index /= ALPHABET.length();
            } while (index > 0);
            return result.toString();
        }
    }

    public static JsonObject object(Object... pairs) {
        var result = new JsonObject();
        for (int i = 0; i < pairs.length; i += 2) {
            var value = pairs[i + 1];
            var name = (String) pairs[i];
            switch (value) {
                case JsonElement json -> result.add(name, json);
                case String text -> result.addProperty(name, text);
                case Number number -> result.addProperty(name, number);
                // Geometry literals use the Minecraft schema even with custom scalar adapters.
                case null, default -> result.add(name, AssetReader.DEFAULT_GSON.toJsonTree(value));
            }
        }
        return result;
    }

    public String minecraft(String path) {
        return omitMinecraftNamespace ? path : "minecraft:" + path;
    }

    public JsonObject composite(JsonArray models) {
        return switch (models.size()) {
            case 0 -> empty();
            case 1 -> models.get(0).getAsJsonObject();
            default -> object("type", minecraft("composite"), "models", models);
        };
    }

    public JsonObject condition(int flag, JsonObject visible, JsonObject hidden) {
        return object(
            "type", minecraft("condition"),
            "property", minecraft("custom_model_data"),
            "index", flag,
            "on_true", visible,
            "on_false", hidden
        );
    }

    public JsonObject empty() {
        return object("type", minecraft("empty"));
    }

    public JsonObject tint(int index) {
        return object("type", minecraft("custom_model_data"), "index", index, "default", CustomModelDataLayout.NEUTRAL_TINT);
    }

    public JsonObject select(int index, JsonArray cases) {
        return select(index, cases, empty());
    }

    public JsonObject select(int index, JsonArray cases, JsonObject fallback) {
        if (cases.isEmpty()) return fallback;
        return object(
            "type",
            minecraft("select"),
            "property",
            minecraft("custom_model_data"),
            "index",
            index,
            "cases",
            cases,
            "fallback",
            fallback
        );
    }

    public static String digest(String algorithm, byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private ResourceKey write(String folder, String path, String suffix, byte[] bytes) {
        var key = ResourceKey.of(namespace, path);
        var file = "assets/" + namespace + "/" + folder + "/" + path + suffix;
        var previous = entries.putIfAbsent(file, new PackResource(file, bytes));
        if (previous != null && (!Arrays.equals(bytes, previous.bytes()) || folder.equals("items"))) {
            throw new IllegalArgumentException("Conflicting pack entry " + file);
        }
        return key;
    }

    private static String mapped(UnaryOperator<String> mapper, String name) {
        var path = mapper.apply("player/" + name);
        if (path == null) throw new IllegalArgumentException("Missing output path for player/" + name);
        return path;
    }

    public String texture(byte[] png) {
        var path = "item/" + mapped(naming.textures, digest("SHA-256", png));
        return write("textures", path, ".png", png).format(omitMinecraftNamespace);
    }

    public ResourceKey itemKey(String name) {
        return ResourceKey.of(namespace, mapped(naming.items, name));
    }

    public void item(ResourceKey key, JsonObject model) {
        write("items", key.path(), ".json", encode(object("model", model)));
    }

    public String model(JsonArray elements, JsonObject textures, List<Double> rotation) {
        return geometry(object("textures", textures), elements, rotation);
    }

    public String parent(JsonArray elements, List<Double> rotation) {
        return geometry(new JsonObject(), elements, rotation);
    }

    public String child(String parent, JsonObject textures) {
        return writeModel(object("parent", parent, "textures", textures));
    }

    private String geometry(JsonObject model, JsonArray elements, List<Double> rotation) {
        model.add("elements", elements);
        if (!rotation.isEmpty()) {
            var display = new JsonObject();
            for (var context : displayContexts) {
                // ItemTransform.apply negates Y and Z for the left hand.
                var angles = context.leftHand() ? List.of(rotation.getFirst(), -rotation.get(1), -rotation.get(2)) : rotation;
                display.add(context.key(), object("rotation", angles));
            }
            model.add("display", display);
        }
        return writeModel(model);
    }

    private String writeModel(JsonObject model) {
        var bytes = encode(model);
        var path = "item/" + mapped(naming.models, digest("SHA-256", bytes));
        return write("models", path, ".json", bytes).format(omitMinecraftNamespace);
    }

    public JsonObject reference(String id, int index) {
        var reference = new JsonObject();
        bind(reference, id, index);
        return reference;
    }

    public void bind(JsonObject reference, String id, int index) {
        var tints = new JsonArray(1);
        if (index >= 0) tints.add(tint(index));
        bind(reference, id, tints);
    }

    public JsonObject reference(String id, JsonArray tints) {
        var reference = new JsonObject();
        bind(reference, id, tints);
        return reference;
    }

    private void bind(JsonObject reference, String id, JsonArray tints) {
        reference.addProperty("type", minecraft("model"));
        reference.addProperty("model", id);
        if (!tints.isEmpty()) reference.add("tints", tints);
    }

    private byte[] encode(JsonObject json) {
        var text = gson.toJson(json);
        // Gson's optional non-executable prefix is not part of the JSON document.
        if (!text.startsWith("{")) text = text.substring(text.indexOf('{'));
        return text.getBytes(StandardCharsets.UTF_8);
    }

    public List<PackResource> resources() {
        return List.copyOf(entries.values());
    }
}
