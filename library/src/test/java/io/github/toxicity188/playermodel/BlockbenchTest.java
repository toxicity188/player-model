/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.internal.AssetReader;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.DisplayContext;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.RotationMode;
import io.github.toxicity188.playermodel.pack.PackBuilder;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.github.toxicity188.playermodel.pack.PackBuilder.object;
import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.*;

class BlockbenchTest {
    private static final ResourceKey ID = ResourceKey.parse("example:knight");
    private static final String SLOT = "33333333-0000-4000-8000-000000000000";
    private static final String LIMB = "33333333-0000-4000-8000-000000000001";
    private static final String DYED = "33333333-0000-4000-8000-000000000002";
    private static final String CUBE = "33333333-0000-4000-8000-000000000003";

    @Test
    void exampleAndTemplateAreDeterministic() throws IOException, NoSuchAlgorithmException {
        var examples = Path.of("..", "examples");
        byte[] example = Files.readAllBytes(examples.resolve("assets/example/equipment/knight.bbmodel"));
        var templateFile = examples.resolve("template.bbmodel");
        var template = ResourceKey.parse("second:knight");
        var builder = PlayerModel.builder().rotationMode(RotationMode.FREE).omitMinecraftNamespace(false).equipmentDirectory(examples);
        try (var input = Files.newInputStream(templateFile)) {
            builder.equipment(template, input);
        }
        var model = builder.build();
        var other = PlayerModel.builder().rotationMode(RotationMode.FREE).omitMinecraftNamespace(false)
            .equipment(template, Files.readAllBytes(templateFile))
            .equipment(ID, example);
        Arrays.fill(example, (byte) 0);
        var second = other.build();
        assertEquals(model.resources().size(), second.resources().size());
        for (int i = 0; i < model.resources().size(); i++) {
            var file = model.resources().get(i);
            assertEquals(file.path(), second.resources().get(i).path());
            assertArrayEquals(file.bytes(), second.resources().get(i).bytes());
        }
        PlayerModelTest.closed(model);
        assertEquals("80581ef05b814201308479451497f343f8faba62566cb029bccda51a2e070f4d", PlayerModelTest.flatFingerprint(model));
        var binary = builder.obfuscate(true).binaryOverlays(true).build();
        var pixels = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        pixels.setRGB(40, 8, 0xFFABCDEF);
        var body = binary.skin(pixels, SkinType.SLIM);
        pixels.setRGB(40, 8, 0);
        var helmet = binary.equipment(EquipmentData.of(ID, EquipmentSlot.HEAD));
        var dressed = requireNonNull(CompiledParts.compose(body, helmet).part(PlayerLimb.HEAD));
        assertEquals(List.of(true, true, true, true, false), dressed.flags().subList(0, 5));
        assertEquals(0xABCDEF, dressed.colors().get(9 + 384));
        assertEquals(requireNonNull(body.part(PlayerLimb.HEAD)).itemModel(), dressed.itemModel());
        assertTrue(dressed.floats().isEmpty());
        // A previous build with fewer models must not reserve any names.
        var shortened = builder.binaryOverlays(false).build();
        PlayerModelTest.closed(shortened);
        var fingerprint = PlayerModelTest.fingerprint(shortened);
        assertEquals(fingerprint, PlayerModelTest.fingerprint(other.obfuscate(true).build()));
        assertEquals(fingerprint, PlayerModelTest.fingerprint(builder.build()));
        assertEquals(PlayerModelTest.fingerprint(model), PlayerModelTest.fingerprint(builder.obfuscate(false).build()));
        var chest = EquipmentData.builder().slot(EquipmentSlot.CHEST).asset(ID);
        var parts = model.equipment(chest.build());
        assertSame(parts, model.equipment(chest.build()));
        assertEquals(Set.of(
            PlayerLimb.CHEST,
            PlayerLimb.WAIST,
            PlayerLimb.LEFT_ARM,
            PlayerLimb.RIGHT_ARM,
            PlayerLimb.LEFT_FOREARM,
            PlayerLimb.RIGHT_FOREARM
        ), parts.parts().keySet());
        var knight = EquipmentData.builder().asset(ID);
        assertEquals(Set.of(PlayerLimb.HEAD), model.equipment(knight.slot(EquipmentSlot.HEAD).build()).parts().keySet());
        assertEquals(
            Set.of(PlayerLimb.HIP, PlayerLimb.LEFT_LEG, PlayerLimb.RIGHT_LEG),
            model.equipment(knight.slot(EquipmentSlot.LEGS).build()).parts().keySet()
        );
        assertEquals(
            Set.of(PlayerLimb.LEFT_FORELEG, PlayerLimb.RIGHT_FORELEG),
            model.equipment(knight.slot(EquipmentSlot.FEET).build()).parts().keySet()
        );
        assertEquals(List.of("example:knight"), requireNonNull(parts.part(PlayerLimb.CHEST)).strings());
        assertEquals(List.of("second:knight"), requireNonNull(model.equipment(chest.asset(template).build()).part(PlayerLimb.CHEST)).strings());
        assertThrows(IllegalArgumentException.class, () -> model.equipment(chest.trim(ID, ID).build()));
        assertThrows(IllegalArgumentException.class, () -> builder.equipmentDirectory(examples).build());
    }

    @Test
    void injectedGsonRetainsStrictBlockbenchNumbersAndWireNames() throws IOException {
        var gson = new GsonBuilder()
            .setFieldNamingPolicy(FieldNamingPolicy.UPPER_CAMEL_CASE)
            .registerTypeAdapter(Double.class, (JsonDeserializer<Double>) (json, type, context) -> 1.0)
            .generateNonExecutableJson()
            .setPrettyPrinting()
            .create();
        var builder = PlayerModel.builder().gson(gson);
        var source = AssetReader.json(Files.readAllBytes(Path.of("../examples/assets/example/equipment/knight.bbmodel")));
        var model = builder.equipment(ID, source.toString().getBytes(StandardCharsets.UTF_8)).build();
        PlayerModelTest.closed(model);
        var item = model.resources().stream().filter(file -> file.path().contains("/items/")).findFirst().orElseThrow();
        assertTrue(new String(item.bytes(), StandardCharsets.UTF_8).contains("\n"));
        var resolution = source.getAsJsonObject("resolution");
        for (var invalid : List.of(new JsonPrimitive("64"), new JsonPrimitive(65537))) {
            resolution.add("width", invalid);
            var bytes = source.toString().getBytes(StandardCharsets.UTF_8);
            var error = assertThrows(IllegalArgumentException.class, () -> PlayerModel.builder().gson(gson).equipment(ID, bytes).build());
            assertTrue(error.getMessage().contains("number"), error::getMessage);
        }
        assertEquals(1.0, gson.fromJson("42", Double.class));
    }

    private static JsonObject model(String path) {
        var face = object("texture", 0, "rotation", 90, "uv", List.of(0, 4, 8, 12));
        var cube = object("uuid", CUBE, "from", List.of(0, 22, 0), "to", List.of(2, 24, 2), "inflate", 0.5);
        cube.add("faces", object("north", face));
        var groups = List.of(
            object("uuid", SLOT, "name", "helmet"),
            object("uuid", LIMB, "name", "head"),
            object("uuid", DYED, "name", "dyed", "origin", List.of(0, 23, 0), "rotation", List.of(0, 0, 90))
        );
        var dyed = object("uuid", DYED, "children", List.of(CUBE));
        var limb = object("uuid", LIMB, "children", List.of(dyed));
        var slot = object("uuid", SLOT, "children", List.of(limb));
        return object(
            "meta",
            object("format_version", "5.0"),
            "resolution",
            object("width", 32, "height", 32),
            "textures",
            List.of(object("relative_path", path)),
            "elements",
            List.of(cube),
            "groups",
            groups,
            "outliner",
            List.of(slot)
        );
    }

    @Test
    void authoredAndInjectedMaterialsShareGeometry(@TempDir Path root) throws Exception {
        var folder = Files.createDirectories(root.resolve("assets/example/equipment"));
        var image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0xFF003300);
        var base = AssetReader.encodePng(image);
        Files.write(folder.resolve("base.png"), base);
        image.setRGB(0, 0, 0xFFAA1177);
        var variant = AssetReader.encodePng(image);
        var variantHash = PackBuilder.digest("SHA-256", variant);
        for (int i = 0; i < 8; i++) image.setRGB(i, 0, 0x80000000 | (224 - 32 * i) * 0x010101);
        var mask = AssetReader.encodePng(image);
        Files.write(folder.resolve("trim.png"), mask);

        var source = model("base.png");
        var textures = source.getAsJsonArray("textures");
        textures.add(object("relative_path", "base.png"));
        textures.add(object("name", "trim.1.edge.png", "relative_path", "trim.png"));
        var faces = source.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces");
        faces.add("south", object("texture", 1, "uv", List.of(0, 4, 8, 12), "rotation", 90));
        source.getAsJsonArray("groups").get(2).getAsJsonObject().addProperty("name", "plain");
        var file = folder.resolve("knight.bbmodel");
        Files.writeString(file, source.toString());

        var jade = ResourceKey.parse("example:jade");
        var edge = ResourceKey.parse("example:edge");
        var gold = ResourceKey.parse("other:gold");
        var colors = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7, 8));
        var slot = EquipmentSlot.HEAD;
        var builder = PlayerModel.builder().targetVersion("1.21.4")
            .displayContexts(DisplayContext.GUI, DisplayContext.FIXED, DisplayContext.GUI)
            .texture(ID, slot, jade, 0, variant)
            .trimPalette(gold, colors)
            .trimPalette(jade, colors)
            .trimPalette(ResourceKey.parse("example:jade_darker"), colors.reversed())
            .trimPalette(ID, colors)
            .trimPalette(ResourceKey.parse("example:knight_darker"), colors.reversed())
            .equipmentDirectory(root);
        colors.clear();
        var selection = EquipmentData.builder().asset(ID).slot(slot);
        var authored = builder.build();
        var defaults = requireNonNull(authored.equipment(selection.build()).part(PlayerLimb.HEAD));
        assertEquals(List.of("example:knight"), defaults.strings());
        var changed = requireNonNull(authored.equipment(selection.texture(jade).build()).part(PlayerLimb.HEAD));
        assertEquals(List.of("example:knight", "", "example:jade"), changed.strings());
        var combined = requireNonNull(authored.equipment(selection.trim(edge, gold).build()).part(PlayerLimb.HEAD));
        assertEquals(defaults.itemModel(), combined.itemModel());
        assertEquals(List.of("example:knight", "example:edge", "example:jade"), combined.strings());
        assertEquals(List.of(0xFFFFFF, 1, 2, 3, 4, 5, 6, 7, 8), combined.colors());
        var darker = requireNonNull(authored.equipment(selection.trim(edge, jade).build()).part(PlayerLimb.HEAD));
        assertEquals(List.of(0xFFFFFF, 8, 7, 6, 5, 4, 3, 2, 1), darker.colors());
        var normal = requireNonNull(authored.equipment(selection.trim(edge, ID).build()).part(PlayerLimb.HEAD));
        assertEquals(combined.colors(), normal.colors());
        var original = new EquipmentData(slot, ID, null, edge, ID);
        assertEquals(darker.colors(), requireNonNull(authored.equipment(original).part(PlayerLimb.HEAD)).colors());
        assertThrows(IllegalArgumentException.class, () -> authored.equipment(selection.texture(edge).build()));
        assertThrows(IllegalArgumentException.class, () -> builder.trimTexture(ID, slot, edge, 1, mask).build());

        textures.remove(2);
        Files.writeString(file, source.toString());
        Arrays.fill(variant, (byte) 0);
        Arrays.fill(mask, (byte) 0);
        var external = builder.build();
        PlayerModelTest.closed(external);
        assertEquals(PlayerModelTest.fingerprint(authored), PlayerModelTest.fingerprint(external));
        var item = external.resources().stream().filter(resource -> resource.path().endsWith("/items/player/limb/head.json"))
            .map(resource -> AssetReader.json(resource.bytes()).getAsJsonObject("model").getAsJsonArray("models")
                .get(1).getAsJsonObject().getAsJsonObject("on_true")).findFirst().orElseThrow();
        var models = item.getAsJsonArray("cases").get(0).getAsJsonObject().getAsJsonObject("model").getAsJsonArray("models");
        var selector = models.get(0).getAsJsonObject();
        assertEquals(2, selector.get("index").getAsInt());
        var fallback = resourceModel(external, selector.getAsJsonObject("fallback").get("model").getAsString());
        var first = selector.getAsJsonArray("cases").get(0).getAsJsonObject().getAsJsonObject("model");
        var replacement = resourceModel(external, first.get("model").getAsString());
        assertTrue(fallback.getAsJsonObject("textures").get("0").getAsString().endsWith(PackBuilder.digest("SHA-256", base)));
        assertTrue(replacement.getAsJsonObject("textures").get("0").getAsString().endsWith(variantHash));
        for (var child : List.of(fallback, replacement)) {
            var bindings = child.getAsJsonObject("textures");
            assertEquals(bindings.get("0"), bindings.get("particle"));
        }
        assertEquals(fallback.getAsJsonObject("textures").get("1"), replacement.getAsJsonObject("textures").get("1"));
        assertEquals(fallback.get("parent"), replacement.get("parent"));
        var geometry = resourceModel(external, fallback.get("parent").getAsString());
        assertEquals(Set.of("fixed", "gui"), geometry.getAsJsonObject("display").keySet());
        assertEquals(List.of("north", "south"), List.copyOf(geometry.getAsJsonArray("elements").get(0)
            .getAsJsonObject().getAsJsonObject("faces").keySet()));
        var overlay = models.get(1).getAsJsonObject();
        assertEquals(1, overlay.get("index").getAsInt());
        var shades = overlay.getAsJsonArray("cases").get(0).getAsJsonObject().getAsJsonObject("model").getAsJsonArray("models");
        assertEquals(8, shades.size());
        var parents = new HashSet<String>();
        for (int i = 0; i < 8; i++) {
            var shade = shades.get(i).getAsJsonObject();
            assertEquals(i + 1, shade.getAsJsonArray("tints").get(0).getAsJsonObject().get("index").getAsInt());
            var child = resourceModel(external, shade.get("model").getAsString());
            var parent = child.get("parent").getAsString();
            parents.add(parent);
            var layer = resourceModel(external, parent);
            assertEquals(geometry.get("display"), layer.get("display"));
            var covered = layer.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces");
            assertEquals(Set.of("south"), covered.keySet());
            assertEquals(90, covered.getAsJsonObject("south").get("rotation").getAsInt());
            assertEquals(0, covered.getAsJsonObject("south").get("tintindex").getAsInt());
        }
        assertEquals(1, parents.size());
        assertEquals(1, external.resources().stream().filter(resource -> Arrays.equals(resource.bytes(), base)).count());
    }

    private static JsonObject resourceModel(PlayerModel model, String reference) {
        var key = ResourceKey.parse(reference);
        return model.resources().stream()
            .filter(resource -> resource.path().equals("assets/" + key.namespace() + "/models/" + key.path() + ".json"))
            .map(resource -> AssetReader.json(resource.bytes())).findFirst().orElseThrow();
    }

    @Test
    void equalMasksAndTexturesShareModelsWithoutSharingTintIndices() throws IOException {
        var example = Files.readAllBytes(Path.of("..", "examples/assets/example/equipment/knight.bbmodel"));
        var image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0xFFFFFFFF);
        var white = AssetReader.encodePng(image);
        image.setRGB(0, 0, 0xFF000000);
        var black = AssetReader.encodePng(image);
        var first = ResourceKey.parse("test:first");
        var second = ResourceKey.parse("test:second");
        var paths = new HashSet<String>();
        var builder = PlayerModel.builder().naming(path -> {
            assertTrue(paths.add(path), path);
            return path;
        });
        for (var asset : List.of(ID, ResourceKey.parse("second:knight"))) {
            builder.equipment(asset, example)
                .trimTexture(asset, EquipmentSlot.HEAD, first, 0, white)
                .trimTexture(asset, EquipmentSlot.HEAD, second, 0, black);
        }
        var model = builder.build();
        var item = model.resources().stream().filter(file -> file.path().endsWith("/limb/head.json"))
            .map(file -> AssetReader.json(file.bytes()).getAsJsonObject("model").getAsJsonArray("models")
                .get(1).getAsJsonObject().getAsJsonObject("on_true")).findFirst().orElseThrow();
        var layers = item.getAsJsonArray("models");
        assertEquals(2, layers.size());
        var base = layers.get(0).getAsJsonObject();
        var cases = base.getAsJsonArray("cases");
        assertEquals(cases.get(0).getAsJsonObject().get("model"), cases.get(1).getAsJsonObject().get("model"));
        var overlay = layers.get(1).getAsJsonObject();
        assertEquals(base.get("index"), overlay.get("index"));
        assertEquals("empty", overlay.getAsJsonObject("fallback").get("type").getAsString());
        assertEquals(1, overlay.getAsJsonArray("cases").size());
        var shared = overlay.getAsJsonArray("cases").get(0).getAsJsonObject();
        assertEquals(List.of("example:knight", "second:knight"),
            shared.getAsJsonArray("when").asList().stream().map(JsonElement::getAsString).toList());
        var trims = shared.getAsJsonObject("model").getAsJsonArray("cases");
        var shades = new ArrayList<Integer>();
        var ids = new HashSet<String>();
        for (var trim : trims) {
            var reference = trim.getAsJsonObject().getAsJsonObject("model");
            ids.add(reference.get("model").getAsString());
            shades.add(reference.getAsJsonArray("tints").get(0).getAsJsonObject().get("index").getAsInt());
        }
        assertEquals(1, ids.size());
        assertEquals(List.of(1, 8), shades);
    }

    @Test
    void rejectsInvalidMaterialBindings() {
        var slot = EquipmentSlot.HEAD;
        var png = AssetReader.encodePng(new BufferedImage(8, 4, BufferedImage.TYPE_INT_RGB));
        var examples = Path.of("..", "examples");
        assertThrows(IllegalArgumentException.class, () -> PlayerModel.builder().trimPalette(ID, List.of(1)));
        assertThrows(IllegalArgumentException.class, () -> PlayerModel.builder().texture(ID, slot, ID, 0, png).build());
        assertThrows(IllegalArgumentException.class, () -> PlayerModel.builder().equipmentDirectory(examples)
            .texture(ID, slot, ID, 0, png).build());
        assertThrows(IllegalArgumentException.class, () -> PlayerModel.builder().equipmentDirectory(examples)
            .trimTexture(ID, slot, ID, 0, png).build());
        assertThrows(IllegalArgumentException.class, () -> PlayerModel.builder().equipmentDirectory(examples)
            .texture(ID, slot, ID, 99, png).build());
    }

    @Test
    void inlineAndReferencedGroupsProduceTheSamePack(@TempDir Path root) throws IOException, NoSuchAlgorithmException {
        var folder = Files.createDirectories(root.resolve("assets/acme/equipment"));
        Files.write(folder.resolve("a.png"), AssetReader.encodePng(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB)));
        var file = folder.resolve("head.bbmodel");
        var json = model("a.png");
        var faces = json.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces");
        faces.add("south", object("texture", null));
        var builder = PlayerModel.builder().equipmentDirectory(root);
        Files.writeString(file, json.toString());
        var modern = PlayerModelTest.fingerprint(builder.build());

        json.getAsJsonObject("meta").addProperty("format_version", "4.10");
        var groups = json.remove("groups").getAsJsonArray();
        var node = json.getAsJsonArray("outliner").get(0);
        for (var group : groups) {
            var branch = node.getAsJsonObject();
            group.getAsJsonObject().entrySet().forEach(entry -> branch.add(entry.getKey(), entry.getValue()));
            node = branch.getAsJsonArray("children").get(0);
        }
        Files.writeString(file, json.toString());
        assertEquals(modern, PlayerModelTest.fingerprint(builder.build()));

        var reference = "33333333-0000-4000-8000-000000000005";
        json.getAsJsonArray("elements").add(object("uuid", reference));
        var hidden = object("uuid", "33333333-0000-4000-8000-000000000004", "export", false, "children", List.of(reference));
        json.getAsJsonArray("outliner").add(hidden);
        Files.writeString(file, json.toString());
        assertEquals(modern, PlayerModelTest.fingerprint(builder.build()));

        hidden.getAsJsonArray("children").add(CUBE);
        Files.writeString(file, json.toString());
        var error = assertThrows(IllegalArgumentException.class, builder::build);
        assertTrue(error.getMessage().contains("Missing or repeated cube " + CUBE));
    }

    @Test
    void legacyAndTaggedGroupsProduceIdenticalResources(@TempDir Path root) throws IOException, NoSuchAlgorithmException {
        var folder = Files.createDirectories(root.resolve("assets/example/equipment"));
        Files.write(folder.resolve("a.png"), AssetReader.encodePng(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB)));
        var file = folder.resolve("knight.bbmodel");
        var json = model("a.png");
        var parent = json.getAsJsonArray("groups").get(1).getAsJsonObject();
        var child = json.getAsJsonArray("groups").get(2).getAsJsonObject();
        var builder = PlayerModel.builder().equipmentDirectory(root);
        Files.writeString(file, json.toString());
        var legacy = PlayerModelTest.fingerprint(builder.build());
        for (var name : List.of("dyed", "dyed_pc_plate")) {
            parent.addProperty("name", name);
            child.addProperty("name", "ph_gem");
            Files.writeString(file, json.toString());
            assertEquals(legacy, PlayerModelTest.fingerprint(builder.build()));
        }
    }

    @Test
    void nestedTagsKeepTransformsAndMergeSiblings(@TempDir Path root) throws IOException {
        var folder = Files.createDirectories(root.resolve("assets/example/equipment"));
        Files.write(folder.resolve("a.png"), AssetReader.encodePng(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB)));
        var json = model("a.png");
        var groups = json.getAsJsonArray("groups");
        var parent = groups.get(1).getAsJsonObject();
        parent.addProperty("name", "PC_plate");
        var nested = groups.get(2).getAsJsonObject();
        parent.add("origin", nested.remove("origin"));
        parent.add("rotation", nested.remove("rotation"));
        nested.addProperty("name", "dyed_ph_gem");
        var elements = json.getAsJsonArray("elements");
        var slot = json.getAsJsonArray("outliner").get(0).getAsJsonObject();
        var branch = slot.getAsJsonArray("children").get(0).getAsJsonObject();
        for (int i = 0; i < 2; i++) {
            var cube = elements.get(0).deepCopy().getAsJsonObject();
            var id = "33333333-0000-4000-8000-00000000001" + i;
            var group = "33333333-0000-4000-8000-00000000002" + i;
            cube.addProperty("uuid", id);
            elements.add(cube);
            groups.add(object("uuid", group, "name", i == 0 ? "metal_ph_detail" : "pc_dyed_cloth"));
            branch.getAsJsonArray("children").add(object("uuid", group, "children", List.of(id)));
        }
        Files.writeString(folder.resolve("knight.bbmodel"), json.toString());
        var snapshot = PlayerModel.builder().rotationMode(RotationMode.FREE).equipmentDirectory(root).build();
        var parts = snapshot.equipment(EquipmentData.builder().slot(EquipmentSlot.HEAD).asset(ID).build());
        assertEquals(Set.of(PlayerLimb.HEAD, PlayerLimb.CHEST), parts.parts().keySet());
        var models = PlayerModelTest.resolved(snapshot).values().stream()
            .map(jsonModel -> jsonModel.getAsJsonArray("elements"))
            .filter(array -> array.get(0).getAsJsonObject().has("rotation")).toList();
        assertEquals(List.of(1, 2), models.stream().map(JsonArray::size).sorted().toList());
        for (var cubes : models) {
            var head = cubes.size() == 1;
            for (int i = 0; i < cubes.size(); i++) {
                var cube = cubes.get(i).getAsJsonObject();
                var rotation = cube.getAsJsonObject("rotation");
                assertEquals(90, rotation.get("z").getAsDouble(), 1e-7);
                assertEquals(head ? 9.5 : 13.25, rotation.getAsJsonArray("origin").get(1).getAsDouble(), 1e-7);
                var face = cube.getAsJsonObject("faces").getAsJsonObject("north");
                assertEquals(head || i == 1, face.has("tintindex"));
                assertEquals(6, face.getAsJsonArray("uv").get(3).getAsDouble());
            }
        }
    }

    @Test
    void conflictingAndUnboundTagsFail(@TempDir Path root) throws IOException {
        var folder = Files.createDirectories(root.resolve("assets/example/equipment"));
        Files.write(folder.resolve("a.png"), AssetReader.encodePng(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB)));
        var json = model("a.png");
        var group = json.getAsJsonArray("groups").get(1).getAsJsonObject();
        for (var name : List.of("ph_dyed_pc_mask", "px_mask", "cloth_ph_mask")) {
            group.addProperty("name", name);
            Files.writeString(folder.resolve("knight.bbmodel"), json.toString());
            var error = assertThrows(IllegalArgumentException.class, () -> PlayerModel.builder().equipmentDirectory(root).build());
            assertTrue(error.getMessage().contains(name.startsWith("ph_") ? "Conflicting limb tags in " + name : "Unbound cube " + CUBE));
        }
    }

    @Test
    void nestedRotationAndRelativePng(@TempDir Path root) throws IOException {
        var folder = Files.createDirectories(root.resolve("assets/acme/equipment/nested"));
        Files.write(folder.resolve("a.png"), AssetReader.encodePng(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB)));
        var path = folder.resolve("helm.bbmodel");
        var json = model("a.png");
        Files.writeString(path, json.toString());
        var builder = PlayerModel.builder().rotationMode(RotationMode.FREE).equipmentDirectory(root);
        var snapshot = builder.build();
        var cube = PlayerModelTest.resolved(snapshot).values().stream()
            .map(model -> model.getAsJsonArray("elements").get(0).getAsJsonObject())
            .filter(element -> element.has("rotation")).findFirst().orElseThrow();
        assertEquals(90, cube.getAsJsonObject("rotation").get("z").getAsDouble(), 1e-7);
        assertEquals(8, cube.getAsJsonObject("rotation").getAsJsonArray("origin").get(0).getAsDouble(), 1e-7);
        assertEquals(8, cube.getAsJsonArray("from").get(1).getAsDouble(), 1e-7);
        var face = cube.getAsJsonObject("faces").getAsJsonObject("north");
        assertEquals(90, face.get("rotation").getAsInt());
        assertEquals(0, face.get("tintindex").getAsInt());
        assertEquals(6, face.getAsJsonArray("uv").get(3).getAsDouble());
        var baseline = builder.rotationMode(RotationMode.LEGACY).build();
        var fixed = baseline.resources().stream().filter(file -> file.path().contains("/models/"))
            .map(file -> AssetReader.json(file.bytes())).filter(model -> model.has("display")).findFirst().orElseThrow();
        assertEquals(90, fixed.getAsJsonObject("display").getAsJsonObject("fixed").getAsJsonArray("rotation").get(2).getAsDouble(), 1e-7);
        var unrotated = fixed.getAsJsonArray("elements").get(0).getAsJsonObject();
        assertFalse(unrotated.has("rotation"));
        assertEquals(8, unrotated.getAsJsonArray("from").get(0).getAsDouble(), 1e-7);
        builder.rotationMode(RotationMode.FREE);
        Files.writeString(path, json.toString().replace("[0,0,90]", "[30,90,50]"));
        var rotation = PlayerModelTest.resolved(builder.build()).values().stream()
            .map(model -> model.getAsJsonArray("elements").get(0).getAsJsonObject())
            .filter(element -> element.has("rotation")).findFirst().orElseThrow().getAsJsonObject("rotation");
        assertEquals(90, rotation.get("y").getAsDouble(), 1e-7);
        assertEquals(20, rotation.get("z").getAsDouble(), 1e-7);
        for (var invalid : List.of("../a.png", "https://example.invalid/a.png", "/a.png", "missing.png")) {
            Files.writeString(path, model(invalid).toString());
            assertThrows(IllegalArgumentException.class, builder::build);
        }
        for (var invalid : List.of(
            json.toString().replace(CUBE, SLOT),
            json.toString().replace(CUBE, "invalid"),
            json.toString().replace("[\"" + CUBE + "\"]", "[\"absent\"]"),
            json.toString().replace("\"width\":32", "\"width\":1e-310"),
            json.toString().replace("\"head\"", "\"neck\""),
            json.toString().replace("\"texture\":0", "\"texture\":9"),
            json.toString().replace("\"texture\":0", "\"texture\":\"0\""),
            json.toString().replace("\"texture\":0,", ""),
            json.toString().replace("\"inflate\":0.5", "\"inflate\":null"),
            json.toString().replace("\"rotation\":90", "\"rotation\":null"),
            json + " {}",
            json.toString().replace("\"inflate\":0.5", "\"inflate\":1e500"),
            json.toString().replace("\"inflate\":0.5", "\"inflate\":40"),
            json.toString().replace("\"inflate\":0.5", "\"type\":\"mesh\""),
            "[".repeat(2000))) {
            Files.writeString(path, invalid);
            assertThrows(IllegalArgumentException.class, builder::build);
        }
        var selection = EquipmentData.builder().slot(EquipmentSlot.HEAD).asset(ResourceKey.parse("acme:nested/helm")).build();
        assertNotNull(snapshot.equipment(selection).part(PlayerLimb.HEAD));
    }
}
