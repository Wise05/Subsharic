# Subsharic

Subsharic is an Android app for listening to a shared music stream with a group. A host controls playback and the queue; each listener plays the audio on their own device. Navidrome supplies the music library and audio, while a sync broker coordinates rooms and playback timing.

This is a class project for COM S 4540 (Distributed Systems) at Iowa State University.

## Repository layout

```text
sync_broker/src/                 TypeScript HTTP and WebSocket server
  server.ts                      HTTP routes, WebSocket handling, audio proxy
  managers/RoomManager.ts        In-memory rooms, host role, queue, playback state
  models/                        Runtime-checked messages and shared data shapes
  services/NavidromeService.ts   Subsonic API requests and audio cache

soundparty_android/              Android application (Kotlin, Compose, Media3)
  app/src/main/java/.../
    MainActivity.kt              UI entry point and screen wiring
    data/                         Navidrome API and media repository
    service/MediaPlaybackService.kt  ExoPlayer, MediaSession, room playback
    sync/                         Broker client, clock sync, scheduling, drift
    ui/                           Lobby, player, and sync controls
```

## How it works

1. The Android app connects to the broker over WebSocket at `/ws` and creates or joins a room.
2. The host selects a track. The broker fetches and caches the audio before accepting the new playing state.
3. The broker timestamps and broadcasts the shared state. Clients use periodic clock pings to estimate the broker clock offset.
4. Each Android playback service schedules playback against that shared time and periodically corrects playhead drift.
5. The broker proxies search, album, artwork, and byte-range audio requests to Navidrome. Room membership and queue state are held in memory and are lost when the broker exits.

## Requirements

- Android Studio with the Android SDK required by the project (compile SDK 35), and a device or emulator running Android 8.0 (API 26) or later.
- Node.js with TypeScript stripping support (Node 22.6 or later) for the broker.
- A reachable Navidrome server and credentials for its Subsonic API.
- Network access from the Android device/emulator to both the broker and Navidrome. For an emulator, use an address reachable from the emulator rather than assuming `localhost` points to your development machine.

## Configuration

The Android Gradle build reads a root `.env` file next to `README.md`. The broker loads `.env` from the working directory, `sync_broker/`, or `sync_broker/src/` (depending on where it is started). Configure the following values in the appropriate file; do not commit real credentials.

```dotenv
NAVIDROME_URL=http://your-navidrome-host:4533
NAVIDROME_USER=your-username
NAVIDROME_PASS=your-password
PORT=3000
SYNC_BROKER_URL=ws://your-broker-host:3000/ws
```

`NAVIDROME_URL` is used by the broker and Android build. The broker needs `NAVIDROME_USER` and `NAVIDROME_PASS` to make Subsonic requests. The Android build reads `SYNC_BROKER_URL`; if it is absent, it derives a WebSocket URL using the Navidrome host and port 3000. Set it explicitly when the broker runs at a different host or port. Use `wss://` for a TLS-enabled broker.

## Run the sync broker

```sh
cd sync_broker/src
npm install
node server.ts
```

The broker listens on port 3000 by default, or `PORT` if configured. It serves HTTP endpoints for `/api/search`, `/api/albums`, `/api/albums/:id`, `/api/artwork/:id`, and `/api/stream/:id`; the WebSocket endpoint is `/ws`.

## Run the Android app

Open `soundparty_android/` in Android Studio, allow Gradle to sync, choose a device or emulator, then run the `app` configuration. Ensure the root `.env` has reachable service URLs before building. The app uses cleartext HTTP by default as permitted in its manifest, which is useful for local development; production deployments should use TLS.

## Main code areas

- **App wiring and screens:** `MainActivity.kt`, `ui/screens/LobbyScreen.kt`, and `ui/screens/PlayerScreen.kt`.
- **Navidrome access:** `data/NavidromeApi.kt`, `data/repository/MediaRepository.kt`, and `sync_broker/src/services/NavidromeService.ts`.
- **Room protocol and policy:** `sync_broker/src/models/Messages.ts` and `sync_broker/src/managers/RoomManager.ts`. The host controls playback state and queue removal/reordering; room members can add tracks.
- **Playback:** `service/MediaPlaybackService.kt` owns ExoPlayer and the MediaSession. `sync/SyncBrokerClient.kt` translates WebSocket messages into app state and actions.
- **Synchronization:** `sync/ClockSynchronizer.kt` estimates the broker clock offset, `sync/TimedPlaybackCoordinator.kt` schedules starts, and `sync/DriftCalculator.kt` corrects playhead differences. `settings/BluetoothLatencyPreferences.kt` and `ui/components/SyncDebugOverlay.kt` expose latency adjustment and diagnostics.

## Tests

- Broker room and host rules: `sync_broker/src/managers/RoomManager.test.ts`.
- Android clock and playback state: `soundparty_android/app/src/test/java/com/zevan/soundparty/sync/`.
- Android UI and device tests: `soundparty_android/app/src/androidTest/`.
