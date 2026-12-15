plugins {
    id("org.jetbrains.kotlin.jvm")
    application
}
repositories { mavenCentral() }
kotlin { jvmToolchain(17) }
dependencies {
    implementation("com.google.code.gson:gson:2.11.0")
    testImplementation("junit:junit:4.13.2")
}
application { mainClass.set("com.morepp461.mlbbmanager.editor.DatabaseEditorDesktopKt") }
