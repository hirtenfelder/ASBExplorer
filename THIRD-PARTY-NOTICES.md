# Third-Party Notices

JServiceBus Explorer is licensed under the [MIT License](LICENSE).

The executable fat JARs (`JServiceBusExplorer-<version>-<platform>.jar`) bundle the third-party
libraries listed below. Each library remains under its own license; the respective license texts are
available at the linked locations and, where provided by the library, inside the JAR under `META-INF/`.

The installers (DMG, MSI, DEB, RPM) contain the same libraries as the fat JARs plus a Java runtime, see
[Java runtime](#java-runtime-installers-only).

The IntelliJ plugin (`JServiceBusExplorer-IntelliJ-<version>.zip`) bundles the same libraries except
OpenJFX and SLF4J Simple (it uses the SLF4J API 1.7.36 required by the Azure SDK); the IntelliJ Platform
itself is provided by the IDE.

This list reflects version 1.0.0. It is generated from the resolved runtime dependencies of the
`fatJar*` Gradle tasks.

## MIT License

| Library | Version | Project |
|---|---|---|
| Azure SDK for Java – `azure-messaging-servicebus` | 7.19.1 | https://github.com/Azure/azure-sdk-for-java |
| Azure SDK for Java – `azure-core` | 1.61.0 | https://github.com/Azure/azure-sdk-for-java |
| Azure SDK for Java – `azure-core-amqp` | 2.13.0 | https://github.com/Azure/azure-sdk-for-java |
| Azure SDK for Java – `azure-core-http-netty` | 1.17.0 | https://github.com/Azure/azure-sdk-for-java |
| Azure SDK for Java – `azure-json` | 1.5.1 | https://github.com/Azure/azure-sdk-for-java |
| Azure SDK for Java – `azure-xml` | 1.2.1 | https://github.com/Azure/azure-sdk-for-java |
| Qpid Proton-J Extensions | 1.2.6 | https://github.com/Azure/qpid-proton-j-extensions |
| SLF4J API, SLF4J Simple | 2.0.17 | https://www.slf4j.org |

License text: https://opensource.org/license/mit

## MIT No Attribution (MIT-0)

| Library | Version | Project |
|---|---|---|
| Reactive Streams | 1.0.4 | https://github.com/reactive-streams/reactive-streams-jvm |

License text: https://opensource.org/license/mit-0

## Apache License 2.0

| Library | Version | Project |
|---|---|---|
| Netty (`netty-buffer`, `netty-codec-*`, `netty-common`, `netty-handler`, `netty-handler-proxy`, `netty-resolver`, `netty-resolver-dns`, `netty-resolver-dns-*-macos`, `netty-transport`, `netty-transport-*-epoll`, `netty-transport-*-kqueue`, `netty-transport-native-unix-common`) | 4.2.19.Final | https://github.com/netty/netty |
| Netty tcnative (`netty-tcnative-classes`, `netty-tcnative-boringssl-static`) | 2.0.84.Final | https://github.com/netty/netty-tcnative |
| Reactor Core | 3.8.7 | https://github.com/reactor/reactor-core |
| Reactor Netty (`reactor-netty-core`, `reactor-netty-http`) | 1.3.7 | https://github.com/reactor/reactor-netty |
| Jackson (`jackson-core`, `jackson-databind`, `jackson-annotations`, `jackson-datatype-jsr310`) | 2.18.11 | https://github.com/FasterXML/jackson |
| Apache Qpid Proton-J | 0.35.0 | https://qpid.apache.org/proton/ |
| JSpecify | 1.0.1 | https://github.com/jspecify/jspecify |

License text: https://www.apache.org/licenses/LICENSE-2.0

`netty-tcnative-boringssl-static` contains a statically linked build of
[BoringSSL](https://boringssl.googlesource.com/boringssl/), which is covered by the OpenSSL/SSLeay and
ISC licenses. See the Netty tcnative project and the license files inside its JAR for details.

## GPL v2 with Classpath Exception

| Library | Version | Project |
|---|---|---|
| OpenJFX (`javafx-base`, `javafx-controls`, `javafx-graphics`) | 27.0.1 | https://openjfx.io |

License text: https://openjdk.org/legal/gplv2+ce.html

OpenJFX is licensed under the GNU General Public License version 2 with the Classpath Exception. The
Classpath Exception allows linking OpenJFX with independent code (such as JServiceBus Explorer) under
terms of your choice. The bundled OpenJFX binaries are unmodified; the corresponding source code is
available at https://github.com/openjdk/jfx.

## Java runtime (installers only)

| Component | Version | Project |
|---|---|---|
| OpenJDK runtime (Eclipse Temurin), created with `jpackage`/`jlink` | 25 | https://adoptium.net |

License text: https://openjdk.org/legal/gplv2+ce.html

The OpenJDK runtime is licensed under the GNU General Public License version 2 with the Classpath
Exception. It is included unmodified (reduced to the required modules by `jlink`); the corresponding source
code is available at https://github.com/adoptium/jdk25u.
