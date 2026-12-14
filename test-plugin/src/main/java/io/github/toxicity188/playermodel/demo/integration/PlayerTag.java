/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo.integration;

import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.Wing;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bone.BoneItemMapper;
import kr.toxicity.model.api.bone.BoneName;
import kr.toxicity.model.api.bone.BoneRenderContext;
import kr.toxicity.model.api.bone.BoneTag;
import kr.toxicity.model.api.bone.BoneTags;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.data.Float3;
import kr.toxicity.model.api.data.ModelAsset;
import kr.toxicity.model.api.data.ModelImporter;
import kr.toxicity.model.api.data.blueprint.BlueprintElement;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.data.renderer.RenderSource;
import kr.toxicity.model.api.data.renderer.RendererGroup;
import kr.toxicity.model.api.platform.PlatformItemTransform;
import kr.toxicity.model.api.tracker.DummyTracker;
import kr.toxicity.model.api.tracker.TrackerUpdateAction;
import kr.toxicity.model.api.util.TransformedItemStack;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.SequencedMap;
import java.util.Set;
import java.util.UUID;

record PlayerTag(
    String name,
    @Nullable EquipmentSlot slot,
    @Nullable PlayerLimb limb,
    @Nullable Wing wing
) implements BoneTag, BoneItemMapper {
    private static final PlayerTag CAPE = new PlayerTag("pmcape", null, null, null);
    private static final PlayerTag ARMORED_CAPE = new PlayerTag("pmarmoredcape", null, null, null);
    private static final PlayerTag HAT = new PlayerTag("pmhat", EquipmentSlot.HEAD, null, null);
    private static final PlayerTag SKULL = new PlayerTag("pmskull", EquipmentSlot.HEAD, null, null);
    private static final List<PlayerTag> TAGS = new ArrayList<>();
    // DelegatedDummy is a value record. Two trackers at the same location still need distinct items.
    private static final Map<RenderSource<?>, Map<PlayerTag, TransformedItemStack>> ITEMS =
        Collections.synchronizedMap(new IdentityHashMap<>());

    static void register() {
        for (var limb : PlayerLimb.values()) {
            TAGS.add(new PlayerTag("pmskin" + limb.tag(), null, limb, null));
            for (var slot : EquipmentSlot.values()) {
                TAGS.add(new PlayerTag("pm" + slot.name().toLowerCase(Locale.ROOT) + limb.tag(), slot, limb, null));
            }
        }
        for (var wing : Wing.values()) {
            TAGS.add(new PlayerTag("pmwing" + wing.name().toLowerCase(Locale.ROOT), EquipmentSlot.CHEST, null, wing));
        }
        TAGS.addAll(List.of(CAPE, ARMORED_CAPE, HAT, SKULL));
        // addTag writes before reporting a duplicate. Check the entire set first.
        for (var tag : TAGS) {
            if (REGISTRY.byTagName(tag.name).isPresent()) throw new IllegalStateException("Duplicate tag " + tag.name);
        }
        TAGS.forEach(REGISTRY::addTag);
    }

    static ModelRenderer steve() {
        var original = BetterModel.limb("steve").orElseThrow();
        var rig = ModelImporter.BBMODEL.load(ModelAsset.of("gallery_rig",
            () -> Objects.requireNonNull(PlayerTag.class.getResourceAsStream("/gallery_rig.bbmodel"))));
        if (!rig.errors().isEmpty()) throw new IllegalStateException(rig.errors().toString());
        var animations = new LinkedHashMap<>(original.animations());
        animations.putAll(rig.blueprint().animations());
        var renderer = new ModelRenderer("pm_steve", original.type(), bind(original.rendererGroups()), animations);
        verify(renderer);
        return renderer;
    }

    // Keep the original animated parents. Only their render layers get new bones.
    private static SequencedMap<BoneName, RendererGroup> bind(SequencedMap<BoneName, RendererGroup> source) {
        var result = new LinkedHashMap<BoneName, RendererGroup>();
        source.forEach((name, group) -> {
            var children = bind(group.getChildren());
            var parent = group.getParent();
            var pivot = parent.origin().invertXZ();
            var mapper = group.getItemMapper();
            if (name.tagged(BoneTags.CAPE)) {
                mapper = CAPE;
                // 3.8.0 does not resend idle transforms after a mapper changes the item offset.
                ARMORED_CAPE.add(children, new Float3(pivot.x(), pivot.y(), pivot.z() + 1), Float3.ZERO);
            }
            for (var limb : PlayerLimb.values()) {
                if (!name.tagged(REGISTRY.byTagName(limb.tag()).orElseThrow())) continue;
                mapper = BoneItemMapper.EMPTY;
                for (var tag : TAGS) {
                    if (tag.limb == limb) tag.add(children, pivot, Float3.ZERO);
                    if (limb == PlayerLimb.CHEST && tag.wing != null) {
                        int sign = tag.wing == Wing.LEFT ? 1 : -1;
                        tag.add(children, new Float3(-4.6875F * sign, 22.5F, 1.875F), new Float3(-15, 0, 15 * sign));
                    }
                }
                if (limb == PlayerLimb.HEAD) {
                    HAT.add(children, new Float3(0, 26.25F, 0), Float3.ZERO);
                    SKULL.add(children, new Float3(0, 30.8F, 0), new Float3(0, 180, 0));
                }
            }
            result.put(name, new RendererGroup(
                parent, group.getPosition(), parent.rotation().toVector(), group.getItemStack(), children,
                group.getHitBox(), group.getHitboxPosition(), mapper, group.getMountController()
            ));
        });
        return result;
    }

    private void add(Map<BoneName, RendererGroup> children, Float3 origin, Float3 rotation) {
        var key = BoneName.of(name + "_layer");
        var bone = new BlueprintElement.Group(UUID.randomUUID(), key, origin, rotation, List.of(), true);
        if (children.putIfAbsent(key, new RendererGroup(1, null, bone, new LinkedHashMap<>(), null)) != null) {
            throw new IllegalArgumentException("Duplicate child " + key);
        }
    }

    static void verify(ModelRenderer renderer) {
        var missing = new HashSet<>(TAGS);
        renderer.flatten().forEach(group -> {
            if (group.getItemMapper() instanceof PlayerTag tag && !missing.remove(tag)) {
                throw new IllegalArgumentException(renderer.name() + " duplicate " + tag.name);
            }
        });
        if (!renderer.name().equals("pm_steve")) missing.removeAll(Set.of(CAPE, ARMORED_CAPE, HAT, SKULL));
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException(renderer.name() + " missing " + missing.iterator().next().name);
        }
    }

    static void replace(
        DummyTracker tracker,
        @Nullable EquipmentSlot slot,
        CompiledParts parts,
        boolean glint
    ) {
        var source = tracker.getPipeline().getSource();
        var items = new HashMap<>(ITEMS.getOrDefault(source, Map.of()));
        for (var tag : TAGS) {
            if (tag.slot != slot || tag == CAPE || tag == ARMORED_CAPE) continue;
            if (tag == HAT || tag == SKULL) {
                items.remove(tag);
                continue;
            }
            var data = tag.limb != null ? parts.part(tag.limb) : parts.wings().get(tag.wing);
            if (data == null) {
                items.remove(tag);
            } else {
                var stack = item(data);
                if (glint) stack.itemStack().enchant(true);
                items.put(tag, stack);
            }
        }
        ITEMS.put(source, Map.copyOf(items));
        tracker.update(TrackerUpdateAction.itemMapping());
    }

    private static TransformedItemStack item(ModelData data) {
        return BetterModel.nms().createSkinItem(
            data.itemModel().toString(), data.floats(), data.flags(), data.strings(), data.colors()
        );
    }

    static void cape(DummyTracker tracker, @Nullable ModelData data, boolean armored) {
        var source = tracker.getPipeline().getSource();
        var items = new HashMap<>(ITEMS.get(source));
        items.remove(CAPE);
        items.remove(ARMORED_CAPE);
        if (data != null) items.put(armored ? ARMORED_CAPE : CAPE, item(data));
        ITEMS.put(source, Map.copyOf(items));
        tracker.update(TrackerUpdateAction.itemMapping());
    }

    static void head(DummyTracker tracker, ItemStack item) {
        var source = tracker.getPipeline().getSource();
        var items = new HashMap<>(ITEMS.get(source));
        items.keySet().removeIf(tag -> tag.slot == EquipmentSlot.HEAD);
        var name = item.getType().name();
        var tag = name.endsWith("_SKULL") || name.endsWith("_HEAD") ? SKULL : HAT;
        items.put(tag, TransformedItemStack.of(BukkitAdapter.adapt(item)));
        ITEMS.put(source, Map.copyOf(items));
        tracker.update(TrackerUpdateAction.itemMapping());
    }

    static void release(DummyTracker tracker) {
        ITEMS.remove(tracker.getPipeline().getSource());
        tracker.close();
    }

    @Override
    public @NotNull List<String> tags() {
        return List.of(name);
    }

    @Override
    public @NotNull BoneItemMapper itemMapper() {
        return this;
    }

    @Override
    public @NotNull PlatformItemTransform transform() {
        return this == HAT || this == SKULL ? PlatformItemTransform.HEAD : PlatformItemTransform.FIXED;
    }

    @Override
    public @NotNull TransformedItemStack apply(@NotNull BoneRenderContext context, @NotNull TransformedItemStack previous) {
        var item = ITEMS.getOrDefault(context.source(), Map.of()).get(this);
        if (item == null) item = previous.isAir() ? previous : previous.asAir();
        // Set the transform even on the initial air stack, before the first animation tick.
        if (wing != null) item.scale().set(0.9375F);
        if (this == HAT) item.scale().set(0.59F);
        if (this == SKULL) item.scale().set(1.18F);
        return item;
    }
}
