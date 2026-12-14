/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo.integration;

import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.entity.Player;
import org.bukkit.profile.PlayerTextures;
import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipFile;

record PlayerState(
    String name,
    UUID id,
    @Nullable URL skin,
    boolean slim,
    Map<EquipmentSlot, Worn> equipment
) {
    record Worn(EquipmentData data, boolean glint) {}

    static PlayerState capture(Player player, boolean sync) {
        var textures = player.getPlayerProfile().getTextures();
        var equipment = new EnumMap<EquipmentSlot, Worn>(EquipmentSlot.class);
        if (sync) {
            var inventory = player.getInventory();
            for (var slot : EquipmentSlot.values()) {
                var item = switch (slot) {
                    case HEAD -> inventory.getHelmet();
                    case CHEST -> inventory.getChestplate();
                    case LEGS -> inventory.getLeggings();
                    case FEET -> inventory.getBoots();
                };
                if (item.isEmpty()) continue;
                var component = item.getData(DataComponentTypes.EQUIPPABLE);
                if (component == null || component.assetId() == null) {
                    throw new IllegalArgumentException(slot + " " + item.getType() + " 장비 에셋 ID 없음");
                }
                var asset = ResourceKey.parse(component.assetId().asString());
                var data = EquipmentData.builder(asset, slot);
                var dye = item.getData(DataComponentTypes.DYED_COLOR);
                if (dye != null) data.color(dye.color().asRGB());
                var trim = item.getData(DataComponentTypes.TRIM);
                if (trim != null) {
                    var armor = trim.armorTrim();
                    var registries = RegistryAccess.registryAccess();
                    data.trim(
                        ResourceKey.parse(registries.getRegistry(RegistryKey.TRIM_PATTERN).getKeyOrThrow(armor.getPattern()).asString()),
                        ResourceKey.parse(registries.getRegistry(RegistryKey.TRIM_MATERIAL).getKeyOrThrow(armor.getMaterial()).asString())
                    );
                }
                var override = item.getData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE);
                equipment.put(slot, new Worn(data.build(), override != null ? override : !item.getEnchantments().isEmpty()));
            }
        }
        return new PlayerState(
            player.getName(),
            player.getUniqueId(),
            textures.getSkin(),
            textures.getSkinModel() == PlayerTextures.SkinModel.SLIM,
            Map.copyOf(equipment)
        );
    }

    CompiledParts encode(PlayerAssets assets) throws IOException {
        if (skin == null) {
            // DefaultPlayerSkin.get(UUID) in the two gallery clients.
            var names = List.of("alex", "ari", "efe", "kai", "makena", "noor", "steve", "sunny", "zuri");
            int index = Math.floorMod(id.hashCode(), 2 * names.size());
            boolean thin = index < names.size();
            var file = "assets/minecraft/textures/entity/player/" + (thin ? "slim/" : "wide/")
                + names.get(index % names.size()) + ".png";
            try (var jar = new ZipFile(assets.client().toFile())) {
                var entry = jar.getEntry(file);
                if (entry == null) throw new IOException("Missing " + file);
                try (var input = jar.getInputStream(entry)) {
                    return assets.model().skin(ImageIO.read(input), thin ? SkinType.SLIM : SkinType.CLASSIC);
                }
            }
        }
        if (!"textures.minecraft.net".equalsIgnoreCase(skin.getHost()) || !skin.getPath().matches("/texture/[a-fA-F0-9]{1,64}")) {
            throw new IOException("지원하지 않는 스킨 주소");
        }
        var url = URI.create("https://textures.minecraft.net" + skin.getPath()).toURL();
        var connection = (HttpURLConnection) url.openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        try {
            if (connection.getResponseCode() != 200) throw new IOException("Skin HTTP " + connection.getResponseCode());
            try (var input = connection.getInputStream()) {
                var png = input.readNBytes(1048577);
                if (png.length > 1048576) throw new IOException("Skin exceeds 1 MiB");
                var image = PlayerAssets.png(png, 64, 64, name);
                return assets.model().skin(image, slim ? SkinType.SLIM : SkinType.CLASSIC);
            }
        } finally {
            connection.disconnect();
        }
    }
}
