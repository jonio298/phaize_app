# PhAize Mobile read-only desktop integration

The Windows bridge is documented in `jonio298/phaize` on `feature/mobile-live-desktop-bridge`. The Android app and Node gateway live in `jonio298/phaize_app`. The gateway adapter is a client of the Windows listener. Companion tests exercise the protocol with a simulated bridge, so use the [live desktop exit checks](NEXT_PHASES.md#read-only-live-desktop-exit-check) to verify a specific Windows build.

## What the bridge carries

The documented Windows implementation samples observed sessions from the native SessionRegistry and recent events and file activity from the SQLite event store. The snapshot is bounded and paths are reduced to basenames. The phone may see event categories, actions and timestamps. Keep native metadata, prompts, network destinations and file contents out of the payload.

The snapshot reports `mode: live`, with `approvalsAvailability`, `controlsAvailability` and `tasksAvailability` set to `not_connected`. Monitoring and containment are both `not_attested_by_bridge`. Polling refreshes the bounded sample. Complete audit export and durable event replay require further desktop work.

The [desktop contract](DESKTOP_BRIDGE_CONTRACT.md) describes additional APIs. Chat history, workspace browsing, diagnostics, reviews, alerts, briefing, build status and operations data require separate native endpoints. Approvals, agent controls, policy changes, tasks, goals, chat sends, review decisions and operations actions require verified native authorization. Treat any optional endpoint as unverified until a specific Windows build and client are tested together.

## Configure the loopback bridge and gateway

On Windows, set a development bridge secret before launching a matching desktop build:

```powershell
$env:PHAIZE_MOBILE_BRIDGE_TOKEN = "REPLACE_WITH_AN_INDEPENDENT_RANDOM_SECRET_AT_LEAST_32_CHARACTERS"
```

The documented desktop listener stays disabled without the secret and binds only to `127.0.0.1:8790` when enabled. It serves bearer-authenticated `GET /mobile/v1/snapshot` and rejects authenticated approval and agent-control POSTs with HTTP 403. The documented denial response is handled by the companion gateway when its body contains `{"status":"forbidden"}`.

On the same Windows host, start the companion gateway from the companion repository root with a different secret:

```powershell
Set-Location gateway
$env:PHAIZE_DEMO = "0"
$env:PHAIZE_HOST = "127.0.0.1"
$env:PHAIZE_PORT = "8787"
$env:PHAIZE_MOBILE_TOKEN = "REPLACE_WITH_A_SECOND_RANDOM_SECRET_AT_LEAST_32_CHARACTERS"
$env:PHAIZE_DESKTOP_BRIDGE_URL = "http://127.0.0.1:8790"
$env:PHAIZE_DESKTOP_BRIDGE_TOKEN = $env:PHAIZE_MOBILE_BRIDGE_TOKEN
node src/server.mjs
```

From a separate terminal on the same host, set `PHAIZE_MOBILE_TOKEN` to the same gateway secret and check:

```powershell
Invoke-RestMethod -Uri "http://127.0.0.1:8787/v1/snapshot" -Headers @{ Authorization = "Bearer $env:PHAIZE_MOBILE_TOKEN" }
```

Compare sessions and activity against Windows. A missing desktop or invalid bridge credential should yield HTTP 503 through the gateway, with no demo fallback. A missing or invalid gateway credential for the snapshot should yield HTTP 401.

## Connect the current Android APK

The [direct Wi-Fi pairing guide](LOCAL_WIFI_CONNECTION.md) describes the separate Windows LAN service on `feature/local-only-secure-mobile`. Android Settings accepts its pairing invitation, pins the TLS certificate on port 8791, exchanges the one-use secret for a read-only credential, and requires a live snapshot. This path goes directly to Windows. A gateway URL and shared bearer cannot be entered in current Settings. A private HTTPS tunnel alone does not supply the LAN enrollment protocol.

Verify the Windows LAN service, pairing, revocation and phone behavior independently of the loopback gateway smoke check. The LAN credential is scoped to read-only access. Any future action-capable credential needs native authorization, audit and an independent security review.
