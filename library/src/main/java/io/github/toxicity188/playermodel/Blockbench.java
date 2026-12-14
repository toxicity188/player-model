package io.github.toxicity188.playermodel;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.joml.Matrix4d;
import org.joml.Vector3d;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static io.github.toxicity188.playermodel.Pack.*;

final class Blockbench {
    private static final Set<String> FACES = Set.of("north", "south", "east", "west", "up", "down");
    private static final String PNG = "data:image/png;base64,";
    private final Map<String, JsonObject> elements = new HashMap<>();
    private final Map<String, JsonObject> groups = new HashMap<>();
    private final Set<String> identifiers = new HashSet<>();
    private final Set<String> visited = new HashSet<>();
    private final List<Texture> textures = new ArrayList<>();
    private final JsonObject bindings = new JsonObject();
    private final Map<PlayerLimb, Map<List<Double>, JsonArray>> parts = new EnumMap<>(PlayerLimb.class);
    private final boolean modern;
    private final Pack pack;

    private record Texture(double width, double height) {}

    private record Cube(JsonObject element, List<Double> fixed) {}

    static void directory(Equipment.Compiler compiler, Path directory) {
        try {
            var root = directory.toRealPath();
            var assets = root.resolve("assets");
            if (!Files.isDirectory(assets) || Files.isSymbolicLink(assets)) throw new IOException("Invalid assets root");
            try (var paths = Files.walk(assets, 64)) {
                for (var file : paths.sorted().toList()) {
                    var path = assets.relativize(file);
                    if (Files.isSymbolicLink(file)) throw new IOException("Symbolic link " + path);
                    if (path.getNameCount() < 3 || !path.getName(1).toString().equals("equipment")
                        || !file.toString().endsWith(".bbmodel")) continue;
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

    static void compile(Equipment.Compiler compiler, ResourceKey key, byte[] bytes, Path root, Path file) {
        try {
            new Blockbench(compiler, key, Inputs.json(bytes), root, file);
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("Parsing " + key + (file == null ? "" : " at " + file) + ": " + e.getMessage(), e);
        }
    }

    private Blockbench(Equipment.Compiler compiler, ResourceKey key, JsonObject data, Path root, Path file) throws IOException {
        pack = compiler.pack;
        var version = data.getAsJsonObject("meta").get("format_version").getAsString();
        if (!version.matches("[45]\\.\\d+(\\.\\d+)?")) throw new IllegalArgumentException("Unsupported Blockbench " + version);
        modern = version.startsWith("5.");
        var resolution = data.getAsJsonObject("resolution");
        var images = data.getAsJsonArray("textures");
        if (images.size() > 128) throw new IllegalArgumentException("Too many textures");
        for (var entry : images) {
            var texture = entry.getAsJsonObject();
            if (texture.has("uuid")) register(texture);
            var source = string(texture, "source", "");
            byte[] bytes;
            if (source.startsWith(PNG)) {
                bytes = Base64.getDecoder().decode(source.substring(PNG.length()));
            } else {
                var path = string(texture, "relative_path", "");
                if (path.isEmpty()) path = string(texture, "path", source);
                path = path.replace('\\', '/');
                if (root == null || path.isBlank() || path.contains(":") || path.startsWith("/")
                    || List.of(path.split("/")).contains("..") || !path.endsWith(".png")) {
                    throw new IllegalArgumentException("Invalid relative texture " + path);
                }
                bytes = read(root, file.resolveSibling(path));
            }
            Inputs.image(bytes);
            var id = pack.texture(bytes);
            if (textures.isEmpty()) bindings.addProperty("particle", id);
            bindings.addProperty(Integer.toString(textures.size()), id);
            double width = number(texture.has("uv_width") ? texture.get("uv_width") : resolution.get("width"));
            double height = number(texture.has("uv_height") ? texture.get("uv_height") : resolution.get("height"));
            if (width < 1 || height < 1) throw new IllegalArgumentException("Invalid UV resolution");
            textures.add(new Texture(width, height));
        }
        for (var entry : data.getAsJsonArray("elements")) {
            var cube = entry.getAsJsonObject();
            var id = register(cube);
            if (!string(cube, "type", "cube").equals("cube")) throw new IllegalArgumentException("Unsupported element " + id);
            elements.put(id, cube);
        }
        if (modern) {
            for (var entry : data.getAsJsonArray("groups")) {
                var group = entry.getAsJsonObject();
                groups.put(register(group), group);
            }
        }
        int count = 0;
        for (var entry : data.getAsJsonArray("outliner")) {
            var node = entry.getAsJsonObject();
            var group = group(node);
            if (!visible(group)) {
                skip(node);
                continue;
            }
            var slot = switch (group.get("name").getAsString()) {
                case "helmet" -> EquipmentSlot.HEAD;
                case "chestplate" -> EquipmentSlot.CHEST;
                case "leggings" -> EquipmentSlot.LEGS;
                case "boots" -> EquipmentSlot.FEET;
                default -> throw new IllegalArgumentException("Unknown slot group " + group.get("name"));
            };
            parts.clear();
            var transform = rotate(new Matrix4d(), group);
            for (var child : node.getAsJsonArray("children")) {
                var branch = child.getAsJsonObject();
                var limbGroup = group(branch);
                if (!visible(limbGroup)) {
                    skip(branch);
                    continue;
                }
                var name = limbGroup.get("name").getAsString();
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
            count++;
        }
        if (count == 0) throw new IllegalArgumentException("No equipment slots");
        for (var id : elements.keySet()) {
            if (!visited.contains(id)) throw new IllegalArgumentException("Unreferenced cube " + id);
        }
        for (var id : groups.keySet()) {
            if (!visited.contains(id)) throw new IllegalArgumentException("Unreferenced group " + id);
        }
    }

    private String register(JsonObject object) {
        var id = object.get("uuid").getAsString();
        if (!UUID.fromString(id).toString().equalsIgnoreCase(id)) throw new IllegalArgumentException("Invalid UUID " + id);
        if (!identifiers.add(id.toLowerCase(Locale.ROOT))) throw new IllegalArgumentException("Duplicate UUID " + id);
        return id;
    }

    private JsonObject group(JsonObject node) {
        var id = modern ? node.get("uuid").getAsString() : register(node);
        var result = modern ? groups.get(id) : node;
        if (result == null || !visited.add(id)) throw new IllegalArgumentException("Missing or repeated group " + id);
        return result;
    }

    private JsonObject cube(String id) {
        var cube = elements.get(id);
        if (cube == null || !visited.add(id)) throw new IllegalArgumentException("Missing or repeated cube " + id);
        return cube;
    }

    private void skip(JsonObject node) {
        for (var child : node.getAsJsonArray("children")) {
            if (child.isJsonPrimitive()) cube(child.getAsString());
            else {
                group(child.getAsJsonObject());
                skip(child.getAsJsonObject());
            }
        }
    }

    private static boolean visible(JsonObject object) {
        return (!object.has("export") || object.get("export").getAsBoolean())
            && (!object.has("visibility") || object.get("visibility").getAsBoolean());
    }

    private void walk(JsonObject node, PlayerLimb limb, Matrix4d parent, boolean dyed) {
        for (var child : node.getAsJsonArray("children")) {
            if (child.isJsonObject()) {
                var nested = child.getAsJsonObject();
                var group = group(nested);
                if (!visible(group)) skip(nested);
                else walk(nested, limb, rotate(parent, group), dyed || "dyed".equals(string(group, "name", "")));
            } else {
                var id = child.getAsString();
                var cube = cube(id);
                if (!visible(cube)) continue;
                try {
                    var element = element(cube, limb, rotate(parent, cube), dyed);
                    parts.computeIfAbsent(limb, ignored -> new LinkedHashMap<>())
                        .computeIfAbsent(element.fixed, ignored -> new JsonArray()).add(element.element);
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException(limb + " cube " + id + ": " + e.getMessage(), e);
                }
            }
        }
    }

    private static String string(JsonObject object, String name, String fallback) {
        return object.has(name) && !object.get(name).isJsonNull() ? object.get(name).getAsString() : fallback;
    }

    private static double number(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("Expected number");
        double number = value.getAsDouble();
        if (!Double.isFinite(number) || Math.abs(number) > 65536) throw new IllegalArgumentException("Invalid number " + value);
        return number;
    }

    private static Vector3d vector(JsonObject object, String key) {
        var array = object.getAsJsonArray(key);
        if (array.size() != 3) throw new IllegalArgumentException("Invalid " + key);
        return new Vector3d(number(array.get(0)), number(array.get(1)), number(array.get(2)));
    }

    private static Matrix4d rotate(Matrix4d parent, JsonObject object) {
        if (!object.has("rotation")) return parent;
        var angles = vector(object, "rotation").mul(Math.PI / 180);
        var pivot = object.has("origin") ? vector(object, "origin") : new Vector3d();
        return new Matrix4d(parent).translate(pivot).rotateZYX(angles.z, angles.y, angles.x)
            .translate(-pivot.x, -pivot.y, -pivot.z);
    }

    private Cube element(JsonObject cube, PlayerLimb limb, Matrix4d transform, boolean dyed) {
        var from = vector(cube, "from");
        var to = vector(cube, "to");
        double inflate = cube.has("inflate") ? number(cube.get("inflate")) : 0;
        var half = new Vector3d(to).sub(from).mul(0.5).add(inflate, inflate, inflate);
        if (half.x < 0 || half.y < 0 || half.z < 0) throw new IllegalArgumentException("Inverted cube");
        var center = transform.transformPosition(from.lerp(to, 0.5)).add(8 - limb.x(), 8 - limb.y(), 8);
        var faces = new JsonObject();
        for (var entry : cube.getAsJsonObject("faces").entrySet()) {
            var face = entry.getValue().getAsJsonObject();
            if (!FACES.contains(entry.getKey())) throw new IllegalArgumentException("Invalid face " + entry.getKey());
            if (face.has("texture") && face.get("texture").isJsonNull()) continue;
            double index = number(face.get("texture"));
            if (index != (int) index || index < 0 || index >= textures.size()) throw new IllegalArgumentException("Invalid texture " + index);
            var texture = textures.get((int) index);
            var input = face.getAsJsonArray("uv");
            if (input.size() != 4) throw new IllegalArgumentException("Invalid UV");
            var uv = new JsonArray();
            for (int i = 0; i < 4; i++) uv.add(number(input.get(i)) * 16 / (i % 2 == 0 ? texture.width : texture.height));
            var result = object("uv", uv, "texture", "#" + (int) index);
            if (dyed) result.addProperty("tintindex", 0);
            double rotation = face.has("rotation") ? number(face.get("rotation")) : 0;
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
            || Math.max(max.x, Math.max(max.y, max.z)) > 32) throw new IllegalArgumentException("Cube outside item bounds");
        return object("from", coordinates(min), "to", coordinates(max), "faces", faces);
    }

    private static List<Double> coordinates(Vector3d point) {
        return List.of(point.x, point.y, point.z);
    }
}
