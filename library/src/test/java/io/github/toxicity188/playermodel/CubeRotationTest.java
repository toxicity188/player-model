/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.internal.AssetReader;
import io.github.toxicity188.playermodel.model.DisplayContext;
import io.github.toxicity188.playermodel.model.RotationMode;
import io.github.toxicity188.playermodel.pack.PackBuilder;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;

import static org.junit.jupiter.api.Assertions.*;

class CubeRotationTest {
    private static final double RAD = Math.PI / 180;

    private static JsonObject fixture() throws IOException {
        return AssetReader.json(Files.readAllBytes(Path.of("../verification/mctest/rotations.bbmodel")));
    }

    private static List<JsonObject> models(PlayerModel.Builder builder, JsonObject source) {
        return builder
            .equipment(ResourceKey.parse("example:crest"), source.toString().getBytes(StandardCharsets.UTF_8))
            .build().resources().stream()
            .filter(file -> file.path().contains("/models/"))
            .map(file -> AssetReader.json(file.bytes()))
            .filter(model -> model.getAsJsonObject("textures").has("1"))
            .toList();
    }

    private static JsonObject crest(JsonObject source) {
        return source.getAsJsonArray("outliner").get(0).getAsJsonObject()
            .getAsJsonArray("children").get(0).getAsJsonObject();
    }

    private static JsonObject rays(int count, IntFunction<Vector3d> rotation) throws IOException {
        var source = fixture();
        var group = crest(source);
        group.remove("rotation");
        var prototype = source.getAsJsonArray("elements").get(0).getAsJsonObject();
        var elements = new JsonArray();
        var children = new JsonArray();
        source.add("elements", elements);
        group.add("children", children);
        for (int i = 0; i < count; i++) {
            var cube = prototype.deepCopy();
            var id = "ab000000-0000-4000-8000-" + (100000000000L + i);
            cube.addProperty("uuid", id);
            var angles = rotation.apply(i);
            for (int axis = 0; axis < 3; axis++) {
                cube.getAsJsonArray("rotation").set(axis, new JsonPrimitive(angles.get(axis)));
            }
            elements.add(cube);
            children.add(id);
        }
        return source;
    }

    @Test
    void minimumCoverBeatsGreedyAndPreservesEquivalentRotations() throws IOException {
        // Greedy takes the middle four rays, leaving both ends in separate models.
        var steps = List.of(0, 3, 4, 5, 6, 9, 16, 20);
        var source = rays(steps.size(), i -> new Vector3d(0, 0, 13 + steps.get(i) * 22.5));
        var result = models(PlayerModel.builder(), source);
        assertEquals(2, result.size());
        assertEquals(8, result.stream().mapToInt(model -> model.getAsJsonArray("elements").size()).sum());
        assertEquals(result, models(PlayerModel.builder().targetVersion("26.4"), source));
        Collections.reverse(crest(source).getAsJsonArray("children").asList());
        var reversed = models(PlayerModel.builder(), source);
        assertEquals(
            result.stream().map(model -> model.get("display").toString()).sorted().toList(),
            reversed.stream().map(model -> model.get("display").toString()).sorted().toList()
        );
    }

    @Test
    void equivalentSignsAndLegalAnglesShareOneModel() throws IOException {
        var opposite = rays(3, i -> new Vector3d(0, -110 - i * 22.5, 0));
        assertEquals(1, models(PlayerModel.builder(), opposite).size());
        var direct = rays(3, i -> new Vector3d().setComponent(i, -22.5));
        var result = models(PlayerModel.builder(), direct);
        assertEquals(1, result.size());
        assertFalse(result.getFirst().has("display"));
    }

    @Test
    void incompatibleBoundsExcludeOnlyTheInvalidPlacement() throws IOException {
        var source = rays(2, i -> new Vector3d(0, 0, i == 0 ? 35 : -10));
        var cube = source.getAsJsonArray("elements").get(0).getAsJsonObject();
        for (var field : List.of("from", "to", "origin")) {
            var point = cube.getAsJsonArray(field);
            point.set(0, new JsonPrimitive(point.get(0).getAsDouble() + 22));
            point.set(1, new JsonPrimitive(point.get(1).getAsDouble() + 10));
        }
        var result = models(PlayerModel.builder(), source);
        assertEquals(1, result.size());
        var fixed = result.getFirst().getAsJsonObject("display").getAsJsonObject("fixed");
        assertEquals(-10, fixed.getAsJsonArray("rotation").get(2).getAsDouble(), 1e-8);
        cube.getAsJsonArray("to").set(0, new JsonPrimitive(100));
        var error = assertThrows(IllegalArgumentException.class, () -> models(PlayerModel.builder(), source));
        assertTrue(error.getMessage().contains(cube.get("uuid").getAsString()));
    }

    @Test
    void largeConnectedComponentPreservesEveryCube() throws IOException {
        var rotation = new Quaterniond();
        var source = rays(1024, i -> {
            if (i % 2 == 0) {
                rotation.rotateX(22.5 * RAD);
            } else {
                rotation.rotateY(22.5 * RAD);
            }
            return rotation.getEulerAnglesZYX(new Vector3d()).div(RAD);
        });
        var result = models(PlayerModel.builder(), source);
        assertTrue(result.size() < 1024);
        assertEquals(1024, result.stream().mapToInt(model -> model.getAsJsonArray("elements").size()).sum());
    }

    @Test
    void nestedRotationsKeepAllCornersAndFaceData() throws IOException {
        var source = fixture();
        var modern = models(PlayerModel.builder().rotationMode(RotationMode.FREE), source);
        assertEquals(1, modern.size());
        assertFalse(modern.getFirst().has("display"));
        var baseline = models(PlayerModel.builder(), source);
        assertEquals(1, baseline.size());
        var model = baseline.getFirst();
        assertEquals(Set.of("fixed"), model.getAsJsonObject("display").keySet());
        var angles = vector(model.getAsJsonObject("display").getAsJsonObject("fixed").getAsJsonArray("rotation")).mul(RAD);
        var fixed = new Quaterniond().rotationXYZ(angles.x, angles.y, angles.z);
        var elements = model.getAsJsonArray("elements");
        assertEquals(3, elements.size());
        for (int i = 0; i < elements.size(); i++) {
            var cube = elements.get(i).getAsJsonObject();
            var original = modern.getFirst().getAsJsonArray("elements").get(i).getAsJsonObject();
            assertEquals(original.get("faces"), cube.get("faces"));
            var face = cube.getAsJsonObject("faces").getAsJsonObject("north");
            assertEquals(i < 2, face.has("tintindex"));
            assertEquals(90, face.get("rotation").getAsInt());
            var relative = new Quaterniond();
            var center = vector(cube.getAsJsonArray("from")).lerp(vector(cube.getAsJsonArray("to")), 0.5);
            if (cube.has("rotation")) {
                var rotation = cube.getAsJsonObject("rotation");
                assertEquals("z", rotation.get("axis").getAsString());
                double angle = rotation.get("angle").getAsDouble();
                assertTrue(Set.of(-45.0, 45.0).contains(angle));
                relative.rotateZ(angle * RAD);
                assertEquals(0, center.distance(vector(rotation.getAsJsonArray("origin"))), 1e-9);
            }
            var nativeRotation = original.getAsJsonObject("rotation");
            var xyz = new Quaterniond().rotationZYX(
                nativeRotation.get("z").getAsDouble() * RAD,
                nativeRotation.get("y").getAsDouble() * RAD,
                nativeRotation.get("x").getAsDouble() * RAD
            );
            var pivot = vector(nativeRotation.getAsJsonArray("origin"));
            for (int corner = 0; corner < 8; corner++) {
                var actual = corner(cube, corner).sub(center).rotate(relative).add(center).sub(8, 8, 8).rotate(fixed);
                var expected = corner(original, corner).sub(pivot).rotate(xyz).add(pivot).sub(8, 8, 8);
                assertEquals(0, expected.distance(actual), 1e-8);
            }
        }
    }

    @Test
    void displayContextsPreserveGroupRotationAndPackOrder() throws Exception {
        var source = fixture().toString().getBytes(StandardCharsets.UTF_8);
        var asset = ResourceKey.parse("example:crest");
        var builder = PlayerModel.builder().targetVersion("1.21.11").obfuscate(true).equipment(asset, source);
        assertThrows(IllegalArgumentException.class, builder::displayContexts);
        assertThrows(IllegalArgumentException.class, () -> builder.displayContexts(DisplayContext.FIXED, DisplayContext.NONE));
        var selected = EnumSet.complementOf(EnumSet.of(DisplayContext.NONE));
        var input = selected.toArray(DisplayContext[]::new);
        builder.displayContexts(input);
        input[0] = DisplayContext.NONE;
        var legacy = builder.build();
        PlayerModelTest.closed(legacy);
        var display = PlayerModelTest.resolved(legacy).values().stream()
            .filter(model -> model.has("display")).findFirst().orElseThrow().getAsJsonObject("display");
        var expectedKeys = Set.of(
            "firstperson_lefthand",
            "firstperson_righthand",
            "thirdperson_lefthand",
            "thirdperson_righthand",
            "head",
            "gui",
            "ground",
            "fixed",
            "on_shelf"
        );
        assertEquals(expectedKeys, display.keySet());
        var fixed = vector(display.getAsJsonObject("fixed").getAsJsonArray("rotation"));
        assertTrue(Math.abs(fixed.y) > 1 && Math.abs(fixed.z) > 1);
        for (var key : display.keySet()) {
            var angles = vector(display.getAsJsonObject(key).getAsJsonArray("rotation"));
            if (key.endsWith("_lefthand")) angles.mul(1, -1, -1);
            assertEquals(0, fixed.distance(angles), 1e-9, key);
        }
        var reversed = List.copyOf(selected).reversed().toArray(DisplayContext[]::new);
        assertEquals(PlayerModelTest.fingerprint(legacy), PlayerModelTest.fingerprint(builder.displayContexts(reversed).build()));
        var free = builder.rotationMode(RotationMode.FREE).build();
        PlayerModelTest.closed(free);
        var data = EquipmentData.of(asset, EquipmentSlot.HEAD);
        assertEquals(legacy.equipment(data).parts(), free.equipment(data).parts());
        assertTrue(PlayerModelTest.resolved(free).values().stream().noneMatch(model -> model.has("display")));

        var gui = builder.rotationMode(RotationMode.LEGACY).displayContexts(DisplayContext.GUI).obfuscate(false).build();
        var file = gui.resources().stream()
            .filter(entry -> entry.path().contains("/models/") && AssetReader.json(entry.bytes()).has("display"))
            .findFirst().orElseThrow();
        assertEquals(Set.of("gui"), AssetReader.json(file.bytes()).getAsJsonObject("display").keySet());
        assertTrue(file.path().endsWith("/" + PackBuilder.digest("SHA-256", file.bytes()) + ".json"));
    }

    private static Vector3d corner(JsonObject cube, int bits) {
        var point = new Vector3d();
        for (int axis = 0; axis < 3; axis++) {
            var coordinates = cube.getAsJsonArray((bits & (1 << axis)) == 0 ? "from" : "to");
            point.setComponent(axis, coordinates.get(axis).getAsDouble());
        }
        return point;
    }

    private static Vector3d vector(JsonArray array) {
        return new Vector3d(array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble());
    }
}
