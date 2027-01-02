import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.util.UUID
import net.minecheck.gradle.LaunchDescriptor
import net.minecheck.gradle.MinecheckLifecyclePlugin
import net.minecheck.gradle.MinecheckLifecycleTest
import net.minecheck.gradle.MinecheckScreenshotBaselines
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileCollection
import org.gradle.api.provider.MapProperty
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.bundling.Jar

plugins {
    java
    id("net.neoforged.moddev") version "2.0.148"
    id("com.diffplug.spotless") version "8.10.2"
    id("net.minecheck")
}

val modId = providers.gradleProperty("mod_id").get()
val modVersion = providers.gradleProperty("compacttunnels.version").get()
val minecraftVersion = providers.gradleProperty("minecraft_version").get()
val neoVersion = providers.gradleProperty("neo_version").get()
val mekanismVersion = providers.gradleProperty("mekanism_version").get()
val jeiVersion = providers.gradleProperty("jei_version").get()
val jadeVersion = providers.gradleProperty("jade_version").get()
val modmenuVersion = providers.gradleProperty("modmenu_version").get()
val createVersion = providers.gradleProperty("create_version").get()
val ae2Version = providers.gradleProperty("ae2_version").get()
val guidemeVersion = providers.gradleProperty("guideme_version").get()
val ponderVersion = providers.gradleProperty("ponder_version").get()
val flywheelVersion = providers.gradleProperty("flywheel_version").get()
val registrateVersion = providers.gradleProperty("registrate_version").get()

group = "dev.compactmods.$modId"
version = modVersion

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

val moduleNames = file("src/modules").listFiles()
    ?.filter { it.isDirectory }
    ?.map { it.name }
    ?.sorted()
    .orEmpty()

val common = sourceSets.create("common")
common.java.srcDirs("src/common/java")

val neoforge = sourceSets.create("neoforge")
neoforge.java.srcDirs("src/neoforge/java")

val modules = moduleNames.map { name ->
    val module = sourceSets.create(name)
    module.java.srcDirs("src/modules/$name/java")
    module
}

sourceSets.main {
    java {
        srcDir("src/main/java")
        srcDir(common.java)
        srcDir(neoforge.java)
        modules.forEach { module -> srcDir(module.java) }
    }
}

val dotEnv: Map<String, String> = layout.projectDirectory.file(".env").asFile.let { file ->
    if (!file.isFile) {
        emptyMap()
    } else {
        file.readLines()
            .map(String::trim)
            .filter { it.isNotEmpty() && !it.startsWith("#") && '=' in it }
            .associate { line ->
                line.substringBefore('=').trim() to
                    line.substringAfter('=').trim().removeSurrounding("\"").removeSurrounding("'")
            }
    }
}

fun credential(property: String, vararg names: String): String? =
    providers.gradleProperty(property).orNull
        ?: names.firstNotNullOfOrNull { name ->
            dotEnv[name]?.takeIf { it.isNotEmpty() }
                ?: System.getenv(name)?.takeIf { it.isNotEmpty() }
        }

repositories {
    maven("https://maven.pkg.github.com/compactmods/compactmachines") {
        name = "CompactMachinesPackages"
        content {
            // includeGroup is an exact match, so the machine packages need naming too.
            includeGroup("dev.compactmods")
            includeGroup("dev.compactmods.compactmachines")
        }
        credentials {
            username = credential("gpr.user", "MAVEN_USERNAME", "GITHUB_USER")
            password = credential("gpr.key", "MAVEN_KEY", "GITHUB_TOKEN")
        }
    }

    mavenLocal {
        content {
            includeGroup("dev.compactmods")
            includeGroup("dev.compactmods.compactmachines")
        }
    }

    maven("https://modmaven.dev") {
        name = "ModMaven"
        content {
            includeGroup("mekanism")
        }
    }

    maven("https://maven.blamejared.com") {
        name = "BlameJared"
        content {
            includeGroup("mezz.jei")
            includeGroup("net.mezzdev.config")
        }
    }

    maven("https://maven.createmod.net") {
        name = "CreateMod"
        content {
            includeGroup("net.createmod.ponder")
            includeGroup("dev.engine-room.flywheel")
        }
    }

    maven("https://maven.ithundxr.dev/snapshots") {
        name = "IThundxr"
        content {
            includeGroup("com.tterrag.registrate")
        }
    }

    maven("https://api.modrinth.com/maven") {
        name = "Modrinth"
        content {
            includeGroup("maven.modrinth")
        }
    }

    maven("https://maven.ftb.dev/releases") {
        name = "FTB"
        content {
            includeGroup("dev.ftb.mods")
        }
    }

    maven("https://maven.architectury.dev") {
        name = "Architectury"
        content {
            includeGroup("dev.architectury")
        }
    }
}

val compactMachinesMod = fileTree("libs") { include("compactmachines*.jar") }
val compactMachinesApi = fileTree("libs") { include("core-api*.jar") }

neoForge {
    version = neoVersion

    runs {
        register("client") {
            client()
            gameDirectory.set(layout.projectDirectory.dir("run"))
            additionalRuntimeClasspathConfiguration.dependencies.add(
                project.dependencies.create("maven.modrinth:mod-menu-neoforge-edition:$modmenuVersion")
            )
        }
        register("server") {
            server()
            gameDirectory.set(layout.projectDirectory.dir("run/server"))
        }
    }

    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
        }
    }

    unitTest {
        enable()
        testedMod = mods.named(modId)
    }
}

neoForge.addModdingDependenciesTo(common)
neoForge.addModdingDependenciesTo(neoforge)
modules.forEach { module -> neoForge.addModdingDependenciesTo(module) }
neoForge.addModdingDependenciesTo(sourceSets.test.get())

dependencies {
    implementation(compactMachinesMod)
    compileOnly(compactMachinesApi)

    compileOnly("mekanism:Mekanism:$mekanismVersion")
    runtimeOnly("mekanism:Mekanism:$mekanismVersion")
    runtimeOnly("mezz.jei:jei-1.21.1-neoforge:$jeiVersion")
    compileOnly("maven.modrinth:jade:$jadeVersion")
    runtimeOnly("maven.modrinth:jade:$jadeVersion")

    compileOnly("maven.modrinth:create:$createVersion")
    runtimeOnly("maven.modrinth:create:$createVersion")
    compileOnly("net.createmod.ponder:ponder-neoforge:$ponderVersion+mc$minecraftVersion")
    runtimeOnly("net.createmod.ponder:ponder-neoforge:$ponderVersion+mc$minecraftVersion")
    compileOnly(
        "dev.engine-room.flywheel:flywheel-neoforge-api-$minecraftVersion:$flywheelVersion"
    )
    runtimeOnly("dev.engine-room.flywheel:flywheel-neoforge-$minecraftVersion:$flywheelVersion")
    compileOnly("com.tterrag.registrate:Registrate:$registrateVersion")
    runtimeOnly("com.tterrag.registrate:Registrate:$registrateVersion")

    compileOnly("maven.modrinth:ae2:$ae2Version")
    runtimeOnly("maven.modrinth:ae2:$ae2Version")
    runtimeOnly("maven.modrinth:guideme:$guidemeVersion")

    compileOnly("dev.ftb.mods:ftb-chunks-neoforge:2101.1.25")
    compileOnly("dev.ftb.mods:ftb-library-neoforge:2101.1.41")
    compileOnly("dev.ftb.mods:ftb-teams-neoforge:2101.1.9")
    compileOnly("dev.architectury:architectury-neoforge:13.0.11")
    runtimeOnly("dev.ftb.mods:ftb-chunks-neoforge:2101.1.25")
    runtimeOnly("dev.ftb.mods:ftb-library-neoforge:2101.1.41")
    runtimeOnly("dev.ftb.mods:ftb-teams-neoforge:2101.1.9")
    runtimeOnly("dev.architectury:architectury-neoforge:13.0.11")

    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testCompileOnly("maven.modrinth:create:$createVersion")
    testRuntimeOnly("maven.modrinth:create:$createVersion")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

modules.forEach { module ->
    dependencies {
        add(module.compileOnlyConfigurationName, compactMachinesMod)
        add(module.compileOnlyConfigurationName, compactMachinesApi)
        add(module.compileOnlyConfigurationName, "maven.modrinth:jade:$jadeVersion")
        add(module.compileOnlyConfigurationName, "maven.modrinth:create:$createVersion")
        add(module.compileOnlyConfigurationName, "maven.modrinth:ae2:$ae2Version")
        add(
            module.compileOnlyConfigurationName,
            "net.createmod.ponder:ponder-neoforge:$ponderVersion+mc$minecraftVersion",
        )
        add(
            module.compileOnlyConfigurationName,
            "dev.engine-room.flywheel:flywheel-neoforge-api-$minecraftVersion:$flywheelVersion",
        )
        add(module.compileOnlyConfigurationName, "com.tterrag.registrate:Registrate:$registrateVersion")
    }
}

val compactMachinesVersion =
    providers.gradleProperty("compactmachines_version").getOrElse("7.0.81")

val devDeps = configurations.create("devDeps") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
}

dependencies {
    devDeps("dev.compactmods.compactmachines:compactmachines-neoforge:$compactMachinesVersion")
}

val ensureDevDeps = tasks.register("ensureDevDeps") {
    group = "build"
    description = "Downloads the Compact Machines dev jars into libs/ when they are missing."

    val libsDir = layout.projectDirectory.dir("libs")
    val downloaded = devDeps.incoming.artifactView { isLenient = true }.files
    val modCoordinate =
        "dev.compactmods.compactmachines:compactmachines-neoforge:$compactMachinesVersion"

    doLast {
        fun jarsWithPrefix(prefix: String) =
            project.fileTree(libsDir) { include("$prefix*.jar") }.files

        fun unpackApi(modJar: File): File? {
            val nested =
                project.zipTree(modJar)
                    .matching { include("META-INF/jarjar/*core-api*.jar") }
                    .files
                    .firstOrNull() ?: return null

            val target = libsDir.file("core-api-$compactMachinesVersion.jar").asFile
            target.parentFile.mkdirs()
            nested.copyTo(target, overwrite = true)
            return target
        }

        val modJar =
            jarsWithPrefix("compactmachines").minByOrNull { it.name }
                ?: downloaded.files.firstOrNull {
                    it.name.startsWith("compactmachines") && it.name.endsWith(".jar")
                }
                ?: throw GradleException(
                    "No compactmachines*.jar in libs/, and $modCoordinate could not be downloaded. " +
                        "Version $compactMachinesVersion has to exist in the " +
                        "CompactMachinesPackages repository on GitHub Packages, so check that it " +
                        "is a released 1.21.1 build, that the network is reachable, and that " +
                        "MAVEN_USERNAME/MAVEN_KEY (or GITHUB_USER/GITHUB_TOKEN) are set with the " +
                        "read:packages scope."
                )

        if (modJar.parentFile != libsDir.asFile) {
            modJar.copyTo(libsDir.file(modJar.name).asFile, overwrite = true)
            logger.lifecycle("Downloaded ${modJar.name} into libs/")
        }

        if (jarsWithPrefix("core-api").isEmpty()) {
            val apiJar =
                unpackApi(modJar)
                    ?: throw GradleException(
                        "No core-api*.jar in libs/, and ${modJar.name} contains no nested Core API " +
                            "jar to unpack. Put the core-api jar matching $compactMachinesVersion " +
                            "into libs/ manually."
                    )
            logger.lifecycle("Extracted ${apiJar.name} from ${modJar.name} into libs/")
        }
    }
}

val minecheckTasks =
    setOf(
        "test",
        "build",
        "minecheckTest",
        "minecheckTestConfirm",
        "minecheckShots",
        "minecheckShotsConfirm",
        "minecheckShotsWrite",
        "generateLocalBaselines",
        "minecheckClientLaunch",
        "minecheckServerLaunch",
        "minecheckLegacyClientLaunch",
        "minecheckFtbcUpdateSeed",
        "minecheckFtbcUpdateVerify",
        "minecheckFtbcUpdate",
        "testNeoforgeAll",
        "testNeoforgeShots",
        "productionJar",
        "shadowJar",
    )

tasks.matching { it.name in minecheckTasks + setOf("compileJava", "runClient", "runServer") }
    .configureEach { dependsOn(ensureDevDeps) }

spotless {
    java {
        googleJavaFormat("1.30.0").skipJavadocFormatting()
        removeUnusedImports()
        importOrder()
        formatAnnotations()
        trimTrailingWhitespace()
        endWithNewline()
    }
}

val minecheckRunDir = layout.projectDirectory.dir("run")
val minecheckServerRunDir = layout.projectDirectory.dir("run/server")
val minecheckScriptsDir = layout.projectDirectory.dir("tests/scripts")
val minecheckWorld = "dev_minecheck"
val minecheckPlayer = "Dev"
val minecheckVersion = providers.gradleProperty("minecheck_version").get()
val minecheckModName = "MineCheck-neoforge-$minecraftVersion-$minecheckVersion.jar"
val minecheckModUrl =
    "https://github.com/kirjorjos/Minecheck/releases/download/v$minecheckVersion/$minecheckModName"
val minecheckModJar =
    providers
        .gradleProperty("minecheck_jar")
        .map { file(it) }
        .orElse(layout.buildDirectory.file("minecheck/mods/$minecheckModName").map { it.asFile })

val ensureMinecheckMod = tasks.register("ensureMinecheckMod") {
    group = "build"
    description =
        "Downloads the Minecheck mod jar for the Minecheck suite, outside the normal run mod folders."

    outputs.file(minecheckModJar)

    doLast {
        val target = minecheckModJar.get()
        if (providers.gradleProperty("minecheck_jar").isPresent) {
            if (!target.isFile || target.length() == 0L) {
                throw GradleException("Minecheck jar override does not exist or is empty: $target")
            }
            return@doLast
        }
        if (target.isFile && target.length() > 0L) return@doLast

        val request =
            HttpRequest.newBuilder(URI(minecheckModUrl))
                .header("User-Agent", "compacttunnels-gradle")
                .GET()
                .build()
        val response =
            HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build()
                .send(request, HttpResponse.BodyHandlers.ofByteArray())
        if (response.statusCode() != 200) {
            throw GradleException(
                "Could not download $minecheckModUrl (HTTP ${response.statusCode()}). " +
                    "Check that the Minecheck $minecheckVersion release exists and that the " +
                    "network is reachable."
            )
        }
        val bytes = response.body()
        if (bytes.size < 4 || bytes[0] != 'P'.code.toByte() || bytes[1] != 'K'.code.toByte()) {
            throw GradleException("Downloaded $minecheckModUrl is not a jar.")
        }

        target.parentFile.mkdirs()
        target.writeBytes(bytes)
        logger.lifecycle("Downloaded ${target.name} into ${target.parentFile}")
    }
}

tasks.matching { it.name in minecheckTasks }
    .configureEach { dependsOn(ensureMinecheckMod) }

fun registerLaunchDescriptor(
    taskName: String,
    runTask: String,
    descriptorName: String,
    taskDescription: String,
    omitModId: String? = null,
) {
    tasks.register(taskName) {
        group = "minecheck"
        description = taskDescription

        dependsOn(tasks.named(runTask).get().dependsOn)
        dependsOn(tasks.named("classes"))
        dependsOn(ensureMinecheckMod)

        val out = layout.buildDirectory.file("minecheck/$descriptorName")
        outputs.file(out)

        doLast {
            val run = tasks.named(runTask).get() as JavaExec

            val runType = run.javaClass
            val classpath =
                runType.getMethod("getClasspathProvider").invoke(run) as FileCollection
            val gameDir =
                (runType.getMethod("getGameDirectory").invoke(run) as DirectoryProperty)
                    .get()
                    .asFile
            @Suppress("UNCHECKED_CAST")
            val extraEnv =
                (runType.getMethod("getEnvironmentProperty").invoke(run) as MapProperty<String, String>)
                    .get()

            val environment =
                run.environment.mapValues { (_, value) -> value?.toString() ?: "" } + extraEnv

            val jvmArgumentProviders = run.jvmArgumentProviders.flatMap { it.asArguments() }
            val programArgumentProviders = run.argumentProviders.flatMap { it.asArguments() }
            val minecheckEntry = "minecheck%%${minecheckModJar.get().absolutePath}"
            val jvmArgs =
                (run.jvmArgs.orEmpty() + jvmArgumentProviders).let { args ->
                    if (args.any { it.startsWith("-Dfml.modFolders=") }) {
                        args.map { arg ->
                            if (arg.startsWith("-Dfml.modFolders=")) {
                                val entries =
                                    arg.removePrefix("-Dfml.modFolders=")
                                        .split(':')
                                        .filterNot {
                                            omitModId != null && it.startsWith("$omitModId%%")
                                        }
                                "-Dfml.modFolders=" + (entries + minecheckEntry).joinToString(":")
                            } else {
                                arg
                            }
                        }
                    } else {
                        args + "-Dfml.modFolders=$minecheckEntry"
                    }
                }

            val omittedClasspath =
                if (omitModId == null) {
                    emptySet()
                } else {
                    setOf(
                        layout.buildDirectory.dir("classes/java/main").get().asFile.absolutePath,
                        layout.buildDirectory.dir("resources/main").get().asFile.absolutePath,
                    )
                }
            val classpathValue =
                classpath.asPath.split(':').filterNot { it in omittedClasspath }.joinToString(":")

            val fields =
                linkedMapOf(
                    "classpath" to classpathValue,
                    "javaExecutable" to
                        run.javaLauncher.get().executablePath.asFile.absolutePath,
                    "mainClass" to run.mainClass.get(),
                    "args" to
                        LaunchDescriptor.joinList(run.args.orEmpty() + programArgumentProviders),
                    "jvmArgs" to LaunchDescriptor.joinList(jvmArgs),
                    "systemProperties" to
                        LaunchDescriptor.joinList(
                            run.systemProperties.map { (key, value) -> "$key=${value ?: ""}" }
                        ),
                    "environment" to LaunchDescriptor.encodeEnvironment(environment),
                    "workingDir" to gameDir.absolutePath,
                )

            out.get().asFile.parentFile.mkdirs()
            out.get().asFile.writeText(
                fields.entries.joinToString(separator = "") { (key, value) -> "$key=$value\n" }
            )
        }
    }
}

registerLaunchDescriptor(
    "minecheckClientLaunch",
    "runClient",
    "client-launch.txt",
    "Writes the dev client's launch descriptor for the Minecheck lifecycle test.",
)

registerLaunchDescriptor(
    "minecheckServerLaunch",
    "runServer",
    "server-launch.txt",
    "Writes the dedicated server's launch descriptor. For a server, the suite starts itself.",
)

registerLaunchDescriptor(
    "minecheckLegacyClientLaunch",
    "runClient",
    "client-legacy-launch.txt",
    "Writes a dev client launch descriptor without CompactTunnels for FTB Chunks update seeding.",
    "compacttunnels",
)

val stageFtbcTestConfig = tasks.register("stageFtbcTestConfig") {
    group = "minecheck"
    description = "Stages the FTB Chunks client config with its minimap disabled for deterministic captures."

    val outFile = minecheckRunDir.file("config/ftbchunks-client.snbt").asFile
    outputs.file(outFile)
    outputs.upToDateWhen { false }
    doLast {
        outFile.parentFile.mkdirs()
        outFile.writeText("{\n\tminimap: {\n\t\tenabled: false\n\t}\n}\n")
    }
}

val minecheckServerOps = tasks.register("minecheckServerOps") {
    group = "minecheck"
    description =
        "Stages ops.json (the dev player, level 4) into the Minecheck server-start template."

    val out = layout.buildDirectory.file("minecheck/server-start/ops.json")
    outputs.file(out)

    val name = minecheckPlayer
    doLast {
        val id = UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray(StandardCharsets.UTF_8))
        val entry =
            """[{"uuid":"$id","name":"$name","level":4,"bypassesPlayerLimit":true}]"""
        out.get().asFile.parentFile.mkdirs()
        out.get().asFile.writeText(entry + "\n")
    }
}

fun configureMinecheckSuite(task: MinecheckLifecycleTest) {
    task.group = "verification"
    task.description =
        "Runs the in-world Minecheck suite (tests/scripts) against the dev client, then the dedicated server it starts."

    task.dependsOn(minecheckServerOps, stageFtbcTestConfig)

    task.loaderTask = ":runClient"
    task.script = "coordinator.lua"
    task.coordinator = "coordinator.lua"
    task.scriptsDir = minecheckScriptsDir.asFile.absolutePath
    task.runDir = minecheckRunDir.asFile.absolutePath
    task.serverRunDir = minecheckServerRunDir.asFile.absolutePath
    task.worldName = minecheckWorld
    task.playerName = minecheckPlayer
    task.verdictTimeout.set(45)
    task.xvfbRun = true
    task.visible.set(!providers.environmentVariable("CI").isPresent)
    task.resultFile.set(minecheckRunDir.file("config/minecheck/run-result.json"))

    task.screenshotProfile = true
    task.cleanScreenshots = true
    task.screenshotWidth.set(854)
    task.screenshotHeight.set(480)
    task.screenshotGuiScale.set(2)
    task.screenshotScale.set(1.0)
    task.screenshotChatVisible.set(false)
    task.outputs.upToDateWhen { false }
}

fun wireMinecheckSuite(task: MinecheckLifecycleTest) {
    MinecheckLifecyclePlugin.wireLaunchDescriptor(
        project,
        ":runClient",
        "minecheckClientLaunch",
        "client-launch.txt",
        task.clientLaunchFile,
        task,
    )
    MinecheckLifecyclePlugin.wireLaunchDescriptor(
        project,
        ":runServer",
        "minecheckServerLaunch",
        "server-launch.txt",
        task.serverLaunchFile,
        task,
    )
}

val minecheckTestTask =
    tasks.register<MinecheckLifecycleTest>("minecheckTest") {
        configureMinecheckSuite(this)
    }

wireMinecheckSuite(minecheckTestTask.get())

fun configureFtbcUpdateTask(
    task: MinecheckLifecycleTest,
    scriptName: String,
    descriptionText: String,
) {
    task.group = "verification"
    task.description = descriptionText
    task.dependsOn(stageFtbcTestConfig)

    task.loaderTask = ":runClient"
    task.script = scriptName
    task.scriptsDir = minecheckScriptsDir.asFile.absolutePath
    task.runDir = minecheckRunDir.asFile.absolutePath
    task.worldName = minecheckWorld
    task.playerName = minecheckPlayer
    task.verdictTimeout.set(180)
    task.xvfbRun = true
    task.visible.set(!providers.environmentVariable("CI").isPresent)
    task.resultFile.set(minecheckRunDir.file("config/minecheck/run-result.json"))

    task.screenshotProfile = true
    task.cleanScreenshots = false
    task.screenshotWidth.set(854)
    task.screenshotHeight.set(480)
    task.screenshotGuiScale.set(2)
    task.screenshotScale.set(1.0)
    task.screenshotChatVisible.set(false)
    task.outputs.upToDateWhen { false }
}

val minecheckFtbcUpdateSeed =
    tasks.register<MinecheckLifecycleTest>("minecheckFtbcUpdateSeed") {
        configureFtbcUpdateTask(
            this,
            "ftbcUpdateSeed.lua",
            "Seeds a multi-chunk Compact Machines room with legacy per-chunk FTB Chunks claims and force loads, without CompactTunnels installed.",
        )
        keepWorld.set(false)
    }

MinecheckLifecyclePlugin.wireLaunchDescriptor(
    project,
    ":runClient",
    "minecheckLegacyClientLaunch",
    "client-legacy-launch.txt",
    minecheckFtbcUpdateSeed.get().clientLaunchFile,
    minecheckFtbcUpdateSeed.get(),
)

val minecheckFtbcUpdateVerify =
    tasks.register<MinecheckLifecycleTest>("minecheckFtbcUpdateVerify") {
        configureFtbcUpdateTask(
            this,
            "ftbcUpdateVerify.lua",
            "Boots the seeded world with CompactTunnels installed and verifies room group adoption, costs, map tile, and group-wide operations.",
        )
        dependsOn(minecheckFtbcUpdateSeed)
        keepWorld.set(true)
    }

MinecheckLifecyclePlugin.wireLaunchDescriptor(
    project,
    ":runClient",
    "minecheckClientLaunch",
    "client-launch.txt",
    minecheckFtbcUpdateVerify.get().clientLaunchFile,
    minecheckFtbcUpdateVerify.get(),
)

tasks.register("minecheckFtbcUpdate") {
    group = "verification"
    description = "Runs the two-boot FTB Chunks update-path test for multi-chunk Compact Machines rooms."
    dependsOn(minecheckFtbcUpdateVerify)
}

tasks.named("test") {
    dependsOn("spotlessCheck", "minecheckShots")
}

val minecheckShotsManifest =
    layout.buildDirectory.file("minecheck/shots-report/neoforge.jsonl")
val minecheckShotsReportFile =
    layout.buildDirectory.file("minecheck/shots-report/neoforge.txt")
val minecheckFirstCapturesDir =
    layout.buildDirectory.dir("minecheck/shots-report/first-captures")

fun minecheckManifestHasEntries(): Boolean {
    val file = minecheckShotsManifest.get().asFile
    return file.isFile && file.readLines().any { it.isNotBlank() }
}

fun configureScreenshotTask(
    task: MinecheckScreenshotBaselines,
    reportPass: Boolean,
    compareFirstCaptures: Boolean,
    updateBaselines: Boolean,
) {
    task.group = "verification"
    task.getLoader().set("neoforge")
    task.getMinecraftVersion().set(minecraftVersion)
    task.capturesDir.set(minecheckRunDir.dir("screenshots"))
    task.baselinesDir.set(layout.projectDirectory.dir("tests/baselines"))
    task.localBaselinesDir.set(layout.projectDirectory.dir("tests/local-baselines"))
    task.ciMode.set(
        providers
            .gradleProperty("minecheck.baselines")
            .map { it.trim().equals("ci", ignoreCase = true) }
            .orElse(false)
    )
    task.report.set(reportPass)
    task.reportFile.set(minecheckShotsReportFile)
    task.manifestFile.set(minecheckShotsManifest)
    if (compareFirstCaptures) {
        task.compareDir.set(minecheckFirstCapturesDir)
    }
    task.update.set(updateBaselines)
}

val minecheckShotsReport =
    tasks.register<MinecheckScreenshotBaselines>("minecheckShotsReport") {
        description =
            "Compares the suite's screenshots against this machine's baseline tree and records any mismatches without writing."
        dependsOn(minecheckTestTask)
        configureScreenshotTask(this, reportPass = true, compareFirstCaptures = false, updateBaselines = false)
    }

val minecheckStashCaptures = tasks.register<Sync>("minecheckStashCaptures") {
    from(minecheckRunDir.dir("screenshots"))
    into(layout.buildDirectory.dir("minecheck/shots-report/first-captures/neoforge"))
    dependsOn(minecheckShotsReport)
    onlyIf { minecheckManifestHasEntries() }
}

val minecheckTestConfirm =
    tasks.register<MinecheckLifecycleTest>("minecheckTestConfirm") {
        configureMinecheckSuite(this)
        dependsOn(minecheckStashCaptures)
        onlyIf { minecheckManifestHasEntries() }
    }

wireMinecheckSuite(minecheckTestConfirm.get())

val minecheckShotsConfirm =
    tasks.register<MinecheckScreenshotBaselines>("minecheckShotsConfirm") {
        description =
            "Compares the second capture against the first for the captures that differed, failing if they are not identical."
        dependsOn(minecheckTestConfirm)
        configureScreenshotTask(this, reportPass = false, compareFirstCaptures = true, updateBaselines = false)
        onlyIf { minecheckManifestHasEntries() }
    }

val minecheckShotsWrite =
    tasks.register<MinecheckScreenshotBaselines>("minecheckShotsWrite") {
        description =
            "Writes the confirmed captures into this machine's baseline tree."
        dependsOn(minecheckShotsConfirm)
        configureScreenshotTask(this, reportPass = false, compareFirstCaptures = false, updateBaselines = true)
        onlyIf { minecheckManifestHasEntries() }
    }

tasks.register("minecheckShots") {
    group = "verification"
    description =
        "Captures the suite's screenshots, compares them against this machine's baseline tree, and confirms changed captures with a second capture before writing them."
    dependsOn(minecheckShotsWrite)
}

tasks.register("generateLocalBaselines") {
    group = "verification"
    description =
        "Runs the baseline flow and writes this machine's confirmed captures to tests/local-baselines."
    dependsOn("minecheckShots")
}

tasks.named<Jar>("jar") {
    archiveBaseName.set("CompactTunnels-neoforge-$minecraftVersion")
    archiveVersion.set(modVersion)
}

tasks.register("productionJar") {
    group = "build"
    description = "Builds the loadable mod jar for the release."
    dependsOn(tasks.named("jar"))
}

tasks.register("shadowJar") {
    group = "build"
    description = "Builds the release jar expected by the shared release workflow."
    dependsOn(tasks.named("jar"))
}

tasks.register("testNeoforgeAll") {
    group = "verification"
    description = "Runs the NeoForge lifecycle suite expected by the shared lifecycle workflow."
    dependsOn(minecheckTestTask)
}

tasks.register<Sync>("testNeoforgeShots") {
    group = "verification"
    description = "Captures screenshots for the shared screenshots workflow."
    dependsOn(minecheckShotsReport)
    from(minecheckRunDir.dir("screenshots"))
    into(layout.projectDirectory.dir("src/neoforge/mod/run/client/screenshots"))
}

tasks.processResources {
        val expansions = mapOf(
            "mod_version" to modVersion,
            "minecraft_version" to minecraftVersion,
            "neo_version" to neoVersion,
        )

        inputs.properties(expansions)
        filesMatching("META-INF/neoforge.mods.toml") { expand(expansions) }
}
