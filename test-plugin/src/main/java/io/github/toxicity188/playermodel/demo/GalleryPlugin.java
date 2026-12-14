package io.github.toxicity188.playermodel.demo;

import com.sun.net.httpserver.HttpServer;
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.Wing;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;
import io.github.toxicity188.playermodel.vanilla.VanillaAssets;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.WeatherType;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;

/**
 * Disposable loopback-only Paper gallery.
 */
public final class GalleryPlugin extends JavaPlugin implements Listener {
    private final List<Entity> displays = new ArrayList<>();
    private final Set<UUID> ready = new HashSet<>();
    private final UUID packId = UUID.fromString("a6b7ebbd-4485-4130-9291-142298fd7b79");
    private HttpServer host;
    private PlayerModel model;
    private PlayerModel baseline;
    private CompiledParts classic;
    private CompiledParts slim;
    private CompiledParts bare;
    private byte[] hash;
    private Runnable closeReference = () -> {};
    private String current = "gallery";

    @Override
    public void onEnable() {
        try {
            var version = "26.4";
            var cache = getDataFolder().toPath();
            var local = cache.resolve(version + ".jar");
            var assets = Files.exists(local) ? VanillaAssets.fromJar(version, local) : VanillaAssets.download(version, cache);
            var builder = PlayerModel.builder().targetVersion(version).vanillaAssets(assets);
            try (var input = Objects.requireNonNull(getResource("knight.bbmodel"))) {
                var data = input.readAllBytes();
                builder.equipment(ResourceKey.parse("example:knight"), data);
                builder.equipment(ResourceKey.parse("second:knight"), data);
            }
            try (var input = Objects.requireNonNull(getResource("rotations.bbmodel"))) {
                var data = input.readAllBytes();
                var crest = ResourceKey.parse("example:crest");
                builder.equipment(crest, data);
                baseline = PlayerModel.builder().namespace("baseline").targetVersion("1.21.4").equipment(crest, data).build();
            }
            var knight = ResourceKey.parse("example:knight");
            var jade = ResourceKey.parse("example:jade");
            var border = ResourceKey.parse("example:border");
            var texture = pattern(false);
            var trim = pattern(true);
            for (var slot : EquipmentSlot.values()) {
                builder.texture(knight, slot, jade, 0, texture);
                builder.trimTexture(knight, slot, border, 0, trim);
            }
            model = builder.build();
            var skin = fixture();
            classic = model.skin(skin, SkinType.CLASSIC);
            slim = model.skin(skin, SkinType.SLIM);
            bare = model.skin(skin, SkinType.CLASSIC, Set.of());
            host = HttpServer.create(new InetSocketAddress("127.0.0.1", 25585), 0);
            var skinBytes = new ByteArrayOutputStream();
            ImageIO.write(skin, "png", skinBytes);
            host.createContext("/skin.png", exchange -> {
                try (exchange) {
                    exchange.sendResponseHeaders(200, skinBytes.size());
                    skinBytes.writeTo(exchange.getResponseBody());
                }
            });
            host.start();
            getServer().getPluginManager().registerEvents(this, this);
            registerCommand("playermodeltest", (source, args) -> command(source.getSender(), args));
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Cannot start gallery", e);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    private static byte[] pattern(boolean overlay) throws IOException {
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int edge = Math.min(Math.min(x, 15 - x), Math.min(y, 15 - y));
                if (overlay) {
                    if (edge < 2) image.setRGB(x, y, edge == 0 ? 0xFF606060 : 0xFFE0E0E0);
                } else {
                    image.setRGB(x, y, (x + y) % 4 == 0 ? 0xFF138879 : 0xFF095459);
                }
            }
        }
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private void publishPack() throws IOException, NoSuchAlgorithmException {
        if (hash != null) return;
        var format = "[104,0]";
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            var meta = "{\"pack\":{\"description\":\"PlayerModel\",\"min_format\":" + format + ",\"max_format\":" + format + "}}";
            add(zip, "pack.mcmeta", meta.getBytes(StandardCharsets.UTF_8));
            for (var entry : model.resources()) add(zip, entry.path(), entry.bytes());
            for (var entry : baseline.resources()) add(zip, entry.path(), entry.bytes());
            var reference = getDataFolder().toPath().resolveSibling("BetterModel/build.zip");
            if (Bukkit.getPluginManager().isPluginEnabled("BetterModel")) {
                if (!Files.isRegularFile(reference)) throw new IOException("BetterModel pack is not ready");
                try (var archive = new ZipFile(reference.toFile())) {
                    for (var entry : archive.stream().filter(e -> !e.isDirectory() && e.getName().startsWith("assets/bettermodel/"))
                        .sorted(Comparator.comparing(ZipEntry::getName)).toList()) {
                        try (var stream = archive.getInputStream(entry)) {
                            add(zip, entry.getName(), stream.readAllBytes());
                        }
                    }
                }
            }
        }
        var pack = bytes.toByteArray();
        hash = MessageDigest.getInstance("SHA-1").digest(pack);
        getLogger().info("Gallery SHA-1 " + HexFormat.of().formatHex(hash));
        host.createContext("/gallery.zip", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, pack.length);
                exchange.getResponseBody().write(pack);
            }
        });
    }

    private static void add(ZipOutputStream zip, String path, byte[] bytes) throws IOException {
        var entry = new ZipEntry(path);
        entry.setTime(0);
        zip.putNextEntry(entry);
        zip.write(bytes);
        zip.closeEntry();
    }

    @EventHandler
    public void status(PlayerResourcePackStatusEvent event) {
        if (!event.getID().equals(packId)) return;
        var id = event.getPlayer().getUniqueId();
        if (event.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) ready.add(id);
        else ready.remove(id);
        getLogger().info("Gallery pack " + event.getStatus());
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        ready.remove(event.getPlayer().getUniqueId());
    }

    private void command(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player) || player.getAddress() == null || !player.getAddress().getAddress().isLoopbackAddress()) return;
        var action = args.length == 0 ? "gallery" : args[0];
        if (action.equals("pack")) {
            try {
                publishPack();
            } catch (Exception e) {
                getLogger().log(Level.WARNING, "Pack generation failed", e);
                player.sendMessage("Pack unavailable, check the server log.");
                return;
            }
            ready.remove(player.getUniqueId());
            player.setResourcePack(packId, "http://127.0.0.1:25585/gallery.zip", hash, Component.text("Load gallery"), false);
            return;
        }
        if (action.equals("clear")) {
            clear();
            return;
        }
        if (!ready.contains(player.getUniqueId())) {
            player.sendMessage("Load the pack first with /playermodeltest pack");
            return;
        }
        if (action.equals("camera")) {
            camera(player, args.length > 1 ? args[1] : "front");
            return;
        }
        if (action.equals("pose") && args.length > 1) action = args[1];
        if (!Set.of(
            "gallery",
            "reference",
            "vanilla",
            "elytra",
            "classic",
            "slim",
            "bare",
            "joint",
            "empty",
            "materials",
            "materials2",
            "dye",
            "trim",
            "custom",
            "native",
            "wings",
            "folded",
            "spread",
            "knight",
            "knight_joint",
            "knight_control",
            "knight_jade",
            "knight_gold",
            "knight_redstone",
            "rotation_fixed",
            "rotation_xyz",
            "second",
            "red",
            "blue",
            "leather",
            "iron",
            "diamond",
            "netherite",
            "copper",
            "gold",
            "chainmail",
            "turtle_scute",
            "sentry",
            "spire",
            "glint",
            "skull",
            "pumpkin"
        ).contains(action)) {
            player.sendMessage("Use gallery, pose <name>, camera <view>, pack or clear.");
            return;
        }
        clear();
        current = action;
        player.setGameMode(GameMode.SPECTATOR);
        player.setPlayerTime(6000, false);
        player.setPlayerWeather(WeatherType.CLEAR);
        var world = player.getWorld();
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                world.getBlockAt(x, 99, z).setType(Material.SMOOTH_QUARTZ, false);
                if (Math.abs(z) == 8 || Math.abs(x) == 8) {
                    for (int y = 100; y < 106; y++) world.getBlockAt(x, y, z).setType(Material.GRAY_CONCRETE, false);
                }
            }
        }
        camera(player, "front");
        var base = new Location(world, 0, 100, 0);
        var scenes = switch (action) {
            case "gallery" -> List.of("classic", "slim", "bare");
            case "materials" -> List.of("iron", "diamond", "netherite", "gold");
            case "materials2" -> List.of("copper", "chainmail", "leather", "turtle_scute");
            case "dye" -> List.of("leather", "red", "blue");
            case "trim" -> List.of("sentry", "spire", "glint");
            case "custom" -> List.of("knight", "second", "joint");
            case "wings" -> List.of("folded", "spread");
            case "native" -> List.of("pumpkin", "skull", "glint");
            case "reference" -> List.of("classic", "bettermodel");
            case "vanilla" -> List.of("diamond", "native_armor");
            case "elytra" -> List.of("folded", "native_wings");
            default -> List.of(action);
        };
        for (int i = 0; i < scenes.size(); i++) {
            var location = base.clone().add((2 * i + 1 - scenes.size()) * (action.equals("wings") ? 1.25 : 0.68), 0, 0);
            show(player, location, scenes.get(i));
        }
        getLogger().info("Gallery scene " + current + " displays " + displays.size());
    }

    private void camera(Player player, String view) {
        double distance = current.startsWith("materials") || current.equals("wings") ? 2.65 : 2.12;
        if (view.equals("close")) distance = 1.65;
        int yaw = switch (view) {
            case "back" -> 0;
            case "side" -> 90;
            default -> 180;
        };
        double angle = Math.toRadians(yaw);
        player.teleport(new Location(
            player.getWorld(),
            distance * Math.sin(angle),
            101 - player.getEyeHeight(),
            -distance * Math.cos(angle),
            yaw,
            0
        ));
    }

    private void show(Player player, Location base, String scene) {
        if (scene.startsWith("native_")) {
            displays.add(base.getWorld().spawn(base, Mannequin.class, mannequin -> {
                mannequin.setPersistent(false);
                mannequin.setImmovable(true);
                mannequin.setDescription(null);
                mannequin.setAI(false);
                var equipment = mannequin.getEquipment();
                if (scene.equals("native_wings")) {
                    equipment.setChestplate(new ItemStack(Material.ELYTRA));
                } else {
                    equipment.setHelmet(new ItemStack(Material.DIAMOND_HELMET));
                    equipment.setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
                    equipment.setLeggings(new ItemStack(Material.DIAMOND_LEGGINGS));
                    equipment.setBoots(new ItemStack(Material.DIAMOND_BOOTS));
                }
            }));
            return;
        }
        if (scene.equals("bettermodel")) {
            if (Bukkit.getPluginManager().isPluginEnabled("BetterModel")) closeReference = Reference.show(player, base);
            else player.sendMessage("BetterModel unavailable");
            return;
        }
        var skin = scene.equals("bare") ? bare : scene.equals("slim") ? slim : classic;
        boolean bent = scene.equals("joint") || scene.equals("knight_joint");
        render(base, skin, bent, false);
        if (scene.equals("rotation_fixed") || scene.equals("rotation_xyz")) {
            var source = scene.equals("rotation_fixed") ? baseline : model;
            var crest = EquipmentData.builder().asset(ResourceKey.parse("example:crest"))
                .slot(EquipmentSlot.HEAD).color(0xE62735).build();
            render(base, source.equipment(crest), false, false);
            return;
        }
        if (Set.of("classic", "slim", "bare", "joint", "empty").contains(scene)) return;
        if (scene.equals("pumpkin") || scene.equals("skull")) {
            boolean skull = scene.equals("skull");
            display(
                base.clone().add(0, (skull ? 30.8 : 26.25) / 16, 0),
                new ItemStack(skull ? Material.SKELETON_SKULL : Material.CARVED_PUMPKIN),
                new Quaternionf().rotateY(skull ? (float) Math.PI : 0),
                ItemDisplay.ItemDisplayTransform.HEAD
            );
            return;
        }
        if (scene.equals("folded") || scene.equals("spread")) {
            var wings = model.equipment(EquipmentData.builder().asset(ResourceKey.parse("elytra")).slot(EquipmentSlot.CHEST).build());
            wings.wings().forEach((wing, data) -> {
                int side = wing == Wing.LEFT ? 1 : -1;
                float roll = (float) Math.toRadians(scene.equals("folded") ? 15 : 65);
                display(
                    base.clone().add(side * 4.6875 / 16, 22.5 / 16, -1.875 / 16),
                    item(data, true),
                    new Quaternionf().rotateZ(side * roll).rotateX((float) Math.toRadians(15)),
                    ItemDisplay.ItemDisplayTransform.FIXED,
                    0.9375f
                );
            });
            return;
        }
        var asset = switch (scene) {
            case "red", "blue" -> "leather";
            case "knight", "knight_joint", "knight_jade", "knight_gold", "knight_redstone" -> "example:knight";
            case "second", "knight_control" -> "second:knight";
            case "sentry", "glint" -> "netherite";
            case "spire" -> "diamond";
            default -> scene;
        };
        for (var slot : EquipmentSlot.values()) {
            if (scene.equals("turtle_scute") && slot != EquipmentSlot.HEAD) continue;
            var data = EquipmentData.builder().asset(ResourceKey.parse(asset)).slot(slot);
            switch (scene) {
                case "red", "knight", "knight_control", "knight_joint" -> data.color(0xE62735);
                case "knight_jade", "knight_gold", "knight_redstone" -> {
                    data.color(0xE62735).texture(ResourceKey.parse("example:jade"));
                    if (!scene.equals("knight_jade")) {
                        var palette = scene.equals("knight_gold") ? "gold" : "redstone";
                        data.trim(ResourceKey.parse("example:border"), ResourceKey.parse(palette));
                    }
                }
                case "blue", "second" -> data.color(0x2868ED);
                case "sentry", "glint" -> data.trim(ResourceKey.parse("sentry"), ResourceKey.parse("gold"));
                case "spire" -> data.trim(ResourceKey.parse("spire"), ResourceKey.parse("redstone"));
            }
            render(base, model.equipment(data.build()), bent, scene.equals("glint") && slot == EquipmentSlot.CHEST);
        }
    }

    private void render(Location base, CompiledParts parts, boolean bent, boolean glint) {
        parts.parts().forEach((limb, data) -> {
            var rotation = new Quaternionf();
            if (bent && limb.name().contains("FORE")) rotation.rotateX(limb.name().endsWith("ARM") ? -1.5707964f : 1.5707964f);
            display(base.clone().add(-limb.x() / 16, limb.y() / 16, 0), item(data, glint), rotation, ItemDisplay.ItemDisplayTransform.FIXED);
        });
    }

    private static ItemStack item(ModelData data, boolean glint) {
        var item = new ItemStack(Material.PAPER);
        item.editMeta(meta -> {
            meta.setItemModel(NamespacedKey.fromString(data.itemModel().toString()));
            var cmd = meta.getCustomModelDataComponent();
            cmd.setStrings(data.strings());
            cmd.setColors(data.colors().stream().map(Color::fromRGB).toList());
            cmd.setFloats(data.floats());
            cmd.setFlags(data.flags());
            meta.setCustomModelDataComponent(cmd);
            meta.setEnchantmentGlintOverride(glint);
        });
        return item;
    }

    private void display(Location location, ItemStack item, Quaternionf rotation, ItemDisplay.ItemDisplayTransform context) {
        float scale = switch (item.getType()) {
            case CARVED_PUMPKIN -> 0.59f;
            case SKELETON_SKULL -> 1.18f;
            default -> 1;
        };
        display(location, item, rotation, context, scale);
    }

    private void display(Location location, ItemStack item, Quaternionf rotation, ItemDisplay.ItemDisplayTransform context, float scale) {
        displays.add(location.getWorld().spawn(location, ItemDisplay.class, display -> {
            display.setPersistent(false);
            display.setBrightness(new Display.Brightness(15, 15));
            display.setItemStack(item);
            display.setItemDisplayTransform(context);
            display.setTransformation(new Transformation(new Vector3f(), rotation, new Vector3f(scale), new Quaternionf()));
        }));
    }

    private static BufferedImage fixture() {
        var image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                image.setRGB(x, y, pixel(x, y));
            }
        }
        return image;
    }

    private static int pixel(int x, int y) {
        if (y < 16 ? x >= 32 : y >= 32 && (y < 48 || x < 16 || x >= 48)) {
            return y % 6 == 3 ? 0xFFF5BE43 : x % 8 == 0 ? 0x80FFFFFF : 0;
        }
        if (y < 10) return 0xFF53301E;
        if (y == 12 && (x == 9 || x == 14)) return 0xFF131325;
        if (x == 11 && y == 14) return 0xFF952E43;
        if (y < 16) return 0xFFE9A875;
        int color = y < 32 ? (x < 16 ? 0xFF334589 : x < 40 ? 0xFF218E99 : 0xFFCD5038)
            : x < 32 ? 0xFF433269 : 0xFF398963;
        return (x + y) % 7 == 0 ? color ^ 0x171717 : color;
    }

    private void clear() {
        displays.forEach(Entity::remove);
        displays.clear();
        closeReference.run();
        closeReference = () -> {};
    }

    @Override
    public void onDisable() {
        clear();
        if (host != null) host.stop(0);
    }
}
