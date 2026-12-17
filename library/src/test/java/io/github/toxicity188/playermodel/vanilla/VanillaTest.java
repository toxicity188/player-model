/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.vanilla;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.sun.net.httpserver.HttpServer;
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.PlayerModelTest;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.internal.AssetReader;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.PackBuilder;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.*;

class VanillaTest {
    @Test
    void grayscaleSamplesKeepAllEightShades() {
        var image = new BufferedImage(8, 1, BufferedImage.TYPE_BYTE_GRAY);
        for (int i = 0; i < 8; i++) image.getRaster().setSample(i, 0, 0, 224 - 32 * i);
        assertEquals(List.of(0xE0E0E0, 0xC0C0C0, 0xA0A0A0, 0x808080, 0x606060, 0x404040, 0x202020, 0),
            VanillaEquipmentCompiler.palette(AssetReader.decodePng(AssetReader.encodePng(image))));
    }

    @Test
    void layersDyeTrimAndSlotIsolation() throws NoSuchAlgorithmException {
        var files = new HashMap<String, byte[]>();
        var image = new BufferedImage(8, 1, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 8; x++) image.setRGB(x, 0, 0xFF000000 | x + 1);
        var png = AssetReader.encodePng(image);
        files.put("assets/test/equipment/nested/suit.json", """
            {"layers":{"humanoid":[{"texture":"test:base","dyeable":{"color_when_undyed":1122867}},
            {"texture":"test:overlay"}],"humanoid_leggings":[{"texture":"test:lower"}]}}
            """.getBytes(StandardCharsets.UTF_8));
        files.put("assets/test/textures/entity/equipment/humanoid/base.png", png);
        files.put("assets/test/textures/entity/equipment/humanoid/overlay.png", png);
        files.put("assets/test/textures/entity/equipment/humanoid_leggings/lower.png", png);
        files.put("assets/test/textures/palettes/trim/pink.png", png);
        image.setRGB(0, 0, 0x80E0E0E0);
        for (int x = 1; x < 8; x++) image.setRGB(x, 0, 0);
        files.put("assets/test/textures/trims/entity/humanoid/border.png", AssetReader.encodePng(image));
        var builder = PlayerModel.builder().omitMinecraftNamespace(false).vanillaAssets(VanillaAssets.of("26.4", files));
        files.put("assets/test/textures/trims/color_palettes/pink.png", png);
        var duplicate = VanillaAssets.of("1.21.11", files);
        assertTrue(assertThrows(IllegalArgumentException.class, duplicate::extract).getMessage().contains("test:pink"));
        files.remove("assets/test/textures/palettes/trim/pink.png");
        var legacy = VanillaAssets.of("1.21.11", files);
        files.remove("assets/test/textures/entity/equipment/humanoid/base.png");
        var model = builder.build();
        PlayerModelTest.closed(model);
        // Original skin and armor JSON presets, including both foreleg textures.
        var expected = "9921c806307b5a5bdc27ea36437117dbb0449e2146c1101b6bae67ff97a68bb6";
        assertEquals(expected, PlayerModelTest.flatFingerprint(model));
        assertEquals(expected, PlayerModelTest.flatFingerprint(PlayerModel.builder().omitMinecraftNamespace(false)
            .vanillaAssets(legacy).build()));
        assertEquals(PlayerModelTest.fingerprint(model), PlayerModelTest.fingerprint(builder.build()));
        var request = EquipmentData.builder().asset(ResourceKey.parse("test:nested/suit")).slot(EquipmentSlot.HEAD);
        assertEquals(0x112233, requireNonNull(model.equipment(request.build()).part(PlayerLimb.HEAD)).colors().getFirst());
        var legs = model.equipment(request.slot(EquipmentSlot.LEGS).build());
        assertNotNull(legs.part(PlayerLimb.LEFT_FORELEG));
        assertNull(legs.part(PlayerLimb.CHEST));
        var boots = model.equipment(request.slot(EquipmentSlot.FEET).color(0xDECAFE).build());
        var skin = model.skin(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), SkinType.SLIM);
        var shin = PlayerLimb.LEFT_FORELEG;
        var dressed = CompiledParts.compose(boots, skin, legs);
        var part = requireNonNull(dressed.part(shin));
        assertEquals(12, dressed.parts().size());
        assertSame(skin.part(PlayerLimb.HEAD), dressed.part(PlayerLimb.HEAD));
        assertEquals(requireNonNull(legs.part(shin)).itemModel(), part.itemModel());
        assertEquals(requireNonNull(boots.part(shin)).itemModel(), part.itemModel());
        assertEquals(requireNonNull(skin.part(shin)).itemModel(), part.itemModel());
        assertEquals(List.of(true, true, true, true), part.flags());
        assertEquals(List.of("test:nested/suit", "", "", "test:nested/suit"), part.strings());
        assertEquals(0xDECAFE, part.colors().get(9));
        assertEquals(requireNonNull(legs.part(shin)).colors(), part.colors().subList(0, 9));
        assertEquals(CompiledParts.compose(skin, legs, boots).parts(), dressed.parts());
        assertEquals(List.of(false, false, true, true), requireNonNull(CompiledParts.compose(legs, boots).part(shin)).flags());
        var cleared = requireNonNull(CompiledParts.compose(skin, boots, CompiledParts.EMPTY).part(shin));
        assertEquals(List.of(true, true, false, true), cleared.flags());
        assertEquals(List.of("", "", "", "test:nested/suit"), cleared.strings());
        assertEquals(part.itemModel(), cleared.itemModel());
        assertEquals(part.colors().subList(9, part.colors().size()), cleared.colors().subList(9, cleared.colors().size()));
        assertSame(skin, CompiledParts.compose(skin, CompiledParts.EMPTY));
        assertThrows(IllegalArgumentException.class, () -> CompiledParts.compose(legs, legs));
        assertThrows(IllegalArgumentException.class, () -> CompiledParts.compose(skin, skin));
        assertThrows(IllegalArgumentException.class, () -> CompiledParts.compose(dressed, boots));
        var other = builder.build().equipment(request.build());
        assertThrows(IllegalArgumentException.class, () -> CompiledParts.compose(skin, other));
        var layers = model.resources().stream().filter(file -> file.path().endsWith("/limb/left_foreleg.json"))
            .map(file -> AssetReader.json(file.bytes()).getAsJsonObject("model").getAsJsonArray("models"))
            .findFirst().orElseThrow();
        assertEquals(3, layers.size());
        for (int i = 0; i < layers.size(); i++) {
            var gate = layers.get(i).getAsJsonObject();
            assertEquals("minecraft:condition", gate.get("type").getAsString());
            assertEquals(i == 0 ? 0 : i + 1, gate.get("index").getAsInt());
            assertEquals("minecraft:empty", gate.getAsJsonObject("on_false").get("type").getAsString());
            if (i == 0) continue;
            var selector = gate.getAsJsonObject("on_true");
            assertEquals("minecraft:select", selector.get("type").getAsString());
            assertEquals(3 * (i - 1), selector.get("index").getAsInt());
            assertEquals(1, selector.getAsJsonArray("cases").size());
        }
        var dyed = request.slot(EquipmentSlot.CHEST).color(0xABCDEF).trim(ResourceKey.parse("test:border"), ResourceKey.parse("test:pink"));
        var chest = model.equipment(dyed.build()).part(PlayerLimb.CHEST);
        assertNotNull(chest);
        assertEquals(List.of(0xABCDEF, 1, 2, 3, 4, 5, 6, 7, 8), chest.colors());
        assertEquals(List.of("test:nested/suit", "test:border"), chest.strings());
        assertTrue(model.resources().stream().filter(file -> file.path().endsWith(".png"))
            .anyMatch(file -> AssetReader.decodePng(file.bytes()).getRGB(0, 0) == 0x80FFFFFF));
        assertThrows(IllegalArgumentException.class, () -> model.equipment(dyed.slot(EquipmentSlot.LEGS).build()));
        var error = assertThrows(IllegalArgumentException.class, () -> builder.vanillaAssets(VanillaAssets.of("26.4", files)).build());
        assertTrue(error.getMessage().contains("base.png"));
    }

    @Test
    void presetAndCustomBindingsSharePaletteAndKeepSlotDefaults() {
        var suit = ResourceKey.parse("test:suit");
        var knight = ResourceKey.parse("example:knight");
        var variant = ResourceKey.parse("test:silver");
        var pattern = ResourceKey.parse("test:stripe");
        var palette = ResourceKey.parse("test:shared");
        var body = new BufferedImage(16, 8, BufferedImage.TYPE_INT_ARGB);
        var square = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        var original = AssetReader.encodePng(body);
        body.setRGB(0, 0, 0xFFFFFFFF);
        square.setRGB(0, 0, 0xFFFFFFFF);
        var replacement = AssetReader.encodePng(body);
        var mask = AssetReader.encodePng(square);
        var files = Map.of(
            "assets/test/equipment/suit.json",
            """
            {"layers":{"humanoid":[
                {"texture":"test:base","dyeable":{"color_when_undyed":1}},
                {"texture":"test:base","dyeable":{"color_when_undyed":2}}
            ]}}
            """.getBytes(StandardCharsets.UTF_8),
            "assets/test/textures/entity/equipment/humanoid/base.png",
            original
        );
        var slot = EquipmentSlot.HEAD;
        var colors = List.of(10, 20, 30, 40, 50, 60, 70, 80);
        var builder = PlayerModel.builder()
            .vanillaAssets(VanillaAssets.of("26.4", files))
            .equipmentDirectory(Path.of("..", "examples"))
            .texture(suit, slot, variant, 0, replacement)
            .trimTexture(suit, slot, pattern, 0, replacement)
            .trimTexture(knight, slot, pattern, 0, mask)
            .trimPalette(palette, colors);
        var compiled = builder.build();
        PlayerModelTest.closed(compiled);
        var request = EquipmentData.builder().slot(slot).asset(knight).trim(pattern, palette);
        var custom = requireNonNull(compiled.equipment(request.build()).part(PlayerLimb.HEAD));
        var preset = requireNonNull(compiled.equipment(request.asset(suit).texture(variant).build()).part(PlayerLimb.HEAD));
        assertEquals(colors, custom.colors().subList(1, 9));
        assertEquals(List.of(1, 10, 20, 30, 40, 50, 60, 70, 80, 2), preset.colors());
        assertEquals(List.of("test:suit", "test:stripe", "test:silver"), preset.strings());
        assertEquals(1, compiled.resources().stream().filter(entry -> Arrays.equals(entry.bytes(), replacement)).count());
        assertThrows(IllegalArgumentException.class, () -> compiled.equipment(request.slot(EquipmentSlot.CHEST).build()));
        assertThrows(IllegalArgumentException.class, () -> builder.trimPalette(palette, colors).build());
    }

    @Test
    void namespaceSelectorsMatchRuntimeAndRegistriesAreImmutable() {
        var asset = ResourceKey.parse("nested/suit");
        var slot = EquipmentSlot.HEAD;
        var texture = ResourceKey.parse("silver");
        var pattern = ResourceKey.parse("stripe");
        var palette = ResourceKey.parse("other:blue");
        var image = new BufferedImage(16, 8, BufferedImage.TYPE_INT_ARGB);
        var files = Map.of(
            "assets/minecraft/equipment/nested/suit.json",
            "{\"layers\":{\"humanoid\":[{\"texture\":\"base\"}]}}".getBytes(StandardCharsets.UTF_8),
            "assets/minecraft/textures/entity/equipment/humanoid/base.png",
            AssetReader.encodePng(image)
        );
        image.setRGB(0, 0, 0xFFFFFFFF);
        var png = AssetReader.encodePng(image);
        var builder = PlayerModel.builder()
            .namespace("minecraft")
            .vanillaAssets(VanillaAssets.of("26.4", files))
            .texture(asset, slot, texture, 0, png)
            .trimTexture(asset, slot, pattern, 0, png)
            .trimPalette(palette, List.of(1, 2, 3, 4, 5, 6, 7, 8));
        var compact = builder.build();
        var explicit = builder.omitMinecraftNamespace(false).build();
        var shortExplicit = builder.obfuscate(true).build();
        var shortCompact = builder.omitMinecraftNamespace(true).build();
        for (var model : List.of(compact, explicit, shortCompact, shortExplicit)) {
            PlayerModelTest.closed(model);
            var prefix = model == compact || model == shortCompact ? "" : "minecraft:";
            var selection = EquipmentData.builder(asset, slot).color(77).texture(texture).trim(pattern, palette);
            var parts = requireNonNull(model.findEquipment(selection.build()));
            var head = requireNonNull(parts.part(PlayerLimb.HEAD));
            var strings = head.strings();
            assertEquals(List.of(prefix + "nested/suit", prefix + "stripe", prefix + "silver"), strings);
            assertEquals("minecraft", head.itemModel().namespace());
            var item = model.resources().stream()
                .filter(file -> file.path().equals("assets/minecraft/items/" + head.itemModel().path() + ".json"))
                .map(file -> AssetReader.json(file.bytes()).getAsJsonObject("model"))
                .findFirst().orElseThrow();
            item = item.getAsJsonArray("models").get(1).getAsJsonObject().getAsJsonObject("on_true");
            var branch = item.getAsJsonArray("cases").get(0).getAsJsonObject();
            var models = branch.getAsJsonObject("model").getAsJsonArray("models");
            for (var selector : List.of(item, models.get(0).getAsJsonObject(), models.get(1).getAsJsonObject())) {
                assertEquals(prefix + "select", selector.get("type").getAsString());
                assertEquals(prefix + "custom_model_data", selector.get("property").getAsString());
                var key = selector.getAsJsonArray("cases").get(0).getAsJsonObject().get("when").getAsString();
                assertEquals(strings.get(selector.get("index").getAsInt()), key);
            }
            var variant = selection.clearTrim().build();
            assertEquals(List.of(strings.getFirst(), "", strings.getLast()),
                requireNonNull(model.equipment(variant).part(PlayerLimb.HEAD)).strings());
            assertEquals(EquipmentData.of(asset, slot), selection.clearColor().clearTexture().build());
            assertEquals(List.of(strings.getFirst()), requireNonNull(model.equipment(selection.build()).part(PlayerLimb.HEAD)).strings());
        }
        assertEquals("minecraft:nested/suit", asset.toString());
        assertEquals("other:blue", palette.format(true));
        assertEquals(Set.of(slot, EquipmentSlot.CHEST, EquipmentSlot.FEET), compact.equipmentSlots().get(asset));
        assertEquals(Set.of(texture), compact.textures(asset, slot));
        assertEquals(Set.of(pattern), compact.trims(asset, slot));
        assertEquals(8, compact.trimPalettes().get(palette).size());
        assertNull(compact.findEquipment(EquipmentData.of(texture, slot)));
        assertNull(compact.findEquipment(EquipmentData.of(asset, EquipmentSlot.LEGS)));
        assertTrue(compact.textures(asset, EquipmentSlot.LEGS).isEmpty());
        assertTrue(compact.trims(texture, slot).isEmpty());
        assertThrows(UnsupportedOperationException.class, compact.equipmentSlots()::clear);
        assertThrows(UnsupportedOperationException.class, compact.equipmentSlots().get(asset)::clear);
        assertThrows(UnsupportedOperationException.class, compact.textures(asset, slot)::clear);
        assertThrows(UnsupportedOperationException.class, compact.trims(asset, slot)::clear);
        assertThrows(UnsupportedOperationException.class, compact.trimPalettes().get(palette)::clear);
    }

    @Test
    void offlineExtractionValidatesEveryRequiredLayerBeforeReturning(@TempDir Path root) throws IOException {
        var jar = root.resolve("client.jar");
        var path = "assets/extra/equipment/nested/outfit.json";
        var base = "assets/extra/textures/entity/equipment/humanoid/cloth.png";
        var files = new HashMap<String, byte[]>();
        files.put(path, "{\"layers\":{\"humanoid\":[{\"texture\":\"extra:cloth\"}]}}".getBytes(StandardCharsets.UTF_8));
        files.put(base, AssetReader.encodePng(new BufferedImage(64, 32, BufferedImage.TYPE_INT_RGB)));
        files.put("assets/extra/textures/trims/entity/humanoid/custom.png", files.get(base));
        files.put("assets/extra/textures/palettes/trim/custom.png", AssetReader.encodePng(new BufferedImage(8, 1, BufferedImage.TYPE_INT_RGB)));
        try (var zip = new ZipOutputStream(Files.newOutputStream(jar))) {
            zip.putNextEntry(new ZipEntry("version.json"));
            zip.write("{\"id\":\"26.4\"}".getBytes(StandardCharsets.UTF_8));
            zip.putNextEntry(new ZipEntry("assets/extra/textures/ignored.png"));
            for (var file : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue());
            }
        }
        var source = VanillaAssets.fromJar("26.4", jar);
        assertEquals("26.4", source.version());
        var snapshot = source.extract();
        assertEquals(files.keySet().stream().sorted().toList(), List.copyOf(snapshot.keySet()));
        snapshot.forEach((key, value) -> assertArrayEquals(files.get(key), value.bytes()));
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        assertThrows(IllegalArgumentException.class, () -> VanillaAssets.fromJar("26.3", jar).extract());
        assertThrows(IllegalArgumentException.class, () -> PlayerModel.builder().targetVersion("26.3").vanillaAssets(source).build());
        Files.delete(jar);
        var offline = VanillaAssets.of("26.4", files);
        files.remove(base);
        var incomplete = VanillaAssets.of("26.4", files);
        var error = assertThrows(IllegalArgumentException.class, incomplete::extract);
        assertTrue(error.getMessage().contains(base));
        assertTrue(error.getMessage().contains(path));
        var editable = offline.copyFiles();
        Arrays.fill(editable.get(base), (byte) 0);
        editable.clear();
        assertArrayEquals(snapshot.get(base).bytes(), offline.extract().get(base).bytes());
        assertTrue(PlayerModel.builder().vanillaAssets(offline).build().equipmentSlots().containsKey(ResourceKey.parse("extra:nested/outfit")));
    }

    @Test
    void malformedLayersRetainSourceContext() {
        var path = "assets/test/equipment/suit.json";
        for (var layer : List.of(
            "null",
            "[]",
            "[{\"texture\":\"test:base\",\"dyeable\":null}]",
            "[{\"texture\":\"test:base\",\"dyeable\":{\"color_when_undyed\":null}}]"
        )) {
            var json = "{\"layers\":{\"humanoid\":" + layer + "}}";
            var files = Map.of(
                path,
                json.getBytes(StandardCharsets.UTF_8),
                "assets/test/textures/entity/equipment/humanoid/base.png",
                AssetReader.encodePng(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB))
            );
            var builder = PlayerModel.builder().vanillaAssets(VanillaAssets.of("26.4", files));
            var error = assertThrows(IllegalArgumentException.class, builder::build, layer);
            assertTrue(error.getMessage().contains(path));
            assertNotNull(error.getCause());
        }
    }

    @Test
    void verifiedAtomicDownload(@TempDir Path cache) throws Exception {
        var host = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var base = URI.create("http://127.0.0.1:" + host.getAddress().getPort());
        var count = new AtomicInteger();
        var jar = "local client".getBytes(StandardCharsets.UTF_8);
        var version = "1.21.6";
        var metadata = PackBuilder.object("id", version, "downloads", PackBuilder.object("client", PackBuilder.object(
            "url", base + "/client", "sha1", PackBuilder.digest("SHA-1", jar), "size", jar.length
        ))).toString().getBytes(StandardCharsets.UTF_8);
        var manifest = PackBuilder.object("versions", List.of(PackBuilder.object(
            "id", version, "url", base + "/metadata", "sha1", PackBuilder.digest("SHA-1", metadata)
        ))).toString().getBytes(StandardCharsets.UTF_8);
        var responses = new HashMap<>(Map.of("/manifest", manifest, "/metadata", metadata, "/client", jar));
        host.createContext("/", exchange -> {
            try (exchange) {
                var path = exchange.getRequestURI().getPath();
                if (path.equals("/client")) count.incrementAndGet();
                var bytes = responses.get(path);
                if (bytes == null) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        host.start();
        var reads = new AtomicInteger();
        var gson = new GsonBuilder()
            .setFieldNamingPolicy(FieldNamingPolicy.UPPER_CAMEL_CASE)
            .registerTypeAdapter(String.class, (JsonDeserializer<String>) (value, type, context) -> {
                reads.incrementAndGet();
                return value.getAsString();
            })
            .create();
        try (var http = HttpClient.newHttpClient()) {
            var endpoint = base.resolve("/manifest");
            for (var invalid : List.of("", "..", "../client", "a/b", "a\\b", "C:foo")) {
                assertThrows(IllegalArgumentException.class, () -> VanillaAssets.download(invalid, cache, gson, http, endpoint));
            }
            var path = cache.resolve(version + ".jar");
            assertEquals(version, VanillaAssets.download(version, cache, gson, http, endpoint).version());
            VanillaAssets.download(version, cache, gson, http, endpoint);
            assertEquals(1, count.get());
            assertTrue(reads.get() > 0);
            Files.write(path, new byte[jar.length]);
            VanillaAssets.download(version, cache, gson, http, endpoint);
            assertArrayEquals(jar, Files.readAllBytes(path));
            assertEquals(2, count.get());
            Files.writeString(path, "bad");
            responses.put("/client", new byte[jar.length]);
            assertThrows(UncheckedIOException.class, () -> VanillaAssets.download(version, cache, gson, http, endpoint));
            assertEquals("bad", Files.readString(path));
            assertThrows(UncheckedIOException.class, () -> VanillaAssets.download(version, cache, gson, http, base.resolve("/missing")));
            assertThrows(UncheckedIOException.class, () -> VanillaAssets.download("1.21.4", cache, gson, http, endpoint));
            var mismatch = AssetReader.json(manifest);
            mismatch.getAsJsonArray("versions").get(0).getAsJsonObject().addProperty("id", "26.3");
            responses.put("/manifest", mismatch.toString().getBytes(StandardCharsets.UTF_8));
            var error = assertThrows(UncheckedIOException.class, () -> VanillaAssets.download("26.3", cache, gson, http, endpoint));
            assertTrue(error.getMessage().contains("Expected 26.3, got " + version));
            assertFalse(Files.exists(cache.resolve("26.3.jar")));
        } finally {
            host.stop(0);
        }
    }
}
