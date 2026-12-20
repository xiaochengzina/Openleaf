pluginManagement {
    // 国内构建可设 OPENLEAF_CN_MIRRORS=true 走镜像；默认仍用官方源，
    // 免得仓库里硬编码镜像影响其他人。
    val cnMirrors = System.getenv("OPENLEAF_CN_MIRRORS") == "true"
    repositories {
        if (cnMirrors) {
            maven("https://maven.aliyun.com/repository/gradle-plugin")
            maven("https://maven.aliyun.com/repository/google")
            maven("https://maven.aliyun.com/repository/public")
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    val cnMirrors = System.getenv("OPENLEAF_CN_MIRRORS") == "true"
    repositories {
        if (cnMirrors) {
            maven("https://maven.aliyun.com/repository/google")
            maven("https://maven.aliyun.com/repository/public")
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "openleaf"
include(":app")
