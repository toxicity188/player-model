/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

package io.github.toxicity188.playermodel.pack;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.regex.Pattern;

/**
 * Canonical, case-sensitive resource identifier.
 *
 * @param namespace lowercase resource namespace
 * @param path relative slash-separated path
 * @since 1.0.0
 */
public record ResourceKey(
    @NotNull String namespace,
    @NotNull String path
) implements Comparable<ResourceKey> {
    private static final Pattern SEGMENT = Pattern.compile("[a-z0-9_.-]+");

    /**
     * Accepts lowercase letters, digits, dots, hyphens and underscores within each segment.
     *
     * @param namespace a single nonempty segment
     * @param path one or more segments separated by forward slashes
     * @throws IllegalArgumentException for invalid or ambiguous segments
     * @since 1.0.0
     */
    public ResourceKey {
        validate(namespace);
        for (var part : path.split("/", -1)) validate(part);
    }

    private static void validate(String part) {
        if (part.equals(".") || part.equals("..") || !SEGMENT.matcher(part).matches()) {
            throw new IllegalArgumentException("Invalid resource segment '" + part + "'");
        }
    }

    /**
     * Creates a qualified key.
     *
     * @param namespace lowercase namespace
     * @param path relative path
     * @return validated identifier for the given namespace and path
     * @throws IllegalArgumentException if the namespace or path contains an invalid segment
     * @since 1.0.0
     */
    @Contract(value = "_, _ -> new", pure = true)
    public static @NotNull ResourceKey of(@NotNull String namespace, @NotNull String path) {
        return new ResourceKey(namespace, path);
    }

    /**
     * Parses a resource location.
     *
     * @param value bare path or qualified key
     * @return parsed identifier, defaulting to minecraft for bare paths
     * @throws IllegalArgumentException if the namespace or path contains an invalid segment
     * @since 1.0.0
     */
    @Contract(value = "_ -> new", pure = true)
    public static @NotNull ResourceKey parse(@NotNull String value) {
        int i = value.indexOf(':');
        return i < 0 ? of("minecraft", value) : of(value.substring(0, i), value.substring(i + 1));
    }

    /**
     * Orders identifiers by namespace and then by path.
     *
     * @param other key to compare
     * @return a negative value, zero or a positive value for a smaller, equal or larger key
     * @since 1.0.0
     */
    @Override
    public int compareTo(@NotNull ResourceKey other) {
        int order = namespace.compareTo(other.namespace);
        return order == 0 ? path.compareTo(other.path) : order;
    }

    /**
     * Formats a wire value without changing canonical identity.
     *
     * @param omitMinecraftNamespace whether to shorten only keys in the minecraft namespace
     * @return the path for a shortened key, otherwise the canonical identifier
     * @since 1.0.0
     */
    public @NotNull String format(boolean omitMinecraftNamespace) {
        return omitMinecraftNamespace && namespace.equals("minecraft") ? path : toString();
    }

    /**
     * Formats this key for use in resource packs and item components.
     *
     * @return the canonical {@code namespace:path} form
     * @since 1.0.0
     */
    @Override
    public @NotNull String toString() {
        return namespace + ":" + path;
    }
}
