package io.github.toxicity188.playermodel;

import org.jetbrains.annotations.NotNull;

import java.util.regex.Pattern;

/**
 * Canonical, case-sensitive resource identifier.
 * @param namespace lowercase resource namespace
 * @param path relative slash-separated path
 * @since 1.0.0
 */
public record ResourceKey(@NotNull String namespace, @NotNull String path) implements Comparable<ResourceKey> {
    private static final Pattern SEGMENT = Pattern.compile("[a-z0-9_.-]+");

    /**
     * Validates all components.
     * @throws IllegalArgumentException for invalid or ambiguous segments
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
     * @param namespace lowercase namespace
     * @param path relative path
     * @return validated identifier for the given namespace and path
     * @since 1.0.0
     */
    public static @NotNull ResourceKey of(@NotNull String namespace, @NotNull String path) {
        return new ResourceKey(namespace, path);
    }

    /**
     * Parses a resource location.
     * @param value bare path or qualified key
     * @return parsed identifier, defaulting to minecraft for bare paths
     * @since 1.0.0
     */
    public static @NotNull ResourceKey parse(@NotNull String value) {
        int i = value.indexOf(':');
        return i < 0 ? of("minecraft", value) : of(value.substring(0, i), value.substring(i + 1));
    }

    @Override
    public int compareTo(@NotNull ResourceKey other) {
        int order = namespace.compareTo(other.namespace);
        return order == 0 ? path.compareTo(other.path) : order;
    }

    @Override
    public @NotNull String toString() {
        return namespace + ":" + path;
    }
}
