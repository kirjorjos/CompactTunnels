pluginManagement {
    val dotEnv: Map<String, String> =
        settingsDir.resolve(".env").takeIf { it.isFile }?.let { file ->
            file
                .readLines()
                .map(String::trim)
                .filter { it.isNotEmpty() && !it.startsWith("#") && '=' in it }
                .associate { line ->
                    line.substringBefore('=').trim() to
                        line.substringAfter('=').trim().removeSurrounding("\"").removeSurrounding("'")
                }
        } ?: emptyMap()

    fun credential(property: String, vararg names: String): String? =
        providers.gradleProperty(property).orNull
            ?: names.firstNotNullOfOrNull { name ->
                dotEnv[name]?.takeIf { it.isNotEmpty() }
                    ?: System.getenv(name)?.takeIf { it.isNotEmpty() }
            }

    plugins {
        id("net.minecheck") version providers.gradleProperty("minecheck_version").get()
    }

    repositories {
        maven("https://maven.pkg.github.com/kirjorjos/Minecheck") {
            name = "MinecheckPackages"
            content {
                includeGroup("net.minecheck")
            }
            credentials {
                username = credential("gpr.user", "MAVEN_USERNAME", "GITHUB_USER")
                password = credential("gpr.key", "MAVEN_KEY", "GITHUB_TOKEN")
            }
        }

        mavenCentral()
        gradlePluginPortal()

        maven("https://maven.neoforged.net/releases") {
            name = "NeoForged"
        }
    }
}

rootProject.name = "compacttunnels"

include("1.21.1-neoforge")
