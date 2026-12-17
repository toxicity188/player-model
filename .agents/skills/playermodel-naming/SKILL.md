---
name: playermodel-naming
description: Choose and review names for PlayerModel Java classes, nested types, methods, and fields. Use when adding internal types or refactoring names while preserving public APIs and resource-pack output.
---

# PlayerModel naming

Read [AGENTS.md](../../../AGENTS.md) and follow [Java style](../java-code-style/SKILL.md) and [formatting](../code-formatting/SKILL.md). Trace the declaration, its callers, and the values it owns. Identify what happens during compilation and what remains available at runtime.

## Name the domain and responsibility

Choose a name that makes sense at an import or call site. Follow the pattern in BetterModel v3's `BlueprintElement`, `PackObfuscator`, and `TextureIndexer`. Use the role that describes the actual work.

| Role | When to use it | PlayerModel examples |
| --- | --- | --- |
| Data | Represents a source document, selection, or output value | `BlockbenchData`, `EquipmentData`, `ModelData` |
| Reader | Reads and validates bounded asset input | `AssetReader` |
| Compiler | Converts inputs into definitions, models, or encoding tables | `BlockbenchCompiler`, `VanillaEquipmentCompiler`, `EquipmentCompiler`, `SkinCompiler` |
| Definition | Describes one asset and slot with its geometry and material bindings | `EquipmentDefinition` |
| Registry | Retains compiled entries for runtime lookup | `EquipmentRegistry` |
| Builder | Accumulates configuration or assembles output | `PlayerModel.Builder`, `PackBuilder` |
| Preset | Supplies reusable geometry or UV rules | `ArmorPreset`, `SkinPreset` |
| Layout | Assigns positions within Custom Model Data (CMD) lists | `CustomModelDataLayout`, `SlotLayout` |

Prefer a precise domain noun when it already explains the type. Keep `EquipmentGeometry`, `EquipmentTexture`, `TrimTexture`, `PackNaming`, and `CubeRotationGroups` concise. Distinguish source types such as `BlockbenchData.Texture` from compiled equipment bindings.

Keep nested types with their owner. Give imported nested types enough context to stand alone, as in `EquipmentRegistry.EquipmentCompiler` and `PackBuilder.PackNaming`. Short private names such as `Key` and `Entry` work when their owner supplies the context. Distinguish similar private types by purpose, such as `TrimBinding` for a source mask and `TrimSelectorKey` for cache identity.

## Name methods and fields at the call site

- Use verbs for work that has a specific effect. Examples include `compileDirectory`, `allocateLayouts`, `appendSelectors`, and `validateTexture`.
- Make conversion direction explicit with `decodePng` and `encodePng`. Keep clear calls such as `registry.lookup(selection)` short.
- Use `Index` for one position and `Offset` for the start of a range. Compare `flagIndex()` with `stringOffset()`, `colorOffset()`, `skinColorOffset()`, and `overlayFlagOffset()`.
- Name fields by what they hold or control. Prefer `binaryOverlays` over `binary`. Keep locals such as `pack` and `compiler` when their types and scope are clear.

## Preserve contracts during renames

Check the [public type list](../../../docs/README.md#public-packages), released signatures, and actual consumers including BetterModel. Cross-package helpers can be `public` and `@ApiStatus.Internal`. Check nested types, constructors, generic signatures, and `@hidden` separately. Preserve external names and package paths.

Rename symbols and their references selectively. Keep serialized field names, resource paths, CMD ordering, cache keys, and evaluation order stable. Avoid splitting classes or adding abstractions solely to improve names.

Update affected tests, imports, Javadoc links, and internal guides. For compatibility-sensitive changes, compare public signatures and run a previously compiled consumer. For compiler changes, compare ordered pack paths and bytes plus item keys and all four CMD lists for identical inputs.
