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

Steorra compiles these sources directly alongside its server API and gameplay code. Keep the `Network` and `SteorraBE` checkouts in the same parent directory.

With JDK 21 installed, run these commands from the Network checkout.

```sh
cd ../SteorraBE
sh mvnw package
```

On Windows, use `mvnw.cmd package` for the Maven step. The server build runs the Network tests in `tests/` and excludes them from the server JAR.

## Automated tests

The [Network tests workflow](https://github.com/SteorraBE/Network/actions/workflows/test.yml) runs on every branch push and on pull requests targeting `main`. Linux and Windows runners use Java 21 to run the server test suite against the proposed Network changes. Each successful run reports how many Network tests ran. Maven test reports are available as artifacts even when tests fail.

Automatic runs use SteorraBE's `main` branch. To test paired changes, choose **Actions → Network tests → Run workflow** and enter the SteorraBE branch, tag or commit.

## Code quality

[Network Qodana](https://github.com/SteorraBE/Network/actions/workflows/qodana.yml) scans pushes and pull requests to `main`. It reports findings as GitHub annotations and uploads the analysis report. Manual runs accept a SteorraBE branch, tag or commit.

The workflow resolves dependencies from the server POM and generates a temporary IntelliJ project. It maps the repository root and `tests/` to the Network package so annotations point to the original files. Server sources provide type information while findings stay scoped to Network.

## Contributing

Edit and commit network sources here. Local SteorraBE builds include uncommitted Network edits. Merge changes into Network's `main` branch before publishing dependent SteorraBE changes. Each server release records the Network commit used for the build.

## License

[Apache License 2.0](LICENSE)
