plugins {
    id("com.android.application") version "9.1.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("com.diffplug.spotless") version "8.12.0"
}

spotless {
    // Only check files that changed since main, so the task stays fast.
    ratchetFrom("origin/main")

    kotlin {
        target("phone/src/**/*.kt")
        ktlint("1.8.0").editorConfigOverride(
            mapOf("ktlint_function_naming_ignore_when_annotated_with" to "Composable"),
        )
    }

    kotlinGradle {
        target("*.gradle.kts", "phone/*.gradle.kts")
        ktlint("1.8.0")
    }

    java {
        target("phone/src/**/*.java")
        googleJavaFormat()
    }

    format("misc") {
        target("*.md", "docs/**/*.md", ".gitignore", ".editorconfig")
        trimTrailingWhitespace()
        endWithNewline()
    }
}
