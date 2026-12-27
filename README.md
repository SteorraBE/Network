# SteorraBE Network

Java 21 networking sources for the Steorra Bedrock server. This repository contains the `com.jaiden.steorra.core.network` package.

| Location | Responsibility |
| --- | --- |
| `nethernet/` | NetherNet server and session handling |
| `raknet/` | RakNet framing, reliability and sessions |
| `RakNetServer.java` and `RakNetPacketHandler.java` | RakNet server and packet dispatch |
| `bedrock/` | Bedrock sessions, protocol versions, compression and game interactions |
| `bedrock/packet/` | Bedrock packet readers and writers |
| `bedrock/auth/` and `bedrock/crypto/` | Login authentication and encrypted transport |
| `bedrock/registry/` and `bedrock/world/` | Runtime block IDs and world encoding |
| `NetworkPolicy.java` | Connection and packet limits |

## Bedrock sessions

[BedrockSession](bedrock/BedrockSession.java) owns login, packet dispatch, world transfers and connection lifecycle. Each connection has its own gameplay handlers in `bedrock/`. Keep mutable gameplay state on the handler that uses it. Schedule work from other threads through the session transport.

| Handler | Responsibility |
| --- | --- |
| SessionChunks | Chunk streaming, time, weather and block updates |
| SessionTracking | Nearby players, mobs, drops and projectiles |
| SessionMovement | Input, movement corrections and teleport acknowledgements |
| SessionBuilding | Block interaction, placement and item use |
| SessionInventory | Hotbar, crafting, transactions and containers |
| SessionForms | Plugin screens, sign edits and workstations |
| SessionCombat | Attacks, damage, knockback and death |
| SessionProjectiles | Fishing, bows, throws and splash potions |
| SessionHazards | Portals, fire, drowning and contact damage |
| SessionSurvival | Food, hunger, status effects and vitals |

## Building

Steorra compiles this package together with its server API, gameplay code and Bedrock resources. The server pins a revision of this repository as a Git submodule at `steorra/src/main/java/com/jaiden/steorra/core/network`.

From a Steorra checkout with JDK 21 installed, run

```sh
git submodule update --init --recursive
sh mvnw package
```

On Windows, use `mvnw.cmd package` for the Maven step.

## Contributing

Create a branch inside the Network submodule before editing. Build from the Steorra root. Publish the Network change first, then update the submodule revision in Steorra so other developers can reproduce the build.

## License

[Apache License 2.0](LICENSE)
