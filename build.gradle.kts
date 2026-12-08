plugins {
    id("java")
    id("org.jetbrains.intellij.platform") version "2.2.1"
}

group = "com.example.gitaccounts"
version = "0.0.4"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        intellijIdeaCommunity("2022.3.3", false)
        bundledPlugin("Git4Idea")
    }
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "223"
        }
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

tasks {
    withType<JavaCompile> {
        options.encoding = "UTF-8"
    }
}

// The platform Gradle plugin requires build 223+. Compile the 221 distribution against its own SDK.
val idea221Home = providers.gradleProperty("idea221Home").map { path ->
    val home = file(path)
    val buildFile = listOf(home.resolve("build.txt"), home.resolve("Resources/build.txt")).firstOrNull { it.isFile }
    require(buildFile != null && buildFile.readText().trim().substringAfter('-').startsWith("221.")) {
        "idea221Home must point to an IDEA 2022.1.x installation (Contents on macOS)"
    }
    home
}

val compileIdea221 by tasks.registering(JavaCompile::class) {
    source(sourceSets.main.get().allJava)
    classpath = files(idea221Home.map { home ->
        fileTree(home) { include("lib/*.jar", "plugins/git4idea/lib/*.jar") }
    })
    options.release.set(11)
    destinationDirectory.set(layout.buildDirectory.dir("idea221/classes"))
}

val jarIdea221 by tasks.registering(Jar::class) {
    destinationDirectory.set(layout.buildDirectory.dir("idea221/lib"))
    from(compileIdea221.flatMap { it.destinationDirectory })
    from("src/main/resources") { exclude("META-INF/plugin.xml") }
    into("META-INF") {
        from(tasks.patchPluginXml.flatMap { it.outputFile }) {
            filter { line ->
                if (line.trimStart().startsWith("<idea-version ")) {
                    """  <idea-version since-build="221" until-build="221.*" />"""
                } else line
            }
        }
    }
}

tasks.register<Zip>("buildPlugin221") {
    group = "build"
    description = "Package the Java 11 plugin for IDEA 2022.1.x using -Pidea221Home=<SDK path>"
    archiveClassifier.set("idea221")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    into("${project.name}/lib") { from(jarIdea221.flatMap { it.archiveFile }) }
}
