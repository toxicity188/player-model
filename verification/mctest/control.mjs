import { Client } from "@modelcontextprotocol/sdk/client/index.js";
import { StdioClientTransport } from "@modelcontextprotocol/sdk/client/stdio.js";
import assert from "node:assert/strict";
import { mkdir, readFile, rmdir, unlink, writeFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import { setTimeout as wait } from "node:timers/promises";

const client = new Client({ name: "playermodel", version: "1" });
const artifacts = new URL("artifacts/", import.meta.url);
await mkdir(artifacts, { recursive: true });
await client.connect(new StdioClientTransport({
    command: process.execPath,
    args: [fileURLToPath(new URL("node_modules/mctest-mcp/dist/index.js", import.meta.url))],
    env: { MCTEST_PORT: "25612" }
}));

async function call(name, args = {}) {
    const result = await client.callTool({ name, arguments: args });
    if (result.isError) throw Error(result.content[0].text);
    const text = result.content.find(part => part.type === "text")?.text;
    if (name === "mc_screenshot") {
        const image = result.content.find(part => part.type === "image");
        await writeFile(new URL(args.name + ".jpg", artifacts), Buffer.from(image.data, "base64"));
    }
    try {
        return JSON.parse(text);
    } catch {
        return text;
    }
}

async function step(input) {
    const [op, value] = input.split("=");
    switch (op) {
        case "wait": return wait(Number(value));
        case "connect": return call("mc_connect", { address: "127.0.0.1:25584", timeoutMs: 30000 });
        case "shot": return call("mc_screenshot", { name: value, maxSize: 768 });
        case "key": return call("mc_key", { key: value });
        case "click": return call("mc_click_widget", { id: value });
        case "screen": return (await call("mc_snapshot")).screen;
        case "accept": {
            const snapshot = await call("mc_snapshot");
            if (snapshot.screen?.simpleName !== "PackConfirmScreen") return;
            const accept = snapshot.widgets.find(widget => widget.text === "Yes");
            if (!accept) throw Error("No pack confirmation button");
            return call("mc_click_widget", { id: accept.id });
        }
        case "status": return call("mc_status");
        case "pm": return call("mc_command", { command: "pmtest " + value, ticks: 16 });
        case "type": return call("mc_type", { text: value });
        case "displays": return call("mc_entities", { type: "minecraft:item_display", limit: 100 });
        case "quit": return call("mc_quit");
        default: return call("mc_command", { command: "playermodeltest " + input, ticks: 12 });
    }
}

async function integration(events) {
    const command = async (args, expected) => {
        const result = await call("mc_command", { command: "pmtest " + args, ticks: args === "reload" ? 60 : 24 });
        const text = result.output.map(line => line.text).join("\n");
        if (expected) assert.ok(text.includes(expected), args + " returned " + text);
        return text;
    };
    const pack = async () => {
        const offset = (await events()).length;
        await command("pack");
        await step("accept");
        for (let i = 0; i < 80; i++) {
            if ((await events()).slice(offset).includes("PMTest pack SUCCESSFULLY_LOADED")
                && !(await step("status")).overlay) return;
            await wait(500);
        }
        throw Error("PMTest pack was not loaded");
    };
    const ids = async () => (await step("displays")).entities.map(e => e.uuid).sort();
    await step("classic");
    await step("clear");
    await pack();
    await command("help", "/pmtest spawn");
    await command("list", "pm_player");
    await command("spawn pm_player", "skin=classic");
    const initial = await ids();
    assert.equal(initial.length, 16);
    await command("skin ModelTester", "skin=ModelTester");
    await command("sync", "skin=ModelTester");
    await command("equip head rpg:aegis", "HEAD rpg:aegis");
    await command("equip chest rpg:arcanist", "CHEST rpg:arcanist");
    await command("equip legs diamond", "LEGS minecraft:diamond");
    await command("equip feet gold", "FEET minecraft:gold");
    await step("shot=pm-mixed");
    await command("animate stride", "animation=stride");
    await command("texture chest rpg:dusk", "texture=rpg:dusk");
    await command("dye chest #FF3761", "dye=#FF3761");
    await command("trim chest rpg:filigree gold", "trim=rpg:filigree/minecraft:gold");
    await command("glint chest true", "CHEST rpg:arcanist glint=true");
    await step("shot=pm-stride");
    await wait(450);
    await step("shot=pm-stride2");
    await command("stop", "animation=-");
    await command("equip feet elytra", "PMTest 오류");
    await command("trim chest rpg:filigree missing", "PMTest 오류");
    await command("glint chest maybe", "PMTest 오류");
    await command("info", "FEET minecraft:gold");
    assert.ok(!(await command("unequip legs", "FEET minecraft:gold")).includes("LEGS "));
    await step("shot=pm-boots");
    await command("reset", "skin=classic");
    assert.deepEqual(await ids(), initial);
    assert.equal((await events()).split("PMTest pack SUCCESSFULLY_LOADED").length, 2);
    await command("remove", "제거 완료");
    assert.deepEqual(await ids(), []);
    console.log("Same 16 display UUIDs across edits, zero after remove");

    await step("diamond_stride");
    await wait(5200);
    const probe = (await events()).match(/Gallery diamond_stride moved 12 limb displays (\d+)/);
    assert.equal(Number(probe?.[1]), 12, "Animated limb displays");
    const animated = await ids();
    console.log(probe[0]);
    await step("shot=pm-overlap");
    await step("cape_reference");
    const original = await ids();
    assert.equal(animated.length, original.length);
    const capture = async (view, name) => {
        await step("camera " + view);
        await wait(650);
        await step("shot=" + name);
    };
    await wait(1700);
    for (const view of ["back", "front", "side"]) await capture(view, "legacy-" + view);
    await step("clear");
    await step("camera preview");
    await command("spawn pm_steve", "skin=classic");
    const steve = await ids();
    assert.equal(steve.length, original.length);
    assert.equal(steve.length, 15);
    await command("cape file:sample", "cape=file:sample");
    for (const view of ["back", "front", "side"]) await capture(view, "cape-" + view);
    await command("equip chest diamond", "CHEST minecraft:diamond");
    await capture("side", "cape-armored");
    await command("unequip chest", "cape=file:sample");
    await capture("side", "cape-restored");
    await command("equip chest diamond", "CHEST minecraft:diamond");
    await command("animate flutter", "animation=flutter");
    await wait(350);
    await step("shot=cape-flutter");
    await command("stop", "animation=-");
    await command("unequip chest", "cape=file:sample");
    await command("skin file:slim slim", "skin=file:slim/SLIM");
    await command("cape file:missing", "PMTest 오류");
    await command("info", "cape=file:sample");
    await command("cape clear", "cape=-");
    await command("equip legs diamond", "LEGS minecraft:diamond");
    await command("equip feet gold", "FEET minecraft:gold");
    assert.deepEqual(await ids(), steve);
    await step("camera preview");
    await command("spawn pm_player", "skin=classic");
    const attachments = await ids();
    await command("skin file:slim slim", "skin=file:slim/SLIM");
    await command("equip legs diamond", "LEGS minecraft:diamond");
    await command("equip feet gold", "FEET minecraft:gold");
    await command("head carved_pumpkin", "HEAD minecraft:carved_pumpkin");
    await capture("front", "pm-pumpkin");
    await command("head skeleton_skull", "HEAD minecraft:skeleton_skull");
    await capture("front", "pm-skull");
    await command("head clear", "skin=file:slim");
    await command("equip head iron", "HEAD minecraft:iron");
    await command("equip chest diamond", "CHEST minecraft:diamond");
    await step("shot=pm-plain");
    for (const slot of ["head", "chest", "legs", "feet"]) {
        await command("glint " + slot + " true", "glint=true");
        await step("shot=pm-glint-" + slot);
        assert.ok(!(await command("glint " + slot + " false")).includes("glint=true"));
    }
    await command("unequip head", "skin=file:slim");
    await command("equip chest elytra", "CHEST minecraft:elytra");
    await command("glint chest true", "CHEST minecraft:elytra glint=true");
    await capture("back", "pm-elytra");
    await command("unequip chest", "FEET minecraft:gold");
    await command("animate stride", "animation=stride");
    await command("equip chest rpg:ranger", "CHEST rpg:ranger");
    await command("texture chest rpg:dusk", "texture=rpg:dusk");
    await command("dye chest #247DB8", "dye=#247DB8");
    await command("trim chest rpg:filigree gold", "trim=rpg:filigree/minecraft:gold");
    await capture("angle", "pm-combination");
    await command("reset", "skin=classic");
    assert.deepEqual(await ids(), attachments);
    await command("remove", "제거 완료");
    assert.deepEqual(await ids(), []);
    console.log("All 13 player tags, same 15 display UUIDs, zero after remove");

    const root = new URL("../../test-plugin/run/plugins/PlayerModelTest/player-assets/assets/pmprobe/", import.meta.url);
    const equipment = new URL("equipment/", root);
    const nested = new URL("nested/", equipment);
    const file = new URL("crest.bbmodel", nested);
    const reload = () => command("reload", "리로드 완료");
    const conflict = new URL("../../models/steve.bbmodel", root);
    await writeFile(conflict, await readFile(new URL("../../models/pm_player.bbmodel", root)), { flag: "wx" });
    try {
        await command("reload", "Duplicate BetterModel player steve");
    } finally {
        await unlink(conflict);
    }
    await mkdir(root); // Fail before touching a pre-existing namespace.
    const capes = new URL("../../capes/", root);
    const secondCape = new URL("pmprobe.png", capes);
    await mkdir(capes, { recursive: true });
    await writeFile(secondCape, await readFile(new URL("../../test-plugin/src/main/resources/classic.png", import.meta.url)), { flag: "wx" });
    try {
        await mkdir(equipment);
        await mkdir(nested);
        await writeFile(file, await readFile(new URL("rotations.bbmodel", import.meta.url)));
        await reload();
        await command("list", "pmprobe:nested/crest");
        await pack();
        await step("camera preview");
        await command("spawn pm_steve", "skin=classic");
        await command("cape file:sample", "cape=file:sample");
        await command("cape file:pmprobe", "cape=file:pmprobe");
        await capture("back", "pm-cape-changed");
        await command("cape clear", "cape=-");
        await capture("back", "pm-cape-cleared");
        await step("camera front");
        await command("equip head pmprobe:nested/crest", "HEAD pmprobe:nested/crest");
        await step("shot=pm-external");
        await writeFile(file, "{");
        await command("reload", "PMTest 오류");
        await command("info", "HEAD pmprobe:nested/crest");
        assert.equal((await ids()).length, 15);
    } finally {
        await unlink(secondCape);
        await unlink(file);
        for (const directory of [nested, equipment, root]) await rmdir(directory);
        await reload();
    }
    assert.deepEqual(await ids(), []);
    assert.ok(!(await command("list", "pm_player")).includes("pmprobe:"));
    const hashes = [...(await events()).matchAll(/PMTest verified .+ SHA-1 ([a-f0-9]+)/g)].map(m => m[1]);
    assert.equal(hashes.length, 2);
    assert.notEqual(hashes[0], hashes[1]);
    console.log("External and restored SHA-1", hashes);
    await pack();
    await step("camera preview");
    await command("spawn pm_steve", "skin=classic");
    await command("cape file:sample", "cape=file:sample");
    await command("cape file:pmprobe", "PMTest 오류");
    await command("equip legs diamond", "LEGS minecraft:diamond");
    await command("equip feet gold", "FEET minecraft:gold");
    await capture("back", "pm-reloaded");
    await command("remove", "제거 완료");
    assert.deepEqual(await ids(), []);
}

async function gallery(mode) {
    const log = new URL("../../test-plugin/run/logs/latest.log", import.meta.url);
    const offset = (await readFile(log, "utf8")).length;
    const status = await step("status");
    const version = process.env.PLAYERMODEL_CLIENT ?? "26.4";
    if (status.minecraftVersion !== version) throw Error("Expected the isolated " + version + " client");
    if (status.state !== "in-world") await step("connect");
    await call("mc_window_resize", { width: 1280, height: 720 });
    await step("pack");
    await step("accept");
    const events = async () => (await readFile(log, "utf8")).slice(offset);
    for (let i = 0; i < 90; i++) {
        if ((await events()).includes("Gallery pack SUCCESSFULLY_LOADED")) break;
        await wait(500);
    }
    if (!(await events()).includes("Gallery pack SUCCESSFULLY_LOADED")) throw Error("Pack was not loaded");
    for (let i = 0; i < 60 && (await step("status")).overlay; i++) {
        await wait(250);
    }
    if ((await step("status")).overlay) throw Error("Loading overlay still visible");
    await wait(1800);
    if (mode === "integration") return integration(events);
    if (mode === "paths" || mode === "rotations") {
        const scenes = mode === "rotations" ? ["rotation_fixed", "rotation_left", "rotation_xyz"] : [
            "classic", "slim", "trim", "aegis_dusk", "rotation_fixed", "reference", "sentry",
            "overlays", "aegis_trim", "dye"
        ];
        for (const scene of scenes) {
            await step(scene);
            for (const view of mode === "rotations" ? ["front", "side"] : ["front"]) {
                if (view !== "front") await step("camera " + view);
                await wait(1000);
                const name = mode === "rotations" ? scene + "-" + view : "paths-" + scene;
                console.log(name, (await step("shot=" + name)).path);
            }
        }
        await step("clear");
        return;
    }
    const shots = mode !== "capture" ? {} : {
        gallery: ["front", "back"],
        classic: ["front", "side", "back", "close"],
        slim: ["front", "side"],
        reference: ["front", "back"],
        materials: ["front", "back"],
        materials2: ["front"],
        vanilla: ["front", "back"],
        dye: ["front"],
        trim: ["front", "back"],
        rotation_xyz: ["front", "side"],
        rotation_fixed: ["front", "side"],
        rotation_left: ["front", "side"],
        joint: ["front", "side"],
        elytra: ["back"],
        folded: ["back", "side"],
        spread: ["front", "back"],
        native: ["front"],
        red: ["front"],
        blue: ["front"],
        sentry: ["front"],
        empty: ["front"]
    };
    shots.skins = ["front", "back"];
    shots.overlays = ["front", "back"];
    shots.rpg = ["front", "back"];
    for (const mode of ["slim", "dusk", "dye", "trim"]) shots["rpg_" + mode] = ["front"];
    shots.aegis_gold = ["front"];
    shots.aegis_darker = ["front"];
    for (const name of ["aegis", "ranger", "arcanist"]) {
        for (const animation of ["twist", "salute", "stride", "roll", "slim_stride"]) {
            const start = (await events()).length;
            const scene = name + "_" + animation;
            await step(scene);
            await step("camera angle");
            for (let frame = 0; frame < 9; frame++) {
                await wait(440);
                await step("shot=" + scene + "-" + frame);
            }
            const result = (await events()).slice(start).match(/Gallery (\w+) moved (\d+) limb displays (\d+)/);
            if (result?.[1] !== scene || Number(result[2]) !== 12 || Number(result[3]) !== 12) {
                throw Error(scene + " failed: " + (result?.[0] ?? "missing motion samples"));
            }
            console.log(result[0]);
        }
        shots[name] = ["front", "angle", "side", "back", "close"];
        shots[name + "_joint"] = ["front", "angle", "side", "back"];
        for (const mode of ["slots", "slim", "dusk", "default", "dye", "trim", "glint"]) {
            shots[name + "_" + mode] = ["front"];
        }
    }
    for (const [scene, views] of Object.entries(mode === "motion" ? {} : shots)) {
        await step(scene);
        if (!(await events()).includes("Gallery scene " + scene + " displays")) throw Error("Missing scene " + scene);
        if (/^(aegis|ranger|arcanist|rpg)(_|$)/.test(scene)) {
            const count = scene.startsWith("rpg") ? 36 : scene.endsWith("_slots") ? 48 : 12;
            if (!(await events()).split(/\r?\n/).some(line => line.endsWith("Gallery scene " + scene + " displays " + count))) {
                throw Error("Expected " + count + " displays for " + scene);
            }
        }
        for (const view of views) {
            if (view !== "front") await step("camera " + view);
            await wait(600);
            const info = await step("shot=" + scene + "-" + view);
            console.log(scene, view, info.path);
        }
    }
    await step("clear");
    const results = await events();
    if (results.split("Gallery pack SUCCESSFULLY_LOADED").length !== 2) throw Error("Pack was reloaded");
    console.log(results.match(/Gallery SHA-1 [a-f0-9]+/)?.[0] ?? "Using the existing published pack");
}

try {
    for (const arg of process.argv.slice(2)) {
        if (["capture", "rpg-capture", "motion", "paths", "rotations", "integration"].includes(arg)) {
            await gallery(arg);
            continue;
        }
        const result = await step(arg);
        if (result) console.log(arg, JSON.stringify(result).slice(0, 1400));
    }
} finally {
    await client.close();
}
