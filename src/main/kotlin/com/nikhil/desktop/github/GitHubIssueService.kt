package com.nikhil.desktop.github

import com.nikhil.desktop.BuildInfo
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Generates prefilled GitHub issue URLs for bug reports and feature requests.
 *
 * Issues are opened in the user's default browser — Velunu never submits
 * issues silently or stores credentials. The user reviews and submits manually.
 */
class GitHubIssueService(
    private val owner: String = BuildInfo.githubOwner,
    private val repo: String = BuildInfo.githubRepo,
) {

    /** Base URL for creating a new issue. */
    private val newIssueUrl = "https://github.com/$owner/$repo/issues/new"

    /**
     * Generates a prefilled bug-report issue URL.
     *
     * @param title Short issue title
     * @param description Description of the bug
     * @param stepsToReproduce Steps to reproduce
     * @param expectedBehaviour Expected behaviour
     * @param actualBehaviour Actual behaviour
     * @param velunuVersion Current Velunu version
     * @param osInfo Operating system information
     */
    fun bugReportUrl(
        title: String,
        description: String,
        stepsToReproduce: String,
        expectedBehaviour: String,
        actualBehaviour: String,
        velunuVersion: String = BuildInfo.version,
        osInfo: String = System.getProperty("os.name") + " " + System.getProperty("os.version") + " (" + System.getProperty("os.arch") + ")",
    ): String {
        val body = buildString {
            appendLine("## Bug Report")
            appendLine()
            appendLine("**Velunu version:** $velunuVersion")
            appendLine("**Operating system:** $osInfo")
            appendLine()
            appendLine("## Description")
            appendLine(description)
            appendLine()
            appendLine("## Steps to Reproduce")
            appendLine(stepsToReproduce)
            appendLine()
            appendLine("## Expected Behaviour")
            appendLine(expectedBehaviour)
            appendLine()
            appendLine("## Actual Behaviour")
            appendLine(actualBehaviour)
            appendLine()
            appendLine("---")
            appendLine("*Submitted from Velunu Desktop*")
        }
        return "$newIssueUrl?title=${encode(title)}&body=${encode(body)}&labels=bug"
    }

    /**
     * Generates a prefilled feature-request issue URL.
     *
     * @param title Feature title
     * @param description Feature description
     * @param whyUseful Why the feature would be useful
     * @param expectedBehaviour Expected behaviour
     */
    fun featureRequestUrl(
        title: String,
        description: String,
        whyUseful: String,
        expectedBehaviour: String,
    ): String {
        val body = buildString {
            appendLine("## Feature Request")
            appendLine()
            appendLine("## Description")
            appendLine(description)
            appendLine()
            appendLine("## Why would this be useful?")
            appendLine(whyUseful)
            appendLine()
            appendLine("## Expected Behaviour")
            appendLine(expectedBehaviour)
            appendLine()
            appendLine("---")
            appendLine("*Submitted from Velunu Desktop*")
        }
        return "$newIssueUrl?title=${encode(title)}&body=${encode(body)}&labels=enhancement"
    }

    /** Open the GitHub issues page. */
    fun issuesUrl(): String = "https://github.com/$owner/$repo/issues"

    /** Open the GitHub discussions page. */
    fun discussionsUrl(): String = "https://github.com/$owner/$repo/discussions"

    private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.toString())
}
