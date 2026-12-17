/*
 * This source file is part of PlayerModel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE for the full license text.
 */

/*
 * Adapted from BetterModel's CubeRotationGroups (MIT).
 * Copyright (c) 2026 toxicity188. See LICENSE and NOTICE.
 */
package io.github.toxicity188.playermodel.blockbench;

import org.joml.Quaterniond;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class CubeRotationGroups {
    /** Maximum quaternion distance for treating two fixed rotations as equal. */
    private static final double EPSILON = 1e-10;
    /** Largest connected group eligible for the bounded cover search. */
    private static final int MAX_COMPONENT = 256;
    /** Search states available for one rotation grouping pass. */
    private static final int MAX_STATES = 50_000;
    /** Bits per component in the packed key, including the endpoint for exactly one. */
    private static final int CELL_BITS = 13;
    /** The low bits divide the unit interval into cells. The high bit holds the endpoint. */
    private static final int CELL_SCALE = 1 << (CELL_BITS - 1);
    private static final List<Element> ELEMENTS = elements();
    private final Map<Long, List<Candidate>> cells = new HashMap<>();
    private final List<Candidate> candidates = new ArrayList<>();
    private final List<List<Candidate>> options = new ArrayList<>();
    private int statesLeft = MAX_STATES;

    record Placement(
        Quaterniond fixed,
        Element element
    ) {}

    record Element(
        Quaterniond rotation,
        String axis,
        double angle
    ) {}

    private record Choice(
        Candidate candidate,
        Element element
    ) {}

    private static final class Candidate {
        final int order;
        final Quaterniond fixed;
        final List<Integer> coverage = new ArrayList<>();

        Candidate(int order, Quaterniond fixed) {
            this.order = order;
            this.fixed = fixed;
        }

        int count(BitSet remaining) {
            int count = 0;
            for (int index : coverage) {
                if (remaining.get(index)) count++;
            }
            return count;
        }

        void cover(BitSet remaining) {
            coverage.forEach(remaining::clear);
        }
    }

    private CubeRotationGroups() {}

    private static List<Element> elements() {
        var rotations = new ArrayList<Element>();
        rotations.add(new Element(new Quaterniond(), "x", 0));
        for (double angle : new double[]{22.5, -22.5, 45, -45}) {
            double radians = Math.toRadians(angle);
            rotations.add(new Element(new Quaterniond().rotationX(radians), "x", angle));
            rotations.add(new Element(new Quaterniond().rotationY(radians), "y", angle));
            rotations.add(new Element(new Quaterniond().rotationZ(radians), "z", angle));
        }
        return rotations;
    }

    static List<Placement> group(List<BlockbenchCompiler.Cube> cubes) {
        var rotations = cubes.stream()
            .map(cube -> cube.transform().getNormalizedRotation(new Quaterniond()).normalize())
            .toList();
        var direct = new ArrayList<Placement>(cubes.size());
        var identity = new Quaterniond();
        for (int i = 0; i < cubes.size(); i++) {
            var rotation = rotations.get(i);
            var cube = cubes.get(i);
            var match = ELEMENTS.stream().filter(e -> sameRotation(e.rotation, rotation)).findFirst().orElse(null);
            if (match == null || !cube.fits(cube.center())) return new CubeRotationGroups().solve(cubes, rotations);
            direct.add(new Placement(identity, match));
        }
        return direct;
    }

    private List<Placement> solve(List<BlockbenchCompiler.Cube> cubes, List<Quaterniond> rotations) {
        var order = Comparator.comparingDouble(Quaterniond::w)
            .thenComparingDouble(Quaterniond::x)
            .thenComparingDouble(Quaterniond::y)
            .thenComparingDouble(Quaterniond::z);
        var distinct = rotations.stream().distinct().sorted(order).toList();
        var seeds = new HashMap<Quaterniond, List<Choice>>();
        // Prefer identity, then original orientations, before introducing new display rotations.
        candidate(new Quaterniond());
        for (var rotation : distinct) seeds.put(rotation, new ArrayList<>(ELEMENTS.size()));
        for (var element : ELEMENTS) {
            var inverse = element.rotation.conjugate(new Quaterniond());
            for (var rotation : distinct) {
                // Full orientation = group display rotation * element rotation.
                var fixed = rotation.mul(inverse, new Quaterniond()).normalize();
                seeds.get(rotation).add(new Choice(candidate(fixed), element));
            }
        }

        // Equal rotations can have different feasible displays near the item bounds.
        var rows = new HashSet<List<Choice>>();
        var placements = new ArrayList<List<Choice>>(cubes.size());
        for (int i = 0; i < cubes.size(); i++) {
            var cube = cubes.get(i);
            var choices = seeds.get(rotations.get(i)).stream()
                .filter(choice -> cube.fits(cube.local(choice.candidate.fixed))).toList();
            if (choices.isEmpty()) {
                throw new IllegalArgumentException("Cube outside item bounds " + cube.source().properties().uuid());
            }
            placements.add(choices);
            rows.add(choices);
        }
        // Search in orientation order, but emit the original outliner order.
        for (var choices : rows.stream().sorted(CubeRotationGroups::compareRows).toList()) {
            for (var choice : choices) choice.candidate.coverage.add(options.size());
            options.add(new ArrayList<>());
        }
        var coverages = new HashSet<List<Integer>>();
        for (var candidate : candidates) {
            if (!coverages.add(candidate.coverage)) continue;
            for (int index : candidate.coverage) options.get(index).add(candidate);
        }
        var selected = select();
        var result = new ArrayList<Placement>(cubes.size());
        for (var choices : placements) {
            var choice = choices.stream().filter(c -> selected.contains(c.candidate)).findFirst().orElseThrow();
            result.add(new Placement(choice.candidate.fixed, choice.element));
        }
        return result;
    }

    private static int compareRows(List<Choice> left, List<Choice> right) {
        for (int i = 0; i < Math.min(left.size(), right.size()); i++) {
            int order = Integer.compare(left.get(i).candidate.order, right.get(i).candidate.order);
            if (order != 0) return order;
        }
        return Integer.compare(left.size(), right.size());
    }

    private Candidate candidate(Quaterniond fixed) {
        // Index absolute components so q and -q share a cell. Check both sides of cell boundaries.
        for (int x = first(fixed.x); x <= last(fixed.x); x++) {
            for (int y = first(fixed.y); y <= last(fixed.y); y++) {
                for (int z = first(fixed.z); z <= last(fixed.z); z++) {
                    for (int w = first(fixed.w); w <= last(fixed.w); w++) {
                        var matches = cells.get(key(x, y, z, w));
                        if (matches == null) continue;
                        for (var match : matches) {
                            if (sameRotation(match.fixed, fixed)) return match;
                        }
                    }
                }
            }
        }
        var result = new Candidate(candidates.size(), fixed);
        candidates.add(result);
        var key = key(cell(fixed.x), cell(fixed.y), cell(fixed.z), cell(fixed.w));
        cells.computeIfAbsent(key, ignored -> new ArrayList<>()).add(result);
        return result;
    }

    private static int cell(double value) {
        return (int) (Math.abs(value) * CELL_SCALE);
    }

    private static int first(double value) {
        return cell(Math.abs(value) - EPSILON);
    }

    private static int last(double value) {
        return cell(Math.abs(value) + EPSILON);
    }

    private static long key(int x, int y, int z, int w) {
        return (long) x << (3 * CELL_BITS) | (long) y << (2 * CELL_BITS) | (long) z << CELL_BITS | w;
    }

    private static boolean sameRotation(Quaterniond a, Quaterniond b) {
        double sign = Math.copySign(1, a.dot(b));
        double x = a.x - sign * b.x;
        double y = a.y - sign * b.y;
        double z = a.z - sign * b.z;
        double w = a.w - sign * b.w;
        return x * x + y * y + z * z + w * w <= EPSILON * EPSILON;
    }

    private Set<Candidate> select() {
        var selected = new HashSet<Candidate>();
        var unseen = new BitSet(options.size());
        unseen.set(0, options.size());
        for (int first = unseen.nextSetBit(0); first >= 0; first = unseen.nextSetBit(first + 1)) {
            if (options.get(first).size() == 1 && options.get(first).getFirst().coverage.size() == 1) {
                selected.add(options.get(first).getFirst());
                unseen.clear(first);
                continue;
            }
            var component = new BitSet();
            var pending = new ArrayList<Integer>();
            var connected = new LinkedHashSet<Candidate>();
            unseen.clear(first);
            pending.add(first);
            for (int i = 0; i < pending.size(); i++) {
                int row = pending.get(i);
                component.set(row);
                for (var candidate : options.get(row)) {
                    if (!connected.add(candidate)) continue;
                    for (int index : candidate.coverage) {
                        if (!unseen.get(index)) continue;
                        unseen.clear(index);
                        pending.add(index);
                    }
                }
            }
            var remaining = (BitSet) component.clone();
            var best = new ArrayList<Candidate>();
            while (!remaining.isEmpty()) {
                // Avoid rescanning a large connected component for every greedy step.
                var pool = pending.size() > MAX_COMPONENT ? options.get(remaining.nextSetBit(0)) : connected;
                var largest = pool.stream().max(Comparator.comparingInt(c -> c.count(remaining))).orElseThrow();
                largest.cover(remaining);
                best.add(largest);
            }
            if (best.size() > 1 && pending.size() <= MAX_COMPONENT) {
                best = search(component, new ArrayList<>(), best, best.getFirst().coverage.size(), new HashMap<>());
            }
            selected.addAll(best);
        }
        return selected;
    }

    private ArrayList<Candidate> search(
        BitSet remaining,
        ArrayList<Candidate> path,
        ArrayList<Candidate> best,
        int maxCoverage,
        Map<BitSet, Integer> visited
    ) {
        if (remaining.isEmpty()) return path.size() < best.size() ? new ArrayList<>(path) : best;
        int budget = best.size() - path.size();
        if (Math.ceilDiv(remaining.cardinality(), maxCoverage) >= budget || statesLeft == 0) return best;
        if (visited.getOrDefault(remaining, Integer.MAX_VALUE) <= path.size()) return best;
        statesLeft--;
        visited.put(remaining, path.size());

        // Each mutually incompatible row needs at least one additional display.
        var separate = (BitSet) remaining.clone();
        for (int i = separate.nextSetBit(0); i >= 0; i = separate.nextSetBit(i + 1)) {
            if (--budget == 0) return best;
            for (var candidate : options.get(i)) candidate.cover(separate);
        }
        int pivot = remaining.nextSetBit(0);
        for (int i = remaining.nextSetBit(pivot + 1); i >= 0; i = remaining.nextSetBit(i + 1)) {
            if (options.get(i).size() < options.get(pivot).size()) pivot = i;
        }
        for (var candidate : options.get(pivot)) {
            var next = (BitSet) remaining.clone();
            candidate.cover(next);
            path.add(candidate);
            best = search(next, path, best, maxCoverage, visited);
            path.removeLast();
        }
        return best;
    }
}
