package io.github.toxicity188.playermodel;

import com.google.gson.JsonElement;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class PlayerModelTest {
    private static final PlayerModel MODEL = PlayerModel.builder().build();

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
        assertEquals(768, head.colors().size());
        assertEquals(0x123456, head.colors().getFirst());
        assertEquals(0x987654, head.colors().get(1));
        assertEquals(0x111111, head.colors().get(64));
        assertEquals(0xABCDEF, head.colors().get(384));
        assertEquals(List.of(1f, 2f, 0f), head.floats().subList(0, 3));
        assertTrue(head.flags().isEmpty());
        var slim = MODEL.skin(image, SkinType.SLIM, Set.of(SkinLayer.LEFT_SLEEVE));
        assertEquals(0f, slim.part(PlayerLimb.HEAD).floats().getFirst());
        assertEquals(0xAAAAAA, slim.part(PlayerLimb.LEFT_ARM).colors().get(18));
        assertEquals(192, slim.part(PlayerLimb.LEFT_ARM).colors().size());
        assertEquals(224, classic.part(PlayerLimb.LEFT_ARM).colors().size());
        assertEquals(22.5, PlayerLimb.HEAD.y());
        assertEquals(-5, PlayerLimb.LEFT_FOREARM.x());
        assertEquals(5.625, PlayerLimb.RIGHT_FORELEG.y());
        var binary = PlayerModel.builder().binaryOverlays(true).build().skin(image, SkinType.CLASSIC);
        assertEquals(List.of(true, true, false), binary.part(PlayerLimb.HEAD).flags().subList(0, 3));
        assertTrue(binary.part(PlayerLimb.HEAD).floats().isEmpty());
        assertThrows(UnsupportedOperationException.class, classic.parts()::clear);
    }

    @Test
    void legacyAndOwnership() {
        var legacy = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        legacy.setRGB(47, 20, 0xFF112233);
        var arm = MODEL.skin(legacy, SkinType.CLASSIC).part(PlayerLimb.LEFT_ARM);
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

    static void closed(PlayerModel model) {
        var paths = model.resources().stream().map(PackResource::path).collect(Collectors.toCollection(HashSet::new));
        assertEquals(paths.size(), model.resources().size());
        for (var file : model.resources()) {
            if (!file.path().endsWith(".json")) continue;
            var json = Inputs.json(file.bytes());
            if (file.path().contains("/items/")) checkItem(json.get("model"), paths);
            else {
                var textures = json.getAsJsonObject("textures");
                for (var texture : textures.entrySet()) {
                    var key = ResourceKey.parse(texture.getValue().getAsString());
                    assertTrue(paths.contains("assets/" + key.namespace() + "/textures/" + key.path() + ".png"));
                }
                for (var cube : json.getAsJsonArray("elements")) {
                    for (var face : cube.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                        assertTrue(textures.has(face.getValue().getAsJsonObject().get("texture").getAsString().substring(1)));
                    }
                }
            }
        }
    }

    private static void checkItem(JsonElement element, Set<String> paths) {
        if (element.isJsonArray()) element.getAsJsonArray().forEach(child -> checkItem(child, paths));
        if (!element.isJsonObject()) return;
        var object = element.getAsJsonObject();
        if (object.has("type") && object.get("type").getAsString().equals("minecraft:model")) {
            var key = ResourceKey.parse(object.get("model").getAsString());
            assertTrue(paths.contains("assets/" + key.namespace() + "/models/" + key.path() + ".json"));
        }
        object.entrySet().forEach(entry -> checkItem(entry.getValue(), paths));
    }
}
