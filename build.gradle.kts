import groovy.json.JsonOutput
import groovy.json.JsonSlurper

plugins {
    kotlin("jvm") version "2.4.21"
    id("net.neoforged.moddev") version "2.0.150"
}

val modId: String by project.extra { property("mod_id") as String }
val modVersion = property("mod_version") as String

group = "host.bisquit"
version = modVersion
base.archivesName = modId

kotlin.jvmToolchain(25)

repositories {
    mavenCentral()
    maven("https://thedarkcolour.github.io/KotlinForForge/") {
        content { includeGroup("thedarkcolour") }
    }
    maven("https://maven.blamejared.com") {
        content {
            includeGroup("mezz.jei")
            includeGroupByRegex("net\\.mezzdev.*")
        }
    }
}

sourceSets.main {
    resources.srcDir("src/generated/resources")
}

neoForge {
    version = property("neo_version") as String

    runs {
        create("client") {
            client()
            // -PquickPlay=<save> joins that singleplayer world on launch; tools/client_tour.sh uses it.
            findProperty("quickPlay")?.let { programArguments.addAll("--quickPlaySingleplayer", it.toString(), "--width", "1600", "--height", "1000") }
            // -PquickPlayMultiplayer=<host:port> joins that server on launch as the player Tour (tools/client_tour.sh --server).
            findProperty("quickPlayMultiplayer")?.let {
                programArguments.addAll("--quickPlayMultiplayer", it.toString(), "--username", "Tour", "--width", "1600", "--height", "1000")
            }
            // -Ptour=<script> -PtourOut=<dir> plays a tour script in the client (see devtour/client/TourDriver.kt).
            findProperty("tour")?.let { systemProperty("foundation.tour", it.toString()) }
            findProperty("tourOut")?.let { systemProperty("foundation.tour.out", it.toString()) }
        }
        create("server") {
            server()
            programArgument("--nogui")
        }
        create("gameTestServer") {
            type = "gameTestServer"
            // -PgameTests=<Class,Class> runs only those game test classes (see core/test/GameTestSelection.kt).
            findProperty("gameTests")?.let { systemProperty("foundation.gameTests", it.toString()) }
        }
        create("data") {
            clientData()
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
    // JEI is optional: the plugin compiles against its API, and it is present in development runs only.
    compileOnly("mezz.jei:jei-${property("minecraft_version")}-neoforge-api:${property("jei_version")}")
    runtimeOnly("mezz.jei:jei-${property("minecraft_version")}-neoforge:${property("jei_version")}")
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

// The block atlas stitches textures/block and the item atlas textures/item. Models that use a texture from
// elsewhere (chests and OBJ models use textures/model) need it listed in the block atlas, so collect those.
val blockAtlas by tasks.registering {
    val assets = layout.projectDirectory.dir("src/main/resources/assets/$modId")
    val output = layout.buildDirectory.dir("generated/atlas")
    inputs.dir(assets.dir("models"))
    inputs.dir(assets.dir("textures"))
    outputs.dir(output)
    doLast {
        val textures = sortedSetOf<String>()
        fun consider(reference: String) {
            val path = reference.removePrefix("$modId:")
            if (path != reference && !path.startsWith("block/") && !path.startsWith("item/") &&
                assets.file("textures/$path.png").asFile.isFile
            ) textures += path
        }
        val mtlTexture = Regex("""map_K[da]\s+(\S+)""")
        assets.dir("models").asFile.walkTopDown().filter { it.isFile }.forEach { file ->
            when (file.extension) {
                "mtl" -> mtlTexture.findAll(file.readText()).forEach { consider(it.groupValues[1]) }
                // A texture is a sprite id, or {"sprite": id, "force_translucent": true}.
                "json" -> ((JsonSlurper().parse(file) as? Map<*, *>)?.get("textures") as? Map<*, *>)?.values?.forEach {
                    consider(((it as? Map<*, *>)?.get("sprite") ?: it).toString())
                }
            }
        }
        val sources = textures.map { mapOf("type" to "single", "resource" to "$modId:$it") }
        output.get().file("assets/minecraft/atlases/blocks.json").asFile.apply { parentFile.mkdirs() }
            .writeText(JsonOutput.prettyPrint(JsonOutput.toJson(mapOf("sources" to sources))))
    }
}
sourceSets.main { resources.srcDir(blockAtlas) }

// Generated data is not committed, and generating it needs the mod's own resources, so it cannot run before
// processResources. The jar generates first and takes those files itself, in place of any copy that
// processResources made earlier.
// Generated files of removed content would otherwise survive in src/generated and reach the jar, so a jar build
// starts from an empty folder, before resources are processed and data is generated again.
val cleanGenerated by tasks.registering(Delete::class) { delete("src/generated") }
tasks.processResources { mustRunAfter(cleanGenerated) }
tasks.named("runData") { mustRunAfter(cleanGenerated) }

tasks.jar {
    dependsOn(cleanGenerated, "runData")
    includeEmptyDirs = false
    val generated = layout.projectDirectory.dir("src/generated/resources").asFile
    val processed = layout.buildDirectory.dir("resources/main").get().asFile
    eachFile { if (' ' in name || file.startsWith(processed) && generated.resolve(path).isFile) exclude() }
    from(generated) { exclude(".cache/**") }
    // Game tests run from the development classpath only (tools/check.sh), so the jar leaves them and their structure out
    exclude("host/bisquit/foundation/**/test/**", "data/foundation/structure/empty.nbt")
}

tasks.processResources {
    val props = mapOf("mod_id" to modId, "mod_version" to modVersion, "neo_version_range" to project.property("neo_version_range") as String)
    inputs.properties(props)
    filesMatching("META-INF/neoforge.mods.toml") { expand(props) }
    // iCloud leaves conflict copies such as "stone 2.json", which the game rejects
    exclude("**/* *")
    duplicatesStrategy = DuplicatesStrategy.FAIL
}
