package com.rapli.magivant.about

import org.junit.Assert.assertEquals
import org.junit.Test

class GitHubProfileTest {
    @Test
    fun parseUserJsonReadsLiveFields() {
        val json = """
            {
              "login": "RapliVx",
              "name": "Rapli Dev",
              "bio": "Audio & Android builder",
              "avatar_url": "https://avatars.githubusercontent.com/u/154667713?v=4",
              "html_url": "https://github.com/RapliVx"
            }
        """.trimIndent()

        val parsed = MagivantAboutInfo.parseUserJson(json)
        assertEquals("RapliVx", parsed.login)
        assertEquals("Rapli Dev", parsed.name)
        assertEquals("Audio & Android builder", parsed.bio)
        assertEquals("https://avatars.githubusercontent.com/u/154667713?v=4", parsed.avatarUrl)
        assertEquals("https://github.com/RapliVx", parsed.profileUrl)
        assertEquals(MagivantAboutInfo.GITHUB_REPO_URL, parsed.repositoryUrl)
    }

    @Test
    fun parseUserJsonFallsBackForNullOrBlankFields() {
        val json = """
            {
              "login": "",
              "name": null,
              "bio": "   "
            }
        """.trimIndent()

        val parsed = MagivantAboutInfo.parseUserJson(json)
        assertEquals(MagivantAboutInfo.defaultProfile, parsed)
    }

    @Test
    fun parseUserJsonHandlesMalformedInputSafely() {
        val parsed = MagivantAboutInfo.parseUserJson("{not valid json")
        assertEquals(MagivantAboutInfo.defaultProfile, parsed)
    }
}
