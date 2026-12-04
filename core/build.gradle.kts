// Pure Java: the Coolify API client and the log formatting.
// It has no Minecraft dependency, so its tests run without a server.
dependencies {
    // Paper ships Gson at runtime, so it is not bundled into the plugin jar.
    "compileOnly"("com.google.code.gson:gson:2.14.0")
    "testImplementation"("com.google.code.gson:gson:2.14.0")
    "testImplementation"(platform("org.junit:junit-bom:6.1.3"))
    "testImplementation"("org.junit.jupiter:junit-jupiter")
    "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
}

tasks.named<Test>("test") {
    useJUnitPlatform()
}
