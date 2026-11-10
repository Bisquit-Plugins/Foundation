import groovy.json.JsonOutput
import groovy.json.JsonSlurper

plugins {
    kotlin("jvm") version "2.4.0"
    id("net.neoforged.moddev") version "2.0.148"
}

val modId: String by project.extra { property("mod_id") as String }
val modVersion = property("mod_version") as String

group = "host.bisquit"
version = modVersion
base.archivesName = modId

kotlin.jvmToolchain(21)

repositories {
    mavenCentral()
    maven("https://thedarkcolour.github.io/KotlinForForge/") {
        content { includeGroup("thedarkcolour") }
    }
}

sourceSets.main {
    resources.srcDir("src/generated/resources")
}

neoForge {
    version = property("neo_version") as String

    runs {
        create("client") { client() }
        create("server") {
            server()
            programArgument("--nogui")
        }
        create("gameTestServer") { type = "gameTestServer" }
        create("data") {
            data()
            programArguments.addAll(
                "--mod", modId, "--all",
                "--output", file("src/generated/resources").absolutePath,
                "--existing", file("src/main/resources").absolutePath,
            )
        }
        configureEach {
            systemProperty("neoforge.enabledGameTestNamespaces", modId)
        }
    }

    mods {
        create(modId) { sourceSet(sourceSets.main.get()) }
    }
}

dependencies {
    implementation("thedarkcolour:kotlinforforge-neoforge:${property("kff_version")}")
}

// Language files are authored as fragments in src/main/lang/<module>/<locale>.json so that
// modules never edit a shared file. This merges them into assets/<modid>/lang/<locale>.json
// and fails on a key defined twice with different text.
val mergeLang by tasks.registering {
    val fragments = layout.projectDirectory.dir("src/main/lang")
    val output = layout.buildDirectory.dir("generated/lang")
    inputs.dir(fragments)
    outputs.dir(output)
    doLast {
        val merged = sortedMapOf<String, MutableMap<String, String>>()
        val conflicts = mutableListOf<String>()
        fragments.asFile.walkTopDown().filter { it.isFile && it.extension == "json" }.sortedBy { it.path }.forEach { file ->
            val locale = merged.getOrPut(file.nameWithoutExtension) { sortedMapOf() }
            @Suppress("UNCHECKED_CAST")
            (JsonSlurper().parse(file) as Map<String, String>).forEach { (key, value) ->
                val previous = locale.put(key, value)
                if (previous != null && previous != value) conflicts += "${file.nameWithoutExtension}: $key (${file.parentFile.name})"
            }
        }
        check(conflicts.isEmpty()) { "Conflicting lang keys:\n" + conflicts.joinToString("\n") }
        val dir = output.get().dir("assets/$modId/lang").asFile.apply { deleteRecursively(); mkdirs() }
        merged.forEach { (locale, entries) -> dir.resolve("$locale.json").writeText(JsonOutput.prettyPrint(JsonOutput.toJson(entries))) }
    }
}
sourceSets.main { resources.srcDir(mergeLang) }

tasks.processResources {
    val props = mapOf("mod_id" to modId, "mod_version" to modVersion)
    inputs.properties(props)
    filesMatching("META-INF/neoforge.mods.toml") { expand(props) }
    duplicatesStrategy = DuplicatesStrategy.FAIL
}
