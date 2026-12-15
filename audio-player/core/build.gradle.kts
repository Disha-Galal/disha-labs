plugins { kotlin("jvm") }

kotlin {
    jvmToolchain(21)
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}

tasks.compileJava { options.release.set(17) }

tasks.compileTestJava { options.release.set(17) }

dependencies { testImplementation("junit:junit:4.13.2") }

tasks.register("testDebugUnitTest") { dependsOn("test") }
