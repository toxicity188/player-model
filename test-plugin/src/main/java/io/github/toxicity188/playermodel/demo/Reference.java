/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo;

import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.armor.PlayerArmor;
import kr.toxicity.model.api.bone.BoneItemMapper;
import kr.toxicity.model.api.bone.BoneName;
import kr.toxicity.model.api.bone.BonePosition;
import kr.toxicity.model.api.bone.BoneRenderContext;
import kr.toxicity.model.api.bone.BoneTag;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.data.Float3;
import kr.toxicity.model.api.data.ModelAsset;
import kr.toxicity.model.api.data.ModelImporter;
import kr.toxicity.model.api.data.blueprint.BlueprintElement;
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
import java.util.List;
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
        CompiledParts skin,
        Map<EquipmentSlot, CompiledParts> equipment,
        Logger logger
    ) {
        var steve = BetterModel.limb("steve").orElseThrow();
        var bindings = new EnumMap<PlayerLimb, BoneName>(PlayerLimb.class);
        var groups = bind(steve.rendererGroups(), skin, equipment, bindings);
        var animation = scene.substring(scene.indexOf('_') + 1);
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
            var checks = new EnumMap<PlayerLimb, Joint>(PlayerLimb.class);
            for (var limb : PlayerLimb.values()) {
                var name = Objects.requireNonNull(bindings.get(limb), limb.name());
                var bone = Objects.requireNonNull(tracker.bone(name));
                var body = Objects.requireNonNull(tracker.bone(BoneName.of("skin_" + limb.tag())));
                var layers = equipment.entrySet().stream().filter(entry -> entry.getValue().part(limb) != null)
                    .map(entry -> Objects.requireNonNull(tracker.bone(BoneName.of(entry.getKey() + "_" + limb.tag()))))
                    .toList();
                checks.put(limb, new Joint(bone, body, layers));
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

    private static RendererGroup layer(String name, Float3 pivot, ModelData part) {
        var layer = new BlueprintElement.Group(UUID.randomUUID(), BoneName.of(name), pivot, Float3.ZERO, List.of(), true);
        var item = GalleryPlugin.item(part, false);
        return new RendererGroup(1, BukkitAdapter.adapt(item), layer, new LinkedHashMap<>(), null);
    }

    // Both layers inherit the same animated pivot and have identical local transforms.
    private static SequencedMap<BoneName, RendererGroup> bind(
        SequencedMap<BoneName, RendererGroup> source,
        CompiledParts skin,
        Map<EquipmentSlot, CompiledParts> equipment,
        Map<PlayerLimb, BoneName> bindings
    ) {
        var result = new LinkedHashMap<BoneName, RendererGroup>();
        source.forEach((name, group) -> {
            var children = bind(group.getChildren(), skin, equipment, bindings);
            var parent = group.getParent();
            for (var limb : PlayerLimb.values()) {
                if (!name.tagged(BoneTag.REGISTRY.byTagName(limb.tag()).orElseThrow())) continue;
                var pivot = parent.origin().invertXZ();
                if (pivot.x() != limb.x() || pivot.y() != limb.y() || pivot.z() != 0) {
                    throw new IllegalStateException("Unexpected steve binding " + name + " at " + pivot);
                }
                if (bindings.put(limb, name) != null) throw new IllegalStateException("Duplicate steve tag " + limb.tag());
                var body = layer("skin_" + limb.tag(), pivot, Objects.requireNonNull(skin.part(limb), limb.name()));
                children.put(body.name(), body);
                equipment.forEach((slot, parts) -> {
                    var data = parts.part(limb);
                    if (data == null) return;
                    var armor = layer(slot + "_" + limb.tag(), pivot, data);
                    children.put(armor.name(), armor);
                });
            }
            result.put(name, new RendererGroup(
                parent,
                group.getPosition(),
                parent.rotation().toVector(),
                TransformedItemStack.empty(),
                children,
                null,
                group.getHitboxPosition(),
                BoneItemMapper.EMPTY,
                group.getMountController()
            ));
        });
        return result;
    }

    private record Joint(RenderedBone pivot, RenderedBone skin, List<RenderedBone> layers) {}

    private static final class MotionCheck {
        private final Map<PlayerLimb, Vector3f> first = new EnumMap<>(PlayerLimb.class);
        private final Set<PlayerLimb> moved = EnumSet.noneOf(PlayerLimb.class);
        private final List<BonePosition> probes = List.of(
            new BonePosition(new Vector3f(), new Vector3f(), null),
            new BonePosition(new Vector3f(), new Vector3f(0.25F, 0, 0), null),
            new BonePosition(new Vector3f(), new Vector3f(0, 0.25F, 0), null)
        );
        private int ticks;
        private float error;

        void sample(String scene, Map<PlayerLimb, Joint> joints, Logger logger) {
            if (++ticks > 90) return;
            joints.forEach((limb, joint) -> {
                var rotation = joint.pivot.worldRotation();
                if (first.computeIfAbsent(limb, ignored -> rotation).distance(rotation) > 0.01F) moved.add(limb);
                for (var probe : probes) {
                    var position = joint.skin.worldPosition(probe);
                    for (var layer : joint.layers) {
                        error = Math.max(error, position.distance(layer.worldPosition(probe)));
                    }
                }
            });
            if (ticks == 90) logger.info("Gallery " + scene + " moved " + moved.size() + " max error " + error);
        }
    }

    static Runnable show(Player player, Location location, boolean cape) {
        var profile = ModelProfile.of(
            new ModelProfileInfo(UUID.fromString(cape ? "b0539d66-85e4-457c-a16e-480166cd3a16" : "b0539d66-85e4-457c-a16e-480166cd3a15"), "Gallery"),
            new ModelProfileSkin(
                URI.create("http://127.0.0.1:25585/skin.png"),
                cape ? URI.create("http://127.0.0.1:25585/cape.png") : null,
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
