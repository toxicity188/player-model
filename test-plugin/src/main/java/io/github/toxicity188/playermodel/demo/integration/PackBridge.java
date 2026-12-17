/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo.integration;

import com.sun.net.httpserver.HttpServer;
import io.github.toxicity188.playermodel.demo.GalleryPlugin;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.BetterModelPlatform.ReloadResult;
import kr.toxicity.model.api.data.ModelAsset;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.event.ModelAssetsEvent;
import kr.toxicity.model.api.event.ModelEventListener;
import kr.toxicity.model.api.event.PluginEndReloadEvent;
import kr.toxicity.model.api.event.PluginStartReloadEvent;
import org.bukkit.entity.Player;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.zip.ZipOutputStream;

final class PackBridge {
    /** Path served to clients for the current integration pack. */
    private static final String PACK_PATH = "/pmtest.zip";
    static final UUID ID = UUID.fromString("b731ead6-70ee-4da5-a300-a110b953f024");

    record Snapshot(PlayerAssets assets, Map<String, ModelRenderer> models, byte[] zip, byte[] hash) {
        void send(Player player) {
            player.addResourcePack(ID, GalleryPlugin.BASE_URL + PACK_PATH, hash, "PlayerModel", false);
        }
    }

    private static final class Load {
        private final PlayerAssets assets;
        private String error = "BetterModel PLAYER 모델 수집 실패. player-animation 설정을 확인하세요.";

        private Load(PlayerAssets assets) {
            this.assets = assets;
        }
    }

    private final GalleryPlugin plugin;
    private final Path root;
    private final String version;
    private final List<ModelEventListener> listeners;
    // BetterModel fires start and asset collection synchronously on the reload caller.
    private final ThreadLocal<Load> staging = new ThreadLocal<>();
    private volatile Snapshot current;

    PackBridge(GalleryPlugin plugin, HttpServer host, String version) {
        this.plugin = plugin;
        this.version = version;
        root = plugin.getDataFolder().toPath().resolve("player-assets");
        PlayerTag.register();
        var bus = BetterModel.eventBus();
        listeners = List.of(
            bus.subscribe(plugin::isEnabled, PluginStartReloadEvent.class, this::inject),
            bus.subscribe(plugin::isEnabled, ModelAssetsEvent.class, this::models),
            bus.subscribe(plugin::isEnabled, PluginEndReloadEvent.class, this::finishStartup)
        );
        host.createContext(PACK_PATH, exchange -> {
            try (exchange) {
                var snapshot = current;
                if (snapshot == null) {
                    exchange.sendResponseHeaders(HttpURLConnection.HTTP_UNAVAILABLE, -1);
                    return;
                }
                exchange.sendResponseHeaders(HttpURLConnection.HTTP_OK, snapshot.zip.length);
                exchange.getResponseBody().write(snapshot.zip);
            }
        });
        plugin.getLogger().info("PMTest tags registered before BetterModel reload");
    }

    Snapshot snapshot() {
        if (current == null) throw new IllegalStateException("팩이 준비되지 않았습니다. /pmtest reload");
        return current;
    }

    private PlayerAssets load() throws IOException {
        PlayerAssets.install(root);
        return PlayerAssets.load(root, version);
    }

    private void inject(PluginStartReloadEvent event) {
        var stage = staging.get();
        if (stage == null) {
            try {
                stage = new Load(current == null ? load() : current.assets);
                staging.set(stage);
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Cannot load " + root, e);
                return;
            }
        }
        var pack = event.zipper().assets();
        var resources = stage.assets.model().resources();
        for (var resource : resources) pack.add(resource.path(), resource.size(), resource::bytes);
        plugin.getLogger().info("PMTest injected " + resources.size() + " entries");
    }

    private void models(ModelAssetsEvent event) {
        if (event.type() != ModelRenderer.Type.PLAYER) return;
        var stage = staging.get();
        if (stage == null) return;
        var rigs = stage.assets.rigs();
        // The event bus drops throwing subscribers. Report a conflict through the reload result.
        for (var rig : rigs) {
            if (event.assets().contains(rig)) {
                stage.error = "Duplicate BetterModel player " + rig.name();
                plugin.getLogger().warning(stage.error);
                return;
            }
        }
        rigs.forEach(event::addAsset);
        stage.error = null;
        plugin.getLogger().info("PMTest submitted " + rigs.stream().map(ModelAsset::name).toList());
    }

    private void finishStartup(PluginEndReloadEvent event) {
        var stage = staging.get();
        staging.remove();
        if (stage == null || !(event.result() instanceof ReloadResult.Success success && success.firstLoad())) return;
        try {
            current = verify(stage, success);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Cannot verify BetterModel pack", e);
        }
    }

    Snapshot reload() throws Exception {
        var stage = new Load(load());
        staging.set(stage);
        try {
            return switch (BetterModel.platform().reload()) {
                case ReloadResult.Failure failure -> throw new IllegalStateException(
                    "BetterModel reload " + failure.throwable().getMessage(),
                    failure.throwable()
                );
                case ReloadResult.OnReload ignored -> throw new IllegalStateException("BetterModel 리로드 진행 중");
                case ReloadResult.Success success -> verify(stage, success);
            };
        } finally {
            staging.remove();
        }
    }

    private Snapshot verify(Load stage, ReloadResult.Success result) throws Exception {
        if (stage.error != null) throw new IOException(stage.error);
        var assets = stage.assets;
        var models = new HashMap<String, ModelRenderer>();
        for (var rig : assets.rigs()) {
            var renderer = BetterModel.limb(rig.name()).orElseThrow(() -> new IOException("Missing rig " + rig));
            models.put(rig.name(), PlayerTag.bind(rig.name(), renderer));
        }
        if (models.putIfAbsent("pm_steve", PlayerTag.steve()) != null) throw new IOException("Reserved rig pm_steve");
        var entries = new HashMap<String, byte[]>();
        result.packResult().stream().forEach(entry -> entries.put(entry.path().path(), entry.bytes()));
        var output = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(output)) {
            GalleryPlugin.add(zip, "pack.mcmeta", plugin.metadata());
            for (var resource : assets.model().resources()) {
                var bytes = entries.get(resource.path());
                if (!Arrays.equals(resource.bytes(), bytes)) throw new IOException("Pack mismatch " + resource.path());
                GalleryPlugin.add(zip, resource.path(), bytes);
            }
        }
        var bytes = output.toByteArray();
        var hash = MessageDigest.getInstance("SHA-1").digest(bytes);
        plugin.getLogger().info("PMTest verified " + models.keySet() + " SHA-1 " + HexFormat.of().formatHex(hash));
        return new Snapshot(assets, Map.copyOf(models), bytes, hash);
    }

    void publish(Snapshot snapshot) {
        current = snapshot;
    }

    void close() {
        listeners.forEach(ModelEventListener::unregister);
        current = null;
    }
}
