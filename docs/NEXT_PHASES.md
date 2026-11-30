# Integration roadmap and acceptance gates

The companion repository (`jonio298/phaize_app`) owns Android, the gateway and companion CI. The Windows desktop repository (`jonio298/phaize`) owns the native services, data and enforcement. See the [README](../README.md) for startup and workflow availability.

## Polished demo exit check

The standalone gateway ships sample agents, tasks, file activity, timeline events and read-only conversations. Approve once and deny exercise in-memory fixtures. Other commands and optional desktop-backed reads are outside the demo. Android Settings currently requires direct Windows pairing and a live snapshot. A phone demo without Windows still needs a demo entry point in the companion.

Close the demo milestone when all of these checks pass on the same companion revision:

- [ ] The gateway CI job passes `npm test` and the bounded startup smoke check. An authenticated snapshot reports `mode: demo` and a request without credentials returns HTTP 401. The Android CI job passes debug unit tests and assembly and publishes the installable debug APK.
- [ ] With Windows PhAize stopped, install the APK and enter an explicit demo mode via a companion-owned offline fixture path or a development connection to the demo gateway. Home, Agents, Work and Files show recognizable sample data, and Work → Chats opens a sample conversation. The UI labels the data as demo throughout the walkthrough.
- [ ] At the gateway, approve one sample request and deny the other. Each leaves the pending list and adds a demo timeline event. Verify valid agent-control requests are rejected and a gateway restart restores the fixtures. In the APK, live-only controls are unavailable and unsupported screens explain their availability.
- [ ] Verify the documented demo setup from a clean install, including an offline or connection-loss case appropriate to the chosen demo path. Record the CI run, APK artifact and a screen recording or test report covering the walkthrough. Keep Windows services and credentials out of the demo setup.

## Read-only live desktop exit check

The [loopback bridge](LIVE_DESKTOP_INTEGRATION.md) describes observed native sessions and bounded, redacted file and event activity. Approval, control and task authority are unavailable. Android's [direct Wi-Fi pairing](LOCAL_WIFI_CONNECTION.md) uses a separate Windows listener. A passing check on either transport covers that transport only.

- [ ] **Windows desktop and companion gateway.** Build and test the matching Windows bridge in `jonio298/phaize`. With the Node gateway running against that build, compare `/v1/snapshot` to a known session and recent file event in Windows. Require `mode: live`, bounded activity, basename-only paths, all three authority fields at `not_connected`, and monitoring and containment marked `not_attested_by_bridge`. Check that a wrong gateway token returns 401, authenticated approval and control POSTs return 403, and a wrong bridge token or stopped desktop returns 503 with no fixture fallback.
- [ ] **Windows desktop and Android.** Build and test the matching Windows LAN service in `jonio298/phaize`. Install the companion APK on a real phone. Pair over private Wi-Fi with a valid invitation, observe the same known session and file event through a poll, and confirm approval and agent controls stay disabled. Check that a reused or expired invite and a mismatched certificate pin fail. Revoke the paired device from Windows and test host loss separately. In both cases, protected data stops refreshing and the app no longer presents stale activity as live.
- [ ] Record the Windows revision and Rust build/test results for each listener, the companion revision and APK, sanitized HTTP results and a phone walkthrough. Use companion fixture tests as protocol evidence and Windows/phone runs as live evidence.

## Native dependencies and later release gates

| Workflow | Repository responsible |
| --- | --- |
| Read-only snapshots and LAN enrollment | `jonio298/phaize` owns both listeners, bounded and redacted native queries, invitation expiry and single use, and credential revocation. `jonio298/phaize_app` owns client validation, pinned HTTPS and the displayed connection state. |
| Additional read workflows | `jonio298/phaize` owns scoped file browsing, diagnostics and shared logs, conversation history, review data, alerts, briefing evidence, the trusted CI connector, operations metrics and bounded queries or replay. Verify capability and redaction before advertising each workflow as live. |
| Approval, agent and policy changes | `jonio298/phaize` owns exact-operation broker binding, authorization, revision and expiry checks, workspace scope, leases, MXC enforcement, effective policy changes and durable audit/idempotency. Agent start, pause, resume, stop and lockdown require native session and monitoring checks. |
| Tasks, goals, chat sends and review decisions | `jonio298/phaize` owns room-scoped coordinator and session handlers and authoritative outcomes. `jonio298/phaize_app` owns client-side capability gating and end-to-end request/response compatibility with the chosen transport. |
| Advanced operations | `jonio298/phaize` owns native resource limits, the allowlisted command registry, checkpoint verification and recovery, authorized redacted PhAize window capture and audited pixel retrieval. `jonio298/phaize_app` owns screen wiring and safe display. |
| Action-capable pairing and release | `jonio298/phaize` owns device capabilities, rotation and revocation, authoritative rejection and audit. `jonio298/phaize_app` owns the phone confirmation and biometric UX, signing, release configuration and device tests. Verify restart, replay, expiry, stale rooms or revisions, concurrent conflicts and containment failures before enabling actions. |
| Streaming, background delivery and relay | `jonio298/phaize` owns authorized cursors, event visibility and selection of redacted alert data. `jonio298/phaize_app` owns companion transport and notification handling, including optional FCM and relay work. Keep the host authoritative and payloads minimal. |

Before a production release, record the threat model, privacy and permission audit, load-test results and signed build evidence for the supported workflows.
