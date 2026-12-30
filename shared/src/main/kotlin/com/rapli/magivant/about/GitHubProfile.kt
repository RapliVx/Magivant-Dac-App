package com.rapli.magivant.about

import com.google.gson.JsonParser
import java.net.HttpURLConnection
import java.net.URI

data class GitHubProfile(
    val login: String,
    val name: String,
    val bio: String,
    val avatarUrl: String,
    val profileUrl: String,
    val repositoryUrl: String,
    val releasesUrl: String,
    val issuesUrl: String
)

object MagivantAboutInfo {
    const val GITHUB_USERNAME = "RapliVx"
    const val GITHUB_PROFILE_URL = "https://github.com/RapliVx"
    const val GITHUB_REPO_URL = "https://github.com/RapliVx/Magivant-Dac-App"
    const val GITHUB_RELEASES_URL = "https://github.com/RapliVx/Magivant-Dac-App/releases"
    const val GITHUB_ISSUES_URL = "https://github.com/RapliVx/Magivant-Dac-App/issues"
    const val GITHUB_AVATAR_URL = "https://avatars.githubusercontent.com/u/154667713?v=4"
    const val GITHUB_API_USER_URL = "https://api.github.com/users/RapliVx"

    val defaultProfile = GitHubProfile(
        login = GITHUB_USERNAME,
        name = "Rapli",
        bio = "There's Nothing Here, I'm Just a Newbie Developer",
        avatarUrl = GITHUB_AVATAR_URL,
        profileUrl = GITHUB_PROFILE_URL,
        repositoryUrl = GITHUB_REPO_URL,
        releasesUrl = GITHUB_RELEASES_URL,
        issuesUrl = GITHUB_ISSUES_URL
    )

    @Volatile
    private var cachedProfile: GitHubProfile? = null

    fun parseUserJson(json: String, fallback: GitHubProfile = defaultProfile): GitHubProfile {
        return runCatching {
            val obj = JsonParser.parseString(json).asJsonObject
            fun stringField(key: String, default: String): String {
                val elem = obj.get(key) ?: return default
                if (elem.isJsonNull) return default
                return elem.asString.takeIf(String::isNotBlank) ?: default
            }
            GitHubProfile(
                login = stringField("login", fallback.login),
                name = stringField("name", fallback.name),
                bio = stringField("bio", fallback.bio),
                avatarUrl = stringField("avatar_url", fallback.avatarUrl),
                profileUrl = stringField("html_url", fallback.profileUrl),
                repositoryUrl = fallback.repositoryUrl,
                releasesUrl = fallback.releasesUrl,
                issuesUrl = fallback.issuesUrl
            )
        }.getOrDefault(fallback)
    }

    fun fetchLiveProfile(
        apiUrl: String = GITHUB_API_USER_URL,
        timeoutMs: Int = 5000
    ): GitHubProfile {
        cachedProfile?.let { return it }
        val fetched = runCatching {
            val connection = (URI(apiUrl).toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Magivant-DAC-App")
            }
            try {
                if (connection.responseCode !in 200..299) return@runCatching defaultProfile
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                parseUserJson(body, defaultProfile)
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(defaultProfile)
        if (fetched != defaultProfile) {
            cachedProfile = fetched
        }
        return fetched
    }
}
