package io.github.toxicity188.playermodel;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

/** The model elements use Minecraft's limb-local coordinates and material indices. */
final class Pack {
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();
    private final Map<String, PackResource> entries = new TreeMap<>();
    private final String namespace;
    private final UnaryOperator<String> naming;
    final boolean baseline;

    Pack(String namespace, String version, UnaryOperator<String> naming) {
        this.namespace = namespace;
        this.naming = naming;
        baseline = version.equals("1.21.4");
    }

    static JsonObject object(Object... pairs) {
        var result = new JsonObject();
        for (int i = 0; i < pairs.length; i += 2) {
            var value = pairs[i + 1];
            result.add((String) pairs[i], value instanceof JsonElement json ? json : JSON.toJsonTree(value));
        }
        return result;
    }

    static JsonObject composite(JsonArray models) {
        return object("type", "minecraft:composite", "models", models);
    }

    static JsonObject empty() {
        return object("type", "minecraft:empty");
    }

    static JsonObject tint(int index) {
        return object("type", "minecraft:custom_model_data", "index", index, "default", 0xFFFFFF);
    }

    static JsonObject select(int index, JsonArray cases) {
        return object("type", "minecraft:select", "property", "minecraft:custom_model_data",
            "index", index, "cases", cases, "fallback", empty());
    }

    static String digest(String algorithm, byte[] bytes) {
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

    String texture(byte[] png) {
        var path = "item/" + naming.apply("player/" + digest("SHA-256", png));
        return write("textures", path, ".png", png).toString();
    }

    ResourceKey item(String name, JsonObject model) {
        return write("items", naming.apply("player/" + name), ".json", encode(object("model", model)));
    }

    JsonObject model(JsonArray elements, String texture, int tint) {
        var tints = new JsonArray();
        if (tint >= 0) tints.add(tint(tint));
        return model(elements, object("0", texture, "particle", texture), tints);
    }

    JsonObject model(JsonArray elements, JsonObject textures, JsonArray tints) {
        return model(elements, textures, tints, List.of());
    }

    JsonObject model(JsonArray elements, JsonObject textures, JsonArray tints, List<Double> fixed) {
        var model = object("textures", textures, "elements", elements);
        if (!fixed.isEmpty()) model.add("display", object("fixed", object("rotation", fixed)));
        var bytes = encode(model);
        var path = "item/" + naming.apply("player/" + digest("SHA-256", bytes));
        var id = write("models", path, ".json", bytes);
        var reference = object("type", "minecraft:model", "model", id.toString());
        if (!tints.isEmpty()) reference.add("tints", tints);
        return reference;
    }

    private static byte[] encode(JsonObject json) {
        return JSON.toJson(json).getBytes(StandardCharsets.UTF_8);
    }

    List<PackResource> resources() {
        return List.copyOf(entries.values());
    }
}
