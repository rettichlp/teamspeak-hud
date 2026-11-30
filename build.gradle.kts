import org.gradle.api.JavaVersion.VERSION_25

plugins {
    id("net.fabricmc.fabric-loom")
    id("me.modmuss50.mod-publish-plugin") version "2.2.1"
    `maven-publish`
}

val minecraftVersion = sc.current.version

version = "${property("mod_version")}+$minecraftVersion"
group = property("maven_group") as String

base {
    archivesName = rootProject.name
}

repositories {
    mavenCentral()

    maven {
        name = "Terraformers"
        url = uri("https://maven.terraformersmc.com/")
    }
}

dependencies {
    // To change the versions see the gradle.properties files
    minecraft("com.mojang:minecraft:$minecraftVersion")

    implementation("net.fabricmc:fabric-loader:${property("loader_version")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")

    // https://mvnrepository.com/artifact/org.projectlombok/lombok
    compileOnly("org.projectlombok:lombok:1.18.48")
    annotationProcessor("org.projectlombok:lombok:1.18.48")

    // https://github.com/TerraformersMC/ModMenu
    compileOnly("com.terraformersmc:modmenu:${property("modmenu_version")}")
    localRuntime("com.terraformersmc:modmenu:${property("modmenu_version")}")

    // https://modrinth.com/mod/dev-auth-neo
    localRuntime("net.litetex.mcm:dev-auth-neo:${property("dev_auth_neo_version")}")
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version.toString(),
        "loader_version" to project.property("loader_version") as String,
        "minecraft_dependency" to project.property("minecraft_dependency") as String
    )
    inputs.properties(props)

    filesMatching("fabric.mod.json") {
        expand(props)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 25
}

java {
    withSourcesJar()

    sourceCompatibility = VERSION_25
    targetCompatibility = VERSION_25
}

tasks.jar {
    val projectName = rootProject.name
    inputs.property("projectName", projectName)

    from(rootProject.file("LICENSE")) {
        rename { "${it}_$projectName" }
    }
}

// Collects the jars of all versions in the build directory of the root project
val collectJars by tasks.registering(Copy::class) {
    group = "build"
    description = "Copies the mod jars into the build directory of the root project."

    from(tasks.jar, tasks.named("sourcesJar"))
    into(rootProject.layout.buildDirectory.dir("libs"))
}

tasks.build {
    dependsOn(collectJars)
}

// configure the Modrinth publication
publishMods {
    val modVersion = property("mod_version") as String
    val changelogFile = rootProject.layout.projectDirectory.file("changelogs/$modVersion.md")

    file = tasks.jar.flatMap { it.archiveFile }
    displayName = "TeamSpeak HUD ${project.version}"
    changelog = providers.fileContents(changelogFile).asText.orElse("")
    type = STABLE
    modLoaders.add("fabric")
    dryRun = providers.gradleProperty("publishDryRun").isPresent

    modrinth {
        accessToken = providers.environmentVariable("MODRINTH_TOKEN")
        projectId = "f6t0CWZO"
        minecraftVersions.addAll((property("minecraft_releases") as String).split(","))
        environment = CLIENT_ONLY
        additionalFile(tasks.named("sourcesJar")) {
            type = SOURCES_JAR
        }
        requires("fabric-api")
        optional("modmenu")
    }
}

// configure the maven publication
publishing {
    publications {
        register<MavenPublication>("mavenJava") {
            from(components["java"])
        }
    }
}

loom {
    runs {
        named("client") {
            // Shares the run directory between all versions
            runDir = "../../run"
            property("devauth.enabled", "1")
        }
    }
}
