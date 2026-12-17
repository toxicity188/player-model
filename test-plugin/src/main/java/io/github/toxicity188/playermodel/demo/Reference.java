/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo;

import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.armor.PlayerArmor;
import kr.toxicity.model.api.bone.BoneItemMapper;
import kr.toxicity.model.api.bone.BoneName;
import kr.toxicity.model.api.bone.BoneRenderContext;
import kr.toxicity.model.api.bone.BoneTag;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.data.ModelAsset;
import kr.toxicity.model.api.data.ModelImporter;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.data.renderer.RendererGroup;
import kr.toxicity.model.api.platform.PlatformItemTransform;
import kr.toxicity.model.api.profile.ModelProfile;
import kr.toxicity.model.api.profile.ModelProfileInfo;
import kr.toxicity.model.api.profile.ModelProfileSkin;
import kr.toxicity.model.api.util.TransformedItemStack;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector3f;

import java.net.URI;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.SequencedMap;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

final class Reference {
    private Reference() {}

    static Runnable animate(
        Player player,
        Location location,
        String scene,
        CompiledParts parts,
        Logger logger
    ) {
        var steve = BetterModel.limb("steve").orElseThrow();
        var bindings = new EnumMap<PlayerLimb, BoneName>(PlayerLimb.class);
        var groups = bind(steve.rendererGroups(), parts, bindings);
        var animation = scene.substring(scene.lastIndexOf('_') + 1);
        var animations = steve.animations();
        boolean roll = animation.equals("roll");
        if (!roll) {
            var asset = ModelAsset.of(
                "gallery_rig",
                () -> Objects.requireNonNull(Reference.class.getResourceAsStream("/gallery_rig.bbmodel"))
            );
            var result = ModelImporter.BBMODEL.load(asset);
            if (!result.errors().isEmpty()) throw new IllegalStateException(result.errors().toString());
            animations = result.blueprint().animations();
        }
        var renderer = new ModelRenderer(steve.name(), steve.type(), groups, animations);
        var tracker = renderer.create(BukkitAdapter.adapt(location));
        try {
            var checks = new EnumMap<PlayerLimb, RenderedBone>(PlayerLimb.class);
            for (var limb : PlayerLimb.values()) {
                var name = Objects.requireNonNull(bindings.get(limb), limb.name());
                var bone = Objects.requireNonNull(tracker.bone(name));
                if (!bone.applyAtDisplay(ignored -> true, display -> {})) throw new IllegalStateException("No display " + name);
                checks.put(limb, bone);
            }
            var modifier = AnimationModifier.builder().type(AnimationIterator.Type.LOOP).speed(roll ? 0.16F : 1F).build();
            if (!tracker.animate(animation, modifier)) throw new IllegalStateException("Missing animation " + animation);
            var probe = new MotionCheck();
            tracker.tick(ignored -> probe.sample(scene, checks, logger));
            tracker.spawn(BukkitAdapter.adapt(player));
            return tracker::close;
        } catch (RuntimeException | Error failure) {
            tracker.close();
            throw failure;
        }
    }

    private static SequencedMap<BoneName, RendererGroup> bind(
        SequencedMap<BoneName, RendererGroup> source,
        CompiledParts parts,
        Map<PlayerLimb, BoneName> bindings
    ) {
        var result = new LinkedHashMap<BoneName, RendererGroup>();
        source.forEach((name, group) -> {
            var children = bind(group.getChildren(), parts, bindings);
            var parent = group.getParent();
            var mapper = group.getItemMapper();
            for (var limb : PlayerLimb.values()) {
                if (!name.tagged(BoneTag.REGISTRY.byTagName(limb.tag()).orElseThrow())) continue;
                var pivot = parent.origin().invertXZ();
                if (pivot.x() != limb.x() || pivot.y() != limb.y() || pivot.z() != 0) {
                    throw new IllegalStateException("Unexpected steve binding " + name + " at " + pivot);
                }
                if (bindings.put(limb, name) != null) throw new IllegalStateException("Duplicate steve tag " + limb.tag());
                var data = Objects.requireNonNull(parts.part(limb));
                mapper = new BoneItemMapper() {
                    @Override
                    public @NotNull PlatformItemTransform transform() {
                        return PlatformItemTransform.FIXED;
                    }

                    @Override
                    public @NotNull TransformedItemStack apply(@NotNull BoneRenderContext context, @NotNull TransformedItemStack previous) {
                        return BetterModel.nms().createSkinItem(
                            data.itemModel().toString(), data.floats(), data.flags(), data.strings(), data.colors()
                        );
                    }
                };
            }
            result.put(name, new RendererGroup(
                parent,
                group.getPosition(),
                parent.rotation().toVector(),
                group.getItemStack(),
                children,
                null,
                group.getHitboxPosition(),
                mapper,
                group.getMountController()
            ));
        });
        return result;
    }

    private static final class MotionCheck {
        /** Number of ticks sampled before reporting how many limb displays moved. */
        private static final int SAMPLE_TICKS = 90;

        private final Map<PlayerLimb, Vector3f> first = new EnumMap<>(PlayerLimb.class);
        private final Set<PlayerLimb> moved = EnumSet.noneOf(PlayerLimb.class);
        private int ticks;

        void sample(String scene, Map<PlayerLimb, RenderedBone> joints, Logger logger) {
            if (++ticks > SAMPLE_TICKS) return;
            joints.forEach((limb, joint) -> {
                var rotation = joint.worldRotation();
                if (first.computeIfAbsent(limb, ignored -> rotation).distance(rotation) > 0.01F) moved.add(limb);
            });
            if (ticks == SAMPLE_TICKS) {
                logger.info("Gallery " + scene + " moved " + moved.size() + " limb displays " + joints.size());
            }
        }
    }

    static Runnable show(Player player, Location location, boolean cape) {
        var profile = ModelProfile.of(
            new ModelProfileInfo(UUID.fromString(cape ? "b0539d66-85e4-457c-a16e-480166cd3a16" : "b0539d66-85e4-457c-a16e-480166cd3a15"), "Gallery"),
            new ModelProfileSkin(
                URI.create(GalleryPlugin.BASE_URL + GalleryPlugin.SKIN_PATH),
                cape ? URI.create(GalleryPlugin.BASE_URL + GalleryPlugin.CAPE_PATH) : null,
                false,
                ""
            )
        );
        var tracker = BetterModel.limb("steve").orElseThrow().create(BukkitAdapter.adapt(location), profile);
        try {
            if (cape) {
                // ProfiledDummy loads SkinData but does not implement Profiled. Bypass only the visibility gate.
                var bone = Objects.requireNonNull(tracker.bone(BoneName.of("cape_cape")));
                bone.setItemMapper(new BoneItemMapper() {
                    @Override
                    public @NotNull PlatformItemTransform transform() {
                        return PlatformItemTransform.FIXED;
                    }

                    @Override
                    public @NotNull TransformedItemStack apply(@NotNull BoneRenderContext context, @NotNull TransformedItemStack previous) {
                        return Objects.requireNonNullElseGet(context.skin().cape(PlayerArmor.EMPTY), TransformedItemStack::empty);
                    }
                });
                bone.updateItem(ignored -> true);
            }
            tracker.spawn(BukkitAdapter.adapt(player));
            return tracker::close;
        } catch (RuntimeException | Error failure) {
            tracker.close();
            throw failure;
        }
    }
}
