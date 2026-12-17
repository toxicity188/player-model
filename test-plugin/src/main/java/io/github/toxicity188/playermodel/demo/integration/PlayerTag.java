/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo.integration;

import io.github.toxicity188.playermodel.demo.GalleryPlugin;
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
import kr.toxicity.model.api.data.ModelAsset;
import kr.toxicity.model.api.data.ModelImporter;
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

record PlayerTag(
    String name,
    @Nullable PlayerLimb limb,
    @Nullable Wing wing
) implements BoneTag, BoneItemMapper {
    private static final PlayerTag CAPE = new PlayerTag("cape", null, null);
    private static final PlayerTag HAT = new PlayerTag("pmhat", null, null);
    private static final PlayerTag SKULL = new PlayerTag("pmskull", null, null);
    private static final List<PlayerTag> TAGS = new ArrayList<>();
    // DelegatedDummy is a value record. Two trackers at the same location still need distinct items.
    private static final Map<RenderSource<?>, Map<PlayerTag, TransformedItemStack>> ITEMS =
        Collections.synchronizedMap(new IdentityHashMap<>());

    static void register() {
        for (var wing : Wing.values()) {
            TAGS.add(new PlayerTag("pmwing" + wing.name().toLowerCase(Locale.ROOT), null, wing));
        }
        TAGS.addAll(List.of(HAT, SKULL));
        // addTag writes before reporting a duplicate. Check the entire set first.
        for (var tag : TAGS) {
            if (REGISTRY.byTagName(tag.name).isPresent()) throw new IllegalStateException("Duplicate tag " + tag.name);
        }
        TAGS.forEach(REGISTRY::addTag);
        TAGS.add(CAPE);
        for (var limb : PlayerLimb.values()) TAGS.add(new PlayerTag(limb.tag(), limb, null));
    }

    static ModelRenderer steve() {
        var original = BetterModel.limb("steve").orElseThrow();
        var rig = ModelImporter.BBMODEL.load(ModelAsset.of("gallery_rig",
            () -> Objects.requireNonNull(PlayerTag.class.getResourceAsStream("/gallery_rig.bbmodel"))));
        if (!rig.errors().isEmpty()) throw new IllegalStateException(rig.errors().toString());
        var animations = new LinkedHashMap<>(original.animations());
        animations.putAll(rig.blueprint().animations());
        return bind("pm_steve", new ModelRenderer("pm_steve", original.type(), original.rendererGroups(), animations));
    }

    static ModelRenderer bind(String id, ModelRenderer original) {
        var renderer = new ModelRenderer(id, original.type(), bind(original.rendererGroups()), original.animations());
        var missing = new HashSet<>(TAGS);
        renderer.flatten().forEach(group -> {
            if (group.getItemMapper() instanceof PlayerTag tag && !missing.remove(tag)) {
                throw new IllegalArgumentException(id + " duplicate " + tag.name);
            }
        });
        missing.removeIf(tag -> tag.limb == null && !(tag == CAPE && id.equals("pm_steve")));
        if (!missing.isEmpty()) throw new IllegalArgumentException(id + " missing " + missing.iterator().next().name);
        return renderer;
    }

    private static SequencedMap<BoneName, RendererGroup> bind(SequencedMap<BoneName, RendererGroup> source) {
        var result = new LinkedHashMap<BoneName, RendererGroup>();
        source.forEach((name, group) -> {
            var children = bind(group.getChildren());
            var parent = group.getParent();
            var mapper = group.getItemMapper();
            for (var tag : TAGS) {
                if (tag == CAPE && name.tagged(BoneTags.CAPE)
                    || tag.limb != null && name.tagged(REGISTRY.byTagName(tag.name).orElseThrow())) {
                    mapper = tag;
                }
            }
            result.put(name, new RendererGroup(
                parent, group.getPosition(), parent.rotation().toVector(), group.getItemStack(), children,
                group.getHitBox(), group.getHitboxPosition(), mapper, group.getMountController()
            ));
        });
        return result;
    }

    static void replace(
        DummyTracker tracker,
        CompiledParts parts,
        Set<PlayerLimb> glint,
        boolean wingGlint,
        @Nullable ItemStack head,
        @Nullable ModelData cape,
        boolean armored
    ) {
        var items = new HashMap<PlayerTag, TransformedItemStack>();
        for (var tag : TAGS) {
            if (tag.limb == null && tag.wing == null) continue;
            var data = tag.limb != null ? parts.part(tag.limb) : parts.wings().get(tag.wing);
            if (data == null) continue;
            var stack = item(data);
            if (tag.limb != null ? glint.contains(tag.limb) : wingGlint) stack.itemStack().enchant(true);
            items.put(tag, stack);
        }
        if (cape != null) {
            var stack = item(cape);
            if (armored) stack.offset().set(0, 0, -1F / GalleryPlugin.PIXELS_PER_BLOCK);
            items.put(CAPE, stack);
        }
        if (head != null) {
            var name = head.getType().name();
            var tag = name.endsWith("_SKULL") || name.endsWith("_HEAD") ? SKULL : HAT;
            items.put(tag, TransformedItemStack.of(BukkitAdapter.adapt(head)));
        }
        ITEMS.put(tracker.getPipeline().getSource(), Map.copyOf(items));
        tracker.update(TrackerUpdateAction.itemMapping());
    }

    private static TransformedItemStack item(ModelData data) {
        return BetterModel.nms().createSkinItem(
            data.itemModel().toString(), data.floats(), data.flags(), data.strings(), data.colors()
        );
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
        if (wing != null) item.scale().set(GalleryPlugin.WING_SCALE);
        if (this == HAT) item.scale().set(GalleryPlugin.HAT_SCALE);
        if (this == SKULL) item.scale().set(GalleryPlugin.SKULL_SCALE);
        return item;
    }
}
