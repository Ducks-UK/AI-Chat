# DuckGPT Chat — Fabric 1.21.11

A client-side Fabric mod for Minecraft **1.21.11**. This version uses the same direct Gemini `generateContent` API approach as the supplied U.R.A.I. 1.21.11 reference mod.

## No browser or bridge required

DuckGPT sends requests directly from Minecraft to Google's Gemini Developer API using Java's built-in HTTP client. There is no HTML tab, Node.js process, local bridge, or separate AI application to keep open.

## Build with GitHub Actions

1. Upload the contents of this project to the root of a GitHub repository.
2. Open **Actions**.
3. Select **Build DuckGPT Fabric 1.21.11** and run it, or push a commit to `main`/`master`.
4. Download the `DuckGPT-Fabric-1.21.11` artifact from the successful run.
5. Use the remapped `.jar` from the artifact in the Minecraft instance's `mods` folder.

The build uses Java 21, Fabric Loom 1.14, Minecraft 1.21.11, Yarn mappings, Fabric Loader 0.18.3 and Fabric API 0.141.7+1.21.11.

## Install

Install Fabric Loader for Minecraft 1.21.11 and Fabric API 0.141.7+1.21.11. Put the built `duckgpt-*.jar` in the instance's `mods` folder.

## Configure

1. Launch Minecraft with the mod installed.
2. Enter a world or server and type `/duckgpt`.
3. Paste your Gemini API key into the first field. It is masked while typing.
4. Keep the default model `gemini-3.8-flash`, or enter another Gemini model ID available to your API key.
5. Leave **AI processing** ON and click **Save & Close**.

The key and settings are saved locally in `config/duckgpt.json`. The key is not written to the Minecraft log. Do not share that config file or commit it to a public repository. Use a key restricted to the Gemini API and monitor its usage/limits.

## Chat behavior

- With AI processing enabled, type a message that includes your exact Minecraft username, for example `Ducks_UK: How do I bake a cake?`.
- DuckGPT removes every case-insensitive occurrence of your username and sends the remaining text to Gemini.
- The original trigger message is cancelled and Gemini's reply is sent as your chat message.
- Messages without your username pass through unchanged.
- If the key is missing, the request fails, the response is empty, or Gemini is unavailable, the mod reports the problem and sends the cleaned question instead of silently dropping it.
- Only one request is processed at a time. This also prevents overlapping or recursive requests.
- Network requests run asynchronously off the Minecraft client thread.

## API details

The mod uses the Gemini Developer API `models/{model}:generateContent` endpoint and the `x-goog-api-key` header. The default model is `gemini-3.8-flash`. Google model access and quotas are controlled by the API key/project, and model availability may change.

## Important privacy note

Messages that contain your Minecraft username are sent to Google's Gemini API after the username is removed. Do not send passwords, private information, or anything you do not want sent to the API provider.
