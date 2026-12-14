/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo.integration;

import io.github.toxicity188.playermodel.demo.integration.PlayerState.Worn;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.tracker.DummyTracker;
import kr.toxicity.model.api.tracker.TrackerUpdateAction;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

final class Preview {
    private final PlayerAssets assets;
    private final DummyTracker tracker;
    private final Set<String> animations;
    private final Map<EquipmentSlot, Worn> equipment = new EnumMap<>(EquipmentSlot.class);
    private final Set<EquipmentSlot> editedSinceRequest = EnumSet.noneOf(EquipmentSlot.class);
    private String animation;
    private String skin;
    private int revision;

    Preview(Player player, ModelRenderer renderer, PlayerAssets assets) {
        this.assets = assets;
        animations = renderer.animations().keySet();
        var position = player.getLocation();
        if (player.getGameMode() == GameMode.SPECTATOR) position.add(0, player.getEyeHeight() - 1, 0);
        position.setPitch(0);
        position.add(position.getDirection().multiply(2.5));
        position.setYaw(position.getYaw() + 180);
        tracker = renderer.create(BukkitAdapter.adapt(position));
        try {
            reset();
            tracker.update(TrackerUpdateAction.brightness(15, 15));
            tracker.spawn(BukkitAdapter.adapt(player));
        } catch (RuntimeException | Error e) {
            close();
            throw e;
        }
    }

    Set<String> animations() {
        return animations;
    }

    void animate(String name) {
        if (!animations.contains(name)) throw new IllegalArgumentException("애니메이션 선택 " + animations);
        stop();
        var loop = AnimationModifier.builder().type(AnimationIterator.Type.LOOP).build();
        if (!tracker.animate(name, loop)) throw new IllegalStateException("재생 실패 " + name);
        animation = name;
    }

    void stop() {
        if (animation != null) tracker.stopAnimation(animation);
        animation = null;
    }

    void reset() {
        stop();
        revision++;
        skin = "classic";
        PlayerTag.replace(tracker, null, assets.initialSkin(), false);
        for (var slot : EquipmentSlot.values()) unequip(slot);
    }

    int requestSkin() {
        editedSinceRequest.clear();
        return ++revision;
    }

    boolean current(int request) {
        return request == revision && !tracker.isClosed();
    }

    void sync(PlayerState source, CompiledParts parts, boolean sync) {
        if (sync) {
            var selected = new EnumMap<EquipmentSlot, CompiledParts>(EquipmentSlot.class);
            source.equipment().forEach((slot, worn) -> {
                if (!editedSinceRequest.contains(slot)) selected.put(slot, assets.model().equipment(worn.data()));
            });
            for (var slot : EquipmentSlot.values()) {
                if (editedSinceRequest.contains(slot)) continue;
                var worn = source.equipment().get(slot);
                if (worn == null) unequip(slot);
                else apply(worn, selected.get(slot));
            }
        }
        PlayerTag.replace(tracker, null, parts, false);
        skin = source.name() + (source.skin() == null ? "(UUID 기본)" : "");
    }

    void unequip(EquipmentSlot slot) {
        editedSinceRequest.add(slot);
        if (equipment.remove(slot) != null) PlayerTag.replace(tracker, slot, CompiledParts.EMPTY, false);
    }

    Worn worn(EquipmentSlot slot) {
        var worn = equipment.get(slot);
        if (worn == null) throw new IllegalArgumentException(slot + " 슬롯이 비었습니다. /pmtest equip");
        return worn;
    }

    void change(EquipmentSlot slot, String[] args) {
        var value = args[2];
        if (args[0].equals("equip")) {
            var data = EquipmentData.of(ResourceKey.parse(value), slot);
            apply(new Worn(data, false), assets.model().equipment(data));
            return;
        }
        var worn = worn(slot);
        var data = worn.data();
        var color = data.color();
        var pattern = data.pattern();
        var material = data.material();
        var texture = data.texture();
        var glint = worn.glint();
        boolean clear = value.equals("clear");
        switch (args[0]) {
            case "texture" -> texture = clear ? null : ResourceKey.parse(value);
            case "trim" -> {
                pattern = clear ? null : ResourceKey.parse(value);
                material = clear ? null : ResourceKey.parse(args[3]);
            }
            case "dye" -> {
                if (!clear && !value.matches("#?[a-fA-F0-9]{6}")) throw new IllegalArgumentException("색상은 #RRGGBB 또는 clear");
                color = clear ? null : Integer.parseInt(value.replace("#", ""), 16);
            }
            case "glint" -> glint = switch (value) {
                case "true" -> true;
                case "false" -> false;
                default -> throw new IllegalArgumentException("glint 값은 true 또는 false");
            };
        }
        var next = new EquipmentData(slot, data.asset(), color, pattern, material, texture);
        apply(new Worn(next, glint), assets.model().equipment(next));
    }

    private void apply(Worn worn, CompiledParts parts) {
        var slot = worn.data().slot();
        PlayerTag.replace(tracker, slot, parts, worn.glint());
        editedSinceRequest.add(slot);
        equipment.put(slot, worn);
    }

    String info() {
        var result = new StringBuilder(tracker.name()).append(" #").append(Integer.toHexString(System.identityHashCode(tracker)))
            .append(" skin=").append(skin).append(" animation=").append(animation == null ? "-" : animation);
        equipment.forEach((slot, worn) -> {
            var data = worn.data();
            result.append("\n").append(slot).append(" ").append(data.asset()).append(" glint=").append(worn.glint());
            if (data.texture() != null) result.append(" texture=").append(data.texture());
            if (data.color() != null) result.append(" dye=#%06X".formatted(data.color()));
            if (data.pattern() != null) result.append(" trim=").append(data.pattern()).append("/").append(data.material());
        });
        return result.toString();
    }

    void close() {
        PlayerTag.release(tracker);
    }
}
