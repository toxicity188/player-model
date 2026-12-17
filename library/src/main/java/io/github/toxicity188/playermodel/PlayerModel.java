/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel;

import com.google.gson.Gson;
import io.github.toxicity188.playermodel.blockbench.BlockbenchCompiler;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentRegistry;
import io.github.toxicity188.playermodel.equipment.EquipmentRegistry.EquipmentCompiler;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.internal.AssetReader;
import io.github.toxicity188.playermodel.internal.CustomModelDataLayout;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.DisplayContext;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.RotationMode;
import io.github.toxicity188.playermodel.pack.PackBuilder;
import io.github.toxicity188.playermodel.pack.PackBuilder.PackNaming;
import io.github.toxicity188.playermodel.pack.PackResource;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinCompiler;
import io.github.toxicity188.playermodel.skin.SkinLayer;
import io.github.toxicity188.playermodel.skin.SkinType;
import io.github.toxicity188.playermodel.vanilla.VanillaAssets;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * Thread-safe compiled pack and runtime item data. Each {@link PlayerLimb} uses one composite item.
 * Cache the skin and each equipment selection from this build. Call
 * {@link CompiledParts#compose(CompiledParts...)} when any layer changes.
 * <pre>{@code
 * var model = PlayerModel.builder().namespace("example").build();
 * var head = model.skin(image, SkinType.CLASSIC).part(PlayerLimb.HEAD);
 * }</pre>
 *
 * @since 1.0.0
 */
public final class PlayerModel {
    private static final Set<SkinLayer> ALL = Set.copyOf(EnumSet.allOf(SkinLayer.class));
    private final SkinCompiler skinCompiler;
    private final EquipmentRegistry equipment;
    private final List<PackResource> resources;

    private PlayerModel(Builder builder) {
        var pack = new PackBuilder(
            builder.namespace,
            builder.displayContexts,
            builder.naming != null ? builder.naming : PackNaming.defaults(builder.obfuscate),
            builder.gson,
            builder.omitMinecraftNamespace
        );
        var compiler = new EquipmentCompiler(pack, builder.rotationMode);
        if (builder.vanilla != null) {
            builder.vanilla.compile(compiler, builder.version);
        }
        for (var root : builder.directories) BlockbenchCompiler.compileDirectory(compiler, root);
        for (var source : builder.sources) BlockbenchCompiler.compile(compiler, source.asset, source.data);
        builder.materials.forEach(input -> input.accept(compiler));
        equipment = new EquipmentRegistry(compiler);
        skinCompiler = new SkinCompiler(pack, builder.binaryOverlays, compiler, equipment.layouts());
        resources = pack.resources();
    }

    /**
     * Starts an offline skin-only configuration.
     *
     * @return a new mutable compiler configuration
     * @since 1.0.0
     */
    @Contract(value = "-> new", pure = true)
    public static @NotNull Builder builder() {
        return new Builder();
    }

    /**
     * Provides entries for the caller's resource pack.
     *
     * @return immutable resources in path order, excluding pack.mcmeta
     * @since 1.0.0
     */
    @Contract(pure = true)
    public @NotNull @Unmodifiable List<PackResource> resources() {
        return resources;
    }

    /**
     * Encodes all skin layers.
     *
     * @param image 64x64 or legacy 64x32 skin
     * @param type explicit arm layout
     * @return all twelve parts with every overlay enabled
     * @throws IllegalArgumentException if the skin dimensions are unsupported
     * @since 1.0.0
     */
    public @NotNull CompiledParts skin(@NotNull BufferedImage image, @NotNull SkinType type) {
        return skin(image, type, ALL);
    }

    /**
     * Reads pixels synchronously without retaining the image.
     *
     * @param image 64x64 or legacy 64x32 skin
     * @param type explicit arm layout
     * @param layers enabled overlays, or an empty set to hide every overlay
     * @return immutable skin data
     * @throws IllegalArgumentException for unsupported dimensions
     * @since 1.0.0
     */
    public @NotNull CompiledParts skin(@NotNull BufferedImage image, @NotNull SkinType type, @NotNull Set<SkinLayer> layers) {
        return skinCompiler.encode(image, type, layers);
    }

    /**
     * Encodes a cape with its pivot at the top edge for the FIXED display transform.
     * The 10 by 16 by 1 pixel surface uses RGB even for transparent pixels.
     * The caller controls visibility, animation and the chestplate offset.
     *
     * @param image 64x32 or 64x64 cape, read synchronously and never retained
     * @return independent immutable item data with 372 colors
     * @throws IllegalArgumentException for unsupported dimensions
     * @since 1.0.0
     */
    public @NotNull ModelData cape(@NotNull BufferedImage image) {
        return skinCompiler.cape(image);
    }

    /**
     * Resolves equipment without parsing assets.
     *
     * @param data logical selection
     * @return only the parts for this equipment slot
     * @throws IllegalArgumentException for an unknown combination, texture, pattern or palette
     * @since 1.0.0
     */
    public @NotNull CompiledParts equipment(@NotNull EquipmentData data) {
        var parts = findEquipment(data);
        if (parts == null) throw new IllegalArgumentException("Unknown equipment " + data.asset() + " in " + data.slot());
        return parts;
    }

    /**
     * Resolves a selection when the asset and slot are registered.
     *
     * @param data logical selection
     * @return the selected parts, or null for an unknown asset or slot
     * @throws IllegalArgumentException for an invalid texture, pattern or palette on registered equipment
     * @since 1.0.0
     */
    public @Nullable CompiledParts findEquipment(@NotNull EquipmentData data) {
        return equipment.lookup(data);
    }

    /**
     * Lists the available slots for every registered equipment asset, including wings.
     *
     * @return immutable snapshot with no iteration order guarantee
     * @since 1.0.0
     */
    public @NotNull @Unmodifiable Map<ResourceKey, Set<EquipmentSlot>> equipmentSlots() {
        return equipment.slots();
    }

    /**
     * Lists named texture variants, excluding the implicit original bindings.
     *
     * @param asset logical equipment key
     * @param slot equipment slot
     * @return immutable unordered keys, empty for an unknown combination
     * @since 1.0.0
     */
    public @NotNull @Unmodifiable Set<ResourceKey> textures(@NotNull ResourceKey asset, @NotNull EquipmentSlot slot) {
        return equipment.textures(asset, slot);
    }

    /**
     * Lists registered trim patterns.
     *
     * @param asset logical equipment key
     * @param slot equipment slot
     * @return immutable unordered keys, empty for an unknown combination
     * @since 1.0.0
     */
    public @NotNull @Unmodifiable Set<ResourceKey> trims(@NotNull ResourceKey asset, @NotNull EquipmentSlot slot) {
        return equipment.trims(asset, slot);
    }

    /**
     * Lists shared trim palettes.
     *
     * @return immutable unordered map of keys to eight RGB values in CMD shade order
     * @since 1.0.0
     */
    public @NotNull @Unmodifiable Map<ResourceKey, List<Integer>> trimPalettes() {
        return equipment.palettes();
    }

    private record BlockbenchSource(
        ResourceKey asset,
        byte[] data
    ) {}

    /**
     * Single-threaded, reusable builder. Defaults to namespace playermodel and legacy rotations in FIXED.
     *
     * @since 1.0.0
     */
    public static final class Builder {
        private final List<Path> directories = new ArrayList<>();
        private final List<BlockbenchSource> sources = new ArrayList<>();
        private final List<Consumer<EquipmentCompiler>> materials = new ArrayList<>();
        private String namespace = "playermodel";
        private @Nullable String version;
        private RotationMode rotationMode = RotationMode.LEGACY;
        private List<DisplayContext> displayContexts = List.of(DisplayContext.FIXED);
        private @Nullable PackNaming naming;
        private boolean obfuscate;
        private @Nullable VanillaAssets vanilla;
        private boolean binaryOverlays;
        private Gson gson = AssetReader.DEFAULT_GSON;
        private boolean omitMinecraftNamespace = true;

        private Builder() {}

        /**
         * Derives a compiler from the caller's Gson without changing it. Input field names,
         * strict parsing and Blockbench numeric validation are fixed by the file formats.
         * Adapters must be thread-safe and compatible with the source types.
         *
         * @param value Gson configuration for input binding and pack output
         * @return this builder
         * @since 1.0.0
         */
        public @NotNull Builder gson(@NotNull Gson value) {
            gson = Objects.requireNonNull(value);
            return this;
        }

        /**
         * Controls Minecraft identifiers in JSON and matching CMD strings.
         * Canonical resource keys and pack paths remain namespaced.
         *
         * @param value true by default, false to emit the full minecraft prefix
         * @return this builder
         * @since 1.0.0
         */
        public @NotNull Builder omitMinecraftNamespace(boolean value) {
            omitMinecraftNamespace = value;
            return this;
        }

        /**
         * Selects the generated asset namespace.
         *
         * @param value lowercase namespace
         * @return this builder with a validated output namespace
         * @throws IllegalArgumentException if the namespace is invalid
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder namespace(@NotNull String value) {
            namespace = ResourceKey.of(value, "item").namespace();
            return this;
        }

        /**
         * Checks the version of an optional vanilla source at build time. By default the source
         * supplies its own version. This check does not select the output rotation format.
         *
         * @param value exact game version
         * @return this builder
         * @throws IllegalArgumentException for an invalid client identifier
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder targetVersion(@NotNull String value) {
            version = VanillaAssets.checkVersion(value);
            return this;
        }

        /**
         * Selects the Blockbench rotation format. Defaults to {@link RotationMode#LEGACY}.
         *
         * @param value output mode supported by the consuming client
         * @return this builder
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder rotationMode(@NotNull RotationMode value) {
            rotationMode = Objects.requireNonNull(value);
            return this;
        }

        /**
         * Replaces the contexts for legacy group rotations. Defaults to {@link DisplayContext#FIXED}.
         * Free rotations and identity groups omit the display transform.
         *
         * @param values contexts copied in enum order, ignoring duplicates
         * @return this builder
         * @throws IllegalArgumentException if empty or containing {@link DisplayContext#NONE}
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder displayContexts(@NotNull DisplayContext @NotNull ... values) {
            var contexts = EnumSet.noneOf(DisplayContext.class);
            Collections.addAll(contexts, values);
            if (contexts.isEmpty() || contexts.contains(DisplayContext.NONE)) {
                throw new IllegalArgumentException("Select at least one display context and exclude NONE");
            }
            displayContexts = List.copyOf(contexts);
            return this;
        }

        /**
         * Enables BetterModel's sequential names. Disabled by default. Each build starts fresh
         * for textures, models and items. Explicit naming functions take precedence.
         * Use a dedicated namespace or share the pack owner's naming functions when merging.
         *
         * @param enabled whether to shorten generated paths
         * @return this builder
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder obfuscate(boolean enabled) {
            obfuscate = enabled;
            return this;
        }

        /**
         * Maps all output paths with one function. Overrides {@link #obfuscate(boolean)}.
         *
         * @param mapper deterministic function retained for subsequent builds, called on logical paths
         * @return this builder with a deterministic, collision-free relative path mapper
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder naming(@NotNull UnaryOperator<String> mapper) {
            return naming(mapper, mapper, mapper);
        }

        /**
         * Maps relative paths independently. Pass the same allocators used by the enclosing pack,
         * for example {@code naming(textures::obfuscate, models::obfuscate, items::obfuscate)}.
         * Functions receive {@code player/} followed by a SHA-256 digest or an item name.
         * Return unique legal paths within each kind, without extensions or the atlas prefix.
         * The caller owns their state across builds. Overrides {@link #obfuscate(boolean)}.
         *
         * @param textures texture path mapper
         * @param models model path mapper
         * @param items item definition path mapper
         * @return this builder
         * @since 1.0.0
         */
        @Contract(value = "_, _, _ -> this", mutates = "this")
        public @NotNull Builder naming(
            @NotNull UnaryOperator<String> textures,
            @NotNull UnaryOperator<String> models,
            @NotNull UnaryOperator<String> items
        ) {
            naming = new PackNaming(
                Objects.requireNonNull(textures),
                Objects.requireNonNull(models),
                Objects.requireNonNull(items)
            );
            return this;
        }

        /**
         * Selects the alpha encoding.
         *
         * @param value true for binary alpha, false for three levels
         * @return this builder using binary flags for alpha instead of the default three float levels
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder binaryOverlays(boolean value) {
            binaryOverlays = value;
            return this;
        }

        /**
         * Replaces the vanilla asset source.
         *
         * @param value source matching the target version
         * @return this builder with the selected offline vanilla source
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder vanillaAssets(@NotNull VanillaAssets value) {
            vanilla = Objects.requireNonNull(value);
            return this;
        }

        /**
         * Registers a directory to scan on each build.
         *
         * @param root authorized pack root
         * @return this builder with another pack root containing assets/namespace/equipment
         * @since 1.0.0
         */
        @Contract(value = "_ -> this", mutates = "this")
        public @NotNull Builder equipmentDirectory(@NotNull Path root) {
            directories.add(Objects.requireNonNull(root));
            return this;
        }

        /**
         * Copies an embedded-texture model.
         *
         * @param asset logical key
         * @param bytes UTF-8 JSON, at most 8 MiB
         * @return this builder with a copied, self-contained bbmodel
         * @throws IllegalArgumentException if the model exceeds 8 MiB
         * @since 1.0.0
         */
        @Contract(value = "_, _ -> this", mutates = "this")
        public @NotNull Builder equipment(@NotNull ResourceKey asset, byte @NotNull [] bytes) {
            if (bytes.length > AssetReader.LIMIT) throw new IllegalArgumentException("Oversized model " + asset);
            sources.add(new BlockbenchSource(Objects.requireNonNull(asset), bytes.clone()));
            return this;
        }

        /**
         * Reads a model synchronously.
         *
         * @param asset logical key
         * @param stream caller-owned UTF-8 JSON stream
         * @return this builder after reading the bbmodel without closing the caller's stream
         * @throws UncheckedIOException if reading fails or the model exceeds 8 MiB
         * @since 1.0.0
         */
        @Contract(value = "_, _ -> this", mutates = "this, param2")
        public @NotNull Builder equipment(@NotNull ResourceKey asset, @NotNull InputStream stream) {
            try {
                return equipment(asset, AssetReader.read(stream, AssetReader.LIMIT));
            } catch (IOException e) {
                throw new UncheckedIOException("Reading " + asset, e);
            }
        }

        /**
         * Replaces one base binding within a named variant. Other bindings and upper layers stay intact.
         * The PNG must match the UV aspect ratio. Registrations are resolved at build time.
         *
         * @param asset logical equipment key
         * @param slot target slot
         * @param variant key for {@link EquipmentData.Builder#texture(ResourceKey)}
         * @param binding zero-based Blockbench texture index, or zero for a preset
         * @param png PNG bytes copied immediately
         * @return this builder
         * @throws IllegalArgumentException if the PNG exceeds 8 MiB
         * @since 1.0.0
         */
        public @NotNull Builder texture(
            @NotNull ResourceKey asset,
            @NotNull EquipmentSlot slot,
            @NotNull ResourceKey variant,
            int binding,
            byte @NotNull [] png
        ) {
            var bytes = copyTexture(png);
            materials.add(compiler -> compiler.texture(asset, slot, variant, binding, bytes));
            return this;
        }

        /**
         * Adds an overlay for one binding. Transparent pixels and other bindings remain uncovered.
         * Use the same UV aspect ratio and eight grayscale bands from light to dark.
         *
         * @param asset logical equipment key
         * @param slot target slot
         * @param pattern pattern key for {@link EquipmentData.Builder#trim(ResourceKey, ResourceKey)}
         * @param binding zero-based texture index
         * @param png PNG bytes copied immediately, at most 512 by 512 pixels
         * @return this builder
         * @throws IllegalArgumentException if the PNG exceeds 8 MiB
         * @since 1.0.0
         */
        public @NotNull Builder trimTexture(
            @NotNull ResourceKey asset,
            @NotNull EquipmentSlot slot,
            @NotNull ResourceKey pattern,
            int binding,
            byte @NotNull [] png
        ) {
            var bytes = copyTexture(png);
            materials.add(compiler -> compiler.trimTexture(asset, slot, pattern, binding, bytes));
            return this;
        }

        private static byte[] copyTexture(byte[] png) {
            if (png.length > AssetReader.LIMIT) throw new IllegalArgumentException("Oversized PNG");
            return png.clone();
        }

        /**
         * Registers a shared palette for any compiled trim pattern.
         *
         * @param key material key
         * @param colors eight RGB colors in shade order, copied immediately
         * @return this builder
         * @throws IllegalArgumentException if the size or an RGB value is invalid
         * @since 1.0.0
         */
        public @NotNull Builder trimPalette(@NotNull ResourceKey key, @NotNull List<Integer> colors) {
            var snapshot = List.copyOf(colors);
            if (snapshot.size() != CustomModelDataLayout.TRIM_COLORS) throw new IllegalArgumentException("Expected eight trim colors");
            snapshot.forEach(ModelData::checkColor);
            materials.add(compiler -> compiler.palette(key, snapshot));
            return this;
        }

        /**
         * Compiles all registered inputs.
         *
         * @return a new independent snapshot, reading directories and local jars now
         * @throws IllegalArgumentException on invalid, missing or conflicting assets
         * @since 1.0.0
         */
        @Contract("-> new")
        public @NotNull PlayerModel build() {
            return new PlayerModel(this);
        }
    }
}
