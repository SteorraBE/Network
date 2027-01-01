# Bedrock client support

Steorra targets Minecraft Bedrock **1.26.70**, protocol **2259**. No physical client runs have been recorded yet. Each cell counts verified successful joins toward the required 20. Record the full installed build number and OS version before counting a run.

| Platform | Target | Installed build | RakNet | NetherNet |
| --- | --- | --- | --- | --- |
| Windows | 1.26.70 | Pending | 0/20 | 0/20 |
| Android | 1.26.70 | Pending | 0/20 | 0/20 |
| iOS | 1.26.70 | Pending | 0/20 | 0/20 |

RakNet uses UDP 19132 by default. A bind failure stops startup. NetherNet is optional and enabled by default. Its signaling TCP port defaults to the RakNet port number and WebRTC uses UDP 19133. Check the startup summary and the `nethernet` settings (`enabled`, `signaling-port`, `webrtc-port`, `advertised-address`) before testing. An unavailable NetherNet listener leaves RakNet running. Confirm which transport actually handled each join.

## Automated checks

From a sibling SteorraBE checkout with Java 21, run `sh mvnw -B -ntp -f steorra/pom.xml clean test` or `.\mvnw.cmd -B -ntp -f steorra/pom.xml clean test` on Windows.

| Client protocol | Expected result at network settings and login |
| --- | --- |
| Older than 2259, tested with 2258 | PlayStatus 1, outdated client, then close |
| 2259 | Continue to the next login step |
| Newer than 2259, tested with 2260 | PlayStatus 2, outdated server, then close |

[SessionCompatibilityTest](tests/bedrock/SessionCompatibilityTest.java) checks version rejection, resource pack identifiers and raw DEFLATE framing including the 16 MiB decoded limit. [AdmissionQueueTest](tests/AdmissionQueueTest.java) checks contention, expiry, FIFO order and stale disconnects. These tests do not count as physical joins.

### Extended run

The local Windows run on 2026-12-30 passed all 188 tests, including 158 Network tests, with no skips. SteorraBE 1.2.3-dev.0 and Network included local changes based on `046805e` and `d094859` respectively. The run completed 20 simulated play reconnects and 20 additional UDP connection cycles. Linux verification is pending.

Run **Network tests** manually in GitHub Actions to include the extended cases on Windows and Linux. Push and pull request runs use the shorter suite. To reproduce the extended run locally from SteorraBE, use the command for your platform.

```powershell
.\mvnw.cmd -B -ntp -f steorra/pom.xml "-Dsteorra.soak=true" "-Dsteorra.load=true" clean test
```

```sh
sh mvnw -B -ntp -f steorra/pom.xml -Dsteorra.soak=true -Dsteorra.load=true clean test
```

| Test | Coverage | Boundary |
| --- | --- | --- |
| [RakNetLoopbackTest](tests/RakNetLoopbackTest.java) | Two UDP sockets sharing one address, request ordering, timeout, retry after a lost ACK, explicit NACK, network settings, ping and 20 repeated connections | Ends before account login |
| [NetherNetDiscoveryTest](tests/nethernet/NetherNetDiscoveryTest.java) | Local HTTP discovery, server and world names, protocol, live counts, shutdown and same-port restart | Requires the native runtime. No authenticated WebRTC gameplay |
| [NetherNetLifecycleTest](tests/nethernet/NetherNetLifecycleTest.java) | Maintenance cancellation on channel inactivity and handler removal | Embedded Netty channel |
| [TransportAuthenticationTest](tests/bedrock/TransportAuthenticationTest.java) | Signed test identities, both authentication paths, failed proof and identity binding | Local test credentials |
| [ServerSessionTest](tests/bedrock/ServerSessionTest.java) | Isolated server, 60 idle seconds, pack bytes, cached response, refusal, interrupted request, plugin cancellation, duplicate, queue expiry and promotion, updated access rules, terrain backpressure, movement, chat and 20 reconnects | In-memory transport with a signed fixture. Checks online players, tracked players and retained chunks after disconnect |

The current server ticks while empty. The idle check measures tick progress before joining. A physical run must also check movement and timing from the player's perspective. Keep UDP connection counts and simulated play counts separate from the platform table.

### Concurrent session results

Windows with OpenJDK 21.0.13.1, a fresh flat world and signed local identities. The load test adds players sequentially, keeping existing players online. At each tier it runs five concurrent rounds. One sample starts with movement input and ends when the same session observes its chat echo. The checks require correct movement, a response from every player, the expected online count, no queue and full cleanup after the last tier.

| Players | Samples | Actions/s | Median | 95th percentile | Received | Sent | Used heap |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 10 | 50 | 4,335 | 0.93 ms | 3.66 ms | 6,350 B | 36,911 B | 59 MiB |
| 25 | 125 | 5,754 | 0.88 ms | 4.68 ms | 16,075 B | 225,353 B | 70 MiB |
| 50 | 250 | 5,198 | 0.98 ms | 7.31 ms | 32,200 B | 877,643 B | 24 MiB |
| 100 | 500 | 4,021 | 0.89 ms | 13.31 ms | 64,950 B | 3,606,811 B | 195 MiB |

These are short in-memory bursts from one run. Throughput counts complete movement and echo pairs per elapsed second. Traffic includes unrelated Bedrock batches in the same window. Heap is sampled at the end of each tier and varies with garbage collection. The figures cannot predict internet ping or sustained player capacity.

### Transport coverage

| Capability | RakNet | NetherNet |
| --- | --- | --- |
| Discovery and startup | UDP handshake on loopback | HTTP probe and same-port restart |
| Identity | Local signed fixture with encrypted handshake | Local signed fixture with simulated transport binding |
| Terrain pacing | RTT and in-flight budget tests | SCTP window and queue budget tests |
| Disconnect | UDP timeout, reconnect and ACK cancellation | Embedded channel timer cancellation |
| Queue, packs, terrain, movement and chat | Shared Bedrock session harness | Shared Bedrock session harness |
| Authenticated device play | Pending | Pending |

## Qualify each platform and transport

1. Record the server and Network revisions, OS, full client build, transport, ports and test conditions. For NetherNet verify discovery and signaling independently.
2. Sign in with an authorized account, load terrain, move, chat, disconnect and reconnect. Repeat until 20 complete cycles succeed. Record every failed attempt and its disconnect reason. Check terrain, chat and pack batches with compression enabled.
3. Try duplicate and cancelled logins. Fill two slots, queue two players, cancel one, let another expire, then reconnect. Confirm FIFO promotion and one live session per account.
4. Exercise first pack download, cached join, refusal and interrupted transfer. Leave during the handshake, terrain load and play. Confirm slot counts, timers, viewers and chunk work return to baseline.
5. Join after 60 idle seconds and check first movement and scheduled ticks for missed-tick replay. Repeat on delayed and lossy links and with two clients sharing an address. Record latency and corrections.
6. Attach results with date, revisions, build, platform, transport, successes, attempts, failures, cleanup counts and log references. Mark a combination qualified only after all checks pass. Keep unsupported combinations explicit.

## Update the protocol

Changing `network.protocol` alone cannot add a codec. Update BedrockProtocol and its version assertions together. Review packet IDs, field layouts, login status bytes, compression and pack framing. Regenerate matching registry and palette fixtures, compare block hashes in initial chunks and updates, and refresh both adjacent rejection cases. Run the full suite, reset the affected counts and repeat physical qualification before advertising support.
