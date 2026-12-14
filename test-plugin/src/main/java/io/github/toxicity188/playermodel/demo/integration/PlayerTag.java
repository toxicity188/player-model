/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo.integration;

import io.github.toxicity188.playermodel.demo.GalleryPlugin;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.Wing;
import kr.toxicity.model.api.bone.BoneItemMapper;
import kr.toxicity.model.api.bone.BoneRenderContext;
import kr.toxicity.model.api.bone.BoneTag;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.data.renderer.RenderSource;
import kr.toxicity.model.api.platform.PlatformItemTransform;
import kr.toxicity.model.api.tracker.DummyTracker;
import kr.toxicity.model.api.tracker.TrackerUpdateAction;
import kr.toxicity.model.api.util.TransformedItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

record PlayerTag(
    String name,
    @Nullable EquipmentSlot slot,
    @Nullable PlayerLimb limb,
    @Nullable Wing wing
) implements BoneTag, BoneItemMapper {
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
        // addTag writes before reporting a duplicate. Check the entire set first.
        for (var tag : TAGS) {
            if (REGISTRY.byTagName(tag.name).isPresent()) throw new IllegalStateException("Duplicate tag " + tag.name);
        }
        TAGS.forEach(REGISTRY::addTag);
    }

    static void verify(ModelRenderer renderer) {
        var missing = new HashSet<>(TAGS);
        renderer.flatten().forEach(group -> {
            if (group.getItemMapper() instanceof PlayerTag tag && !missing.remove(tag)) {
                throw new IllegalArgumentException(renderer.name() + " duplicate " + tag.name);
            }
        });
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
            if (tag.slot != slot) continue;
            var data = tag.limb != null ? parts.part(tag.limb) : parts.wings().get(tag.wing);
            if (data == null) {
                items.remove(tag);
            } else {
                var stack = TransformedItemStack.of(BukkitAdapter.adapt(GalleryPlugin.item(data, glint)));
                if (tag.wing != null) stack.scale().set(0.9375F);
                items.put(tag, stack);
            }
        }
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
        return PlatformItemTransform.FIXED;
    }

    @Override
    public @NotNull TransformedItemStack apply(@NotNull BoneRenderContext context, @NotNull TransformedItemStack previous) {
        var item = ITEMS.getOrDefault(context.source(), Map.of()).get(this);
        if (item != null) return item;
        return previous.isAir() ? previous : previous.asAir();
    }
}
