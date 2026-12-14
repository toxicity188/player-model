/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.pack;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * One immutable resource owned by a compiled snapshot.
 *
 * @since 1.0.0
 */
public final class PackResource {
    private final String path;
    private final byte[] bytes;

    /**
     * Copies a validated resource into a snapshot.
     *
     * @param path relative pack path
     * @param bytes original file contents
     * @hidden
     */
    @ApiStatus.Internal
    public PackResource(@NotNull String path, byte @NotNull [] bytes) {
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
     * Reports the uncompressed file size.
     *
     * @return number of bytes
     * @since 1.0.0
     */
    public int size() {
        return bytes.length;
    }

    /**
     * Opens an independent stream positioned at the first byte.
     *
     * @return a new caller-owned stream
     * @since 1.0.0
     */
    public @NotNull InputStream openStream() {
        return new ByteArrayInputStream(bytes());
    }

    /**
     * Writes the entire file without flushing or closing the destination.
     *
     * @param output caller-owned stream
     * @throws IOException if the write fails
     * @since 1.0.0
     */
    public void writeTo(@NotNull OutputStream output) throws IOException {
        output.write(bytes());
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
