/*
 * Copyright (c) 2020, Red Hat Inc. All rights reserved.
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information regarding copyright ownership.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * You may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */
package org.graalvm.tests.integration.utils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.graalvm.tests.integration.AppReproducersTest.BASE_DIR;
import static org.graalvm.tests.integration.AppReproducersTest.BUILDX_LOAD_TOKEN;
import static org.graalvm.tests.integration.AppReproducersTest.LOCALEINCLUDES_TOKEN_1;
import static org.graalvm.tests.integration.AppReproducersTest.LOCALEINCLUDES_TOKEN_2;
import static org.graalvm.tests.integration.AppReproducersTest.MONITOR_OFFSET_COMPRESSED_REFS_TOKEN;
import static org.graalvm.tests.integration.AppReproducersTest.MONITOR_OFFSET_PROFILE_SUFFIX_TOKEN;
import static org.graalvm.tests.integration.AppReproducersTest.RUNTIME_IMAGE_BASE_TOKEN;
import static org.graalvm.tests.integration.PerfCheckTest.FINAL_NAME_TOKEN;
import static org.graalvm.tests.integration.PerfCheckTest.GC_HEAP_MB;
import static org.graalvm.tests.integration.PerfCheckTest.MX_HEAP_MB;
import static org.graalvm.tests.integration.PerfCheckTest.NATIVE_IMAGE_XMX_GB;
import static org.graalvm.tests.integration.utils.AuxiliaryOptions.ForeignAPISupport_24_2;
import static org.graalvm.tests.integration.utils.Commands.BUILDER_IMAGE;
import static org.graalvm.tests.integration.utils.Commands.CONTAINER_RUNTIME;
import static org.graalvm.tests.integration.utils.Commands.GRAALVM_BUILD_OUTPUT_JSON_FILE;
import static org.graalvm.tests.integration.utils.Commands.GRAALVM_EXPERIMENTAL_BEGIN;
import static org.graalvm.tests.integration.utils.Commands.GRAALVM_EXPERIMENTAL_END;
import static org.graalvm.tests.integration.utils.Commands.IS_THIS_MACOS;
import static org.graalvm.tests.integration.utils.Commands.IS_THIS_WINDOWS;
import static org.graalvm.tests.integration.utils.Commands.QUARKUS_VERSION;
import static org.graalvm.tests.integration.utils.Commands.getUnixUIDGID;

/**
 * BuildAndRunCmds
 *
 * The last command is used to run the final binary.
 * All previous commands are used to build it.
 *
 * Hints:
 * Tempted to use e.g. UsedVersion.getVersion(... here? Might not work.
 * Builder image tests do not require the host env to have native-image installed.
 *
 * @author Michal Karm Babacek <karm@redhat.com>
 */
public enum BuildAndRunCmds {
    // Note that at least 2 commands are expected. One or more to build. The last one to run the app.
    // Make sure you use an explicit --name when running the app as a container. It is used throughout the TS.

    // Requires with podman:
    //
    // export DOCKER_HOST=unix:///run/user/${UID}/podman/podman.sock
    // export TESTCONTAINERS_RYUK_DISABLED=true
    QUARKUS_MP_ORM_DBS_AWT(
            new String[][] {
                    { "mvn", "--batch-mode", "verify", "-Pnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.profile=test",
                            "-DBuildOutputJSONFile=" + GRAALVM_BUILD_OUTPUT_JSON_FILE,
                            "-DUnlockExperimentalBEGIN=" + GRAALVM_EXPERIMENTAL_BEGIN,
                            "-DUnlockExperimentalEND=" + GRAALVM_EXPERIMENTAL_END,
                            // You can't add additional-build-args here. It overrides what's in application.properties.
                            //"-Dquarkus.native.additional-build-args=",
                            "-Dquarkus.native.native-image-xmx=" + NATIVE_IMAGE_XMX_GB + "g",
                            "-DfinalName=" + FINAL_NAME_TOKEN
                    } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\" + FINAL_NAME_TOKEN + ".exe" : "./target/" + FINAL_NAME_TOKEN } }
    ),
    QUARKUS_PICOCLI_SBOM(
            new String[][] {
                {"mvn", "--batch-mode", "package", "-Dnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString() }
            },
            new String[][] {
                // Run the CLI
                { IS_THIS_WINDOWS ? "target\\quarkus-picocli-sbom-1.0.0-SNAPSHOT-runner.exe" : "./target/quarkus-picocli-sbom-1.0.0-SNAPSHOT-runner", "Sir" },
                // Use native-image-configure to get the SBOM and verify it
                { IS_THIS_WINDOWS ? "native-image-configure.exe" : "native-image-configure", "extract-sbom", "--image-path=" +
                        (IS_THIS_WINDOWS ? "target\\quarkus-picocli-sbom-1.0.0-SNAPSHOT-runner.exe" : "./target/quarkus-picocli-sbom-1.0.0-SNAPSHOT-runner") },
            }
    ),
    QUARKUS_PICOCLI_SBOM_BUILDER_IMAGE(
            new String[][] {
                // Build using the container
                {"mvn", "--batch-mode", "package", "-Dnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                    "-Dquarkus.native.container-build=true",
                    "-Dquarkus.native.container-runtime=" + CONTAINER_RUNTIME,
                    "-Dquarkus.native.builder-image=" + BUILDER_IMAGE,
                }
            },
            new String[][] {
                // Run the CLI
                { IS_THIS_WINDOWS ? "target\\quarkus-picocli-sbom-1.0.0-SNAPSHOT-runner.exe" : "./target/quarkus-picocli-sbom-1.0.0-SNAPSHOT-runner", "Sir" },
                // Use native-image-utils (symlink to native-image-configure) to get the SBOM and verify it
                { CONTAINER_RUNTIME, "run", "-i", "--rm", "-v", "./target:/project:z",
                    "--entrypoint", "native-image-utils", BUILDER_IMAGE, "extract-sbom", "--image-path=/project/quarkus-picocli-sbom-1.0.0-SNAPSHOT-runner" },
            }
    ),
    QUARKUS_BUILDER_IMAGE_MP_ORM_DBS_AWT(
            new String[][] {
                    { "mvn", "--batch-mode", "verify", "-Pnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),

                            "-Dquarkus.native.container-build=true",
                            "-Dquarkus.container-image.build=true",
                            "-Dquarkus.native.container-runtime=" + CONTAINER_RUNTIME,
                            "-Dquarkus.native.builder-image=" + BUILDER_IMAGE,

                            "-Dquarkus.profile=test",
                            "-DBuildOutputJSONFile=" + GRAALVM_BUILD_OUTPUT_JSON_FILE,
                            "-DUnlockExperimentalBEGIN=" + GRAALVM_EXPERIMENTAL_BEGIN,
                            "-DUnlockExperimentalEND=" + GRAALVM_EXPERIMENTAL_END,
                            "-Dquarkus.native.native-image-xmx=" + NATIVE_IMAGE_XMX_GB + "g",
                            "-DfinalName=" + FINAL_NAME_TOKEN
                    } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\" + FINAL_NAME_TOKEN + ".exe" : "./target/" + FINAL_NAME_TOKEN } }
    ),
    QUARKUS_FULL_MICROPROFILE(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.native.additional-build-args=" +
                                    "-H:Log=registerResource:," +
                                    "--trace-object-instantiation=java.util.Random," +
                                    "-J--add-opens=java.base/java.lang=ALL-UNNAMED," +
                                    "-J--enable-native-access=ALL-UNNAMED"
                    } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\quarkus-runner.exe" : "./target/quarkus-runner" } }
    ),
    DEBUG_QUARKUS_FULL_MICROPROFILE(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.native.debug.enabled=true", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.native.additional-build-args=" +
                                    "-H:Log=registerResource:," +
                                    "--trace-object-instantiation=java.util.Random," +
                                    "-J--add-opens=java.base/java.lang=ALL-UNNAMED," +
                                    "-J--enable-native-access=ALL-UNNAMED"
                    },
                    { "mvn", "--batch-mode", "dependency:resolve-sources", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString() } },
            new String[][] { { IS_THIS_WINDOWS ? "target\\quarkus-runner.exe" : "./target/quarkus-runner" } }
    ),
    QUARKUS_FULL_MICROPROFILE_PERF(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.native.additional-build-args=" +
                                    "-J--add-opens=java.base/java.lang=ALL-UNNAMED," +
                                    "-J--enable-native-access=ALL-UNNAMED," +
                                    "-H:Log=registerResource:," +
                                    "--trace-object-instantiation=java.util.Random," +
                                    "-R:MaxHeapSize=" + MX_HEAP_MB + "m" +
                                    GRAALVM_BUILD_OUTPUT_JSON_FILE
                    },
                    { "mvn", "--batch-mode", "package", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString() } },
            new String[][] {
                    // GC: https://github.com/Karm/mandrel-integration-tests/pull/127#discussion_r1066802872
                    // -XX:+UseShenandoahGC
                    // -XX:+UseSerialGC
                    // -XX:+UseG1GC
                    // Profile capture:
                    // No "--delay", "2000",  for perf o capture startup too...
                    { "perf", "stat", "-e", "duration_time,user_time,system_time,context-switches,page-faults,cpu-migrations,task-clock", "java", "-Xlog:gc", "-XX:+UseSerialGC", "-Xmx" + MX_HEAP_MB + "m", "-jar", "target/quarkus-app/quarkus-run.jar" },
                    { "perf", "stat", "-e", "duration_time,user_time,system_time,context-switches,page-faults,cpu-migrations,task-clock", "./target/quarkus-runner", "-XX:+PrintGC" } }
    ),
    QUARKUS_FULL_MICROPROFILE_GC(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.native.additional-build-args=" +
                                    "-J--add-opens=java.base/java.lang=ALL-UNNAMED," +
                                    "-J--enable-native-access=ALL-UNNAMED," +
                                    "-R:MaxHeapSize=" + GC_HEAP_MB + "m" +
                                    GRAALVM_BUILD_OUTPUT_JSON_FILE
                    },
                    { "mvn", "--batch-mode", "package", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString() } },
            new String[][] {
                    { "java", "-Xlog:gc", "-XX:+UseSerialGC", "-Xmx" + GC_HEAP_MB + "m", "-jar", "target/quarkus-app/quarkus-run.jar" },
                    { "./target/quarkus-runner", "-XX:+PrintGC" },
                    hyperfoil() }
    ),
    QUARKUS_JSON_PERF_PARSEONCE(
            new String[][] {
                    // TODO tune and report: https://www.graalvm.org/22.0/reference-manual/native-image/MemoryManagement/
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.native.additional-build-args=" +
                                    "-J--add-opens=java.base/java.lang=ALL-UNNAMED," +
                                    "-J--enable-native-access=ALL-UNNAMED," +
                                    "-R:MaxHeapSize=" + MX_HEAP_MB + "m," +
                                    "-H:-ParseOnce" +
                                    GRAALVM_BUILD_OUTPUT_JSON_FILE + "-ParseOnce",
                            "-Dcustom.final.name=quarkus-json_-ParseOnce" },
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.native.additional-build-args=" +
                                    "-J--add-opens=java.base/java.lang=ALL-UNNAMED," +
                                    "-J--enable-native-access=ALL-UNNAMED," +
                                    "-R:MaxHeapSize=" + MX_HEAP_MB + "m," +
                                    "-H:+ParseOnce" +
                                    GRAALVM_BUILD_OUTPUT_JSON_FILE + "+ParseOnce",
                            "-Dcustom.final.name=quarkus-json_+ParseOnce" },
                    { "mvn", "--batch-mode", "package", "-Dcustom.final.name=quarkus-json", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString() } },
            new String[][] {
                    //-XX:+UseShenandoahGC
                    //-XX:+UseSerialGC
                    //-XX:+UseG1GC
                    { "perf", "stat", "-e", "duration_time,user_time,system_time,context-switches,page-faults,cpu-migrations,task-clock", "--delay", "2000", "java", "-Xlog:gc", "-XX:+UseSerialGC", "-Xmx" + MX_HEAP_MB + "m", "-jar", "target/quarkus-app/quarkus-run.jar" },
                    { "perf", "stat", "-e", "duration_time,user_time,system_time,context-switches,page-faults,cpu-migrations,task-clock", "--delay", "1000", "./target/quarkus-json_-ParseOnce-runner", "-XX:+PrintGC" },
                    { "perf", "stat", "-e", "duration_time,user_time,system_time,context-switches,page-faults,cpu-migrations,task-clock", "--delay", "1000", "./target/quarkus-json_+ParseOnce-runner", "-XX:+PrintGC" } }
    ),
    QUARKUS_JSON_PERF(
            new String[][] {
                    // TODO tune and report: https://www.graalvm.org/22.0/reference-manual/native-image/MemoryManagement/
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.native.additional-build-args=" +
                                    "-J--add-opens=java.base/java.lang=ALL-UNNAMED," +
                                    "-J--enable-native-access=ALL-UNNAMED," +
                                    "-R:MaxHeapSize=" + MX_HEAP_MB + "m" +
                                    GRAALVM_BUILD_OUTPUT_JSON_FILE,
                            "-Dcustom.final.name=quarkus-json" },
                    { "mvn", "--batch-mode", "package", "-Dcustom.final.name=quarkus-json", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString() } },
            new String[][] {
                    { "perf", "stat", "-e", "duration_time,user_time,system_time,context-switches,page-faults,cpu-migrations,task-clock", "--delay", "2000", "java", "-Xlog:gc", "-XX:+UseSerialGC", "-Xmx" + MX_HEAP_MB + "m", "-jar", "target/quarkus-app/quarkus-run.jar" },
                    { "perf", "stat", "-e", "duration_time,user_time,system_time,context-switches,page-faults,cpu-migrations,task-clock", "--delay", "1000", "./target/quarkus-json-runner", "-XX:+PrintGC" } }
    ),
    QUARKUS_BUILDER_IMAGE_ENCODING(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.native.container-build=true",
                            "-Dquarkus.native.container-runtime=" + CONTAINER_RUNTIME,
                            "-Dquarkus.native.builder-image=" + BUILDER_IMAGE, "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.native.additional-build-args=-J--add-opens=java.base/java.lang=ALL-UNNAMED,-J--enable-native-access=ALL-UNNAMED"},
                    { CONTAINER_RUNTIME, "build", "-f", "src/main/docker/Dockerfile.native", "-t", "my-quarkus-mandrel-app", "." } },
            new String[][] {

                    { CONTAINER_RUNTIME, "run", "-i", "--rm", "-p", "8080:8080",
                            "--name", ContainerNames.QUARKUS_BUILDER_IMAGE_ENCODING.name, "my-quarkus-mandrel-app" } }
    ),
    DEBUG_QUARKUS_BUILDER_IMAGE_VERTX(
            new String[][] {
                    { "mvn", "--batch-mode", "dependency:resolve-sources", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString() },
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.native.container-build=true",
                            "-Dquarkus.native.container-runtime=" + CONTAINER_RUNTIME,
                            "-Dquarkus.native.builder-image=" + BUILDER_IMAGE,
                            "-Dquarkus.native.debug.enabled=true", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.native.additional-build-args=-J--add-opens=java.base/java.lang=ALL-UNNAMED,-J--enable-native-access=ALL-UNNAMED"
                    },
                    { CONTAINER_RUNTIME, "build", "--network=host", "-f", "src/main/docker/Dockerfile.native", "-t", "my-quarkus-mandrel-app", "." },
                    { CONTAINER_RUNTIME, "run", "--network=host", "--ulimit", "memlock=-1:-1", "-it", "-d", "--rm=true",
                            "--name", "quarkus_test_db", "-e", "POSTGRES_USER=quarkus_test", "-e", "POSTGRES_PASSWORD=quarkus_test",
                            "-e", "POSTGRES_DB=quarkus_test", "quay.io/debezium/postgres:15" } },
            new String[][] {
                    { CONTAINER_RUNTIME, "run", "--network=host", "--cap-add=SYS_PTRACE", "--security-opt=seccomp=unconfined",
                            "-i", "-d", "--rm", "--name", ContainerNames.DEBUG_QUARKUS_BUILDER_IMAGE_VERTX.name, "my-quarkus-mandrel-app" } }
    ),
    RANDOM_NUMBERS(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { "native-image", "-jar", "target/random-numbers.jar", "target/random-numbers" } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\random-numbers.exe" : "./target/random-numbers" } }
    ),
    HELIDON_QUICKSTART_SE(
            new String[][] {
                    { "mvn", "--batch-mode", "package" } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\helidon-quickstart-se.exe" : "./target/helidon-quickstart-se" } }
    ),
    TIMEZONES(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { "native-image", LOCALEINCLUDES_TOKEN_1, LOCALEINCLUDES_TOKEN_2, "-jar", "target/timezones.jar", "target/timezones" } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\timezones.exe" : "./target/timezones" } }
    ),
    JDK_REFLECTIONS(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { "java", "--add-opens=java.base/java.lang=ALL-UNNAMED", "-agentlib:native-image-agent=config-output-dir=./target/AGENT",
                            "-cp", "target/jdkreflections.jar", "jdkreflections.Main" },
                    { "native-image", "-J--add-opens=java.base/java.lang=ALL-UNNAMED", "-H:ConfigurationFileDirectories=./target/AGENT",
                            "--link-at-build-time=", "--no-fallback", "-march=native", "-jar", "target/jdkreflections.jar", "target/jdkreflections" }
            },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\jdkreflections.exe" : "./target/jdkreflections" } }
    ),
    CACERTS(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { "native-image", "-J--enable-native-access=ALL-UNNAMED", "--link-at-build-time=", "--no-fallback", "-jar", "target/cacerts.jar", "target/cacerts" }
            },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\cacerts.exe" : "./target/cacerts" } }
    ),
    JDK_REFLECTIONS_BUILDER_IMAGE(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "--entrypoint", "java", "-v", BASE_DIR + File.separator + "apps" + File.separator + "jdkreflections:/project:z",
                            BUILDER_IMAGE, "--add-opens=java.base/java.lang=ALL-UNNAMED",
                            "-agentlib:native-image-agent=config-output-dir=./target/AGENT", "-cp", "target/jdkreflections.jar", "jdkreflections.Main" },
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-v", BASE_DIR + File.separator + "apps" + File.separator + "jdkreflections:/project:z",
                            BUILDER_IMAGE, "-J--add-opens=java.base/java.lang=ALL-UNNAMED",
                            "-H:ConfigurationFileDirectories=./target/AGENT", "--link-at-build-time=", "--no-fallback", "-march=native",
                            "-jar", "target/jdkreflections.jar", "target/jdkreflections" } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\jdkreflections.exe" : "./target/jdkreflections" } }
    ),
    CALENDARS(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { "native-image", "-J--enable-native-access=ALL-UNNAMED", "--link-at-build-time=calendar.Main", "-jar", "target/calendars.jar", "target/calendars" } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\calendars.exe" : "./target/calendars" } }
    ),
    RECORDANNOTATIONS(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { "native-image", "--no-fallback", "-jar", "target/recordannotations.jar", "target/recordannotations" } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\recordannotations.exe" : "./target/recordannotations" } }
    ),
    IMAGEIO(
            new String[][] {
                    { "mvn", "--batch-mode", "clean", "package" },
                    { "java", "-Djava.awt.headless=true", "-agentlib:native-image-agent=config-output-dir=src/main/resources/META-INF/native-image", "-jar", "target/imageio.jar" },
                    { "jar", "uf", "target/imageio.jar", "-C", "src/main/resources/", "META-INF" },
                    { "native-image", "-H:+UnlockExperimentalVMOptions", ForeignAPISupport_24_2.token, "-H:-UnlockExperimentalVMOptions",
                            "-J-Djava.awt.headless=true", "--no-fallback", "-jar", "target/imageio.jar", "target/imageio" } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\imageio.exe" : "./target/imageio", "-Djava.home=.", "-Djava.awt.headless=true" } }
    ),
    IMAGEIO_BUILDER_IMAGE(
            new String[][] {
                    // Bring Your Own Maven (not a part of the builder image toolchain)
                    { "mvn", "--batch-mode", "package" },
                    // TODO: Ad -u: Test access rights with -u on Windows, Docker Desktop Hyper-V backend vs. WSL2 backend.
                    // Java from Builder image container is used for the sake of consistence.
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "--entrypoint", "java", "-v", BASE_DIR + File.separator + "apps" + File.separator + "imageio:/project:z",
                            BUILDER_IMAGE, "-Djava.awt.headless=true",
                            "-agentlib:native-image-agent=config-output-dir=src/main/resources/META-INF/native-image", "-jar", "target/imageio.jar" },
                    // Jar could be used locally, but we use the one from container too.
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "--entrypoint", "jar", "-v", BASE_DIR + File.separator + "apps" + File.separator + "imageio:/project:z",
                            BUILDER_IMAGE,
                            "uf", "target/imageio.jar", "-C", "src/main/resources/", "META-INF" },
                    // Native image build itself (jar was updated with properties in the previous step)
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "imageio:/project:z",
                            BUILDER_IMAGE, "-H:+UnlockExperimentalVMOptions", ForeignAPISupport_24_2.token, "-H:-UnlockExperimentalVMOptions",
                            "-J-Djava.awt.headless=true", "--no-fallback", "-jar", "target/imageio.jar", "target/imageio" }
            },
            new String[][] {
                    // We build runtime images, different bases, runtime dependencies, e.g. fontconfig installed.
                    { CONTAINER_RUNTIME, "build", "--network=host", "-f", "Dockerfile." + RUNTIME_IMAGE_BASE_TOKEN,
                            "-t", ContainerNames.IMAGEIO_BUILDER_IMAGE.name + "_" + RUNTIME_IMAGE_BASE_TOKEN, BUILDX_LOAD_TOKEN,"." },
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "imageio:/work:z",
                            ContainerNames.IMAGEIO_BUILDER_IMAGE.name + "_" + RUNTIME_IMAGE_BASE_TOKEN,
                            "/work/target/imageio", "-Djava.home=.", "-Djava.awt.headless=true" }
            }
    ),
    DEBUG_SYMBOLS_SMOKE(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    IS_THIS_WINDOWS ?
                            new String[] { "pwsh", "-c", "\"Expand-Archive -Path test_data.txt.zip -DestinationPath target -Force\"" }
                            : new String[] { "unzip", "test_data.txt.zip", "-d", "target" },
                    { "native-image", "-H:+UnlockExperimentalVMOptions",
                            "-H:GenerateDebugInfo=" + (IS_THIS_MACOS ? "0" : "1"), "-H:+PreserveFramePointer", "-H:-DeleteLocalSymbols",
                            "-H:+TrackNodeSourcePosition",
                            "-H:+DebugCodeInfoUseSourceMappings",
                            "-H:+OmitInlinedMethodDebugLineInfo",
                            "-H:-UnlockExperimentalVMOptions",
                            "-jar", "target/debug-symbols-smoke.jar", "target/debug-symbols-smoke" } },
            new String[][] {
                    { "java", "-jar", "./target/debug-symbols-smoke.jar" },
                    { IS_THIS_WINDOWS ? "target\\debug-symbols-smoke.exe" : "./target/debug-symbols-smoke" } }
    ),
    JFR_PERFORMANCE(
            new String[][] {
                    // Why do you need -H:+SignalHandlerBasedExecutionSampler?
                    // The recurring callback sampler runs by default and is biased. It also tends to sample a lot more than the
                    // SIGPROF based one (even though you can technically specify a desired rate). The SIGPROF one is what people
                    // should generally be using for now so I decided it was best to test that one.
                    // I don't think the difference between the two will be that huge anyway though.
                    // Source: https://github.com/Karm/mandrel-integration-tests/pull/179#discussion_r1295933521
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(), "-Dquarkus.native.monitoring=jfr",
                            "-Dquarkus.native.additional-build-args=-J--add-opens=java.base/java.lang=ALL-UNNAMED,-J--enable-native-access=ALL-UNNAMED,-H:+SignalHandlerBasedExecutionSampler",
                            "-DfinalName=jfr-perf" } },
            new String[][] {
                    { "./target/jfr-perf-runner",
                            "-XX:+FlightRecorder",
                            "-XX:StartFlightRecording=settings=" + BASE_DIR + File.separator + "apps" + File.separator + "jfr-native-image-performance/jfr-perf.jfc,filename=logs/flight-native.jfr",
                            "-XX:FlightRecorderLogging=jfr" },
                    hyperfoil() }
    ),
    PLAINTEXT_PERFORMANCE(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.native.additional-build-args=-J--add-opens=java.base/java.lang=ALL-UNNAMED,-J--enable-native-access=ALL-UNNAMED",
                            "-DfinalName=jfr-plaintext" } },
            new String[][] {
                    { "./target/jfr-plaintext-runner" },
                    hyperfoil() }
    ),
    JFR_PERFORMANCE_BUILDER_IMAGE(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.native.container-build=true",
                            "-Dquarkus.native.container-runtime=" + CONTAINER_RUNTIME,
                            "-Dquarkus.native.builder-image=" + BUILDER_IMAGE, "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(), "-Dquarkus.native.monitoring=jfr",
                            "-Dquarkus.native.additional-build-args=-J--add-opens=java.base/java.lang=ALL-UNNAMED,-J--enable-native-access=ALL-UNNAMED,-H:+SignalHandlerBasedExecutionSampler",
                            "-DfinalName=jfr-perf" },
                    { CONTAINER_RUNTIME, "build", "-f", "src/main/docker/Dockerfile.native", "-t", "jfr-performance-app", "." } },
            new String[][] {
                    { CONTAINER_RUNTIME, "run", "--rm", "--network=host",
                            "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t",
                            "-v", BASE_DIR + File.separator + "apps" + File.separator + "jfr-native-image-performance/logs:/tmp:z",
                            "--name", ContainerNames.JFR_PERFORMANCE_BUILDER_IMAGE.name, "jfr-performance-app", "-XX:+FlightRecorder",
                            "-XX:StartFlightRecording=settings=/work/jfr-perf.jfc,filename=/tmp/flight-native.jfr",
                            "-XX:FlightRecorderLogging=jfr" },
                    hyperfoil()
            }
    ),
    PLAINTEXT_PERFORMANCE_BUILDER_IMAGE(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-Pnative", "-Dquarkus.native.container-build=true",
                            "-Dquarkus.native.container-runtime=" + CONTAINER_RUNTIME,
                            "-Dquarkus.native.builder-image=" + BUILDER_IMAGE, "-Dquarkus.version=" + QUARKUS_VERSION.getVersionString(),
                            "-Dquarkus.native.additional-build-args=-J--add-opens=java.base/java.lang=ALL-UNNAMED,-J--enable-native-access=ALL-UNNAMED",
                            "-DfinalName=jfr-plaintext" },
                    { CONTAINER_RUNTIME, "build", "-f", "src/main/docker/Dockerfile.native", "-t", "jfr-plaintext-app", "." } },
            new String[][] {
                    { CONTAINER_RUNTIME, "run", "--rm", "--network=host",
                            "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t",
                            //"-v", BASE_DIR + File.separator + "apps" + File.separator + "jfr-native-image-performance/logs:/tmp:z",
                            "--name", ContainerNames.JFR_PLAINTEXT_BUILDER_IMAGE.name, "jfr-plaintext-app" },
                    hyperfoil() }
    ),
    JFR_SMOKE(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    IS_THIS_WINDOWS ?
                            new String[] { "pwsh", "-c", "\"Expand-Archive -Path test_data.txt.zip -DestinationPath target -Force\"" }
                            : new String[] { "unzip", "test_data.txt.zip", "-d", "target" },
                    { "native-image", BuildAndRunCmds.JFR_SMOKE_BUILDER_JVM_OPTION, "--enable-monitoring=jfr", "-jar",
                            "target/debug-symbols-smoke.jar", "target/debug-symbols-smoke" } },
            new String[][] {
                    { "java", "-jar", "./target/debug-symbols-smoke.jar" },
                    { "java",
                            "-XX:StartFlightRecording=filename=logs/flight-java.jfr",
                            "-Xlog:jfr", "-jar", "./target/debug-symbols-smoke.jar" },
                    { IS_THIS_WINDOWS ? "target\\debug-symbols-smoke.exe" : "./target/debug-symbols-smoke" },
                    { IS_THIS_WINDOWS ? "target\\debug-symbols-smoke.exe" : "./target/debug-symbols-smoke",
                            "-XX:+FlightRecorder",
                            "-XX:StartFlightRecording=filename=logs/flight-native.jfr",
                            "-XX:FlightRecorderLogging=jfr" } }
    ),
    JFR_SMOKE_BUILDER_IMAGE(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { "unzip", "test_data.txt.zip", "-d", "target" },
                    { CONTAINER_RUNTIME, "run", "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "debug-symbols-smoke:/project:z",
                            "--name", ContainerNames.JFR_SMOKE_BUILDER_IMAGE.name + "-build",
                            BUILDER_IMAGE, "--enable-monitoring=jfr", "-jar", "target/debug-symbols-smoke.jar", "target/debug-symbols-smoke" } },
            new String[][] {
                    { CONTAINER_RUNTIME, "run", "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-i",
                            "--entrypoint", "java", "-v", BASE_DIR + File.separator + "apps" + File.separator + "debug-symbols-smoke:/project:z",
                            "--name", ContainerNames.JFR_SMOKE_BUILDER_IMAGE.name + "-run-java",
                            BUILDER_IMAGE, "-jar", "./target/debug-symbols-smoke.jar" },
                    { CONTAINER_RUNTIME, "run", "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-i",
                            "--entrypoint", "java", "-v", BASE_DIR + File.separator + "apps" + File.separator + "debug-symbols-smoke:/project:z",
                            "--name", ContainerNames.JFR_SMOKE_BUILDER_IMAGE.name + "-run-java-jfr",
                            BUILDER_IMAGE,
                            "-XX:StartFlightRecording=filename=logs/flight-java.jfr",
                            "-Xlog:jfr", "-jar", "./target/debug-symbols-smoke.jar" },
                    { "./target/debug-symbols-smoke" },
                    { "./target/debug-symbols-smoke",
                            "-XX:+FlightRecorder",
                            "-XX:StartFlightRecording=filename=logs/flight-native.jfr",
                            "-XX:FlightRecorderLogging=jfr" } }
    ),
    JFR_OPTIONS(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { "native-image", "--enable-monitoring=jfr", "-jar", "target/timezones.jar", "target/timezones" }/* @see JFRTest.java */ }
    ),
    JFR_OPTIONS_BUILDER_IMAGE(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { CONTAINER_RUNTIME, "run", "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "timezones:/project:z",
                            "--name", ContainerNames.JFR_SMOKE_BUILDER_IMAGE.name + "-build",
                            BUILDER_IMAGE, "--enable-monitoring=jfr", "-jar", "target/timezones.jar", "target/timezones" }/* @see JFRTest.java */ }
    ),
    RESLOCATIONS(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { "native-image", "--initialize-at-build-time=.", "--no-fallback",
                            "--add-opens=java.desktop/com.sun.imageio.plugins.common=ALL-UNNAMED",
                            "-jar", "./target/reslocations.jar", "target/reslocations" } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\reslocations.exe" : "./target/reslocations" } }
    ),
    MONITOR_OFFSET_OK(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-POK" + MONITOR_OFFSET_PROFILE_SUFFIX_TOKEN },
                    { "native-image", "-R:-InstallSegfaultHandler", "-march=native", "--gc=serial", "--no-fallback",
                            MONITOR_OFFSET_COMPRESSED_REFS_TOKEN,
                            "-jar", "target/monitor-field-offsets-ok.jar", "target/monitor-field-offsets-ok" } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\monitor-field-offsets-ok" : "./target/monitor-field-offsets-ok" } }
    ),
    MONITOR_OFFSET_NOK(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-PNOK" + MONITOR_OFFSET_PROFILE_SUFFIX_TOKEN },
                    { "native-image", "-R:-InstallSegfaultHandler", "-march=native", "--gc=serial", "--no-fallback",
                            MONITOR_OFFSET_COMPRESSED_REFS_TOKEN,
                            "-jar", "target/monitor-field-offsets-nok.jar", "target/monitor-field-offsets-nok" } }
    ),
    MONITOR_OFFSET_OK_BUILDER_IMAGE(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-POK" + MONITOR_OFFSET_PROFILE_SUFFIX_TOKEN },
                    { CONTAINER_RUNTIME, "run", "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "monitor-field-offset:/project:z",
                            "--name", ContainerNames.MONITOR_OFFSET_BUILDER_IMAGE.name,
                            BUILDER_IMAGE, "-R:-InstallSegfaultHandler", "-march=native", "--gc=serial", "--no-fallback",
                            MONITOR_OFFSET_COMPRESSED_REFS_TOKEN,
                            "-jar", "target/monitor-field-offsets-ok.jar", "target/monitor-field-offsets-ok" },
                    { CONTAINER_RUNTIME, "build", "--network=host", "-t", ContainerNames.MONITOR_OFFSET_BUILDER_IMAGE.name, "." } },
            new String[][] {
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "monitor-field-offset:/work:z",
                            ContainerNames.MONITOR_OFFSET_BUILDER_IMAGE.name, "target/monitor-field-offsets-ok" } }
    ),
    MONITOR_OFFSET_NOK_BUILDER_IMAGE(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-PNOK" + MONITOR_OFFSET_PROFILE_SUFFIX_TOKEN },
                    { CONTAINER_RUNTIME, "run", "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "monitor-field-offset:/project:z",
                            "--name", ContainerNames.MONITOR_OFFSET_BUILDER_IMAGE.name,
                            BUILDER_IMAGE, "-R:-InstallSegfaultHandler", "-march=native", "--gc=serial", "--no-fallback",
                            MONITOR_OFFSET_COMPRESSED_REFS_TOKEN,
                            "-jar", "target/monitor-field-offsets-nok.jar", "target/monitor-field-offsets-nok" } }
    ),
    WIDE_MONITOR_OFFSET(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-Pwide-monitor" },
                    wideMonitorImageCommand("native-image") },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\wide-monitor-offset.exe" : "./target/wide-monitor-offset" } }
    ),
    WIDE_MONITOR_OFFSET_BUILDER_IMAGE(
            new String[][] {
                    { "mvn", "--batch-mode", "package", "-Pwide-monitor" },
                    wideMonitorImageCommand(CONTAINER_RUNTIME, "run", "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "monitor-field-offset:/project:z",
                            "--name", ContainerNames.MONITOR_OFFSET_BUILDER_IMAGE.name, BUILDER_IMAGE),
                    { CONTAINER_RUNTIME, "build", "--network=host", "-t", ContainerNames.MONITOR_OFFSET_BUILDER_IMAGE.name, "." } },
            new String[][] {
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "monitor-field-offset:/work:z",
                            ContainerNames.MONITOR_OFFSET_BUILDER_IMAGE.name, "target/wide-monitor-offset" } }
    ),
    FOR_SERIALIZATION(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { "java", "-agentlib:native-image-agent=config-output-dir=src/main/resources/META-INF/native-image",
                            "-jar", "target/for-serialization.jar" },
                    { "native-image", "-ea", "-march=native", "--no-fallback", "--link-at-build-time",
                            "-H:ConfigurationFileDirectories=src/main/resources/META-INF/native-image",
                            "-jar", "target/for-serialization.jar", "target/for-serialization" } },
            new String[][] {
                    { "java", "-jar", "target/for-serialization.jar" },
                    { IS_THIS_WINDOWS ? "target\\for-serialization.exe" : "./target/for-serialization" } }
    ),
    FOR_SERIALIZATION_BUILDER_IMAGE(
            new String[][] {
                    // Maven build
                    { "mvn", "--batch-mode", "package" },
                    // Collect agent info
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "--entrypoint", "java", "-v", BASE_DIR + File.separator + "apps" + File.separator + "for-serialization:/project:z",
                            BUILDER_IMAGE, "-agentlib:native-image-agent=config-output-dir=src/main/resources/META-INF/native-image",
                            "-jar", "target/for-serialization.jar" },
                    // Native image build
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "for-serialization:/project:z",
                            BUILDER_IMAGE, "-ea", "-march=native", "--no-fallback", "--link-at-build-time",
                            "-H:ConfigurationFileDirectories=src/main/resources/META-INF/native-image",
                            "-jar", "target/for-serialization.jar", "target/for-serialization" },
                    // Build runtime container for native executable
                    { CONTAINER_RUNTIME, "build", "--network=host", "-t", ContainerNames.FOR_SERIALIZATION_BUILDER_IMAGE.name, "." } },
            new String[][] {
                    // Run Java, HotSpot version in container, uses our builder image
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "--entrypoint", "java", "-v", BASE_DIR + File.separator + "apps" + File.separator + "for-serialization:/project:z",
                            BUILDER_IMAGE, "-jar", "target/for-serialization.jar" },
                    // Run native executable in container, uses a plain UBI image
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "for-serialization:/work:z",
                            ContainerNames.FOR_SERIALIZATION_BUILDER_IMAGE.name, "target/for-serialization" } }
    ),
    RUN_JAEGER(
            new String[][] {},
            new String[][] {
                    { CONTAINER_RUNTIME, "run", "--rm", "-d", "-p", "4317:4317", "-e", "COLLECTOR_OTLP_ENABLED=true", "-p", "5775:5775/udp", "-p", "6831:6831/udp", "-p", "6832:6832/udp", "-p",
                            "5778:5778", "-p",
                            "16686:16686", "-p", "14268:14268", "--name", "quarkus_jaeger", "quay.io/jaegertracing/all-in-one:latest"
                    }
            }
    ),
    TLS_HYBRID_KEM(
            new String[][] {
                    { "keytool", "-genkeypair", "-keyalg", "EC", "-groupname", "secp256r1",
                            "-validity", "365", "-keystore", "server.p12", "-storetype", "pkcs12",
                            "-storepass", "password", "-dname", "CN=localhost" },
                    { "mvn", "--batch-mode", "package" },
                    { "native-image", "-ea", "-march=native", "--no-fallback", "--link-at-build-time",
                            "-jar", "target/tls-hybrid-kem.jar", "target/tls-hybrid-kem" } },
            new String[][] {
                    // Tries HotSpot first.
                    { "java", "-Djavax.net.ssl.keyStore=server.p12",
                            "-Djavax.net.ssl.keyStorePassword=password",
                            "-Djavax.net.debug=ssl,handshake",
                            "-jar", "target/tls-hybrid-kem.jar" },
                    // Then native.
                    { IS_THIS_WINDOWS ? "target\\tls-hybrid-kem.exe" : "./target/tls-hybrid-kem",
                            "-Djavax.net.ssl.keyStore=server.p12",
                            "-Djavax.net.ssl.keyStorePassword=password",
                            "-Djavax.net.debug=ssl,handshake" } }
    ),
    TLS_HYBRID_KEM_BUILDER_IMAGE(
            new String[][] {
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "--entrypoint", "keytool",
                            "-v", BASE_DIR + File.separator + "apps" + File.separator + "tls-hybrid-kem:/project:z",
                            BUILDER_IMAGE,
                            "-genkeypair", "-keyalg", "EC", "-groupname", "secp256r1",
                            "-validity", "365", "-keystore", "server.p12", "-storetype", "pkcs12",
                            "-storepass", "password", "-dname", "CN=localhost" },
                    // Compile with javac from the builder image (TLS 1.3 + PQC requires JDK 25 for this test)
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "--entrypoint", "javac",
                            "-v", BASE_DIR + File.separator + "apps" + File.separator + "tls-hybrid-kem:/project:z",
                            BUILDER_IMAGE,
                            "-d", "target/classes",
                            "src/main/java/tlshybridkem/Main.java" },
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "--entrypoint", "jar",
                            "-v", BASE_DIR + File.separator + "apps" + File.separator + "tls-hybrid-kem:/project:z",
                            BUILDER_IMAGE,
                            "cfe", "target/tls-hybrid-kem.jar", "tlshybridkem.Main",
                            "-C", "target/classes", "." },
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "tls-hybrid-kem:/project:z",
                            BUILDER_IMAGE,
                            "-ea", "-march=native", "--no-fallback", "--link-at-build-time",
                            "-jar", "target/tls-hybrid-kem.jar", "target/tls-hybrid-kem" } },
            new String[][] {
                    // Build per base runtime image, Dockerfiles are the same as in vthread_props
                    // so we just reuse those. Crypto possibly OS sensitive, so we try more runtime images.
                    { CONTAINER_RUNTIME, "build", "--network=host",
                            "-f", BASE_DIR + File.separator + "apps" + File.separator + "vthread_props" + File.separator + "Dockerfile." + RUNTIME_IMAGE_BASE_TOKEN,
                            "-t", ContainerNames.TLS_HYBRID_KEM_BUILDER_IMAGE.name + "_" + RUNTIME_IMAGE_BASE_TOKEN, "." },
                    // We don't bother running HotSpot mode in container, just native.
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "tls-hybrid-kem:/work:z",
                            ContainerNames.TLS_HYBRID_KEM_BUILDER_IMAGE.name + "_" + RUNTIME_IMAGE_BASE_TOKEN,
                            "/work/target/tls-hybrid-kem",
                            "-Djavax.net.ssl.keyStore=server.p12",
                            "-Djavax.net.ssl.keyStorePassword=password",
                            "-Djavax.net.debug=ssl,handshake" } }
    ),
    VTHREADS_PROPS(
            new String[][] {
                    { "mvn", "--batch-mode", "package" },
                    { "native-image", "-ea", "-march=native", "--no-fallback", "--link-at-build-time", "-jar", "target/vthread_props.jar", "target/vthread_props" } },
            new String[][] {
                    { IS_THIS_WINDOWS ? "target\\vthread_props.exe" : "./target/vthread_props" } }
    ),
    VTHREADS_PROPS_BUILDER_IMAGE(
            new String[][] {
                    { "mkdir", "-p", "target" },
                    // VThreads (JEP 444) code wouldn't work in JDK 17 javac. We use javac from the builder image.
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "--entrypoint", "javac", "-v", BASE_DIR + File.separator + "apps" + File.separator + "vthread_props:/project:z",
                            BUILDER_IMAGE, "-d", "target", "src/main/java/vthread_props/Main.java" },
                    // Native image build
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "vthread_props:/project:z",
                            BUILDER_IMAGE, "-ea", "-march=native", "--no-fallback", "--link-at-build-time",
                            "-cp", "target", "vthread_props.Main", "-o", "target" + File.separator + "vthread_props.bin" } },
            new String[][] {
                    // We build runtime images, different bases
                    { CONTAINER_RUNTIME, "build", "--network=host", "-f", "Dockerfile." + RUNTIME_IMAGE_BASE_TOKEN,
                            "-t", ContainerNames.VTHREADS_PROPS_BUILDER_IMAGE.name + "_" + RUNTIME_IMAGE_BASE_TOKEN, "." },
                    { CONTAINER_RUNTIME, "run", IS_THIS_WINDOWS ? "" : "-u", IS_THIS_WINDOWS ? "" : getUnixUIDGID(),
                            "-t", "-v", BASE_DIR + File.separator + "apps" + File.separator + "vthread_props:/work:z",
                            ContainerNames.VTHREADS_PROPS_BUILDER_IMAGE.name + "_" + RUNTIME_IMAGE_BASE_TOKEN,
                            "/work/target/vthread_props.bin" }
            }
    );

    private static String[] wideMonitorImageCommand(String... launcher) {
        var command = new ArrayList<>(List.of(launcher));
        command.addAll(List.of("--gc=serial",
                "-J--add-exports=org.graalvm.nativeimage.builder/com.oracle.svm.hosted=ALL-UNNAMED",
                "-J--add-exports=org.graalvm.nativeimage.builder/com.oracle.svm.hosted.meta=ALL-UNNAMED",
                "--features=monitor_field_offset.WideMonitorOffset$CheckOffset",
                "-jar", "target/wide-monitor-offset.jar", "target/wide-monitor-offset"));
        return command.toArray(String[]::new);
    }

    private static String[] hyperfoil() {
        if (IS_THIS_MACOS) {
            // --network=host does not do what you think it does on macOS. It creates a shared network
            // between your container and the VM running it.
            // The step that would bring the connection all the way up the stack to your host
            // is an ssh tunnel. This last step is manual, and we run it separately during the test.
            return new String[] { CONTAINER_RUNTIME, "run", "--name", ContainerNames.HYPERFOIL.name, "--rm", "--network=host",
                    "--entrypoint=/bin/bash", "quay.io/karmkarm/hyperfoil:0.25.2", "/deployment/bin/standalone.sh",
                    "-Dio.hyperfoil.controller.host=localhost" };
        } else {
            return new String[] { CONTAINER_RUNTIME, "run", "--name", ContainerNames.HYPERFOIL.name, "--rm", "--network=host",
                    "quay.io/karmkarm/hyperfoil:0.25.2", "standalone" };
        }
    }

    public static final String JFR_SMOKE_BUILDER_JVM_OPTION = "<JFR_SMOKE_BUILDER_JVM_OPTION>";

    public final String[][] buildCommands;
    public final String[][] runCommands;

    BuildAndRunCmds(String[][] buildCommands, String[][] runCommands)
    {
        this.buildCommands = buildCommands;
        this.runCommands = runCommands;
    }

    BuildAndRunCmds(String[][] buildCommands)
    {
        this(buildCommands, null);
    }
}
