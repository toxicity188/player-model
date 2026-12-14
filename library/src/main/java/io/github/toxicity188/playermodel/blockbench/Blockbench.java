package io.github.toxicity188.playermodel.blockbench;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.toxicity188.playermodel.blockbench.data.BlockbenchData;
import io.github.toxicity188.playermodel.blockbench.data.BlockbenchData.Group;
import io.github.toxicity188.playermodel.blockbench.data.BlockbenchData.Properties;
import io.github.toxicity188.playermodel.equipment.Equipment;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.internal.Inputs;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.Pack;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Vector3d;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static io.github.toxicity188.playermodel.pack.Pack.*;

/**
 * Emits limb-local equipment from resolved Blockbench nodes.
 *
 * @hidden
 */
@ApiStatus.Internal
public final class Blockbench {
    private static final Set<String> FACES = Set.of("north", "south", "east", "west", "up", "down");
    private static final String PNG = "data:image/png;base64,";
    private final List<Texture> textures = new ArrayList<>();
    private final JsonObject bindings = new JsonObject();
    private final Map<PlayerLimb, Map<List<Double>, JsonArray>> parts = new EnumMap<>(PlayerLimb.class);
    private final Pack pack;

    private record Texture(
        double width,
        double height
    ) {}

    private record Cube(
        JsonObject element,
        List<Double> fixed
    ) {}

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
            new Blockbench(compiler, key, BlockbenchData.parse(bytes), root, file);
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
        pack = compiler.pack;
        var resolution = data.resolution();
        for (var texture : data.textures()) {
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
            Inputs.image(bytes);
            var id = pack.texture(bytes);
            if (textures.isEmpty()) bindings.addProperty("particle", id);
            bindings.addProperty(Integer.toString(textures.size()), id);
            double width = texture.uvWidth() != null ? texture.uvWidth() : resolution.width();
            double height = texture.uvHeight() != null ? texture.uvHeight() : resolution.height();
            if (width < 1 || height < 1) throw new IllegalArgumentException("Invalid UV resolution");
            textures.add(new Texture(width, height));
        }
        if (data.outliner().isEmpty()) throw new IllegalArgumentException("No equipment slots");
        for (var node : data.outliner()) {
            if (!(node instanceof Group(var properties, var children))) {
                throw new IllegalArgumentException("Expected slot group");
            }
            var slot = switch (Objects.requireNonNull(properties.name(), "Missing slot name")) {
                case "helmet" -> EquipmentSlot.HEAD;
                case "chestplate" -> EquipmentSlot.CHEST;
                case "leggings" -> EquipmentSlot.LEGS;
                case "boots" -> EquipmentSlot.FEET;
                default -> throw new IllegalArgumentException("Unknown slot group " + properties.name());
            };
            parts.clear();
            var transform = rotate(new Matrix4d(), properties);
            for (var child : children) {
                if (!(child instanceof Group branch)) throw new IllegalArgumentException("Expected limb group");
                var limbGroup = branch.properties();
                var name = Objects.requireNonNull(limbGroup.name(), "Missing limb name");
                var limb = PlayerLimb.valueOf(name.toUpperCase(Locale.ROOT));
                if (!limb.name().toLowerCase(Locale.ROOT).equals(name)) throw new IllegalArgumentException("Invalid limb " + name);
                walk(branch, limb, rotate(transform, limbGroup), false);
            }
            if (parts.isEmpty()) throw new IllegalArgumentException("No visible cubes in " + slot);
            var definition = compiler.define(key, slot, Set.of());
            parts.forEach((limb, batches) -> {
                var tints = new JsonArray();
                tints.add(tint(0));
                var models = new JsonArray();
                batches.forEach((fixed, cubes) -> models.add(pack.model(cubes, bindings, tints, fixed)));
                definition.add(limb, models.size() == 1 ? models.get(0).getAsJsonObject() : composite(models));
            });
        }
    }

    private void walk(Group node, PlayerLimb limb, Matrix4d parent, boolean dyed) {
        for (var child : node.children()) {
            var properties = child.properties();
            if (child instanceof Group nested) {
                walk(nested, limb, rotate(parent, properties), dyed || "dyed".equals(properties.name()));
            } else if (child instanceof BlockbenchData.Cube cube) {
                try {
                    var element = element(cube.geometry(), limb, rotate(parent, properties), dyed);
                    parts.computeIfAbsent(limb, ignored -> new LinkedHashMap<>())
                        .computeIfAbsent(element.fixed, ignored -> new JsonArray()).add(element.element);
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

    private Cube element(BlockbenchData.Geometry cube, PlayerLimb limb, Matrix4d transform, boolean dyed) {
        var from = vector(cube.from(), "from");
        var to = vector(cube.to(), "to");
        double inflate = cube.inflate() != null ? cube.inflate() : 0;
        var half = new Vector3d(to).sub(from).mul(0.5).add(inflate, inflate, inflate);
        if (half.x < 0 || half.y < 0 || half.z < 0) throw new IllegalArgumentException("Inverted cube");
        var center = transform.transformPosition(from.lerp(to, 0.5)).add(8 - limb.x(), 8 - limb.y(), 8);
        var faces = new JsonObject();
        for (var entry : cube.faces().entrySet()) {
            var face = entry.getValue();
            if (!FACES.contains(entry.getKey())) throw new IllegalArgumentException("Invalid face " + entry.getKey());
            if (face.texture() == null) continue;
            double index = face.texture();
            if (index != (int) index || index < 0 || index >= textures.size()) throw new IllegalArgumentException("Invalid texture " + index);
            var texture = textures.get((int) index);
            var input = face.uv();
            if (input.size() != 4) throw new IllegalArgumentException("Invalid UV");
            var uv = new JsonArray();
            for (int i = 0; i < 4; i++) uv.add(input.get(i) * 16 / (i % 2 == 0 ? texture.width : texture.height));
            var result = object("uv", uv, "texture", "#" + (int) index);
            if (dyed) result.addProperty("tintindex", 0);
            double rotation = face.rotation() != null ? face.rotation() : 0;
            if (rotation % 90 != 0 || rotation < 0 || rotation >= 360) throw new IllegalArgumentException("Invalid UV rotation");
            if (rotation != 0) result.addProperty("rotation", (int) rotation);
            faces.add(entry.getKey(), result);
        }
        if (faces.isEmpty()) throw new IllegalArgumentException("Cube has no textured faces");
        var angles = transform.getEulerAnglesZYX(new Vector3d());
        if (Math.abs(Math.cos(angles.y)) < 1e-8) {
            angles.set(0, Math.copySign(Math.PI / 2, angles.y), Math.atan2(-transform.m10(), transform.m11()));
        }
        angles.mul(180 / Math.PI);
        int axis = -1;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(angles.get(i)) < 1e-9) continue;
            if (axis >= 0) {
                axis = 3;
                break;
            }
            axis = i;
        }
        if (axis < 0) return new Cube(box(center, half, faces), List.of());
        var rotation = object("origin", coordinates(center));
        if (pack.baseline) {
            double angle = axis == 3 ? 180 : angles.get(axis);
            double allowed = Math.rint(angle / 22.5) * 22.5;
            if (Math.abs(angle - allowed) > 1e-8 || Math.abs(allowed) > 45) {
                // Factor the full rotation into display.fixed, which rotates about the item center.
                var local = center.sub(8, 8, 8);
                new Matrix4d(transform).invert().transformDirection(local).add(8, 8, 8);
                var fixed = transform.getEulerAnglesXYZ(new Vector3d());
                if (Math.abs(Math.cos(fixed.y)) < 1e-8) {
                    fixed.set(Math.atan2(transform.m12(), transform.m11()), Math.copySign(Math.PI / 2, fixed.y), 0);
                }
                return new Cube(box(local, half, faces), coordinates(fixed.mul(180 / Math.PI)));
            }
            rotation.addProperty("axis", "xyz".substring(axis, axis + 1));
            rotation.addProperty("angle", allowed);
        } else {
            rotation.addProperty("x", angles.x);
            rotation.addProperty("y", angles.y);
            rotation.addProperty("z", angles.z);
        }
        var result = box(center, half, faces);
        result.add("rotation", rotation);
        return new Cube(result, List.of());
    }

    private static JsonObject box(Vector3d center, Vector3d half, JsonObject faces) {
        var min = new Vector3d(center).sub(half);
        var max = new Vector3d(center).add(half);
        if (!center.isFinite() || Math.min(min.x, Math.min(min.y, min.z)) < -16
            || Math.max(max.x, Math.max(max.y, max.z)) > 32) {
            throw new IllegalArgumentException("Cube outside item bounds");
        }
        return object("from", coordinates(min), "to", coordinates(max), "faces", faces);
    }

    private static List<Double> coordinates(Vector3d point) {
        return List.of(point.x, point.y, point.z);
    }
}
