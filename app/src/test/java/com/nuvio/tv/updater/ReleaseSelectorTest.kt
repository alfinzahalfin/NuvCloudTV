package com.nuvio.tv.updater

import com.nuvio.tv.data.remote.dto.GitHubReleaseDto
import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseSelectorTest {
    @Test fun stableNeverOffersBetaInUpdatesOrHistory() {
        val releases = listOf(release("v2.2.0-beta.2", prerelease = true), release("v2.2.0-beta.1"),
            release("v2.1.1", prerelease = true), release("v2.1.0"), release("v2.0.2"))
        assertEquals("v2.1.0", ReleaseSelector.eligibleReleases(releases, UpdateChannel.STABLE).first().tagName)
        assertEquals("v2.2.0-beta.2", ReleaseSelector.eligibleReleases(releases, UpdateChannel.BETA).first().tagName)
        assertEquals(listOf("v2.1.0", "v2.0.2"),
            ReleaseSelector.olderReleases(releases, UpdateChannel.STABLE, "2.2.0-beta.2").map { it.tagName })
        assertEquals(listOf("v2.0.2"),
            ReleaseSelector.olderReleases(releases, UpdateChannel.STABLE, "2.1.0").map { it.tagName })
        assertEquals(false, ReleaseSelector.permitsTag(UpdateChannel.STABLE, "v2.2.0-beta.2"))
    }

    @Test
    fun `stable channel excludes GitHub and tag prereleases`() {
        val releases = listOf(
            release("1.1.0-beta.2", prerelease = true),
            release("1.1.0-beta.1"),
            release("1.0.1"),
            release("1.0.0")
        )

        val selected = ReleaseSelector.eligibleReleases(releases, UpdateChannel.STABLE)

        assertEquals(listOf("1.0.1", "1.0.0"), selected.map { it.tagName })
    }

    @Test
    fun `beta channel prefers final promotion over its betas`() {
        val releases = listOf(
            release("1.1.0-beta.10", prerelease = true),
            release("1.1.0"),
            release("1.1.0-beta.9", prerelease = true)
        )

        val selected = ReleaseSelector.eligibleReleases(releases, UpdateChannel.BETA)

        assertEquals(
            listOf("1.1.0", "1.1.0-beta.10", "1.1.0-beta.9"),
            selected.map { it.tagName }
        )
    }

    @Test
    fun `legacy release title marks beta without tag suffix`() {
        val releases = listOf(
            release(tag = "0.7.18", name = "Beta 0.7.18 Hotfix"),
            release(tag = "0.7.17")
        )

        val selected = ReleaseSelector.eligibleReleases(releases, UpdateChannel.STABLE)

        assertEquals(listOf("0.7.17"), selected.map { it.tagName })
    }

    @Test
    fun `drafts and invalid tags are excluded`() {
        val releases = listOf(
            release("1.2.0", draft = true),
            release("nightly"),
            release("1.1.0")
        )

        val selected = ReleaseSelector.eligibleReleases(releases, UpdateChannel.BETA)

        assertEquals(listOf("1.1.0"), selected.map { it.tagName })
    }

    private fun release(
        tag: String,
        name: String = tag,
        draft: Boolean = false,
        prerelease: Boolean = false
    ) = GitHubReleaseDto(
        tagName = tag,
        name = name,
        draft = draft,
        prerelease = prerelease
    )
}
