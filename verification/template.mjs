import { mkdirSync, writeFileSync } from "node:fs";
import { crc32, deflateSync } from "node:zlib";

const pivots = {
    "head": [0, 22.5, 0],
    "chest": [0, 18.75, 0],
    "waist": [0, 15, 0],
    "hip": [0, 11.25, 0],
    "left_arm": [-5, 22, 0],
    "right_arm": [5, 22, 0],
    "left_forearm": [-5, 16.5, 0],
    "right_forearm": [5, 16.5, 0],
    "left_leg": [-1.875, 11.25, 0],
    "right_leg": [1.875, 11.25, 0],
    "left_foreleg": [-1.875, 5.625, 0],
    "right_foreleg": [1.875, 5.625, 0]
};

const slots = {
    helmet: ["ph_head"],
    chestplate: ["pc_chest", "pw_waist", "pla_left_arm", "plfa_left_forearm", "pra_right_arm", "prfa_right_forearm"],
    leggings: ["phip_hip", "pll_left_leg", "prl_right_leg"],
    boots: ["plfl_left_foreleg", "prfl_right_foreleg"]
};

function png(rgb) {
    const word = n => {
        const bytes = Buffer.alloc(4);
        bytes.writeUInt32BE(n);
        return bytes;
    };

    const chunk = (name, bytes) => {
        const body = Buffer.concat([Buffer.from(name), bytes]);
        return Buffer.concat([word(bytes.length), body, word(crc32(body))]);
    };
    return "data:image/png;base64," + Buffer.concat([
        Buffer.from("89504e470d0a1a0a", "hex"),
        chunk("IHDR", Buffer.from("00000001000000010802000000", "hex")),
        chunk("IDAT", deflateSync(Buffer.from([0, ...rgb]))),
        chunk("IEND", Buffer.alloc(0))
    ]).toString("base64");
}

let counter = 0;
const uuid = () => "00000000-0000-4000-8000-" + String(++counter).padStart(12, "0");
const group = (name, origin = [0, 0, 0]) => ({ name, uuid: uuid(), origin, children: [] });

function build(example) {
    const elements = [];
    const outliner = [];
    const add = (parent, name, from, to, texture = 0) => {
        const faces = Object.fromEntries(["north", "south", "west", "east", "up", "down"].map(direction =>
            [direction, { uv: [0, 0, 16, 16], texture, rotation: direction === "up" ? 90 : 0 }]));
        const cube = { uuid: uuid(), name, type: "cube", from, to, origin: parent.origin, faces };
        elements.push(cube);
        parent.children.push(cube.uuid);
        return cube;
    };
    if (!example) {
        const reference = group("reference");
        reference.export = false;
        outliner.push(reference);
        for (const [name, [x, y]] of Object.entries(pivots)) {
            const head = name === "head";
            const torso = ["waist", "chest", "hip"].includes(name);
            const w = head || torso ? 3.75 : 1.875;
            const z = head ? 3.75 : 1.875;
            const bottom = head || torso ? y : y - 5.625;
            const top = head ? y + 7.5 : torso ? y + 3.75 : y;
            add(reference, name, [x - w, bottom, -z], [x + w, top, z], 2).export = false;
        }
    }
    for (const [name, limbs] of Object.entries(slots)) {
        const slot = group(name);
        const parts = new Map();
        for (const bone of limbs) {
            const limb = bone.slice(bone.indexOf("_") + 1);
            const part = group(bone, pivots[limb]);
            parts.set(limb, part);
            const parent = limb.endsWith("_forearm") ? parts.get(limb.replace("_forearm", "_arm")) : slot;
            parent.children.push(part);
            const [x, y] = part.origin;
            if (limb === "head") {
                add(part, "circlet", [-4.6, 28, -4.6], [4.6, 29.6, 4.6]);
                const dyed = group("ph_dyed_jewel", [0, 29, -4.8]);
                const gem = group("gem", dyed.origin);
                gem.rotation = [0, 0, 22.5];
                slot.children.push(dyed);
                dyed.children.push(gem);
                add(gem, "crystal", [-1, 28, -5.2], [1, 30, -4.5], 1).rotation = [0, 0, 22.5];
            } else if (limb === "chest") {
                const dyed = group("dyed_pc_cloth", part.origin);
                slot.children.push(dyed);
                add(part, "rim", [-4.4, 21.9, -2.6], [4.4, 22.8, 2.6]);
                add(dyed, "plate", [-4.2, 18.5, -2.4], [4.2, 22.8, 2.4], 1).inflate = 0.1;
            } else if (limb === "waist") {
                add(part, "sash", [-4.2, 15.4, -2.4], [4.2, 16.9, 2.4]);
            } else if (limb.endsWith("_arm")) {
                add(part, "pauldron", [x - 2.8, y - 2.5, -2.7], [x + 2.8, y + 1, 2.7]);
            } else if (limb.endsWith("_forearm")) {
                const cuff = group("dyed_cuff", part.origin);
                part.children.push(cuff);
                add(cuff, "bracer", [x - 2.35, y - 4.9, -2.35], [x + 2.35, y - 2.5, 2.35], 1);
            } else if (limb === "hip") {
                add(part, "belt", [-4.25, 12, -2.5], [4.25, 13.5, 2.5]);
            } else if (limb.endsWith("_leg")) {
                add(part, "guard", [x - 1.86, y - 3, -2.45], [x + 1.86, y - 1.4, 2.45]);
            } else if (limb.endsWith("foreleg")) {
                add(part, "boot", [x - 2.1, 0, -2.4], [x + 2.1, 3, 2.4]);
            }
        }
        outliner.push(slot);
    }
    const textures = [[255, 181, 51], [255, 255, 255], [95, 113, 139]].slice(0, example ? 2 : 3)
        .map((rgb, i) => ({ name: "material" + i + ".png", id: String(i), uuid: uuid(), internal: true, source: png(rgb) }));
    return {
        meta: { format_version: "4.10", model_format: "free", box_uv: false },
        resolution: { width: 16, height: 16 },
        elements,
        outliner,
        textures
    };
}

mkdirSync("examples/assets/example/equipment", { recursive: true });
writeFileSync("examples/template.bbmodel", JSON.stringify(build(false), null, 4) + "\n");
writeFileSync("examples/assets/example/equipment/knight.bbmodel", JSON.stringify(build(true), null, 4) + "\n");
