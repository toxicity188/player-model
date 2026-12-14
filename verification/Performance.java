import com.sun.management.ThreadMXBean;
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;
import io.github.toxicity188.playermodel.vanilla.VanillaAssets;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

// Run from the repository root on JDK 21 with the library and its runtime dependencies.
final class Performance {
    private static final ThreadMXBean THREADS = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static volatile Object sink;

    public static void main(String[] args) throws Exception {
        var skin = measure("skin", PlayerModel.builder());
        var image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 4096; i++) image.setRGB(i % 64, i / 64, i * 0x9E3779B9);
        time("classic", 1000, () -> skin.skin(image, SkinType.CLASSIC));
        var binary = PlayerModel.builder().binaryOverlays(true).build();
        time("slim binary", 1000, () -> binary.skin(image, SkinType.SLIM));

        var builder = PlayerModel.builder().targetVersion("26.4")
            .vanillaAssets(VanillaAssets.fromJar("26.4", Path.of(".gradle/research/26.4.jar")))
            .equipmentDirectory(Path.of("examples"))
            .equipment(ResourceKey.parse("second:knight"), Files.readAllBytes(Path.of("examples/template.bbmodel")));
        var root = Path.of("test-plugin/src/main/resources/assets/rpg/equipment");
        var dusk = ResourceKey.parse("rpg:dusk");
        var pattern = ResourceKey.parse("rpg:filigree");
        for (var name : List.of("aegis", "ranger", "arcanist")) {
            var asset = ResourceKey.parse("rpg:" + name);
            builder.equipment(asset, Files.readAllBytes(root.resolve(name + ".bbmodel")));
            var texture = Files.readAllBytes(root.resolve(name + "_dusk.png"));
            var mask = Files.readAllBytes(root.resolve(name + "_trim.png"));
            for (var slot : EquipmentSlot.values()) {
                builder.texture(asset, slot, dusk, 0, texture).trimTexture(asset, slot, pattern, 0, mask);
            }
        }
        var model = measure("mixed", builder);
        var chest = EquipmentSlot.CHEST;
        var gold = ResourceKey.parse("gold");
        var plain = new EquipmentData(chest, gold, null, null, null);
        var trim = new EquipmentData(chest, gold, null, ResourceKey.parse("sentry"), gold);
        var custom = new EquipmentData(chest, ResourceKey.parse("rpg:aegis"), 0x773344, pattern, gold, dusk);
        time("default", 100000, () -> model.equipment(plain));
        time("gold trim", 50000, () -> model.equipment(trim));
        time("custom", 50000, () -> model.equipment(custom));

        // Hold alpha and pixel traversal constant while varying Integer cache hits.
        for (int value : List.of(127, 128)) {
            for (int i = 0; i < 4096; i++) image.setRGB(i % 64, i / 64, (i << 24) | value);
            time("classic RGB " + value, 1000, () -> skin.skin(image, SkinType.CLASSIC));
        }
    }

    private static PlayerModel measure(String name, PlayerModel.Builder builder) throws Exception {
        time(name + " build", 1, builder::build);
        var calls = new HashMap<String, Integer>();
        var model = builder.naming(path -> {
            calls.merge(path, 1, Integer::sum);
            return path;
        }).build();
        int models = 0;
        int writes = 0;
        int textures = 0;
        int raw = 0;
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            for (var resource : model.resources()) {
                var path = resource.path();
                if (path.contains("/models/")) {
                    models++;
                    writes += calls.get(path.substring(path.indexOf("player/"), path.length() - 5));
                }
                if (path.endsWith(".png")) textures++;
                var data = resource.bytes();
                raw += data.length;
                var entry = new ZipEntry(path);
                entry.setTime(946684800000L);
                zip.putNextEntry(entry);
                zip.write(data);
                zip.closeEntry();
            }
        }
        System.out.printf("%s models=%d writes=%d png=%d raw=%d zip=%d%n", name, models, writes, textures, raw, bytes.size());
        return model;
    }

    private static void time(String name, int count, Supplier<?> operation) {
        var nanos = new long[9];
        var allocated = new long[9];
        for (int round = -5; round < nanos.length; round++) {
            long before = THREADS.getCurrentThreadAllocatedBytes();
            long start = System.nanoTime();
            for (int i = 0; i < count; i++) sink = operation.get();
            if (round >= 0) {
                nanos[round] = (System.nanoTime() - start) / count;
                allocated[round] = (THREADS.getCurrentThreadAllocatedBytes() - before) / count;
            }
        }
        Arrays.sort(nanos);
        Arrays.sort(allocated);
        System.out.printf("%s %d ns/op %d B/op%n", name, nanos[4], allocated[4]);
    }
}
