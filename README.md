# Gravestones (UNOFFICIAL)

An independent Fabric port of [Gravestones](https://modrinth.com/mod/gravestones) by Geometrically for Minecraft Java 1.21.1.

Gravestones store a player's inventory and experience on death. Retrieve the contents by breaking, using, or stepping on the grave, according to the configuration. Settings also control looting, coordinates, and the percentage of experience returned. Graves can be crafted and named as decorations.

## Requirements

- Minecraft 1.21.1 and Java 21
- Fabric Loader 0.16.14 or newer and Fabric API
- Cloth Config 15.0.140 or newer, included in the JAR
- Mod Menu and Trinkets are optional. Trinkets must be installed separately for its inventory integration.

Install on the server and clients. The port retains the original mod ID and assets.

## Verification

The release JAR loaded on an isolated dedicated server. A local test player died with seven diamonds and experience, then broke the grave and recovered the diamonds and a portion of the experience. A separate restart test verified that a grave retained eleven diamonds across a server restart and that the player could recover them. Grave inventories remain server-side during block updates. Client rendering, multiplayer permissions, and optional integrations still need testing.

## Credits and license

Original project by Geometrically, released under [CC0 1.0](https://github.com/Geometrically/Gravestones/blob/master/LICENSE). Original source is [Geometrically/Gravestones](https://github.com/Geometrically/Gravestones). This port is not endorsed by the original author.

Port source is [JustHari01/Gravestones-1.21.1-Fabric-Port](https://github.com/JustHari01/Gravestones-1.21.1-Fabric-Port).

Build with Java 21 using `gradlew remapJar`.

AI tools assisted with the compatibility changes, testing, and documentation.
