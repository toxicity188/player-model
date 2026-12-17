/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.blockbench.data;

import com.google.gson.Gson;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;
import io.github.toxicity188.playermodel.internal.AssetReader;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Resolves outliner nodes before geometry conversion.
 *
 * @param resolution default UV dimensions
 * @param textures textures in index order
 * @param outliner resolved root nodes
 * @hidden
 */
@ApiStatus.Internal
public record BlockbenchData(
    Resolution resolution,
    List<Texture> textures,
    List<Node> outliner
) {
    private record Meta(@SerializedName("format_version") String version) {}

    private record Document(
        Meta meta,
        Resolution resolution,
        List<Texture> textures,
        List<JsonObject> elements,
        @Nullable List<JsonObject> groups,
        List<JsonElement> outliner
    ) {}

    /**
     * Default texture size in UV units.
     *
     * @param width horizontal units
     * @param height vertical units
     * @hidden
     */
    public record Resolution(
        Double width,
        Double height
    ) {}

    /**
     * Texture source with optional per-axis UV overrides.
     *
     * @param name optional file name for authored trim masks
     * @param uuid optional texture UUID
     * @param source embedded PNG or source path
     * @param relativePath preferred source-relative path
     * @param path fallback source path
     * @param uvWidth optional horizontal scale
     * @param uvHeight optional vertical scale
     * @hidden
     */
    public record Texture(
        @Nullable String name,
        @Nullable String uuid,
        @Nullable String source,
        @SerializedName("relative_path") @Nullable String relativePath,
        @Nullable String path,
        @SerializedName("uv_width") @Nullable Double uvWidth,
        @SerializedName("uv_height") @Nullable Double uvHeight
    ) {}

    /**
     * A resolved group or cube.
     *
     * @hidden
     */
    public sealed interface Node permits Group, Cube {
        /**
         * Identifies the node and its local transform.
         *
         * @return shared transform and identifier
         */
        Properties properties();
    }

    /**
     * Common fields on groups and cubes.
     *
     * @param uuid canonical node identifier
     * @param name group or cube name
     * @param rotation optional ZYX Euler angles in degrees
     * @param origin optional pivot in model pixels
     * @hidden
     */
    public record Properties(
        String uuid,
        @Nullable String name,
        @Nullable List<Double> rotation,
        @Nullable List<Double> origin
    ) {}

    /**
     * A group with children in authoring order.
     *
     * @param properties group transform and identifier
     * @param children resolved child nodes
     * @hidden
     */
    public record Group(
        Properties properties,
        List<Node> children
    ) implements Node {}

    /**
     * A cube resolved from a UUID reference.
     *
     * @param properties cube transform and identifier
     * @param geometry local dimensions and faces
     * @hidden
     */
    public record Cube(
        Properties properties,
        Geometry geometry
    ) implements Node {}

    /**
     * Untransformed cube coordinates and ordered faces.
     *
     * @param from minimum corner
     * @param to maximum corner
     * @param inflate optional expansion on every side
     * @param faces face bindings in source order
     * @hidden
     */
    public record Geometry(
        List<Double> from,
        List<Double> to,
        @Nullable Double inflate,
        Map<String, Face> faces
    ) {}

    /**
     * A face with a nullable texture index for disabled faces.
     *
     * @param texture texture index or null to skip this face
     * @param uv four texture coordinates
     * @param rotation optional clockwise rotation in degrees
     * @hidden
     */
    public record Face(
        @Nullable Double texture,
        List<Double> uv,
        @Nullable Double rotation
    ) {}

    /** Maximum absolute value accepted for numeric Blockbench geometry and UV fields. */
    private static final int MAX_MAGNITUDE = 65_536;
    /** Maximum number of texture entries in one document, including trim masks. */
    private static final int MAX_TEXTURES = 128;

    private static final JsonDeserializer<Double> NUMBER = (json, type, context) -> {
        if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Expected number");
        }
        double number = json.getAsDouble();
        if (!Double.isFinite(number) || Math.abs(number) > MAX_MAGNITUDE) {
            throw new IllegalArgumentException("Invalid number " + json);
        }
        return number;
    };

    public static BlockbenchData parse(Gson source, byte[] bytes) {
        var gson = source.newBuilder().registerTypeAdapter(Double.class, NUMBER).create();
        var input = AssetReader.json(bytes);
        var data = gson.fromJson(input, Document.class);
        var version = data.meta.version;
        if (!version.matches("[45]\\.\\d+(\\.\\d+)?")) {
            throw new IllegalArgumentException("Unsupported Blockbench " + version);
        }
        if (data.textures.size() > MAX_TEXTURES) throw new IllegalArgumentException("Too many textures");
        var resolver = new Resolver(gson, version.startsWith("5."));
        for (var texture : input.getAsJsonArray("textures")) {
            var object = texture.getAsJsonObject();
            AssetReader.rejectNulls(object, "uuid", "uv_width", "uv_height");
            if (object.has("uuid")) resolver.register(object);
        }
        for (var element : data.elements) {
            var id = resolver.register(element);
            var type = element.get("type");
            if (type != null && !type.isJsonNull() && !"cube".equals(type.getAsString())) {
                throw new IllegalArgumentException("Unsupported element " + id);
            }
            resolver.cubes.put(id, element);
        }
        if (resolver.modern) {
            if (data.groups == null) throw new IllegalArgumentException("Missing groups");
            for (var group : data.groups) resolver.groups.put(resolver.register(group), group);
        }
        var outliner = resolver.resolve(data.outliner, true);
        if (!resolver.cubes.isEmpty()) {
            throw new IllegalArgumentException("Unreferenced cube " + resolver.cubes.keySet().iterator().next());
        }
        if (!resolver.groups.isEmpty()) {
            throw new IllegalArgumentException("Unreferenced group " + resolver.groups.keySet().iterator().next());
        }
        return new BlockbenchData(data.resolution, data.textures, outliner);
    }

    // Consume each UUID once, even in hidden subtrees. A second visit also catches cycles.
    private static final class Resolver {
        private final Gson gson;
        private final boolean modern;
        private final Map<String, JsonObject> cubes = new HashMap<>();
        private final Map<String, JsonObject> groups = new HashMap<>();
        private final Set<String> identifiers = new HashSet<>();

        private Resolver(Gson gson, boolean modern) {
            this.gson = gson;
            this.modern = modern;
        }

        private String register(JsonObject object) {
            var id = object.get("uuid").getAsString();
            if (!UUID.fromString(id).toString().equalsIgnoreCase(id)) {
                throw new IllegalArgumentException("Invalid UUID " + id);
            }
            if (!identifiers.add(id.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Duplicate UUID " + id);
            }
            return id;
        }

        private List<Node> resolve(List<JsonElement> entries, boolean visible) {
            var nodes = new ArrayList<Node>();
            for (var entry : entries) {
                if (entry.isJsonPrimitive()) {
                    var id = entry.getAsString();
                    var cube = cubes.remove(id);
                    if (cube == null) throw new IllegalArgumentException("Missing or repeated cube " + id);
                    if (visible && exported(cube)) nodes.add(cube(id, cube));
                    continue;
                }
                var branch = entry.getAsJsonObject();
                var id = modern ? branch.get("uuid").getAsString() : register(branch);
                var group = modern ? groups.remove(id) : branch;
                if (group == null) throw new IllegalArgumentException("Missing or repeated group " + id);
                try {
                    boolean include = visible && exported(group);
                    var children = resolve(branch.getAsJsonArray("children").asList(), include);
                    if (include) nodes.add(new Group(properties(group), children));
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException("Group " + id + ": " + e.getMessage(), e);
                }
            }
            return nodes;
        }

        private Cube cube(String id, JsonObject cube) {
            try {
                var properties = properties(cube);
                AssetReader.rejectNulls(cube, "inflate");
                for (var face : cube.getAsJsonObject("faces").entrySet()) {
                    var value = face.getValue().getAsJsonObject();
                    if (!value.has("texture")) throw new IllegalArgumentException("Missing texture");
                    AssetReader.rejectNulls(value, "rotation");
                }
                return new Cube(properties, gson.fromJson(cube, Geometry.class));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Cube " + id + ": " + e.getMessage(), e);
            }
        }

        private static boolean exported(JsonObject object) {
            return (!object.has("export") || object.get("export").getAsBoolean())
                && (!object.has("visibility") || object.get("visibility").getAsBoolean());
        }

        private Properties properties(JsonObject object) {
            AssetReader.rejectNulls(object, "rotation", "origin");
            return gson.fromJson(object, Properties.class);
        }
    }
}
