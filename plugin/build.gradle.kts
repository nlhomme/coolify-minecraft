dependencies {
    "compileOnly"("io.papermc.paper:paper-api:26.3.build.+")
    "implementation"(project(":core"))
}

tasks.named<ProcessResources>("processResources") {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("plugin.yml") { expand(props) }
}

// One jar: the plugin classes plus the core classes.
tasks.named<Jar>("jar") {
    archiveBaseName.set("CoolifyBridge")
    archiveVersion.set("")
    archiveClassifier.set("")
    dependsOn(":core:jar")
    from(project(":core").extensions.getByType<SourceSetContainer>()["main"].output)
}
