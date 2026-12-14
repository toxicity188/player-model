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

async function gallery() {
    const log = new URL("../../test-plugin/run/logs/latest.log", import.meta.url);
    const offset = (await readFile(log, "utf8")).length;
    const status = await step("status");
    if (status.minecraftVersion !== "26.4") throw Error("Expected the isolated 26.4 client");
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
    const shots = {
        gallery: ["front", "back"],
        classic: ["front", "side", "back", "close"],
        slim: ["front", "side"],
        reference: ["front", "back"],
        materials: ["front", "back"],
        materials2: ["front"],
        vanilla: ["front", "back"],
        dye: ["front"],
        trim: ["front", "back"],
        custom: ["front", "back", "close"],
        knight: ["front", "side", "back"],
        knight_control: ["front"],
        knight_jade: ["front"],
        knight_gold: ["front", "back"],
        knight_redstone: ["front"],
        knight_joint: ["front", "side", "back"],
        rotation_xyz: ["front", "side"],
        rotation_fixed: ["front", "side"],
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
    for (const [scene, views] of Object.entries(shots)) {
        await step(scene);
        if (!(await events()).includes("Gallery scene " + scene + " displays")) throw Error("Missing scene " + scene);
        if (scene.startsWith("knight") && !(await events()).includes("Gallery scene " + scene + " displays 24")) {
            throw Error("Expected 12 skin and 12 equipment displays for " + scene);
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
        if (arg === "capture") {
            await gallery();
            continue;
        }
        const result = await step(arg);
        if (result) console.log(arg, JSON.stringify(result).slice(0, 1400));
    }
} finally {
    await client.close();
}
