# PlayerModel developer guide

Use one compiled `PlayerModel` for everyone who has the same resource pack. Supply skin and cape pixels per player. Select equipment separately for each occupied slot. Combine the cached inputs with `CompiledParts.compose` before updating the twelve joint items.

## Choose a task

| I want to… | Guide |
| --- | --- |
| Install the library and build my first pack | [Getting started](getting-started.md) |
| Choose a namespace, Gson instance, rotations and display contexts | [Compiler configuration](configuration.md) |
| Encode a skin, hide sleeves or attach a cape | [Skins and capes](skins.md) |
| Equip armor, dye it or swap a texture and trim | [Equipment](equipment.md) |
| Split a Blockbench model at the joints and paint a trim mask | [Custom equipment](custom-equipment.md) |
| Load an offline client, verify a download or supply my own assets | [Vanilla assets](vanilla-assets.md) |
| Write a ZIP, merge entries or shorten paths | [Resource packs](resource-pack.md) |
| Apply item components and position limbs, wings and capes | [Runtime integration](runtime-integration.md) |
| Pick a client format and understand its limits | [Compatibility](compatibility.md) |

## Public packages

Import `PlayerModel` from `io.github.toxicity188.playermodel`. The following packages are relative to that root.

| Package | Public types |
| --- | --- |
| `model` | `CompiledParts`, `DisplayContext`, `ModelData`, `PlayerLimb`, `RotationMode`, `Wing` |
| `skin` | `SkinLayer`, `SkinType` |
| `equipment` | `EquipmentData`, `EquipmentSlot` |
| `pack` | `PackResource`, `ResourceKey` |
| `vanilla` | `VanillaAssets` |

Each Java example includes its imports. Save it under the public class name with a `.java` extension. Examples that take a `PlayerModel` expect the same snapshot you used to generate the client's pack.

[Project overview](../README.md)
