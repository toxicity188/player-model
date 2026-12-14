/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.blockbench;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.toxicity188.playermodel.blockbench.data.BlockbenchData;
import io.github.toxicity188.playermodel.blockbench.data.BlockbenchData.Group;
import io.github.toxicity188.playermodel.blockbench.data.BlockbenchData.Properties;
import io.github.toxicity188.playermodel.equipment.Equipment;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.equipment.Geometry;
import io.github.toxicity188.playermodel.equipment.Texture;
import io.github.toxicity188.playermodel.internal.Inputs;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.RotationMode;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static io.github.toxicity188.playermodel.pack.Pack.object;

/**
 * Emits limb-local equipment from resolved Blockbench nodes.
 *
 * @hidden
 */
@ApiStatus.Internal
public final class Blockbench {
    private static final Set<String> FACES = Set.of("north", "south", "east", "west", "up", "down");
    private static final String PNG = "data:image/png;base64,";
    private static final Map<String, PlayerLimb> TAGS = Arrays.stream(PlayerLimb.values())
        .collect(Collectors.toUnmodifiableMap(PlayerLimb::tag, limb -> limb));
    private static final Pattern TRIM = Pattern.compile("trim\\.([0-9]+)\\.(.+)\\.png");
    private final Map<Integer, Geometry.UV> textures = new TreeMap<>();
    private final Map<PlayerLimb, List<Cube>> parts = new EnumMap<>(PlayerLimb.class);

    private record Overlay(
        ResourceKey pattern,
        int binding,
        byte[] png
    ) {}

    record Cube(
        BlockbenchData.Cube source,
        Vector3d center,
        Vector3d half,
        Matrix4d transform,
        boolean dyed
    ) {
        Vector3d local(Quaterniond fixed) {
            if (fixed.x == 0 && fixed.y == 0 && fixed.z == 0) return center;
            var point = new Vector3d(center).sub(8, 8, 8);
            return fixed.transformInverse(point).add(8, 8, 8);
        }

        boolean fits(Vector3d point) {
            return point.isFinite()
                && point.x - half.x >= -16 && point.y - half.y >= -16 && point.z - half.z >= -16
                && point.x + half.x <= 32 && point.y + half.y <= 32 && point.z + half.z <= 32;
        }
    }

    public static void directory(Equipment.Compiler compiler, Path directory) {
        try {
            var root = directory.toRealPath();
            var assets = root.resolve("assets");
            if (!Files.isDirectory(assets) || Files.isSymbolicLink(assets)) throw new IOException("Invalid assets root");
            try (var paths = Files.walk(assets, 64)) {
                for (var file : paths.sorted().toList()) {
                    var path = assets.relativize(file);
                    if (Files.isSymbolicLink(file)) throw new IOException("Symbolic link " + path);
                    if (path.getNameCount() < 3 || !path.getName(1).toString().equals("equipment")
                        || !file.toString().endsWith(".bbmodel")) {
                        continue;
                    }
                    var name = path.subpath(2, path.getNameCount()).toString().replace('\\', '/');
                    var key = ResourceKey.of(path.getName(0).toString(), name.substring(0, name.length() - 8));
                    compile(compiler, key, read(root, file), root, file);
                }
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Scanning " + directory + ": " + e.getMessage(), e);
        }
    }

    private static byte[] read(Path root, Path file) throws IOException {
        var real = file.toRealPath();
        if (!real.startsWith(root) || !Files.isRegularFile(real)) throw new IOException("Unauthorized file " + file);
        try (var stream = Files.newInputStream(real)) {
            return Inputs.read(stream, Inputs.LIMIT);
        }
    }

    public static void compile(Equipment.Compiler compiler, ResourceKey key, byte[] bytes) {
        compile(compiler, key, bytes, null, null);
    }

    private static void compile(
        Equipment.Compiler compiler,
        ResourceKey key,
        byte[] bytes,
        @Nullable Path root,
        @Nullable Path file
    ) {
        try {
            new Blockbench(compiler, key, BlockbenchData.parse(compiler.gson(), bytes), root, file);
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("Parsing " + key + (file == null ? "" : " at " + file) + ": " + e.getMessage(), e);
        }
    }

    private Blockbench(
        Equipment.Compiler compiler,
        ResourceKey key,
        BlockbenchData data,
        @Nullable Path root,
        @Nullable Path file
    ) throws IOException {
        var images = new TreeMap<Integer, byte[]>();
        var overlays = new ArrayList<Overlay>();
        var resolution = data.resolution();
        for (int index = 0; index < data.textures().size(); index++) {
            var texture = data.textures().get(index);
            var source = Objects.requireNonNullElse(texture.source(), "");
            byte[] bytes;
            if (source.startsWith(PNG)) {
                bytes = Base64.getDecoder().decode(source.substring(PNG.length()));
            } else {
                var path = Objects.requireNonNullElse(texture.relativePath(), "");
                if (path.isEmpty()) path = Objects.requireNonNullElse(texture.path(), source);
                path = path.replace('\\', '/');
                if (root == null || file == null || path.isBlank() || path.contains(":") || path.startsWith("/")
                    || List.of(path.split("/")).contains("..") || !path.endsWith(".png")) {
                    throw new IllegalArgumentException("Invalid relative texture " + path);
                }
                bytes = read(root, file.resolveSibling(path));
            }
            var trim = TRIM.matcher(Objects.requireNonNullElse(texture.name(), ""));
            if (trim.matches()) {
                var pattern = ResourceKey.of(key.namespace(), trim.group(2));
                overlays.add(new Overlay(pattern, Integer.parseInt(trim.group(1)), bytes));
                continue;
            }
            Inputs.image(bytes);
            images.put(index, bytes);
            double width = texture.uvWidth() != null ? texture.uvWidth() : resolution.width();
            double height = texture.uvHeight() != null ? texture.uvHeight() : resolution.height();
            if (width < 1 || height < 1) throw new IllegalArgumentException("Invalid UV resolution");
            textures.put(index, new Geometry.UV(width, height));
        }
        if (data.outliner().isEmpty()) throw new IllegalArgumentException("No equipment slots");
        var layers = List.of(Texture.of(images, 0xFFFFFF));
        var used = new HashSet<Integer>();
        for (var node : data.outliner()) {
            if (!(node instanceof Group group)) {
                throw new IllegalArgumentException("Expected slot group");
            }
            var properties = group.properties();
            var slot = switch (Objects.requireNonNull(properties.name(), "Missing slot name")) {
                case "helmet" -> EquipmentSlot.HEAD;
                case "chestplate" -> EquipmentSlot.CHEST;
                case "leggings" -> EquipmentSlot.LEGS;
                case "boots" -> EquipmentSlot.FEET;
                default -> throw new IllegalArgumentException("Unknown slot group " + properties.name());
            };
            parts.clear();
            walk(group, null, new Matrix4d(), false);
            if (parts.isEmpty()) throw new IllegalArgumentException("No visible cubes in " + slot);
            var geometry = new Geometry();
            parts.forEach((limb, cubes) -> {
                var placements = compiler.rotationMode() == RotationMode.LEGACY ? CubeRotationGroups.group(cubes) : null;
                var batches = new LinkedHashMap<Quaterniond, JsonArray>();
                var identity = new Quaterniond();
                for (int i = 0; i < cubes.size(); i++) {
                    var cube = cubes.get(i);
                    var placement = placements == null ? null : placements.get(i);
                    var fixed = placement == null ? identity : placement.fixed();
                    try {
                        batches.computeIfAbsent(fixed, ignored -> new JsonArray()).add(element(cube, placement, geometry));
                    } catch (RuntimeException e) {
                        throw new IllegalArgumentException(limb + " cube " + cube.source.properties().uuid() + ": " + e.getMessage(), e);
                    }
                }
                var groups = new ArrayList<Geometry.Batch>();
                batches.forEach((fixed, elements) -> groups.add(new Geometry.Batch(elements, display(fixed))));
                geometry.limbs.put(limb, groups);
            });
            used.addAll(geometry.bindings.keySet());
            compiler.define(key, slot, geometry, layers);
            for (var overlay : overlays) {
                if (geometry.bindings.containsKey(overlay.binding)) {
                    compiler.trimTexture(key, slot, overlay.pattern, overlay.binding, overlay.png);
                }
            }
        }
        for (var overlay : overlays) {
            if (!used.contains(overlay.binding)) {
                throw new IllegalArgumentException("Unused trim binding #" + overlay.binding + " for " + overlay.pattern);
            }
        }
    }

    private void walk(Group node, @Nullable PlayerLimb inherited, Matrix4d parent, boolean dyed) {
        var name = Objects.requireNonNullElse(node.properties().name(), "").toLowerCase(Locale.ROOT);
        var tokens = name.split("_");
        PlayerLimb tagged = null;
        // BetterModel consumes a prefix and reserves the last token for the bone name.
        for (int i = 0; i < tokens.length - 1; i++) {
            if (tokens[i].equals("dyed")) {
                dyed = true;
                continue;
            }
            var target = TAGS.get(tokens[i]);
            if (target == null) break;
            if (tagged != null && tagged != target) {
                throw new IllegalArgumentException("Conflicting limb tags in " + node.properties().name());
            }
            tagged = target;
        }
        var limb = tagged == null ? inherited : tagged;
        if (limb == null) {
            for (var legacy : PlayerLimb.values()) {
                if (legacy.name().equalsIgnoreCase(name)) limb = legacy;
            }
        }
        dyed |= name.equals("dyed");
        var transform = rotate(parent, node.properties());
        for (var child : node.children()) {
            var properties = child.properties();
            if (child instanceof Group nested) {
                walk(nested, limb, transform, dyed);
            } else if (child instanceof BlockbenchData.Cube cube) {
                if (limb == null) {
                    throw new IllegalArgumentException("Unbound cube " + properties.uuid() + " in " + name + " requires a limb tag");
                }
                try {
                    parts.computeIfAbsent(limb, ignored -> new ArrayList<>())
                        .add(cube(cube, limb, rotate(transform, properties), dyed));
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException(limb + " cube " + properties.uuid() + ": " + e.getMessage(), e);
                }
            }
        }
    }

    private static Vector3d vector(List<Double> values, String key) {
        if (values.size() != 3) throw new IllegalArgumentException("Invalid " + key);
        return new Vector3d(values.get(0), values.get(1), values.get(2));
    }

    private static Matrix4d rotate(Matrix4d parent, Properties properties) {
        if (properties.rotation() == null) return parent;
        var angles = vector(properties.rotation(), "rotation").mul(Math.PI / 180);
        var pivot = properties.origin() == null ? new Vector3d() : vector(properties.origin(), "origin");
        return new Matrix4d(parent).translate(pivot).rotateZYX(angles.z, angles.y, angles.x)
            .translate(-pivot.x, -pivot.y, -pivot.z);
    }

    private static Cube cube(BlockbenchData.Cube source, PlayerLimb limb, Matrix4d transform, boolean dyed) {
        var cube = source.geometry();
        var from = vector(cube.from(), "from");
        var to = vector(cube.to(), "to");
        double inflate = cube.inflate() != null ? cube.inflate() : 0;
        var half = new Vector3d(to).sub(from).mul(0.5).add(inflate, inflate, inflate);
        if (half.x < 0 || half.y < 0 || half.z < 0) throw new IllegalArgumentException("Inverted cube");
        var center = transform.transformPosition(from.lerp(to, 0.5)).add(8 - limb.x(), 8 - limb.y(), 8);
        return new Cube(source, center, half, transform, dyed);
    }

    private JsonObject element(Cube cube, @Nullable CubeRotationGroups.Placement placement, Geometry geometry) {
        var center = placement == null ? cube.center : cube.local(placement.fixed());
        if (!cube.fits(center)) throw new IllegalArgumentException("Cube outside item bounds");
        var faces = new JsonObject();
        for (var entry : cube.source.geometry().faces().entrySet()) {
            var face = entry.getValue();
            if (!FACES.contains(entry.getKey())) throw new IllegalArgumentException("Invalid face " + entry.getKey());
            if (face.texture() == null) continue;
            double index = face.texture();
            if (index != (int) index || !textures.containsKey((int) index)) throw new IllegalArgumentException("Invalid texture " + index);
            var texture = textures.get((int) index);
            geometry.bindings.put((int) index, texture);
            var input = face.uv();
            if (input.size() != 4) throw new IllegalArgumentException("Invalid UV");
            var uv = new JsonArray();
            for (int i = 0; i < 4; i++) uv.add(input.get(i) * 16 / (i % 2 == 0 ? texture.width() : texture.height()));
            var result = object("uv", uv, "texture", "#" + (int) index);
            if (cube.dyed) result.addProperty("tintindex", 0);
            double rotation = face.rotation() != null ? face.rotation() : 0;
            if (rotation % 90 != 0 || rotation < 0 || rotation >= 360) throw new IllegalArgumentException("Invalid UV rotation");
            if (rotation != 0) result.addProperty("rotation", (int) rotation);
            faces.add(entry.getKey(), result);
        }
        if (faces.isEmpty()) throw new IllegalArgumentException("Cube has no textured faces");
        var result = object(
            "from",
            coordinates(new Vector3d(center).sub(cube.half)),
            "to",
            coordinates(new Vector3d(center).add(cube.half)),
            "faces",
            faces
        );
        if (placement != null) {
            var element = placement.element();
            if (element.angle() != 0) {
                result.add("rotation", object("origin", coordinates(center), "axis", element.axis(), "angle", element.angle()));
            }
            return result;
        }
        var transform = cube.transform;
        var angles = transform.getEulerAnglesZYX(new Vector3d());
        if (Math.abs(Math.cos(angles.y)) < 1e-8) {
            angles.set(0, Math.copySign(Math.PI / 2, angles.y), Math.atan2(-transform.m10(), transform.m11()));
        }
        angles.mul(180 / Math.PI);
        if (Math.max(Math.abs(angles.x), Math.max(Math.abs(angles.y), Math.abs(angles.z))) >= 1e-9) {
            result.add("rotation", object("origin", coordinates(center), "x", angles.x, "y", angles.y, "z", angles.z));
        }
        return result;
    }

    private static List<Double> display(Quaterniond fixed) {
        if (fixed.x == 0 && fixed.y == 0 && fixed.z == 0) return List.of();
        var matrix = new Matrix4d().rotation(fixed);
        var angles = matrix.getEulerAnglesXYZ(new Vector3d());
        if (Math.hypot(matrix.m00(), matrix.m10()) < 1e-10) {
            angles.set(Math.atan2(matrix.m12(), matrix.m11()), Math.copySign(Math.PI / 2, matrix.m20()), 0);
        }
        return coordinates(angles.mul(180 / Math.PI));
    }

    private static List<Double> coordinates(Vector3d point) {
        return List.of(point.x, point.y, point.z);
    }
}
