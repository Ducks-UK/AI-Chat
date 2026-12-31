# DuckGPT Chat Bridge — Fabric 26.2

A **client-side** Fabric mod plus a tiny local relay. The included patched DuckGPT page keeps running WebLLM in your browser; the relay passes Minecraft requests to that page over a local WebSocket. No second model copy or cloud API is needed.

## Version/toolchain

- Minecraft Java Edition: **26.2**
- Java: **25**
- Fabric Loader: **0.19.5** (metadata accepts 0.19.3+)
- Fabric API: **0.161.2+26.2**
- Fabric Loom: **1.17.19**
- Gradle: **9.5.1**

## Build on GitHub (no local Java or Gradle install)

This repository includes `.github/workflows/build.yml`. Upload the project contents to a GitHub repository, then:

1. Open the repository's **Actions** tab.
2. Select **Build Fabric mod**.
3. Choose **Run workflow** (or push a commit; builds also run automatically on pushes and pull requests).
4. Open the completed workflow run and download the **duckgpt-fabric-26.2** artifact from its Artifacts section.
5. Unzip the downloaded artifact. The mod JAR is inside.

GitHub's hosted runner installs Java 25 and Gradle 9.5.1 for the build. You do not need to install either on your own device.

The JAR is also created at `build/libs/duckgpt-chat-1.0.0.jar` inside the workflow runner. This project does not include a local Gradle wrapper because the GitHub Actions workflow installs the pinned Gradle version directly.

## Build locally (optional)

If you already have JDK 25 and Gradle 9.5.1, run `gradle --no-daemon clean build` from the project directory.

## Install

1. Install Minecraft Java 26.2, Fabric Loader 0.19.5, Fabric API **0.161.2+26.2**, JDK 25, and Node.js LTS.
2. Build this project using the commands below, then put `build/libs/duckgpt-chat-1.0.0.jar` and Fabric API in the instance `mods` folder.
3. Open `DuckGPT-Minecraft.html` in the same browser you use for DuckGPT. This is the patched copy of the HTML you provided; your original file is unchanged. Load a model in DuckGPT as usual.
4. Start the local relay: Windows: double-click `bridge/start-windows.bat`. macOS/Linux: run `bridge/start-linux-macos.sh`.
5. Keep the DuckGPT tab and relay running, launch Minecraft, and enter `/duckgpt` to open settings.
6. Turn AI processing ON. Mention your exact Minecraft username in a normal chat message to trigger rewriting. Messages without your username pass through unchanged.

The relay uses only Node.js built-in modules and listens only on `127.0.0.1` (your own computer).

## In-game behavior

- AI processing starts OFF. The toggle and selected model are persisted.
- With the toggle OFF, chat is not changed by this mod.
- With it ON, a message is intercepted only if it contains the local player's username (case-insensitive).
- Every literal occurrence of the username is removed. The remaining text is cleaned and sent to the bridge.
- If the username is absent, the message passes through unchanged.
- The AI response is cleaned and checked before sending.
- HTTP errors, invalid/empty output, and timeouts fall back to sending the cleaned original. A disconnect before completion is reported in the status.
- Commands are not intercepted; this applies to ordinary outgoing player chat.
- AI processing and HTTP I/O run on a worker thread. Sending back to the game is scheduled on the client thread. The mod uses the direct connection send method for the completed message, so it does not re-enter the outgoing chat event.

## Local bridge contract

The Node relay listens at `http://127.0.0.1:8765/generate` and the patched DuckGPT page connects to `ws://127.0.0.1:8766`. Keep both running.

The mod sends an HTTP `POST` with JSON:

```json
{
  "model": "Qwen2.5-Coder-1.5B-Instruct-q4f16_1-MLC",
  "message": "cleaned chat text"
}
```

The bridge must return a 2xx response with JSON:

```json
{
  "text": "generated chat text"
}
```

The relay forwards the selected model ID and message to the browser page. The page calls DuckGPT's existing `loadModel(modelId)` and `engine.chat.completions.create(...)`, then returns the generated text. If the browser tab is closed, no model is loaded, or inference fails, the mod sends its cleaned fallback message and reports the error. The model remains in the browser; the Node process does not load model weights.

## Configuration

After first launch, edit:

`<minecraft instance>/config/duckgpt-chat.json`

Example:

```json
{
  "enabled": false,
  "modelIndex": 0,
  "endpoint": "http://127.0.0.1:8765/generate"
}
```

`modelIndex` is zero-based and cycles through all ten supplied model IDs in the requested order. The GUI shows the current selection. Restart or reopen the screen after manual config edits.

## Chat validation

The cleaner removes Minecraft section-sign formatting sequences, control/format characters, and undefined code points; it collapses line breaks/tabs and repeated spaces, trims edges, and limits output to 256 Unicode code points. It preserves ordinary readable Unicode, spaces, and punctuation. It is applied both before the bridge request and to its response.

If removing the username leaves no text, the mod leaves the original message alone and reports why rather than sending an empty chat packet.

## Notes / limitations

- The HTTP endpoint is trusted with the text you mention it in chat. Do not send passwords, private information, or anything you do not want the local bridge/model to process.
- The mod cannot guarantee server acceptance of a message; server-side chat limits and moderation still apply.
- There is no cancel button; the local relay request is bounded by 45 seconds. If you disconnect while it is running, the message is not sent and the status records the cancellation.
- This source targets the Mojang-named 26.2 toolchain. Fabric's 26.2 porting notes specify Loom 1.17 and Gradle 9.5.1. If the ecosystem publishes a newer compatible patch, update the pinned dependency versions together.
