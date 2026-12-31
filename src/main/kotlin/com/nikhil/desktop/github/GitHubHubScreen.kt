package com.nikhil.desktop.github

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.BuildInfo
import com.nikhil.desktop.ui.components.CloseIcon
import com.nikhil.desktop.ui.components.DownloadIcon
import com.nikhil.desktop.ui.components.GitHubIcon
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.NoticeBanner
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.components.SkeletonBox
import com.nikhil.desktop.ui.components.SkeletonText
import com.nikhil.desktop.ui.components.focusedRing
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneRadius
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * GitHub Hub — the application's connection to its official repository.
 *
 * Shown as an overlay (opened from Settings → About & GitHub). All data comes
 * from the live GitHub REST API or from the on-disk cache when offline.
 * No fabricated statistics, no auto-download, no credentials required.
 */
@Composable
fun GitHubHubScreen(
    repoService: GitHubRepositoryService,
    releaseService: GitHubReleaseService,
    updateService: GitHubUpdateService,
    issueService: GitHubIssueService,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val repoState by repoService.state.collectAsState()
    val releaseState by releaseService.state.collectAsState()
    val updateState by updateService.state.collectAsState()

    var showReleaseNotes by remember { mutableStateOf<GitHubRelease?>(null) }
    var showUpdateResult by remember { mutableStateOf<Boolean>(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var issueMode by remember { mutableStateOf<IssueFormMode?>(null) }
    var downloadState by remember { mutableStateOf<DownloadState>(DownloadState.Idle) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    val downloader = remember { GitHubDownloader.open() }

    fun startDownload(asset: GitHubReleaseAsset, checksums: GitHubReleaseAsset?) {
        downloadJob?.cancel()
        downloadJob = scope.launch {
            downloadState = DownloadState.Downloading(0f, asset.size)
            try {
                downloadState = downloader.download(asset, checksums) { state -> downloadState = state }
            } catch (e: CancellationException) {
                downloadState = DownloadState.Cancelled
                throw e
            } catch (e: Exception) {
                downloadState = DownloadState.Failed(e.message ?: "Download failed.")
            }
        }
    }

    LaunchedEffect(Unit) {
        if (repoService.state.value is GitHubRepositoryService.RepoState.Idle) repoService.refresh()
        if (releaseService.state.value is GitHubReleaseService.ReleaseState.Idle) releaseService.refresh()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VelunePalette.Background),
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = VeluneSpacing.xxl, top = VeluneSpacing.xxl, end = VeluneSpacing.xxl, bottom = VeluneSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GitHubIcon(color = VelunePalette.Accent, iconSize = 24.dp)
            Spacer(modifier = Modifier.width(VeluneSpacing.md))
            Column {
                Text(
                    text = "GitHub Hub",
                    style = VeluneType.ScreenTitle,
                    color = VelunePalette.OnSurface,
                )
                Text(
                    text = "Velune Desktop · ${BuildInfo.githubOwner}/${BuildInfo.githubRepo}",
                    style = VeluneType.Caption,
                    color = VelunePalette.TextSecondary,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                icon = { CloseIcon(it, 20.dp) },
                label = "Close",
                onClick = onClose,
                size = 36.dp,
            )
        }

        SectionDivider()

        notice?.let { message ->
            Box(modifier = Modifier.padding(horizontal = VeluneSpacing.xxl)) {
                NoticeBanner(
                    text = message,
                    onDismiss = { notice = null },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Section 1: Project overview
        SectionHeading("Project")
        RepoInfoCard(
            state = repoState,
            onRefresh = { repoService.refresh() },
            onOpenRepository = { repoService.openRepository() },
            onNotice = { notice = it },
        )

        // Section 2: Repository details
        SectionHeading("Repository Details")
        RepoDetailsCard(
            repo = repoService.currentRepository,
            state = repoState,
            error = repoService.lastFetchError,
            onRetry = { repoService.refresh() },
        )

        // Section 3: Latest release
        SectionHeading("Latest Release")
        LatestReleaseCard(
            state = releaseState,
            release = releaseService.latestStableRelease,
            error = releaseService.lastFetchError,
            onRefresh = { releaseService.refresh() },
            onOpenRelease = { release -> releaseService.openRelease(release) },
            onViewNotes = { showReleaseNotes = it },
            onNotice = { notice = it },
            onStartDownload = { asset, checksums -> startDownload(asset, checksums) },
            downloadState = downloadState,
            onCancelDownload = { downloadJob?.cancel() },
        )

        // Section 4: Previous releases
        SectionHeading("Previous Releases")
        PreviousReleasesList(
            releases = releaseService.stableReleases,
            state = releaseState,
            onOpenRelease = { rel -> releaseService.openRelease(rel) },
            onNotice = { notice = it },
        )

        // Section 5: Update checker
        SectionHeading("Updates")
        UpdateCheckerCard(
            state = updateState,
            currentVersion = BuildInfo.version,
            onCheck = { scope.launch { updateService.checkForUpdates() } },
            onOpenRelease = { rel -> releaseService.openRelease(rel) },
            onNotice = { notice = it },
            showResult = showUpdateResult,
            setShowResult = { showUpdateResult = it },
            onStartDownload = { asset, checksums -> startDownload(asset, checksums) },
            downloadState = downloadState,
            onCancelDownload = { downloadJob?.cancel() },
        )

        // Section 6: Feedback & contribution
        SectionHeading("Feedback & Contribution")
        FeedbackCard(
            issueService = issueService,
            currentVersion = BuildInfo.version,
            onOpenForm = { issueMode = it },
            onNotice = { notice = it },
        )

        Spacer(modifier = Modifier.height(VeluneSpacing.xxl))
    }

        showReleaseNotes?.let { notes ->
            ReleaseNotesOverlay(
                release = notes,
                onClose = { showReleaseNotes = null },
                onOpenRelease = { rel -> releaseService.openRelease(rel) },
                onNotice = { notice = it },
            )
        }

        issueMode?.let { mode ->
            IssueFormOverlay(
                mode = mode,
                issueService = issueService,
                onClose = { issueMode = null },
                onError = { notice = it },
            )
        }
    }
}

/** Horizontal rule between sections. */
@Composable
private fun SectionDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(VelunePalette.BorderSoft)
            .padding(start = VeluneSpacing.xxl, top = VeluneSpacing.md, end = VeluneSpacing.xxl, bottom = VeluneSpacing.md),
    )
}

/** Section heading with eyebrow style. */
@Composable
private fun SectionHeading(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = VeluneSpacing.xxl, top = VeluneSpacing.xxl, end = VeluneSpacing.xxl, bottom = VeluneSpacing.sm),
    ) {
        Text(
            text = text.uppercase(),
            style = VeluneType.Badge,
            color = VelunePalette.Accent,
        )
    }
}

/** Card surface wrapper matching existing panel conventions. */
@Composable
private fun CardSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(VelunePalette.SurfaceMid, RoundedCornerShape(VeluneRadius.panel))
            .border(VeluneSizing.border, VelunePalette.BorderSoft, RoundedCornerShape(VeluneRadius.panel))
            .padding(VeluneSpacing.md),
    ) {
        content()
    }
}

/** Repository info card — name, description, open actions. */
@Composable
private fun RepoInfoCard(
    state: GitHubRepositoryService.RepoState,
    onRefresh: () -> Unit,
    onOpenRepository: () -> String?,
    onNotice: (String) -> Unit,
) {
    CardSurface {
        when (state) {
            is GitHubRepositoryService.RepoState.Idle ->
                RepoInfoContent(repo = null, loading = false, error = null, onRefresh = onRefresh, onOpenRepository = onOpenRepository, onNotice = onNotice)
            is GitHubRepositoryService.RepoState.Loading ->
                RepoInfoContent(repo = null, loading = true, error = null, onRefresh = onRefresh, onOpenRepository = onOpenRepository, onNotice = onNotice)
            is GitHubRepositoryService.RepoState.Loaded ->
                RepoInfoContent(repo = state.repository, loading = false, error = null, onRefresh = onRefresh, onOpenRepository = onOpenRepository, onNotice = onNotice)
            is GitHubRepositoryService.RepoState.Cached ->
                RepoInfoContent(
                    repo = state.repository,
                    loading = false,
                    error = null,
                    onRefresh = onRefresh,
                    onOpenRepository = onOpenRepository,
                    onNotice = onNotice,
                    offlineNote = "Showing cached data (last fetched ${formatAgo(state.fetchedAt)}).",
                )
            is GitHubRepositoryService.RepoState.Error ->
                RepoInfoContent(
                    repo = null,
                    loading = false,
                    error = state.reason,
                    onRefresh = onRefresh,
                    onOpenRepository = onOpenRepository,
                    onNotice = onNotice,
                )
        }
    }
}

@Composable
private fun RepoInfoContent(
    repo: GitHubRepository?,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onOpenRepository: () -> String?,
    onNotice: (String) -> Unit,
    offlineNote: String? = null,
) {
    Column {
        if (loading) {
            SkeletonLoadingBlock()
        } else if (error != null) {
            ErrorBlock(text = error, onRetry = onRefresh)
        } else if (repo != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = repo.fullName ?: "Velune-Desktop",
                        style = VeluneType.Heading,
                        color = VelunePalette.OnSurface,
                    )
                    repo.description?.let {
                        Text(
                            text = it,
                            style = VeluneType.Body,
                            color = VelunePalette.TextSecondary,
                            modifier = Modifier.padding(top = VeluneSpacing.xs),
                        )
                    }
                    offlineNote?.let {
                        Text(
                            text = it,
                            style = VeluneType.Micro,
                            color = VelunePalette.TextTertiary,
                            modifier = Modifier.padding(top = VeluneSpacing.xs),
                        )
                    }
                }
                Column(
                    modifier = Modifier.padding(start = VeluneSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(VeluneSpacing.xs),
                ) {
                    PillButton(
                        text = "Open on GitHub",
                        primary = true,
                        compact = true,
                        onClick = {
                            onOpenRepository()?.let(onNotice)
                        },
                    )
                }
            }
        } else {
            EmptyBlock(text = "No repository information available.")
        }
    }
}

/** Repository details card — metadata table. */
@Composable
private fun RepoDetailsCard(
    repo: GitHubRepository?,
    state: GitHubRepositoryService.RepoState,
    error: String?,
    onRetry: () -> Unit,
) {
    CardSurface {
        when {
            state is GitHubRepositoryService.RepoState.Loading -> SkeletonLoadingBlock()
            error != null -> ErrorBlock(text = error, onRetry = onRetry)
            repo == null -> EmptyBlock(text = "No repository details available.")
            else -> {
                Column {
                    DetailRow("Repository", repo.fullName ?: "Velune-Desktop")
                    DetailRow("Owner", repo.ownerLogin)
                    DetailRow("Visibility", repo.visibilityLabel)
                    DetailRow("Default branch", repo.defaultBranch ?: "main")
                    repo.stars?.let { DetailRow("Stars", it.toString()) }
                    repo.forks?.let { DetailRow("Forks", it.toString()) }
                    repo.updatedAt?.let { DetailRow("Last updated", formatDate(it)) }
                    repo.homepage?.takeIf { it.isNotBlank() }?.let { DetailRow("Homepage", it) }
                }
            }
        }
    }
}

/** Latest release card. */
@Composable
private fun LatestReleaseCard(
    state: GitHubReleaseService.ReleaseState,
    release: GitHubRelease?,
    error: String?,
    onRefresh: () -> Unit,
    onOpenRelease: (GitHubRelease) -> String?,
    onViewNotes: (GitHubRelease) -> Unit,
    onNotice: (String) -> Unit,
    onStartDownload: (GitHubReleaseAsset, GitHubReleaseAsset?) -> Unit,
    downloadState: DownloadState,
    onCancelDownload: () -> Unit,
) {
    CardSurface {
        when {
            state is GitHubReleaseService.ReleaseState.Loading -> SkeletonLoadingBlock()
            error != null -> ErrorBlock(text = error, onRetry = onRefresh)
            release == null -> EmptyBlock(text = "No releases found.")
            else -> {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = release.displayName,
                                style = VeluneType.Heading,
                                color = VelunePalette.OnSurface,
                            )
                            Text(
                                text = "v${release.tagName} · ${release.publishedAt?.let { formatDate(it) } ?: "unknown date"}",
                                style = VeluneType.Caption,
                                color = VelunePalette.TextSecondary,
                                modifier = Modifier.padding(top = VeluneSpacing.xs),
                            )
                            if (release.prerelease) {
                                Text(
                                    text = "Prerelease",
                                    style = VeluneType.SmallBold,
                                    color = VelunePalette.Warning,
                                    modifier = Modifier.padding(top = VeluneSpacing.xs),
                                )
                            }
                            if (release.draft) {
                                Text(
                                    text = "Draft",
                                    style = VeluneType.SmallBold,
                                    color = VelunePalette.TextTertiary,
                                    modifier = Modifier.padding(top = VeluneSpacing.xs),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.padding(start = VeluneSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(VeluneSpacing.xs),
                        ) {
                            PillButton(
                                text = "View Notes",
                                compact = true,
                                onClick = { onViewNotes(release) },
                            )
                            PillButton(
                                text = "Open on GitHub",
                                compact = true,
                                onClick = { onOpenRelease(release)?.let(onNotice) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(VeluneSpacing.md))
                    release.displayBody.takeIf { it.isNotEmpty() }?.let {
                        GitHubMarkdown(
                            markdown = it,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = VeluneSpacing.md),
                            onLinkClick = { url -> openUrlInBrowser(url)?.let(onNotice) },
                        )
                    }
                    val assets = release.assets.filter { it.browserDownloadUrl?.let(::isAllowedGitHubDownloadUrl) == true }
                    if (assets.isNotEmpty()) {
                        SectionHeading("Assets")
                        Column {
                            assets.forEach { asset ->
                                AssetRow(
                                    asset = asset,
                                    onDownload = { onStartDownload(asset, findChecksumAsset(release)) },
                                )
                            }
                        }
                        DownloadStatusBlock(
                            state = downloadState,
                            onCancel = onCancelDownload,
                            onNotice = onNotice,
                        )
                    }
                }
            }
        }
    }
}

/** Release notes overlay shown when "View Notes" is tapped. */
@Composable
private fun ReleaseNotesOverlay(
    release: GitHubRelease,
    onClose: () -> Unit,
    onOpenRelease: (GitHubRelease) -> Unit,
    onNotice: (String) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VelunePalette.Scrim),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
        ) {
            val boxWidth = maxWidth
            val boxHeight = maxHeight
            Box(
                modifier = Modifier
                    .width(boxWidth.coerceAtMost(800.dp))
                    .padding(32.dp)
                    .background(VelunePalette.SurfaceMid, RoundedCornerShape(VeluneRadius.panelLarge))
                    .border(VeluneSizing.border, VelunePalette.BorderSoft, RoundedCornerShape(VeluneRadius.panelLarge)),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .height(boxHeight.coerceAtLeast(300.dp).coerceAtMost(600.dp)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Release Notes — ${release.displayName}",
                            style = VeluneType.Heading,
                            color = VelunePalette.OnSurface,
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(
                            icon = { CloseIcon(it, 20.dp) },
                            label = "Close",
                            onClick = onClose,
                            size = 32.dp,
                        )
                    }
                    Spacer(modifier = Modifier.height(VeluneSpacing.md))
                    GitHubMarkdown(
                        markdown = release.displayBody,
                        modifier = Modifier.fillMaxWidth(),
                        onLinkClick = { url -> openUrlInBrowser(url)?.let(onNotice) },
                    )
                    Spacer(modifier = Modifier.height(VeluneSpacing.md))
                    PillButton(
                        text = "Open Release on GitHub",
                        primary = true,
                        compact = true,
                        onClick = {
                            onOpenRelease(release)
                            onClose()
                        },
                    )
                }
            }
        }
    }
}

/** Previous releases list. */
@Composable
private fun PreviousReleasesList(
    releases: List<GitHubRelease>,
    state: GitHubReleaseService.ReleaseState,
    onOpenRelease: (GitHubRelease) -> String?,
    onNotice: (String) -> Unit,
) {
    CardSurface {
        when {
            state is GitHubReleaseService.ReleaseState.Loading -> SkeletonLoadingBlock()
            releases.isEmpty() -> EmptyBlock(text = "No previous releases.")
            else -> {
                Column {
                    releases.forEachIndexed { index, release ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = { onOpenRelease(release)?.let(onNotice) })
                                .padding(vertical = VeluneSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = release.displayName,
                                    style = VeluneType.Body,
                                    color = VelunePalette.OnSurface,
                                )
                                Text(
                                    text = "v${release.tagName} · ${release.publishedAt?.let { formatDate(it) } ?: ""}",
                                    style = VeluneType.Caption,
                                    color = VelunePalette.TextSecondary,
                                )
                                if (release.prerelease) {
                                    Text(
                                        text = "Prerelease",
                                        style = VeluneType.Micro,
                                        color = VelunePalette.Warning,
                                    )
                                }
                            }
                            Text(
                                text = "→",
                                style = VeluneType.Body,
                                color = VelunePalette.TextTertiary,
                            )
                        }
                        if (index < releases.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.02f)
                                    .height(1.dp)
                                    .background(VelunePalette.BorderSoft)
                                    .padding(start = VeluneSpacing.md, end = VeluneSpacing.md),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Update checker card. */
@Composable
private fun UpdateCheckerCard(
    state: GitHubUpdateService.UpdateState,
    currentVersion: String,
    onCheck: () -> Unit,
    onOpenRelease: (GitHubRelease) -> String?,
    onNotice: (String) -> Unit,
    showResult: Boolean,
    setShowResult: (Boolean) -> Unit,
    onStartDownload: (GitHubReleaseAsset, GitHubReleaseAsset?) -> Unit,
    downloadState: DownloadState,
    onCancelDownload: () -> Unit,
) {
    CardSurface {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Installed version",
                        style = VeluneType.CaptionBold,
                        color = VelunePalette.OnSurface,
                    )
                    Text(
                        text = "v$currentVersion",
                        style = VeluneType.BodyBold,
                        color = VelunePalette.OnSurface,
                    )
                }
                PillButton(
                    text = "Check for Updates",
                    primary = true,
                    compact = true,
                    onClick = onCheck,
                )
            }
            Spacer(modifier = Modifier.height(VeluneSpacing.md))

            when (state) {
                is GitHubUpdateService.UpdateState.Idle -> {
                    // Nothing to show until checked
                    Text(
                        text = "Click \"Check for Updates\" to compare against the latest stable release on GitHub.",
                        style = VeluneType.Caption,
                        color = VelunePalette.TextTertiary,
                    )
                }
                is GitHubUpdateService.UpdateState.Checking -> {
                    CheckingBlock()
                }
                is GitHubUpdateService.UpdateState.UpToDate -> {
                    SuccessBlock(
                        text = "You're using the latest version (v${state.latestVersion}).",
                        onDismiss = { setShowResult(false) },
                    )
                }
                is GitHubUpdateService.UpdateState.UpdateAvailable -> {
                    UpdateAvailableBlock(
                        currentVersion = state.currentVersion,
                        latestVersion = state.latestVersion,
                        release = state.release,
                        onOpenRelease = onOpenRelease,
                        onNotice = onNotice,
                        onDismiss = { setShowResult(false) },
                        onStartDownload = onStartDownload,
                        downloadState = downloadState,
                        onCancelDownload = onCancelDownload,
                    )
                }
                is GitHubUpdateService.UpdateState.Unavailable -> {
                    ErrorBlock(
                        text = "Update check: ${state.reason}",
                        onRetry = onCheck,
                    )
                }
            }
        }
    }
}

/** Update available block with download action. */
@Composable
private fun UpdateAvailableBlock(
    currentVersion: String,
    latestVersion: String,
    release: GitHubRelease,
    onOpenRelease: (GitHubRelease) -> String?,
    onNotice: (String) -> Unit,
    onDismiss: () -> Unit,
    onStartDownload: (GitHubReleaseAsset, GitHubReleaseAsset?) -> Unit,
    downloadState: DownloadState,
    onCancelDownload: () -> Unit,
) {
    Column {
        Text(
            text = "Update available",
            style = VeluneType.Heading,
            color = VelunePalette.OnSurface,
        )
        Text(
            text = "v$currentVersion → v$latestVersion",
            style = VeluneType.Body,
            color = VelunePalette.TextSecondary,
            modifier = Modifier.padding(top = VeluneSpacing.xs, bottom = VeluneSpacing.md),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeluneSpacing.sm),
        ) {
            PillButton(
                text = "View Release",
                compact = true,
                onClick = { onOpenRelease(release)?.let(onNotice) },
            )
            val installer = selectWindowsInstaller(release)
            if (installer != null) {
                PillButton(
                    text = "Download Installer",
                    compact = true,
                    onClick = { onStartDownload(installer, findChecksumAsset(release)) },
                )
            } else {
                PillButton(
                    text = "Open Release Page",
                    compact = true,
                    onClick = { onOpenRelease(release)?.let(onNotice) },
                )
            }
        }
        Spacer(modifier = Modifier.height(VeluneSpacing.md))
        DownloadStatusBlock(
            state = downloadState,
            onCancel = onCancelDownload,
            onNotice = onNotice,
        )
        Text(
            text = "Downloads are saved to your Velune data folder and checked against the published SHA-256 checksum when available. Velunu never runs the installer automatically.",
            style = VeluneType.Caption,
            color = VelunePalette.TextTertiary,
        )
    }
}

/** Feedback & contribution card. */
@Composable
private fun FeedbackCard(
    issueService: GitHubIssueService,
    currentVersion: String,
    onOpenForm: (IssueFormMode) -> Unit,
    onNotice: (String) -> Unit,
) {
    CardSurface {
        Column {
            Text(
                text = "Report an issue or request a feature",
                style = VeluneType.Heading,
                color = VelunePalette.OnSurface,
            )
            Text(
                text = "Issues are opened in your default browser. You review and submit them yourself — nothing is sent automatically.",
                style = VeluneType.Caption,
                color = VelunePalette.TextSecondary,
                modifier = Modifier.padding(top = VeluneSpacing.xs, bottom = VeluneSpacing.md),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VeluneSpacing.sm),
            ) {
                PillButton(
                    text = "Report a Bug",
                    compact = true,
                    onClick = { onOpenForm(IssueFormMode.Bug) },
                )
                PillButton(
                    text = "Request a Feature",
                    compact = true,
                    onClick = { onOpenForm(IssueFormMode.Feature) },
                )
                PillButton(
                    text = "View Issues",
                    compact = true,
                    onClick = { openUrlInBrowser(issueService.issuesUrl())?.let(onNotice) },
                )
            }
        }
    }
}

/** Progress / result block for an in-app release asset download. */
@Composable
private fun DownloadStatusBlock(
    state: DownloadState,
    onCancel: () -> Unit,
    onNotice: (String) -> Unit,
) {
    when (state) {
        is DownloadState.Idle -> Unit
        is DownloadState.Downloading -> Column(
            modifier = Modifier.fillMaxWidth().padding(top = VeluneSpacing.sm),
        ) {
            val percent = if (state.progress >= 0f) "${(state.progress * 100).toInt()}%" else "working"
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Downloading ($percent)…",
                    style = VeluneType.Caption,
                    color = VelunePalette.TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                PillButton(text = "Cancel", compact = true, onClick = onCancel)
            }
            Spacer(modifier = Modifier.height(VeluneSpacing.xs))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(VelunePalette.SurfaceElev, RoundedCornerShape(3.dp)),
            ) {
                val fraction = if (state.progress >= 0f) state.progress else 0.15f
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                        .height(6.dp)
                        .background(VelunePalette.Accent, RoundedCornerShape(3.dp)),
                )
            }
        }
        is DownloadState.Completed -> Column(
            modifier = Modifier.fillMaxWidth().padding(top = VeluneSpacing.sm),
        ) {
            Text(
                text = "Saved to your Velune data folder",
                style = VeluneType.SmallBold,
                color = VelunePalette.Success,
            )
            Text(
                text = state.filePath,
                style = VeluneType.Caption,
                color = VelunePalette.TextSecondary,
            )
            val checksumText = when (state.checksum) {
                is ChecksumResult.Verified -> "SHA-256 checksum verified."
                is ChecksumResult.Failed -> "Checksum mismatch — do not run this file."
                is ChecksumResult.Unavailable -> "No published SHA-256 checksum was available for this asset."
            }
            Text(
                text = checksumText,
                style = VeluneType.Caption,
                color = if (state.checksum is ChecksumResult.Verified) VelunePalette.Success else VelunePalette.TextSecondary,
            )
            Text(
                text = "Velunu does not run the installer. Review the file before opening it.",
                style = VeluneType.Caption,
                color = VelunePalette.TextTertiary,
            )
        }
        is DownloadState.Failed -> Text(
            text = "Download failed: ${state.reason}",
            style = VeluneType.Small,
            color = VelunePalette.Negative,
            modifier = Modifier.fillMaxWidth().padding(top = VeluneSpacing.sm),
        )
        is DownloadState.Cancelled -> Text(
            text = "Download cancelled. The partial file was removed.",
            style = VeluneType.Small,
            color = VelunePalette.TextSecondary,
            modifier = Modifier.fillMaxWidth().padding(top = VeluneSpacing.sm),
        )
    }
}

/** Asset download row. */
@Composable
private fun AssetRow(
    asset: GitHubReleaseAsset,
    onDownload: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onDownload)
            .padding(vertical = VeluneSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = asset.name,
                style = VeluneType.Body,
                color = VelunePalette.OnSurface,
            )
            asset.size?.let { size ->
                Text(
                    text = formatFileSize(size),
                    style = VeluneType.Caption,
                    color = VelunePalette.TextSecondary,
                )
            }
        }
        IconButton(
            icon = { DownloadIcon(it, 16.dp) },
            label = "Download ${asset.name}",
            onClick = onDownload,
            size = 32.dp,
        )
    }
}

/** Skeleton loading block. */
@Composable
private fun SkeletonLoadingBlock() {
    Column(modifier = Modifier.fillMaxWidth()) {
        SkeletonText(width = 200.dp, height = 16.dp)
        Spacer(modifier = Modifier.height(VeluneSpacing.sm))
        SkeletonText(width = 320.dp, height = 12.dp)
        Spacer(modifier = Modifier.height(VeluneSpacing.sm))
        SkeletonText(width = 180.dp, height = 11.dp)
    }
}

/** Error block with retry. */
@Composable
private fun ErrorBlock(text: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VeluneSpacing.sm),
    ) {
        Text(
            text = text,
            style = VeluneType.Small,
            color = VelunePalette.Negative,
        )
        PillButton(
            text = "Try Again",
            compact = true,
            onClick = onRetry,
        )
    }
}

/** Empty state block. */
@Composable
private fun EmptyBlock(text: String) {
    Text(
        text = text,
        style = VeluneType.Body,
        color = VelunePalette.TextTertiary,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Success block with dismiss. */
@Composable
private fun SuccessBlock(text: String, onDismiss: () -> Unit) {
    NoticeBanner(
        text = text,
        onDismiss = onDismiss,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Checking block. */
@Composable
private fun CheckingBlock() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBox(modifier = Modifier.size(16.dp), shape = RoundedCornerShape(8.dp))
        Spacer(modifier = Modifier.width(VeluneSpacing.sm))
        Text(
            text = "Checking for updates…",
            style = VeluneType.Small,
            color = VelunePalette.TextSecondary,
        )
    }
}

/** Detail row: label + value. */
@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = VeluneSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = VeluneType.CaptionBold,
            color = VelunePalette.TextSecondary,
            modifier = Modifier.widthIn(min = 120.dp).padding(end = VeluneSpacing.md),
        )
        Text(
            text = value,
            style = VeluneType.Body,
            color = VelunePalette.OnSurface,
        )
    }
}

/** Format file size in human-readable form. */
fun formatFileSize(bytes: Long): String {
    val units = listOf("B", "KB", "MB", "GB")
    var size = bytes.toDouble()
    var unitIndex = 0
    while (size >= 1024.0 && unitIndex < units.size - 1) {
        size /= 1024.0
        unitIndex++
    }
    return "%.1f ${units[unitIndex]}".format(size)
}

/** Format an ISO-8601 date string for display. */
fun formatDate(isoDate: String): String {
    return try {
        val parsed = java.time.Instant.parse(isoDate)
        val local = parsed.atZone(java.time.ZoneId.systemDefault())
        java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy").format(local)
    } catch (_: Exception) {
        isoDate
    }
}

/** Format "time ago" for cache freshness. */
fun formatAgo(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diffMs = now - timestamp
    val diffMinutes = diffMs / (1000L * 60)
    val diffHours = diffMs / (1000L * 60 * 60)
    val diffDays = diffMs / (1000L * 60 * 60 * 24)
    return when {
        diffMinutes < 1L -> "just now"
        diffMinutes < 60L -> "${diffMinutes} minute${if (diffMinutes != 1L) "s" else ""} ago"
        diffHours < 24L -> "${diffHours} hour${if (diffHours != 1L) "s" else ""} ago"
        else -> "${diffDays} day${if (diffDays != 1L) "s" else ""} ago"
    }
}
