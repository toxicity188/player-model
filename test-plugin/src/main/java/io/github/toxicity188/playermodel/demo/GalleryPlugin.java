/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo;

import com.sun.net.httpserver.HttpServer;
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.demo.integration.Integration;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.DisplayContext;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.RotationMode;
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
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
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
    /** Model pixels in one block when converting rig pivots to display positions. */
    public static final int PIXELS_PER_BLOCK = 16;
    /** Scale that fits vanilla wing geometry to the player rig. */
    public static final float WING_SCALE = 15f / PIXELS_PER_BLOCK;
    /** Scale applied to a carved pumpkin in the native head display context. */
    public static final float HAT_SCALE = 0.59f;
    /** Scale applied to a skeleton skull in the native head display context. */
    public static final float SKULL_SCALE = 1.18f;
    /** Fixed block and sky light levels for comparable display captures. */
    public static final int FULL_BRIGHTNESS = 15;
    /** Width and maximum height in pixels of gallery skins and capes. */
    public static final int IMAGE_SIZE = 64;
    /** Height in pixels of rectangular capes and legacy skins. */
    public static final int SHORT_HEIGHT = 32;

    /** Loopback interface shared by the pack and texture endpoints. */
    private static final String HOST = "127.0.0.1";
    /** Local HTTP port used by the gallery verification scripts. */
    private static final int PORT = 25585;
    /** Origin advertised to the local client for all gallery resources. */
    public static final String BASE_URL = "http://" + HOST + ":" + PORT;
    /** Path of the static gallery pack on the local server. */
    private static final String PACK_PATH = "/gallery.zip";
    /** Skin texture path used by the BetterModel reference profile. */
    static final String SKIN_PATH = "/skin.png";
    /** Cape texture path used by the BetterModel reference profile. */
    static final String CAPE_PATH = "/cape.png";

    /** Distance in blocks from the gallery center to the perimeter walls. */
    private static final int ROOM_RADIUS = 8;
    /** World Y coordinate of the models' feet, just above the floor. */
    private static final int BASE_Y = 100;
    /** Width of one cape face and its adjacent edge in texture pixels. */
    private static final int CAPE_PANEL_WIDTH = 11;
    /** Number of texture rows occupied by the cape and its top edge. */
    private static final int CAPE_ROWS = 17;
    /** Red RGB dye shared by the crest and leather samples. */
    private static final int RED_DYE = 0xE62735;
    /** Elbow and knee bend in radians for the joint alignment scene. */
    private static final float JOINT_BEND = (float) (Math.PI / 2);

    private static final List<String> RPG = List.of("aegis", "ranger", "arcanist");
    private static final ResourceKey DUSK = ResourceKey.parse("rpg:dusk");
    private static final ResourceKey GOLD = ResourceKey.parse("gold");
    private static final ResourceKey FILIGREE = ResourceKey.parse("rpg:filigree");
    private final List<Entity> displays = new ArrayList<>();
    private final Set<UUID> ready = new HashSet<>();
    private final UUID packId = UUID.fromString("a6b7ebbd-4485-4130-9291-142298fd7b79");
    private HttpServer host;
    private Integration integration;
    private final String version = System.getenv().getOrDefault("PLAYERMODEL_CLIENT", "26.4");
    private PlayerModel model;
    private PlayerModel baseline;
    private CompiledParts baselineSkin;
    private CompiledParts classic;
    private CompiledParts slim;
    private CompiledParts bare;
    private CompiledParts steve;
    private CompiledParts alex;
    private byte[] hash;
    private Runnable closeReference = () -> {};
    private String current = "gallery";

    @Override
    public void onEnable() {
        try {
            var cache = getDataFolder().toPath();
            var local = cache.resolve(version + ".jar");
            var assets = Files.exists(local) ? VanillaAssets.fromJar(version, local) : VanillaAssets.download(version, cache);
            var obfuscate = Boolean.parseBoolean(System.getenv("PLAYERMODEL_OBFUSCATE"));
            var builder = PlayerModel.builder().vanillaAssets(assets).rotationMode(RotationMode.FREE).obfuscate(obfuscate);
            try (var input = Objects.requireNonNull(getResource("rotations.bbmodel"))) {
                var data = input.readAllBytes();
                var crest = ResourceKey.parse("example:crest");
                builder.equipment(crest, data);
                baseline = PlayerModel.builder()
                    .namespace("baseline")
                    .rotationMode(RotationMode.LEGACY)
                    .displayContexts(DisplayContext.FIXED, DisplayContext.THIRD_PERSON_LEFT_HAND)
                    .equipment(crest, data)
                    .obfuscate(obfuscate)
                    .build();
            }
            for (var name : RPG) {
                var key = ResourceKey.of("rpg", name);
                var path = "assets/rpg/equipment/" + name;
                builder.equipment(key, resource(path + ".bbmodel"));
                var dusk = resource(path + "_dusk.png");
                var filigree = resource(path + "_trim.png");
                for (var slot : EquipmentSlot.values()) {
                    builder.texture(key, slot, DUSK, 0, dusk);
                    // Identical artwork isolates the same-material trim palette in the two gold scenes.
                    builder.texture(key, slot, GOLD, 0, dusk);
                    builder.trimTexture(key, slot, FILIGREE, 0, filigree);
                }
            }
            model = builder.build();
            var skin = ImageIO.read(new ByteArrayInputStream(resource("classic.png")));
            classic = model.skin(skin, SkinType.CLASSIC);
            baselineSkin = baseline.skin(skin, SkinType.CLASSIC);
            slim = model.skin(ImageIO.read(new ByteArrayInputStream(resource("slim.png"))), SkinType.SLIM);
            try (var jar = new ZipFile(local.toFile())) {
                var wide = playerSkin(jar, "wide/steve");
                steve = model.skin(wide, SkinType.CLASSIC);
                bare = model.skin(wide, SkinType.CLASSIC, Set.of());
                alex = model.skin(playerSkin(jar, "slim/alex"), SkinType.SLIM);
            }
            host = HttpServer.create(new InetSocketAddress(HOST, PORT), 0);
            var skinBytes = new ByteArrayOutputStream();
            ImageIO.write(skin, "png", skinBytes);
            host.createContext(SKIN_PATH, exchange -> {
                try (exchange) {
                    exchange.sendResponseHeaders(HttpURLConnection.HTTP_OK, skinBytes.size());
                    skinBytes.writeTo(exchange.getResponseBody());
                }
            });
            var capeBytes = new ByteArrayOutputStream();
            ImageIO.write(sampleCape(), "png", capeBytes);
            host.createContext(CAPE_PATH, exchange -> {
                try (exchange) {
                    exchange.sendResponseHeaders(HttpURLConnection.HTTP_OK, capeBytes.size());
                    capeBytes.writeTo(exchange.getResponseBody());
                }
            });
            host.start();
            getServer().getPluginManager().registerEvents(this, this);
            registerCommand("playermodeltest", (source, args) -> command(source.getSender(), args));
            if (Bukkit.getPluginManager().isPluginEnabled("BetterModel")) {
                try {
                    integration = new Integration(this, host, version);
                    registerCommand("pmtest", integration);
                } catch (RuntimeException e) {
                    getLogger().log(Level.SEVERE, "Cannot start /pmtest", e);
                }
            }
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Cannot start gallery", e);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    private byte[] resource(String path) throws IOException {
        try (var input = Objects.requireNonNull(getResource(path), path)) {
            return input.readAllBytes();
        }
    }

    /** Creates an asymmetric RGB fixture shared with the legacy renderer. */
    public static BufferedImage sampleCape() {
        var image = new BufferedImage(IMAGE_SIZE, SHORT_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < CAPE_ROWS; y++) {
            for (int x = 0; x < 2 * CAPE_PANEL_WIDTH; x++) {
                int u = x % CAPE_PANEL_WIDTH;
                int rgb = x < CAPE_PANEL_WIDTH ? 0x176C98 : 0x9B2042;
                if (u == 1 || y == CAPE_ROWS - 1 || y == 1) rgb = 0xFFD754;
                if (u == 3 && y < 9 || y == 8 && u < 7) rgb = 0xF4F4ED;
                image.setRGB(x, y, 0xFF000000 | rgb);
            }
        }
        return image;
    }

    private static BufferedImage playerSkin(ZipFile jar, String name) throws IOException {
        var path = "assets/minecraft/textures/entity/player/" + name + ".png";
        try (var input = jar.getInputStream(Objects.requireNonNull(jar.getEntry(path), path))) {
            return ImageIO.read(input);
        }
    }

    /** Returns metadata for the selected gallery client. */
    public byte[] metadata() {
        var format = switch (version) {
            case "26.3" -> "[97,1]";
            case "26.4" -> "[104,0]";
            default -> throw new IllegalArgumentException("Unsupported gallery client " + version);
        };
        var meta = "{\"pack\":{\"description\":\"PlayerModel\",\"min_format\":" + format + ",\"max_format\":" + format + "}}";
        return meta.getBytes(StandardCharsets.UTF_8);
    }

    private void publishPack() throws IOException, NoSuchAlgorithmException {
        if (hash != null) return;
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            add(zip, "pack.mcmeta", metadata());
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
        host.createContext(PACK_PATH, exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(HttpURLConnection.HTTP_OK, pack.length);
                exchange.getResponseBody().write(pack);
            }
        });
    }

    /** Writes one deterministic ZIP entry without closing the pack. */
    public static void add(ZipOutputStream zip, String path, byte[] bytes) throws IOException {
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
            player.setResourcePack(packId, BASE_URL + PACK_PATH, hash, Component.text("Load gallery"), false);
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
        if (!rpgScene(action) && !Set.of(
            "gallery",
            "rpg",
            "rpg_dusk",
            "rpg_dye",
            "rpg_trim",
            "rpg_slim",
            "overlays",
            "skins",
            "reference",
            "cape_reference",
            "diamond_stride",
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
            "native",
            "wings",
            "folded",
            "spread",
            "rotation_fixed",
            "rotation_left",
            "rotation_xyz",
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
        for (int x = -ROOM_RADIUS; x <= ROOM_RADIUS; x++) {
            for (int z = -ROOM_RADIUS; z <= ROOM_RADIUS; z++) {
                world.getBlockAt(x, BASE_Y - 1, z).setType(Material.SMOOTH_QUARTZ, false);
                if (Math.abs(z) == ROOM_RADIUS || Math.abs(x) == ROOM_RADIUS) {
                    for (int y = BASE_Y; y < BASE_Y + 6; y++) world.getBlockAt(x, y, z).setType(Material.GRAY_CONCRETE, false);
                }
            }
        }
        camera(player, "front");
        var base = new Location(world, 0, BASE_Y, 0);
        var scenes = switch (action) {
            case "gallery", "rpg" -> RPG;
            case "rpg_dusk", "rpg_dye", "rpg_trim", "rpg_slim" -> {
                var suffix = action.substring(3);
                yield RPG.stream().map(name -> name + suffix).toList();
            }
            case "skins" -> List.of("classic", "slim", "steve", "alex");
            case "overlays" -> List.of("steve", "bare");
            case "materials" -> List.of("iron", "diamond", "netherite", "gold");
            case "materials2" -> List.of("copper", "chainmail", "leather", "turtle_scute");
            case "dye" -> List.of("leather", "red", "blue");
            case "trim" -> List.of("sentry", "spire", "glint");
            case "wings" -> List.of("folded", "spread");
            case "native" -> List.of("pumpkin", "skull", "glint");
            case "reference" -> List.of("classic", "bettermodel");
            case "vanilla" -> List.of("diamond", "native_armor");
            case "elytra" -> List.of("folded", "native_wings");
            default -> List.of(action);
        };
        if (action.endsWith("_slots")) {
            var name = action.substring(0, action.indexOf('_'));
            int index = 0;
            for (var slot : EquipmentSlot.values()) {
                armor(base.clone().add((index++ - 1.5) * 1.45, 0, 0), name, slot);
            }
        } else if (motion(action)) {
            if (!Bukkit.getPluginManager().isPluginEnabled("BetterModel")) {
                player.sendMessage("BetterModel unavailable");
                return;
            }
            var asset = action.equals("diamond_stride") ? ResourceKey.parse("diamond")
                : ResourceKey.of("rpg", action.substring(0, action.indexOf('_')));
            var equipment = new EnumMap<EquipmentSlot, CompiledParts>(EquipmentSlot.class);
            for (var slot : EquipmentSlot.values()) {
                equipment.put(slot, model.equipment(EquipmentData.of(asset, slot)));
            }
            var skin = action.contains("_slim_") ? alex : steve;
            closeReference = Reference.animate(player, base, action, compose(skin, equipment), getLogger());
            return;
        } else {
            for (int i = 0; i < scenes.size(); i++) {
                var location = base.clone().add((2 * i + 1 - scenes.size()) * (action.equals("wings") ? 1.25 : 0.68), 0, 0);
                show(player, location, scenes.get(i));
            }
        }
        getLogger().info("Gallery scene " + current + " displays " + displays.size());
    }

    private void camera(Player player, String view) {
        boolean wide = current.startsWith("materials") || current.equals("wings")
            || current.endsWith("_slots") || current.equals("skins");
        double distance = wide ? 2.65 : 2.12;
        if (view.equals("preview")) distance = 2.5;
        if (view.equals("close")) distance = 1.65;
        int yaw = switch (view) {
            case "back" -> 0;
            case "side" -> 90;
            case "angle" -> 150;
            default -> 180;
        };
        double angle = Math.toRadians(yaw);
        player.teleport(new Location(
            player.getWorld(),
            distance * Math.sin(angle),
            BASE_Y + 1 - player.getEyeHeight(),
            -distance * Math.cos(angle),
            yaw,
            0
        ));
    }

    private static boolean rpgScene(String scene) {
        var parts = scene.split("_", 2);
        return RPG.contains(parts[0]) && (parts.length == 1 || motion(scene)
            || Set.of("joint", "slots", "slim", "dusk", "dye", "trim", "gold", "darker", "glint", "default").contains(parts[1]));
    }

    private static boolean motion(String scene) {
        return scene.endsWith("_roll") || scene.endsWith("_twist")
            || scene.endsWith("_salute") || scene.endsWith("_stride");
    }

    private void armor(Location base, String scene, EquipmentSlot only) {
        var parts = scene.split("_", 2);
        var asset = ResourceKey.of("rpg", parts[0]);
        var mode = parts.length == 1 ? "default" : parts[1];
        boolean bent = mode.equals("joint");
        var equipment = new EnumMap<EquipmentSlot, CompiledParts>(EquipmentSlot.class);
        for (var slot : EquipmentSlot.values()) {
            if (only != null && only != slot) continue;
            var data = EquipmentData.builder().asset(asset).slot(slot);
            switch (mode) {
                case "dusk" -> data.texture(DUSK);
                case "dye" -> data.color(0xFF3761);
                case "trim" -> data.trim(FILIGREE, ResourceKey.parse("diamond"));
                case "gold" -> data.texture(DUSK).trim(FILIGREE, GOLD);
                case "darker" -> data.texture(GOLD).trim(FILIGREE, GOLD);
            }
            equipment.put(slot, model.equipment(data.build()));
        }
        render(base, mode.equals("slim") ? alex : steve, equipment, bent, mode.equals("glint"));
    }

    private void show(Player player, Location base, String scene) {
        if (rpgScene(scene)) {
            armor(base, scene, null);
            return;
        }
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
        if (scene.equals("bettermodel") || scene.equals("cape_reference")) {
            if (Bukkit.getPluginManager().isPluginEnabled("BetterModel")) {
                closeReference = Reference.show(player, base, scene.equals("cape_reference"));
            }
            else player.sendMessage("BetterModel unavailable");
            return;
        }
        var skin = switch (scene) {
            case "bare" -> bare;
            case "slim" -> slim;
            case "alex" -> alex;
            case "classic", "rotation_fixed", "rotation_left", "rotation_xyz" -> classic;
            default -> steve;
        };
        boolean bent = scene.equals("joint");
        if (scene.startsWith("rotation_")) {
            var source = scene.equals("rotation_xyz") ? model : baseline;
            var crest = EquipmentData.builder().asset(ResourceKey.parse("example:crest"))
                .slot(EquipmentSlot.HEAD).color(RED_DYE).build();
            var context = scene.equals("rotation_left")
                ? ItemDisplay.ItemDisplayTransform.THIRDPERSON_LEFTHAND : ItemDisplay.ItemDisplayTransform.FIXED;
            var body = source == baseline ? baselineSkin : skin;
            render(base, CompiledParts.compose(body, source.equipment(crest)), false, CompiledParts.EMPTY, context);
            return;
        }
        var plain = Set.of("classic", "slim", "bare", "steve", "alex", "joint", "empty");
        if (plain.contains(scene) || Set.of("pumpkin", "skull", "folded", "spread").contains(scene)) {
            render(base, skin, bent, CompiledParts.EMPTY, ItemDisplay.ItemDisplayTransform.FIXED);
            if (plain.contains(scene)) return;
        }
        if (scene.equals("pumpkin") || scene.equals("skull")) {
            boolean skull = scene.equals("skull");
            display(
                base.clone().add(0, (skull ? 30.8 : 26.25) / PIXELS_PER_BLOCK, 0),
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
                    base.clone().add(side * 4.6875 / PIXELS_PER_BLOCK, 22.5 / PIXELS_PER_BLOCK, -1.875 / PIXELS_PER_BLOCK),
                    item(data, true),
                    new Quaternionf().rotateZ(side * roll).rotateX((float) Math.toRadians(15)),
                    ItemDisplay.ItemDisplayTransform.FIXED,
                    WING_SCALE
                );
            });
            return;
        }
        var equipment = new EnumMap<EquipmentSlot, CompiledParts>(EquipmentSlot.class);
        var asset = switch (scene) {
            case "red", "blue" -> "leather";
            case "sentry", "glint" -> "netherite";
            case "spire" -> "diamond";
            default -> scene;
        };
        for (var slot : EquipmentSlot.values()) {
            if (scene.equals("turtle_scute") && slot != EquipmentSlot.HEAD) continue;
            var data = EquipmentData.builder().asset(ResourceKey.parse(asset)).slot(slot);
            switch (scene) {
            case "red" -> data.color(RED_DYE);
                case "blue" -> data.color(0x2868ED);
                case "sentry", "glint" -> data.trim(ResourceKey.parse("sentry"), ResourceKey.parse("gold"));
                case "spire" -> data.trim(ResourceKey.parse("spire"), ResourceKey.parse("redstone"));
            }
            equipment.put(slot, model.equipment(data.build()));
        }
        render(base, skin, equipment, bent, scene.equals("glint"));
    }

    private static CompiledParts compose(CompiledParts skin, EnumMap<EquipmentSlot, CompiledParts> equipment) {
        var layers = new ArrayList<>(equipment.values());
        layers.add(skin);
        return CompiledParts.compose(layers.toArray(CompiledParts[]::new));
    }

    private void render(
        Location base,
        CompiledParts skin,
        EnumMap<EquipmentSlot, CompiledParts> equipment,
        boolean bent,
        boolean glint
    ) {
        var enchanted = glint ? equipment.get(EquipmentSlot.CHEST) : CompiledParts.EMPTY;
        render(base, compose(skin, equipment), bent, enchanted, ItemDisplay.ItemDisplayTransform.FIXED);
    }

    private void render(
        Location base,
        CompiledParts parts,
        boolean bent,
        CompiledParts enchanted,
        ItemDisplay.ItemDisplayTransform context
    ) {
        parts.parts().forEach((limb, data) -> {
            var rotation = new Quaternionf();
            if (bent && limb.name().contains("FORE")) rotation.rotateX(limb.name().endsWith("ARM") ? -JOINT_BEND : JOINT_BEND);
            display(
                base.clone().add(-limb.x() / PIXELS_PER_BLOCK, limb.y() / PIXELS_PER_BLOCK, 0),
                item(data, enchanted.part(limb) != null),
                rotation,
                context
            );
        });
    }

    /** Creates an independent Paper stack with all four CMD lists and explicit glint. */
    public static ItemStack item(ModelData data, boolean glint) {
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
            case CARVED_PUMPKIN -> HAT_SCALE;
            case SKELETON_SKULL -> SKULL_SCALE;
            default -> 1;
        };
        display(location, item, rotation, context, scale);
    }

    private void display(Location location, ItemStack item, Quaternionf rotation, ItemDisplay.ItemDisplayTransform context, float scale) {
        displays.add(location.getWorld().spawn(location, ItemDisplay.class, display -> {
            display.setPersistent(false);
        display.setBrightness(new Display.Brightness(FULL_BRIGHTNESS, FULL_BRIGHTNESS));
            display.setItemStack(item);
            display.setItemDisplayTransform(context);
            display.setTransformation(new Transformation(new Vector3f(), rotation, new Vector3f(scale), new Quaternionf()));
        }));
    }

    private void clear() {
        displays.forEach(Entity::remove);
        displays.clear();
        closeReference.run();
        closeReference = () -> {};
    }

    @Override
    public void onDisable() {
        if (integration != null) integration.close();
        clear();
        if (host != null) host.stop(0);
    }
}
