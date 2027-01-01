# Steorra Network 2.0

Java 21 networking for Minecraft Bedrock **1.26.70**, protocol **2259**.
The main artifact contains RakNet, the session engine, authentication, encryption,
compression and Bedrock codecs. It has no dependency on SteorraBE, Cloudburst or
native WebRTC libraries. [Client verification](CLIENT_SUPPORT.md) tracks the
remaining device tests.

## Build

Use Maven 3.9 and JDK 21 in this checkout. No server sources are required.

```sh
mvn test
mvn clean package
mvn clean install -Dsteorra.soak=true
```

The last command also exercises repeated UDP reconnects and installs the library
and test fixtures locally. Maven Central supplies the default dependencies.
The production JAR is `target/steorra-network-2.0.0-SNAPSHOT.jar`.

```xml
<dependency>
    <groupId>com.jaiden.steorra</groupId>
    <artifactId>steorra-network</artifactId>
    <version>2.0.0-SNAPSHOT</version>
</dependency>
```

For [SteorraBE](https://github.com/SteorraBE/SteorraBE), install Network first,
then run `sh mvnw clean package` or `mvnw.cmd clean package` in SteorraBE.
Its test scope also uses the attached tests JAR for signed local login fixtures.
The checkouts can live anywhere. Reinstall when changing the library. CI installs
the exact commit recorded in the server's `.github/network.sha`. Before publishing
a release, replace the snapshot with an immutable version in both projects and
set the server's `network.version` property. Publish both JARs and the POM.

## Host API

Use the `com.jaiden.steorra.core.network` package and its `bedrock` and
`bedrock.packet` subpackages. Supply a `NetworkHost` factory and share one
`NetworkPolicy` across listeners. This example shows the boundary for a host
that implements its own session.

```java
NetworkHost host = GameSession::new;
NetworkPolicy limits = new NetworkPolicy(Map.of("max-players", 100), host);
try (RakNetServer udp = new RakNetServer(19132, limits)) {
    try {
        waitForServerShutdown();
    } finally {
        limits.drain();
    }
}
```

`GameSession` extends `ProtocolSession` and takes `(BedrockTransport, NetworkPolicy)`.
The [server adapter](https://github.com/SteorraBE/SteorraBE/blob/rewrite/v2/steorra/src/main/java/com/jaiden/steorra/core/network/bedrock/BedrockSession.java)
is a working implementation. Keep callbacks short and nonblocking.

| Callback or operation | Contract |
| --- | --- |
| `NetworkHost.open` | Allocate one session per connection. Admission and authentication follow. |
| `NetworkHost.denial` | Return a denial message or null. The host owns access rules. |
| `authenticated` | Identity proof succeeded. RakNet completed the encrypted handshake or the transport bound the key. |
| `resourcePack` | Return a preloaded pack or null. Network checks requests and sends the stack and chunks. |
| `publish` | Receive pack, queue, admission, play and closure notifications. Queue positions start at one. |
| `beginStartGame` | Prepare the host's world and send bootstrap packets. A host deferring play must set the preparing state and transition to play when ready. |
| `acceptPacket`, `onPacket` | Apply optional early filters and receive decoded input. Validate and execute gameplay in the host. |
| `send`, `execute` | Send on the owning event loop. Schedule work from other threads with `execute`. |
| `traffic`, `connectionMetrics`, `protocolVersion`, `remoteAddress` | Inspect counters, transport diagnostics and the installed protocol. |
| `kick`, `onClose` | Initiate disconnect and release host resources. Network releases admission even if cleanup fails. |

Each connection has ordered callbacks. Hosts share no session state by default.
Authentication runs on bounded concurrent virtual threads. The host must offload
disk access and terrain generation. Do not block an event loop waiting for
`drain` or server closure. `BedrockPacketCodec.encode` returns a caller-owned
Netty buffer. `BedrockBatch.encode` releases temporary buffers itself.

## Optional NetherNet

Only the separate `nethernet` project uses Cloudburst and libdatachannel. It
provides HTTP signaling, WebRTC, key binding and SCTP pacing via
`ServiceLoader<NetherNetProvider>`. Build it after installing the main JAR.

```sh
mvn -f nethernet/pom.xml clean install -Dsteorra.soak=true
```

Build SteorraBE with `-Pnethernet` and set `nethernet.enabled` to `true`.
The provider uses pinned OpenCollab snapshots. It shares the same host, packet
codecs, admission limits and session lifecycle as RakNet. The default build
does not resolve these snapshots. Removing this provider entirely would remove
the existing NetherNet transport.

## Updating the wire protocol

1. Check the release tag in [Mojang's protocol schemas](https://github.com/Mojang/bedrock-protocol-docs/tree/v1.26.70/json).
   Run `python tools/check_protocol.py /path/to/bedrock-protocol-docs` against
   that checkout. It compares declared packet IDs and protocol numbers. Four
   compatibility readers without tagged schemas retain their previous IDs.
2. Update `BedrockProtocol`, the single supported version and ID table.
   Review the dispatch switches in `BedrockPacketCodec` and `ClientRequests`
   plus affected packet records. Review auth, encryption or framing only if
   their wire formats changed.
3. Review `bedrock.registry`, `BedrockInventoryCodec` and `bedrock.world`
   for palette, item and chunk format changes. Hosts supply NBT, item
   definitions, creative groups, read-only chunk views and runtime ID mappings.
   SteorraBE selects its world, items, entities, commands and forms.
4. Refresh byte fixtures and the server's protocol setting and data. Run the
   independent suites, server integration and device checklist. A passing ID
   check alone cannot establish payload or live client compatibility.

See [migration inventory](MIGRATION.md) for the former subsystem locations.
