plugins {
    java
    application
}

repositories {
    mavenCentral()
}

val jmhVersion = "1.37"

dependencies {
    implementation(project(":opa-evaluator"))
    implementation(project(":opa-jackson"))
    implementation("com.styra.opa:opa-java-wasm:1.0.3")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.0")
    implementation("org.openjdk.jmh:jmh-core:$jmhVersion")
    annotationProcessor("org.openjdk.jmh:jmh-generator-annprocess:$jmhVersion")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

application {
    mainClass = "org.openjdk.jmh.Main"
}

tasks.named<JavaExec>("run") {
    jvmArgs = listOf("-Djmh.ignoreLock=true")
}
