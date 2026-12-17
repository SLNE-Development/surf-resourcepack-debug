plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
}

group = "dev.slne.surf"
version = "1.1.0"

val minecraftVersion = providers.gradleProperty("mc").getOrElse("26.3")

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:0.19.5")

    testImplementation("org.junit.jupiter:junit-jupiter:6.0.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:6.0.3")
}

tasks.processResources {
    val properties = mapOf("version" to project.version.toString())
    inputs.properties(properties)
    filesMatching("fabric.mod.json") { expand(properties) }
}

tasks.jar {
    from("LICENSE")
}

tasks.test {
    useJUnitPlatform()
}
