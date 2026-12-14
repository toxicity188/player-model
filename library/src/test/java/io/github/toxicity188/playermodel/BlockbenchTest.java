package io.github.toxicity188.playermodel;

import com.google.gson.JsonObject;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.internal.Inputs;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.List;

import static io.github.toxicity188.playermodel.pack.Pack.object;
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
        var builder = PlayerModel.builder().equipmentDirectory(examples);
        try (var input = Files.newInputStream(templateFile)) {
            builder.equipment(template, input);
        }
        var model = builder.build();
        var other = PlayerModel.builder().equipment(template, Files.readAllBytes(templateFile))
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
        assertEquals("8f7bd3b8de4c29f2fd7f0ff79c768a3602affb9e21dc580fe14355a9f06c443d", PlayerModelTest.fingerprint(model));
        var chest = EquipmentData.builder().slot(EquipmentSlot.CHEST).asset(ID);
        var parts = model.equipment(chest.build());
        assertSame(parts, model.equipment(chest.build()));
        assertNotNull(parts.part(PlayerLimb.LEFT_ARM));
        assertNull(parts.part(PlayerLimb.RIGHT_ARM));
        assertEquals(List.of("example:knight"), requireNonNull(parts.part(PlayerLimb.CHEST)).strings());
        assertEquals(List.of("second:knight"), requireNonNull(model.equipment(chest.asset(template).build()).part(PlayerLimb.CHEST)).strings());
        assertThrows(IllegalArgumentException.class, () -> model.equipment(chest.trim(ID, ID).build()));
        assertThrows(IllegalArgumentException.class, () -> builder.equipmentDirectory(examples).build());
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
    void inlineAndReferencedGroupsProduceTheSamePack(@TempDir Path root) throws IOException, NoSuchAlgorithmException {
        var folder = Files.createDirectories(root.resolve("assets/acme/equipment"));
        Files.write(folder.resolve("a.png"), Inputs.png(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB)));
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
    void nestedRotationAndRelativePng(@TempDir Path root) throws IOException {
        var folder = Files.createDirectories(root.resolve("assets/acme/equipment/nested"));
        Files.write(folder.resolve("a.png"), Inputs.png(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB)));
        var path = folder.resolve("helm.bbmodel");
        var json = model("a.png");
        Files.writeString(path, json.toString());
        var builder = PlayerModel.builder().equipmentDirectory(root);
        var snapshot = builder.build();
        var cube = snapshot.resources().stream().filter(file -> file.path().contains("/models/"))
            .map(file -> Inputs.json(file.bytes()).getAsJsonArray("elements").get(0).getAsJsonObject())
            .filter(element -> element.has("rotation")).findFirst().orElseThrow();
        assertEquals(90, cube.getAsJsonObject("rotation").get("z").getAsDouble(), 1e-7);
        assertEquals(8, cube.getAsJsonObject("rotation").getAsJsonArray("origin").get(0).getAsDouble(), 1e-7);
        assertEquals(8, cube.getAsJsonArray("from").get(1).getAsDouble(), 1e-7);
        var face = cube.getAsJsonObject("faces").getAsJsonObject("north");
        assertEquals(90, face.get("rotation").getAsInt());
        assertEquals(0, face.get("tintindex").getAsInt());
        assertEquals(6, face.getAsJsonArray("uv").get(3).getAsDouble());
        var baseline = builder.targetVersion("1.21.4").build();
        var fixed = baseline.resources().stream().filter(file -> file.path().contains("/models/"))
            .map(file -> Inputs.json(file.bytes())).filter(model -> model.has("display")).findFirst().orElseThrow();
        assertEquals(90, fixed.getAsJsonObject("display").getAsJsonObject("fixed").getAsJsonArray("rotation").get(2).getAsDouble(), 1e-7);
        var unrotated = fixed.getAsJsonArray("elements").get(0).getAsJsonObject();
        assertFalse(unrotated.has("rotation"));
        assertEquals(8, unrotated.getAsJsonArray("from").get(0).getAsDouble(), 1e-7);
        builder.targetVersion("26.4");
        Files.writeString(path, json.toString().replace("[0,0,90]", "[30,90,50]"));
        var rotation = builder.build().resources().stream().filter(file -> file.path().contains("/models/"))
            .map(file -> Inputs.json(file.bytes()).getAsJsonArray("elements").get(0).getAsJsonObject())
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
