import java.io.File

fun runGit(vararg args: String): String? = try {
    val process = ProcessBuilder(*args)
        .directory(rootDir)
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().readText().trim()
    process.waitFor()
    if (process.exitValue() == 0 && output.isNotBlank()) output else null
} catch (_: Exception) {
    null
}

val gitVersionCode = runGit("git", "rev-list", "--count", "HEAD")?.toIntOrNull() ?: 92

val fullTag = runGit("git", "describe", "--tags", "--abbrev=0")
val gitVersionName = fullTag
    ?.removePrefix("v")
    ?.let { tag ->
        val tagCommitCount = runGit("git", "rev-list", "--count", fullTag)?.toIntOrNull()
        if (tagCommitCount != null && tagCommitCount == gitVersionCode) {
            tag
        } else {
            "$tag.$gitVersionCode"
        }
    } ?: "1.4.0"

extra["versionCode"] = gitVersionCode
extra["versionName"] = gitVersionName