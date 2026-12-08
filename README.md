# AnyModelBot Mobile

Native Android implementation inspired by [AnyModelBot](https://github.com/modelflare-ai/AnyModelBot). This is a Kotlin and Jetpack Compose app, not an Electron wrapper.

## Implemented in 0.1.0

- Android 6.0+ (min SDK 23).
- ARMv7 and ARM64 APK targets.
- Multiple agents with individual names, editable personas, optional model-ID overrides and separate chat histories.
- Clear individual agent chat histories without deleting saved memories.
- Agent deletion with associated local history and memory cleanup.
- Sequential team runs with up to five selected agents.
- OpenAI-compatible Chat Completions, Anthropic Messages and native Gemini generateContent APIs.
- API-key encryption using Android Keystore (AES-GCM).
- Local SQLite chat, agent, memory and skill storage.
- User-managed per-agent memory notes (add and delete).
- Skill library controls (import, enable/disable and delete).
- Import text-based SKILL.md files into local skill library.

## Build

Requires JDK 17 and Android SDK platform 35.

Run: gradle assembleDebug

APK output: app/build/outputs/apk/debug/app-debug.apk

GitHub Actions builds the debug APK on pushes and pull requests and uploads it as an artifact.

## Configure a model

Open Settings, choose API format, enter provider base URL, model ID and API key, then save. OpenAI-compatible providers are called through /chat/completions. Anthropic uses its Messages endpoint. Gemini uses the native generateContent endpoint. Model usage may incur provider charges; the app does not include free inference.

## Privacy

API keys are encrypted using a key held by Android Keystore. Chats, agents, memories and skills are stored in the app's private SQLite database. Prompts and conversation context are sent to the selected model provider when you submit a request. Avoid storing sensitive personal information in memories or prompts.

## Compatibility

The project targets Android API 23+ and packages armeabi-v7a and arm64-v8a. Physical-device validation is still required before claiming tested compatibility with a specific handset.

## Upstream attribution

This is an independent Android implementation inspired by AnyModelBot (https://github.com/modelflare-ai/AnyModelBot), licensed under MIT. It does not bundle the upstream Electron application, Node.js backend, DSH runtime or desktop computer-control subsystem. See NOTICE.md and LICENSE.

## Roadmap

Still planned: streaming and cancellation; multiple named conversation sessions; tool/function calling and a mobile automation runtime; ZIP skill import/export; provider/model discovery; background tasks and notifications; Android share-sheet and document tools; automated tests and physical-device validation. Desktop computer control and desktop channel adapters are not included.
