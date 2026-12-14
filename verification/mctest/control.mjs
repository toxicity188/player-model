import { Client } from "@modelcontextprotocol/sdk/client/index.js";
import { StdioClientTransport } from "@modelcontextprotocol/sdk/client/stdio.js";
import { mkdir, readFile, writeFile } from "node:fs/promises";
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
        case "status": return call("mc_status");
        case "quit": return call("mc_quit");
        default: return call("mc_command", { command: "playermodeltest " + input, ticks: 12 });
    }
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
    const snapshot = await call("mc_snapshot");
    if (snapshot.screen?.simpleName === "PackConfirmScreen") {
        const accept = snapshot.widgets.find(widget => widget.text === "Yes");
        if (!accept) throw Error("No pack confirmation button");
        await call("mc_click_widget", { id: accept.id });
    }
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
    shots.aegis_gold = ["front"];
    shots.aegis_darker = ["front"];
    for (const name of ["aegis", "ranger", "arcanist"]) {
        for (const animation of ["twist", "salute", "stride", "roll"]) {
            const start = (await events()).length;
            const scene = name + "_" + animation;
            await step(scene);
            await step("camera angle");
            for (let frame = 0; frame < 9; frame++) {
                await wait(440);
                await step("shot=" + scene + "-" + frame);
            }
            const result = (await events()).slice(start).match(/Gallery (\w+) moved (\d+) max error (\S+)/);
            if (result?.[1] !== scene || Number(result[2]) !== 12 || !(Number(result[3]) < 0.0001)) {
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
            const count = scene === "rpg" ? 72 : scene.endsWith("_slots") ? 60 : 24;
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
        if (["capture", "rpg-capture", "motion", "paths", "rotations"].includes(arg)) {
            await gallery(arg);
            continue;
        }
        const result = await step(arg);
        if (result) console.log(arg, JSON.stringify(result).slice(0, 1400));
    }
} finally {
    await client.close();
}
