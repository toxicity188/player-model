package io.github.toxicity188.playermodel.equipment;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * One ordered layer of PNG bindings with an optional default dye.
 *
 * @hidden
 */
@ApiStatus.Internal
public record Texture(
    Map<Integer, byte[]> images,
    @Nullable Integer dye
) {}
