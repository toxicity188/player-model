package io.github.toxicity188.playermodel.demo;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.profile.ModelProfile;
import kr.toxicity.model.api.profile.ModelProfileInfo;
import kr.toxicity.model.api.profile.ModelProfileSkin;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.net.URI;
import java.util.UUID;

final class Reference {
    private Reference() {}

    static Runnable show(Player player, Location location) {
        var profile = ModelProfile.of(
            new ModelProfileInfo(UUID.fromString("b0539d66-85e4-457c-a16e-480166cd3a15"), "Gallery"),
            new ModelProfileSkin(URI.create("http://127.0.0.1:25585/skin.png"), null, false, "")
        );
        var tracker = BetterModel.limb("steve").orElseThrow().create(BukkitAdapter.adapt(location), profile);
        try {
            tracker.spawn(BukkitAdapter.adapt(player));
            return tracker::close;
        } catch (RuntimeException | Error failure) {
            tracker.close();
            throw failure;
        }
    }
}
