package io.github.toxicity188.playermodel.pack;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

/**
 * One immutable resource owned by a compiled snapshot.
 *
 * @since 1.0.0
 */
public final class PackResource {
    private final String path;
    private final byte[] bytes;

    PackResource(String path, byte[] bytes) {
        this.path = path;
        this.bytes = bytes.clone();
    }

    /**
     * Identifies the destination file.
     *
     * @return slash-separated path relative to the pack root
     * @since 1.0.0
     */
    public @NotNull String path() {
        return path;
    }

    /**
     * Copies the binary contents.
     *
     * @return a new copy of the file
     * @since 1.0.0
     */
    @Contract(value = "-> new", pure = true)
    public byte @NotNull [] bytes() {
        return bytes.clone();
    }
}
