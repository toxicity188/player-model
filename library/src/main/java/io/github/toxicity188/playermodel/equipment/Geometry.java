package io.github.toxicity188.playermodel.equipment;

import com.google.gson.JsonArray;
import io.github.toxicity188.playermodel.model.PlayerLimb;
import io.github.toxicity188.playermodel.model.Wing;
import org.jetbrains.annotations.ApiStatus;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Slot-local geometry and the UV contract of its numbered face bindings.
 *
 * @hidden
 */
@ApiStatus.Internal
public final class Geometry {
    public final Map<PlayerLimb, List<Batch>> limbs = new EnumMap<>(PlayerLimb.class);
    public final Map<Wing, List<Batch>> wings = new EnumMap<>(Wing.class);
    public final Map<Integer, UV> bindings = new TreeMap<>();

    public record UV(
        double width,
        double height
    ) {}

    public record Batch(
        JsonArray elements,
        List<Double> fixed
    ) {
        boolean uses(Set<Integer> indices) {
            for (var element : elements) {
                for (var entry : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                    var reference = entry.getValue().getAsJsonObject().get("texture").getAsString();
                    if (indices.contains(Integer.parseInt(reference.substring(1)))) return true;
                }
            }
            return false;
        }

        // Retain the exact face UVs and rotation, including the FIXED display batch.
        JsonArray overlay(int binding) {
            var result = new JsonArray();
            for (var element : elements) {
                var copy = element.getAsJsonObject().deepCopy();
                var faces = copy.getAsJsonObject("faces");
                faces.entrySet().removeIf(entry -> !entry.getValue().getAsJsonObject().get("texture").getAsString().equals("#" + binding));
                if (faces.isEmpty()) continue;
                for (var entry : faces.entrySet()) {
                    var face = entry.getValue().getAsJsonObject();
                    face.addProperty("texture", "#0");
                    face.addProperty("tintindex", 0);
                }
                result.add(copy);
            }
            return result;
        }
    }
}
