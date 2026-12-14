/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.demo.integration;

import com.sun.net.httpserver.HttpServer;
import io.github.toxicity188.playermodel.PlayerModel;
import io.github.toxicity188.playermodel.demo.GalleryPlugin;
import io.github.toxicity188.playermodel.equipment.EquipmentSlot;
import io.github.toxicity188.playermodel.skin.SkinType;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.stream.Stream;

/** Hosts private BetterModel previews for local players. */
public final class Integration implements BasicCommand, Listener, AutoCloseable {
    private static final List<String> USAGE = List.of(
        "spawn [model]",
        "remove",
        "skin <player>",
        "skin file:<name> [classic|slim]",
        "cape <player|file:name|clear>",
        "head <item|hand|clear>",
        "equip <slot> <asset>",
        "unequip <slot>",
        "texture <slot> <texture|clear>",
        "dye <slot> <#RRGGBB|clear>",
        "trim <slot> <pattern> <palette>",
        "trim <slot> clear",
        "glint <slot> <true|false>",
        "sync",
        "animate <animation>",
        "stop",
        "reload",
        "pack",
        "list",
        "info",
        "reset",
        "help"
    );
    private final GalleryPlugin plugin;
    private final PackBridge bridge;
    private final Map<UUID, Preview> previews = new HashMap<>();
    private boolean reloading;

    /** Registers the tags and handlers before BetterModel's startup reload. */
    public Integration(GalleryPlugin plugin, HttpServer host, String version) {
        this.plugin = plugin;
        bridge = new PackBridge(plugin, host, version);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void execute(@NotNull CommandSourceStack source, String @NotNull [] args) {
        if (!(source.getSender() instanceof Player player) || player.getAddress() == null
            || !player.getAddress().getAddress().isLoopbackAddress()) {
            source.getSender().sendMessage("로컬 서버에 직접 접속한 플레이어만 사용할 수 있습니다.");
            return;
        }
        try {
            run(player, args);
        } catch (Exception e) {
            error(player, e);
        }
    }

    private void run(Player player, String[] args) {
        var action = args.length == 0 ? "help" : args[0];
        int count = switch (action) {
            case "skin" -> args.length == 3 && args[1].startsWith("file:") ? 3 : 2;
            case "cape", "head", "animate", "unequip" -> 2;
            case "equip", "texture", "dye", "glint" -> 3;
            case "trim" -> args.length > 2 && args[2].equals("clear") ? 3 : 4;
            case "spawn" -> args.length == 1 ? 1 : 2;
            case "help" -> args.length == 0 ? 0 : 1;
            case "pack", "reload", "remove", "list", "info", "reset", "stop", "sync" -> 1;
            default -> throw new IllegalArgumentException("알 수 없는 명령 " + action + ". /pmtest help");
        };
        if (args.length != count) {
            throw new IllegalArgumentException("사용법 " + USAGE.stream().filter(s -> s.split(" ")[0].equals(action)).toList());
        }
        var id = player.getUniqueId();
        switch (action) {
            case "help" -> {
                player.sendMessage("/pmtest " + String.join("\n/pmtest ", USAGE));
                return;
            }
            case "reload" -> {
                reload(player);
                return;
            }
            case "remove" -> {
                remove(player);
                player.sendMessage("테스트 모델 제거 완료");
                return;
            }
        }
        var snapshot = bridge.snapshot();
        switch (action) {
            case "pack" -> {
                snapshot.send(player);
                return;
            }
            case "list" -> {
                player.sendMessage("모델 " + snapshot.models().keySet());
                for (var slot : EquipmentSlot.values()) {
                    player.sendMessage(slot + " " + assets(snapshot.assets().model(), slot).toList());
                }
                return;
            }
            case "spawn" -> {
                var name = args.length == 1 ? "pm_player" : args[1];
                var renderer = snapshot.models().get(name);
                if (renderer == null) throw new IllegalArgumentException("모델 선택 " + snapshot.models().keySet());
                var next = new Preview(player, renderer, snapshot.assets());
                remove(player);
                previews.put(id, next);
            }
            default -> {
                var preview = preview(player);
                switch (action) {
                    case "info" -> {}
                    case "reset" -> preview.reset();
                    case "head" -> {
                        if (args[1].equals("clear")) preview.unequip(EquipmentSlot.HEAD);
                        else if (args[1].equals("hand")) {
                            var item = player.getInventory().getItemInMainHand();
                            if (item.isEmpty()) throw new IllegalArgumentException("Empty hand");
                            preview.head(item.clone());
                        } else {
                            var type = Material.matchMaterial(args[1]);
                            if (type == null || !type.isItem() || type.isAir()) throw new IllegalArgumentException("Unknown item " + args[1]);
                            preview.head(new ItemStack(type));
                        }
                    }
                    case "skin", "cape", "sync" -> {
                        var assets = snapshot.assets();
                        if (action.equals("cape") && args[1].equals("clear")) {
                            preview.cape("-", null);
                            break;
                        }
                        if (args.length > 1 && args[1].startsWith("file:")) {
                            if (action.equals("cape")) {
                                var cape = assets.capes().get(args[1]);
                                if (cape == null) throw new IllegalArgumentException("Unknown cape " + args[1]);
                                preview.cape(args[1], cape);
                            } else {
                                var type = args.length == 3 ? args[2] : args[1].equals("file:slim") ? "slim" : "classic";
                                preview.skin(args[1], SkinType.valueOf(type.toUpperCase(Locale.ROOT)));
                            }
                            break;
                        }
                        boolean sync = action.equals("sync");
                        var target = sync ? player : Bukkit.getPlayerExact(args[1]);
                        if (target == null || !player.canSee(target)) throw new IllegalArgumentException("접속 중인 플레이어를 지정하세요.");
                        skin(player, preview, assets, PlayerState.capture(target, sync), action);
                        return;
                    }
                    case "animate" -> preview.animate(args[1]);
                    case "stop" -> preview.stop();
                    case "unequip" -> preview.unequip(slot(args[1]));
                    default -> preview.change(slot(args[1]), args);
                }
            }
        }
        player.sendMessage(preview(player).info());
    }

    private Preview preview(Player player) {
        var preview = previews.get(player.getUniqueId());
        if (preview == null) throw new IllegalStateException("먼저 /pmtest pack 후 /pmtest spawn");
        return preview;
    }

    private static EquipmentSlot slot(String value) {
        try {
            return EquipmentSlot.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("슬롯 선택 head, chest, legs, feet", e);
        }
    }

    private static Stream<String> assets(PlayerModel model, EquipmentSlot slot) {
        return model.equipmentSlots().entrySet().stream()
            .filter(entry -> entry.getValue().contains(slot))
            .map(entry -> entry.getKey().toString())
            .sorted();
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack source, String @NotNull [] args) {
        if (!(source.getSender() instanceof Player player)) return List.of();
        try {
            var prefix = args.length == 0 ? "" : args[args.length - 1];
            return options(player, args).filter(s -> s.startsWith(prefix) || s.startsWith("minecraft:" + prefix))
                .distinct().sorted().toList();
        } catch (IllegalArgumentException | IllegalStateException ignored) {
            return List.of();
        }
    }

    private Stream<String> options(Player player, String[] args) {
        if (args.length <= 1) return USAGE.stream().map(s -> s.split(" ")[0]);
        var snapshot = bridge.snapshot();
        if (args.length == 2) {
            return switch (args[0]) {
                case "spawn" -> snapshot.models().keySet().stream();
                case "skin", "cape" -> {
                    var assets = snapshot.assets();
                    var files = args[0].equals("skin") ? assets.skins().keySet().stream()
                        : Stream.concat(Stream.of("clear"), assets.capes().keySet().stream());
                    yield Stream.concat(files, Bukkit.getOnlinePlayers().stream().filter(player::canSee).map(Player::getName));
                }
                case "head" -> Stream.concat(Stream.of("clear", "hand"), Arrays.stream(Material.values())
                    .filter(type -> !type.isLegacy() && type.isItem() && !type.isAir()).map(type -> type.getKey().asString()));
                case "animate" -> preview(player).animations().stream();
                case "equip", "unequip", "texture", "trim", "dye", "glint" ->
                    Arrays.stream(EquipmentSlot.values()).map(slot -> slot.name().toLowerCase(Locale.ROOT));
                default -> Stream.empty();
            };
        }
        var model = snapshot.assets().model();
        if (args.length == 3 && args[0].equals("skin") && args[1].startsWith("file:")) return Stream.of("classic", "slim");
        var slot = slot(args[1]);
        if (args.length == 4 && args[0].equals("trim") && !args[2].equals("clear")) {
            return model.trimPalettes().keySet().stream().map(Object::toString);
        }
        if (args.length != 3) return Stream.empty();
        return switch (args[0]) {
            case "equip" -> assets(model, slot);
            case "glint" -> Stream.of("true", "false");
            case "dye" -> Stream.of("clear", "#FF3761", "#2868ED");
            case "texture", "trim" -> {
                var asset = preview(player).worn(slot).data().asset();
                var keys = args[0].equals("trim") ? model.trims(asset, slot) : model.textures(asset, slot);
                yield Stream.concat(Stream.of("clear"), keys.stream().map(Object::toString));
            }
            default -> Stream.empty();
        };
    }

    private void skin(Player player, Preview preview, PlayerAssets assets, PlayerState source, String action) {
        boolean sync = action.equals("sync");
        int request = preview.requestSkin();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                var parts = action.equals("cape") ? null : source.encode(assets);
                var cape = action.equals("skin") ? null : source.encodeCape(assets);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!preview.current(request)) return;
                    try {
                        if (parts != null) preview.sync(source, parts, sync);
                        if (parts == null || sync && preview.supportsCape()) preview.cape(source.name(), cape);
                        player.sendMessage(preview.info());
                    } catch (Exception e) {
                        error(player, e);
                    }
                });
            } catch (Exception e) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (preview.current(request)) error(player, e);
                });
            }
        });
    }

    private void reload(Player player) {
        if (reloading) throw new IllegalStateException("리로드 진행 중");
        reloading = true;
        player.sendMessage("에셋과 BetterModel 리로드 시작");
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                var snapshot = bridge.reload();
                Bukkit.getScheduler().runTask(plugin, () -> {
                    reloading = false;
                    clear();
                    bridge.publish(snapshot);
                    player.sendMessage("리로드 완료. /pmtest pack 후 /pmtest spawn");
                });
            } catch (Exception e) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    error(player, e);
                    reloading = false;
                });
            }
        });
    }

    private void error(Player player, Exception e) {
        player.sendMessage("PMTest 오류 " + e.getMessage());
        if (!(e instanceof IllegalArgumentException || e instanceof IllegalStateException) || reloading) {
            plugin.getLogger().log(Level.WARNING, "PMTest", e);
        }
    }

    @EventHandler
    public void status(PlayerResourcePackStatusEvent event) {
        if (!PackBridge.ID.equals(event.getID())) return;
        plugin.getLogger().info("PMTest pack " + event.getStatus());
        event.getPlayer().sendMessage("PMTest 팩 " + event.getStatus());
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        remove(event.getPlayer());
    }

    @EventHandler
    public void world(PlayerChangedWorldEvent event) {
        remove(event.getPlayer());
    }

    private void remove(Player player) {
        var preview = previews.remove(player.getUniqueId());
        if (preview != null) preview.close();
    }

    private void clear() {
        previews.values().forEach(Preview::close);
        previews.clear();
    }

    @Override
    public void close() {
        clear();
        bridge.close();
    }
}
