/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.internal.AssetReader;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.PackBuilder;
import io.github.toxicity188.playermodel.pack.PackBuilder.PackNaming;
import io.github.toxicity188.playermodel.pack.PackResource;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinLayer;
import io.github.toxicity188.playermodel.skin.SkinType;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.*;

public class PlayerModelTest {
    private static final PlayerModel MODEL = PlayerModel.builder().build();

    @Test
    void limitsJsonNestingAcrossObjectsAndArrays() {
        var prefix = "{\"a\":" + "[".repeat(126);
        var suffix = "]".repeat(126) + "}";
        assertDoesNotThrow(() -> AssetReader.json((prefix + "{},{}" + suffix).getBytes(StandardCharsets.UTF_8)));
        var deep = (prefix + "{\"b\":[]}" + suffix).getBytes(StandardCharsets.UTF_8);
        assertThrows(JsonSyntaxException.class, () -> AssetReader.json(deep));
    }

    @Test
    void skinPixelOrderMatchesOriginalPresets() {
        var image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 4096; i++) image.setRGB(i % 64, i / 64, (i % 3 * 127 << 24) | i);
        var data = new StringBuilder();
        for (var model : List.of(MODEL, PlayerModel.builder().binaryOverlays(true).build())) {
            for (var type : SkinType.values()) {
                // Recreate only the 1.0.0 key and overlay slice for the original UV digest.
                model.skin(image, type).parts().forEach((limb, part) -> data.append(limb)
                    .append("playermodel:player/skin/")
                    .append(type == SkinType.SLIM && limb.name().endsWith("ARM") ? "slim_" : "")
                    .append(limb.name().toLowerCase(Locale.ROOT))
                    .append(part.colors()).append(part.floats()).append(part.flags().subList(2, part.flags().size())));
            }
        }
        assertEquals(
            "ce45c33215b381ce427c726bc2fbfd11530d8389de11c06fe9214c286e09e2d6",
            PackBuilder.digest("SHA-256", data.toString().getBytes(StandardCharsets.UTF_8))
        );
    }

    @Test
    void capeUsesBetterModelRgbFacesAndTopEdgePivot() {
        var image = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 2048; i++) image.setRGB(i % 64, i / 64, (i % 3 * 127 << 24) | i);
        var cape = MODEL.cape(image);
        assertEquals(cape, PlayerModel.builder().binaryOverlays(true).build().cape(image));
        var square = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        square.setData(image.getRaster());
        assertEquals(cape, MODEL.cape(square));
        image.setRGB(12, 1, 0);
        assertNotEquals(cape, MODEL.cape(image));
        assertTrue(cape.floats().isEmpty() && cape.flags().isEmpty() && cape.strings().isEmpty());
        assertEquals(372, cape.colors().size());
        int index = 0;
        for (var face : new int[][] {{12, 1, 10, 16}, {1, 1, 10, 16}, {11, 1, 1, 16},
            {0, 1, 1, 16}, {1, 0, 10, 1}, {11, 0, 10, 1}}) {
            for (int x = 0; x < face[2]; x++) {
                for (int y = 0; y < face[3]; y++) {
                    assertEquals(face[0] + x + 64 * (face[1] + y), cape.colors().get(index++));
                }
            }
        }
        var elements = MODEL.resources().stream().filter(file -> file.path().contains("/models/"))
            .map(file -> AssetReader.json(file.bytes()).getAsJsonArray("elements"))
            .filter(array -> array != null && array.size() == 372).findFirst().orElseThrow();
        var faces = List.of("north", "south", "east", "west", "up", "down");
        int pixel = 0;
        for (int face = 0; face < faces.size(); face++) {
            int count = face < 2 ? 160 : face < 4 ? 16 : 10;
            for (int i = 0; i < count; i++) {
                var sides = elements.get(pixel).getAsJsonObject().getAsJsonObject("faces");
                assertEquals(pixel, sides.getAsJsonObject(faces.get(face)).get("tintindex").getAsInt());
                pixel++;
            }
        }
        assertEquals("[11.75,7.0625,8.0]", elements.get(0).getAsJsonObject().get("from").toString());
        assertEquals("[4.25,-7.0,8.9375]", elements.get(371).getAsJsonObject().get("to").toString());
        assertThrows(IllegalArgumentException.class, () -> MODEL.cape(new BufferedImage(64, 16, 2)));
    }

    @Test
    void compositePreservesOrderAndOnlyWrapsMultipleModels() {
        var pack = new PackBuilder("test", List.of(), PackNaming.defaults(false), AssetReader.DEFAULT_GSON, true);
        var models = new JsonArray();
        assertEquals(pack.empty(), pack.composite(models));
        var first = pack.reference("test:one", 4);
        models.add(first);
        assertSame(first, pack.composite(models));
        var second = pack.reference("test:two", 9);
        models.add(second);
        var composite = pack.composite(models);
        assertEquals("composite", composite.get("type").getAsString());
        assertEquals(List.of(first, second), composite.getAsJsonArray("models").asList());
    }

    @Test
    void skinModelsAreWrittenOncePerPack() {
        for (boolean binary : List.of(false, true)) {
            var paths = new HashSet<String>();
            var model = PlayerModel.builder().binaryOverlays(binary).naming(path -> {
                assertTrue(paths.add(path), path);
                return path;
            }).build();
            assertEquals(model.resources().size(), paths.size());
            closed(model);
            var models = model.resources().stream()
                .filter(file -> file.path().contains("/models/"))
                .map(file -> AssetReader.json(file.bytes()))
                .toList();
            assertEquals(789, models.stream().filter(json -> json.has("elements")).count());
            assertEquals(binary ? 0 : 780, models.stream().filter(json -> json.has("parent")).count());
            assertTrue(models.stream().allMatch(json -> json.has("textures")));
            var image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            var levels = List.of(0, 1, 63, 64, 191, 192, 255);
            for (int i = 0; i < levels.size(); i++) image.setRGB(40, 8 + i, levels.get(i) << 24);
            var head = requireNonNull(model.skin(image, SkinType.CLASSIC).part(PlayerLimb.HEAD));
            if (binary) {
                assertEquals(List.of(false, true, true, true, true, true, true), head.flags().subList(2, 2 + levels.size()));
            } else {
                assertEquals(List.of(0f, 0f, 0f, 1f, 1f, 2f, 2f), head.floats().subList(0, levels.size()));
            }
        }
    }

    @Test
    void betterModelOrderUsesIndependentNamesAndReusesDigests() {
        var naming = PackNaming.defaults(true);
        var alphabet = "abcdefghijkmnlopqrstuvwxyz0123456789";
        var names = new HashSet<String>();
        for (int index = 0; index <= 1296; index++) {
            var key = "player/" + index;
            var name = naming.models().apply(key);
            assertTrue(names.add(name));
            assertEquals(name, naming.models().apply(key));
            if (index < 36) assertEquals(alphabet.substring(index, index + 1), name);
        }
        assertEquals("ab", naming.models().apply("player/36"));
        assertEquals("99", naming.models().apply("player/1295"));
        assertEquals("aab", naming.models().apply("player/1296"));
        assertEquals("a", naming.textures().apply("texture"));
        assertEquals("a", naming.items().apply("item"));
    }

    @Test
    void sharedPackAllocatorsSkipExistingNames() {
        var shared = PackNaming.defaults(true);
        shared.textures().apply("existing");
        shared.models().apply("existing");
        shared.models().apply("another");
        shared.items().apply("existing");
        var builder = PlayerModel.builder().namespace("bettermodel")
            .obfuscate(true)
            .naming(shared.textures(), shared.models(), shared.items());
        var model = builder.build();
        var paths = model.resources().stream().map(PackResource::path).collect(Collectors.toSet());
        assertFalse(paths.contains("assets/bettermodel/textures/item/a.png"));
        assertFalse(paths.contains("assets/bettermodel/models/item/a.json"));
        assertFalse(paths.contains("assets/bettermodel/models/item/b.json"));
        assertFalse(paths.contains("assets/bettermodel/items/a.json"));
        assertTrue(paths.contains("assets/bettermodel/textures/item/b.png"));
        assertTrue(paths.contains("assets/bettermodel/models/item/c.json"));
        var image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        var head = requireNonNull(model.skin(image, SkinType.CLASSIC).part(PlayerLimb.HEAD));
        assertEquals(ResourceKey.parse("bettermodel:b"), head.itemModel());
        assertTrue(paths.contains("assets/bettermodel/items/b.json"));
        closed(model);
        assertThrows(IllegalArgumentException.class, () -> builder.naming(path -> "same").build());
        assertThrows(IllegalArgumentException.class, () -> builder.naming(path -> null, path -> path, path -> path).build());
    }

    @Test
    void presetAndOverlayIndices() {
        var image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(8, 8, 0xFF123456);
        image.setRGB(8, 9, 0xFF987654);
        image.setRGB(24, 8, 0xFF111111);
        image.setRGB(40, 8, 0x80ABCDEF);
        image.setRGB(40, 9, 0xFF000000);
        image.setRGB(43, 52, 0xFFAAAAAA);
        var classic = MODEL.skin(image, SkinType.CLASSIC);
        assertEquals(12, classic.parts().size());
        var head = classic.part(PlayerLimb.HEAD);
        assertNotNull(head);
        assertEquals(768, head.colors().size());
        assertEquals(0x123456, head.colors().getFirst());
        assertEquals(0x987654, head.colors().get(1));
        assertEquals(0x111111, head.colors().get(64));
        assertEquals(0xABCDEF, head.colors().get(384));
        assertEquals(List.of(1f, 2f, 0f), head.floats().subList(0, 3));
        assertEquals(List.of(true, false), head.flags());
        var slim = MODEL.skin(image, SkinType.SLIM, Set.of(SkinLayer.LEFT_SLEEVE));
        var slimHead = slim.part(PlayerLimb.HEAD);
        var slimArm = slim.part(PlayerLimb.LEFT_ARM);
        assertNotNull(slimHead);
        assertNotNull(slimArm);
        assertEquals(0f, slimHead.floats().getFirst());
        assertEquals(0xAAAAAA, slimArm.colors().get(18));
        assertEquals(192, slimArm.colors().size());
        assertEquals(224, requireNonNull(classic.part(PlayerLimb.LEFT_ARM)).colors().size());
        assertEquals(22.5, PlayerLimb.HEAD.y());
        assertEquals(-5, PlayerLimb.LEFT_FOREARM.x());
        assertEquals(5.625, PlayerLimb.RIGHT_FORELEG.y());
        var binary = PlayerModel.builder().namespace("binary").binaryOverlays(true).build().skin(image, SkinType.CLASSIC);
        var binaryHead = binary.part(PlayerLimb.HEAD);
        assertNotNull(binaryHead);
        assertEquals("binary", binaryHead.itemModel().namespace());
        assertEquals(List.of(true, true, false), binaryHead.flags().subList(2, 5));
        assertTrue(binaryHead.floats().isEmpty());
        assertThrows(UnsupportedOperationException.class, classic.parts()::clear);
    }

    @Test
    void legacyAndOwnership() {
        var legacy = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        legacy.setRGB(47, 20, 0xFF112233);
        var arm = MODEL.skin(legacy, SkinType.CLASSIC).part(PlayerLimb.LEFT_ARM);
        assertNotNull(arm);
        legacy.setRGB(47, 20, 0);
        assertEquals(0x112233, arm.colors().getFirst());
        assertThrows(IllegalArgumentException.class, () -> MODEL.skin(new BufferedImage(32, 32, 2), SkinType.CLASSIC));
        var input = new ArrayList<>(List.of(123));
        var data = new ModelData(arm.itemModel(), List.of(), input, List.of(), List.of());
        input.clear();
        assertEquals(List.of(123), data.colors());
        assertThrows(UnsupportedOperationException.class, data.colors()::clear);
        var resource = MODEL.resources().getFirst();
        var bytes = resource.bytes();
        bytes[0]++;
        assertNotEquals(bytes[0], resource.bytes()[0]);
        assertThrows(UnsupportedOperationException.class, MODEL.resources()::clear);
    }

    @Test
    void packStreamsCannotExposeOwnedBytes() throws IOException {
        var resource = MODEL.resources().getFirst();
        var original = resource.bytes();
        assertEquals(original.length, resource.size());
        var sink = new OutputStream() {
            @Override
            public void write(int value) {
                fail("Expected a bulk write");
            }

            @Override
            public void write(byte @NotNull [] bytes, int offset, int length) {
                assertArrayEquals(original, bytes);
                bytes[offset]++;
            }

            @Override
            public void close() {
                fail("Caller owns the stream");
            }
        };
        resource.writeTo(sink);
        try (var stream = resource.openStream()) {
            assertEquals(original.length, stream.transferTo(sink));
        }
        assertArrayEquals(original, resource.bytes());
        try (var stream = resource.openStream()) {
            assertArrayEquals(original, stream.readAllBytes());
        }
    }

    @Test
    void validation() {
        for (var key : List.of("Upper:x", "x:/foo", "x:a/../b", "x:a//b", "x:.", "bad:", "x:a:b", "x:a\\b")) {
            assertThrows(IllegalArgumentException.class, () -> ResourceKey.parse(key));
        }
        var key = ResourceKey.parse("iron");
        assertEquals("minecraft:iron", key.toString());
        assertThrows(IllegalArgumentException.class, () -> new ModelData(key, List.of(), List.of(-1), List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new ModelData(key, List.of(), List.of(), List.of(Float.NaN), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new EquipmentData(EquipmentSlot.HEAD, key, 0x1000000, null, null));
        assertThrows(IllegalArgumentException.class, () -> MODEL.equipment(new EquipmentData(EquipmentSlot.HEAD, key, null, null, null)));
        assertThrows(IllegalArgumentException.class, () -> PlayerModel.builder().naming(name -> "same").build());
    }

    public static String fingerprint(PlayerModel model) throws NoSuchAlgorithmException {
        return fingerprint(model.resources());
    }

    private static String fingerprint(Iterable<PackResource> resources) throws NoSuchAlgorithmException {
        var digest = MessageDigest.getInstance("SHA-256");
        for (var resource : resources) {
            digest.update(resource.path().getBytes(StandardCharsets.UTF_8));
            digest.update(resource.bytes());
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    // Reconstruct the original content-addressed pack, including every item reference, for old golden hashes.
    public static String flatFingerprint(PlayerModel model) throws NoSuchAlgorithmException {
        var files = new TreeMap<String, PackResource>();
        var names = new HashMap<ResourceKey, String>();
        // The legacy pack predates the independent cape. Exclude exactly its item and referenced geometry.
        var cape = model.cape(new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB)).itemModel();
        var pathToCape = "assets/" + cape.namespace() + "/items/" + cape.path() + ".json";
        var item = model.resources().stream().filter(file -> file.path().equals(pathToCape)).findFirst().orElseThrow();
        var references = new HashSet<ResourceKey>();
        visit(AssetReader.json(item.bytes()).get("model"), ref -> references.add(ResourceKey.parse(ref.get("model").getAsString())));
        assertEquals(1, references.size());
        resolved(model).forEach((key, json) -> {
            if (references.contains(key)) return;
            var data = json.toString().getBytes(StandardCharsets.UTF_8);
            var path = "item/player/" + PackBuilder.digest("SHA-256", data);
            var file = "assets/" + key.namespace() + "/models/" + path + ".json";
            names.put(key, key.namespace() + ":" + path);
            assertNull(files.put(file, new PackResource(file, data)), file);
        });
        for (var file : model.resources()) {
            if (file.path().contains("/models/") || file.path().equals(pathToCape)) continue;
            if (file.path().contains("/items/")) {
                var json = AssetReader.json(file.bytes());
                visit(json.get("model"), ref -> {
                    var key = ResourceKey.parse(ref.get("model").getAsString());
                    ref.addProperty("model", requireNonNull(names.get(key)));
                });
                file = new PackResource(file.path(), json.toString().getBytes(StandardCharsets.UTF_8));
            }
            files.put(file.path(), file);
        }
        return fingerprint(files.values());
    }

    static Map<ResourceKey, JsonObject> resolved(PlayerModel model) {
        var models = new HashMap<ResourceKey, JsonObject>();
        var uses = new HashMap<ResourceKey, Integer>();
        for (var file : model.resources()) {
            if (!file.path().contains("/models/")) continue;
            var path = file.path().split("/", 4);
            var key = ResourceKey.of(path[1], path[3].substring(0, path[3].length() - 5));
            assertNull(models.put(key, AssetReader.json(file.bytes())));
        }
        var result = new HashMap<ResourceKey, JsonObject>();
        models.forEach((key, json) -> {
            if (!json.has("textures")) return;
            if (json.has("parent")) {
                assertEquals(Set.of("parent", "textures"), json.keySet());
                var parent = ResourceKey.parse(json.get("parent").getAsString());
                var geometry = models.get(parent);
                assertNotNull(geometry, parent.toString());
                // One inheritance level excludes self references and all longer cycles.
                assertFalse(geometry.has("parent"), parent.toString());
                uses.merge(parent, 1, Integer::sum);
                var flat = PackBuilder.object("textures", json.get("textures"), "elements", geometry.get("elements"));
                if (geometry.has("display")) flat.add("display", geometry.get("display"));
                result.put(key, flat);
            } else {
                result.put(key, json);
            }
        });
        models.forEach((key, json) -> {
            if (json.has("textures")) return;
            assertTrue(json.has("elements") && !json.has("parent"), key.toString());
            assertTrue(uses.getOrDefault(key, 0) >= 2, key.toString());
        });
        return result;
    }

    public static void closed(PlayerModel model) {
        var paths = model.resources().stream().map(PackResource::path).collect(Collectors.toCollection(HashSet::new));
        assertEquals(paths.size(), model.resources().size());
        var resolved = resolved(model);
        for (var file : model.resources()) {
            if (!file.path().contains("/items/")) continue;
            visit(AssetReader.json(file.bytes()).get("model"), ref -> {
                var key = ResourceKey.parse(ref.get("model").getAsString());
                assertTrue(resolved.containsKey(key), key.toString());
            });
        }
        resolved.forEach((id, json) -> {
            var textures = json.getAsJsonObject("textures");
            for (var texture : textures.entrySet()) {
                var key = ResourceKey.parse(texture.getValue().getAsString());
                assertTrue(paths.contains("assets/" + key.namespace() + "/textures/" + key.path() + ".png"));
            }
            var used = new HashSet<String>();
            used.add("particle");
            for (var cube : json.getAsJsonArray("elements")) {
                for (var face : cube.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                    used.add(face.getValue().getAsJsonObject().get("texture").getAsString().substring(1));
                }
            }
            assertEquals(used, textures.keySet(), id.toString());
        });
    }

    private static void visit(JsonElement element, Consumer<JsonObject> reference) {
        if (element.isJsonArray()) element.getAsJsonArray().forEach(child -> visit(child, reference));
        if (!element.isJsonObject()) return;
        var object = element.getAsJsonObject();
        if (object.has("type") && ResourceKey.parse(object.get("type").getAsString()).equals(ResourceKey.parse("composite"))) {
            var models = object.getAsJsonArray("models");
            assertTrue(models.size() > 1);
            for (var child : models) {
                var type = ResourceKey.parse(child.getAsJsonObject().get("type").getAsString());
                assertNotEquals(ResourceKey.parse("composite"), type);
                assertNotEquals(ResourceKey.parse("empty"), type);
            }
        }
        if (object.has("type") && ResourceKey.parse(object.get("type").getAsString()).equals(ResourceKey.parse("model"))) {
            reference.accept(object);
        }
        object.entrySet().forEach(entry -> visit(entry.getValue(), reference));
    }
}
