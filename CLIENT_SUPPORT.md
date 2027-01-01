# Bedrock client support

Steorra targets Minecraft Bedrock **1.26.70**, protocol **2259**. No physical client runs have been recorded yet. Each cell counts verified successful joins toward the required 20. Record the full installed build number and OS version before counting a run.

| Platform | Target | Installed build | RakNet | NetherNet |
| --- | --- | --- | --- | --- |
| Windows | 1.26.70 | Pending | 0/20 | 0/20 |
| Android | 1.26.70 | Pending | 0/20 | 0/20 |
| iOS | 1.26.70 | Pending | 0/20 | 0/20 |

RakNet uses UDP 19132 by default. A bind failure stops startup. NetherNet requires the optional provider and is disabled by default. Its signaling TCP port defaults to the RakNet port number and WebRTC uses UDP 19133. Check the startup summary and the `nethernet` settings (`enabled`, `signaling-port`, `webrtc-port`, `advertised-address`) before testing. An unavailable NetherNet listener leaves RakNet running. Confirm which transport actually handled each join.

## Automated checks

Run `mvn clean install -Dsteorra.soak=true` in Network. Test the optional provider
with `mvn -f nethernet/pom.xml clean test -Dsteorra.soak=true`. Run the server
checks separately from a SteorraBE checkout.

| Client protocol | Expected result at network settings and login |
| --- | --- |
| Older than 2259, tested with 2258 | PlayStatus 1, outdated client, then close |
| 2259 | Continue to the next login step |
| Newer than 2259, tested with 2260 | PlayStatus 2, outdated server, then close |

[SessionCompatibilityTest](https://github.com/SteorraBE/SteorraBE/blob/rewrite/v2/steorra/src/test/java/com/jaiden/steorra/core/network/bedrock/SessionCompatibilityTest.java) checks version rejection, resource pack identifiers and raw DEFLATE framing including the 16 MiB decoded limit. [AdmissionQueueTest](src/test/java/com/jaiden/steorra/core/network/AdmissionQueueTest.java) checks contention, expiry, FIFO order and stale disconnects. These tests do not count as physical joins.

### Extended run

The extended server checks exercise signed local identities, repeated joins
and concurrent sessions. From SteorraBE run the command for your platform.

```powershell
.\mvnw.cmd -B -ntp -f steorra/pom.xml "-Dsteorra.soak=true" "-Dsteorra.load=true" clean test
```

```sh
sh mvnw -B -ntp -f steorra/pom.xml -Dsteorra.soak=true -Dsteorra.load=true clean test
```

| Test | Coverage | Boundary |
| --- | --- | --- |
| [RakNetLoopbackTest](src/test/java/com/jaiden/steorra/core/network/RakNetLoopbackTest.java) | Two UDP sockets sharing one address, request ordering, timeout, retry after a lost ACK, explicit NACK, network settings, ping and 20 repeated connections | Ends before account login |
| [NetherNetDiscoveryTest](nethernet/src/test/java/com/jaiden/steorra/core/network/nethernet/NetherNetDiscoveryTest.java) | Local HTTP discovery, server and world names, protocol, live counts, shutdown and same-port restart | Requires the native runtime. No authenticated WebRTC gameplay |
| [NetherNetLifecycleTest](nethernet/src/test/java/com/jaiden/steorra/core/network/nethernet/NetherNetLifecycleTest.java) | Maintenance cancellation on channel inactivity and handler removal | Embedded Netty channel |
| [TransportAuthenticationTest](src/test/java/com/jaiden/steorra/core/network/bedrock/TransportAuthenticationTest.java) | Signed test identities, both authentication paths, failed proof and identity binding | Local test credentials |
| [ServerSessionTest](https://github.com/SteorraBE/SteorraBE/blob/rewrite/v2/steorra/src/test/java/com/jaiden/steorra/core/network/bedrock/ServerSessionTest.java) | Isolated server, 60 idle seconds, pack bytes, cached response, refusal, interrupted request, plugin cancellation, duplicate, queue expiry and promotion, updated access rules, terrain backpressure, movement, chat and 20 reconnects | In-memory transport with a signed fixture. Checks online players, tracked players and retained chunks after disconnect |

The current server ticks while empty. The idle check measures tick progress before joining. A physical run must also check movement and timing from the player's perspective. Keep UDP connection counts and simulated play counts separate from the platform table.

### Local rewrite checks

Windows, Temurin 21.0.13.1, fresh flat world and local signed credentials.
The server test kept earlier players connected while adding each tier. Each
sample spans movement input through receipt of a chat echo, over an in-memory
transport. These are short bursts from one run. They do not predict internet
latency or sustained player capacity.

| Sessions | Samples | Actions/s | Median | 95th percentile |
| ---: | ---: | ---: | ---: | ---: |
| 10 | 50 | 3,048 | 1.38 ms | 4.79 ms |
| 25 | 125 | 6,722 | 0.82 ms | 4.61 ms |
| 50 | 250 | 4,882 | 1.05 ms | 11.04 ms |
| 100 | 500 | 4,043 | 0.85 ms | 12.85 ms |

### Frame allocation

A 1,200-byte payload previously incurred two array copies during construction
and one accessor call combined. With escape analysis disabled, that operation
allocated 2,488 bytes at `7a1ea6d` and 56 bytes in the rewrite. The package-private
frame now takes ownership of the transport's array. This isolates one operation
and excludes the original payload allocation, socket I/O, framing and encryption.

Reproduce from a full checkout after `mvn clean package` with HotSpot 21.
On Windows use a semicolon as the Java classpath separator.

```sh
mkdir -p target/baseline
git show 7a1ea6d:raknet/RakNetFrame.java > target/baseline/RakNetFrame.java
javac -d target/baseline -cp target/classes target/baseline/RakNetFrame.java tools/FrameMeasurement.java
java -XX:-DoEscapeAnalysis -cp target/baseline:target/classes com.jaiden.steorra.core.network.raknet.FrameMeasurement
java -XX:-DoEscapeAnalysis -cp target/classes:target/baseline com.jaiden.steorra.core.network.raknet.FrameMeasurement
```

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
