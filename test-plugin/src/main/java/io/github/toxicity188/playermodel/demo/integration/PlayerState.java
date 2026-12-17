/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo.integration;

import io.github.toxicity188.playermodel.demo.GalleryPlugin;
import io.github.toxicity188.playermodel.equipment.EquipmentData;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.model.CompiledParts;
import io.github.toxicity188.playermodel.model.ModelData;
import io.github.toxicity188.playermodel.pack.ResourceKey;
import io.github.toxicity188.playermodel.skin.SkinType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.profile.PlayerTextures;
import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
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
    @Nullable URL cape,
    @Nullable ItemStack head,
    boolean slim,
    Map<EquipmentSlot, Worn> equipment
) {
    /** Connect and read timeout in milliseconds for each remote player texture. */
    private static final int TIMEOUT_MILLIS = 5_000;
    /** Maximum downloaded PNG size in bytes, checked before decoding. */
    private static final int MAX_PNG_BYTES = 1 << 20;

    record Worn(EquipmentData data, boolean glint) {}

    static PlayerState capture(Player player, boolean sync) {
        var textures = player.getPlayerProfile().getTextures();
        var equipment = new EnumMap<EquipmentSlot, Worn>(EquipmentSlot.class);
        ItemStack head = null;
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
                    if (slot == EquipmentSlot.HEAD) {
                        head = item.clone();
                        continue;
                    }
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
                equipment.put(slot, new Worn(data.build(), glint(item)));
            }
        }
        return new PlayerState(
            player.getName(),
            player.getUniqueId(),
            textures.getSkin(),
            textures.getCape(),
            head,
            textures.getSkinModel() == PlayerTextures.SkinModel.SLIM,
            Map.copyOf(equipment)
        );
    }

    static boolean glint(ItemStack item) {
        var override = item.getData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE);
        return override != null ? override : !item.getEnchantments().isEmpty();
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
        return assets.model().skin(download(skin), slim ? SkinType.SLIM : SkinType.CLASSIC);
    }

    @Nullable ModelData encodeCape(PlayerAssets assets) throws IOException {
        return cape == null ? null : assets.model().cape(download(cape));
    }

    private BufferedImage download(URL skin) throws IOException {
        if (!"textures.minecraft.net".equalsIgnoreCase(skin.getHost()) || !skin.getPath().matches("/texture/[a-fA-F0-9]{1,64}")) {
            throw new IOException("지원하지 않는 스킨 주소");
        }
        var url = URI.create("https://textures.minecraft.net" + skin.getPath()).toURL();
        var connection = (HttpURLConnection) url.openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        try {
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("Skin HTTP " + connection.getResponseCode());
            }
            try (var input = connection.getInputStream()) {
                var png = input.readNBytes(MAX_PNG_BYTES + 1);
                if (png.length > MAX_PNG_BYTES) throw new IOException("Skin exceeds 1 MiB");
                return PlayerAssets.png(png, GalleryPlugin.IMAGE_SIZE, GalleryPlugin.IMAGE_SIZE, name);
            }
        } finally {
            connection.disconnect();
        }
    }
}
