@file:Suppress("UnstableApiUsage")

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
// 说明：这里不再引入 org.gradle.toolchains.foojay-resolver-convention。
// 本项目未使用 Java Toolchain（build.gradle.kts 中没有 jvmToolchain()），该插件实际不起作用；
// 它需要在 Gradle Plugin Portal 解析，CI 上该仓库偶发不可达会直接导致 settings 阶段失败。
// 守护进程 JDK 21 仍由 gradle/gradle-daemon-jvm.properties 的 Gradle 内置 Daemon JVM 机制指定。
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            mavenContent {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        maven("https://api.xposed.info")
        maven("https://jitpack.io")
        maven("https://repo1.maven.org/maven2")
    }
}

rootProject.name = "MiMarketPurify"
include(":app")
