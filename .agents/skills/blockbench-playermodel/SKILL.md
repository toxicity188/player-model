---
name: blockbench-playermodel
description: Create, edit, or check PlayerModel equipment .bbmodel resources in Blockbench Desktop using Generic Model (free). Use for armor groups, limb pivots, dyed cubes, UVs, and textures in this repository.
---

# PlayerModel equipment

1. Read [blockbench-use](../blockbench-use/SKILL.md). Use the project's `blockbench` MCP server with Blockbench Desktop running. Check `get_capabilities` with `include_tools=true`. If the project is null, open the requested file or start from a copy of [template.bbmodel](../../../examples/template.bbmodel). Refresh the tools after opening the project. Verify the active project name and `format_id=free` before editing.
2. Inspect `list_outline` and `list_textures`. Use [modeling](../blockbench-modeling/SKILL.md) for cubes and groups and [texturing](../blockbench-texturing/SKILL.md) for UVs and PNGs. The [knight example](../../../examples/assets/example/equipment/knight.bbmodel) shows a complete asset.
3. Follow the [bone tags and pivot table](../../../README.md#authoring-and-coordinates). Keep the reference group excluded from export. Use only the required slot roots from `helmet`, `chestplate`, `leggings`, and `boots`. Bind each exported cube through a tagged group such as `pc_chest` or `dyed_pc_cloth`. Split cubes at joints and keep the template pivots. Use static cubes with explicit per-face UVs. Embed PNGs or keep relative PNGs beside or below the model.
4. Check the outline, textures and preview after editing. For editable output, use the `project` codec with `export_model` and a destination under `assets/<namespace>/equipment/<path>.bbmodel`. Preserve the template and existing assets unless editing them was requested. Check the written file and referenced PNGs. If Desktop prompts for file access, distinguish a successful in-memory compile from a saved file.
