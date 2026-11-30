# PhAize Android Companion

This repository (`jonio298/phaize_app`) contains the Android app and the Node.js gateway. The separate Windows desktop repository (`jonio298/phaize`) owns native data, authorization and enforcement.

## What you can run today

| Workflow | Available scope |
| --- | --- |
| Standalone gateway demo | An authenticated API serves sample agents, tasks, file activity, timeline events and read-only conversations. Approve once and deny update in-memory fixtures and add demo timeline events. Restarting the gateway resets the demo. Agent controls, policy changes, task creation, goal delegation, chat sends, review decisions and operations actions are disabled. |
| Documented read-only desktop bridge | The companion gateway can forward a live snapshot from the Windows loopback bridge. The [integration guide](docs/LIVE_DESKTOP_INTEGRATION.md) describes observed sessions and bounded, redacted file and event activity. Approvals, agent controls and task authority are unavailable on this path. A live snapshot does not attest monitoring or MXC enforcement. The companion tests use a simulated bridge. |
| Android direct Wi-Fi pairing | The six Style 2 destinations are Overview, Tasks, Agents, Chat, Log and Settings. The bottom bar is icon-only; tapping or dragging shows the page title. Pairing uses the desktop invitation and pinned HTTPS. The Chat screen reads the same shared Agents Coop room and can submit owner messages through the desktop's room-scoped mobile request queue. Task and approval actions require desktop sharing, phone-control authorization and current room validation. See [local Wi-Fi setup](docs/LOCAL_WIFI_CONNECTION.md). |

Tasks opens after pairing. The Tasks screen includes the pending approval cards and New Task form; chat session selection and inline room approvals share the desktop's published state. Logs combine the desktop event timeline and file events with search and category filters. The APK remains a debug build. Visual acceptance on a real phone, accessibility/font scaling, reconnect and end-to-end desktop task/chat/approval outcomes still need live verification. Stop All Agents is intentionally unavailable because this phone API cannot stop OS processes or report per-agent termination results.

## Run the gateway demo

From the companion repository root in PowerShell, with Node.js 20 or later:

```powershell
Set-Location gateway
npm test
$env:PHAIZE_DEMO = "1"
$env:PHAIZE_HOST = "127.0.0.1"
$env:PHAIZE_PORT = "8787"
$env:PHAIZE_MOBILE_TOKEN = (New-Guid).Guid + (New-Guid).Guid
node src/server.mjs
```

From another terminal, request `GET http://127.0.0.1:8787/v1/snapshot` with an `Authorization: Bearer <demo token>` header. Expect HTTP 200 and `mode: demo`. Use synthetic data and a disposable demo token. The gateway's approval decisions affect fixtures only.

For Android development, open `android/` in Android Studio and run the `app` module. CI runs gateway tests and a demo startup smoke check. The Android job runs debug unit tests and assembles a debug APK before uploading it. Check the CI run for the revision you intend to install.

## Release scope

The [roadmap](docs/NEXT_PHASES.md) defines separate exit checks for a polished demo and read-only live desktop readiness. Production actions require native enforcement, device authorization, durable audit and end-to-end security evidence. Production signing, biometric approval enforcement, background FCM push, live streaming and a hosted relay remain release work.

Keep development bridge and gateway listeners on loopback. Keep credentials distinct and keep project content and secrets out of notification payloads. Android stores the saved development connection credential with Keystore-backed encryption. See [security notes](docs/SECURITY.md).
