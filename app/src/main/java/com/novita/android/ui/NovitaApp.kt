package com.novita.android.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.novita.android.core.model.QaMessageItem
import com.novita.android.core.model.RecordingDetailItem
import com.novita.android.core.model.RecordingItem
import com.novita.android.core.model.RecordingStatus
import com.novita.android.core.model.SummaryItem
import com.novita.android.core.model.TranscriptItem
import com.novita.android.feature.recording.RecorderSession
import com.novita.android.feature.settings.AiSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class NovitaDestination(
    val route: String,
    val label: String,
) {
    HOME("home", "홈"),
    LIBRARY("library", "보관함"),
    SETTINGS("settings", "설정"),
}

private enum class LibraryFilter(
    val label: String,
) {
    ALL("전체보드"),
    FAVORITE("중요보드"),
    PROCESSING("진행중"),
    READY("완료"),
    TRASH("휴지통"),
}

private enum class DetailTab(
    val label: String,
) {
    SUMMARY("요약"),
    TRANSCRIPT("스크립트"),
    QA("질문/답변"),
    MEMO("메모"),
}

private enum class MemoTab(
    val label: String,
) {
    WRITE("Write"),
    VIEW("View"),
}

private data class DashboardStats(
    val total: Int,
    val ready: Int,
    val processing: Int,
    val favorites: Int,
)

private const val DETAIL_ROUTE = "recording-detail"

private val NotivaColors = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    secondary = Color(0xFF1D4ED8),
    onSecondary = Color.White,
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    background = Color(0xFFF3F6FB),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE7EEF7),
    onSurfaceVariant = Color(0xFF475569),
    error = Color(0xFFBE123C),
    onError = Color.White,
)

private val AppShape = RoundedCornerShape(24.dp)
private val SoftShape = RoundedCornerShape(18.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovitaApp(
    settings: AiSettings,
    recordings: List<RecordingItem>,
    trashRecordings: List<RecordingItem>,
    selectedDetail: RecordingDetailItem?,
    activeSession: RecorderSession?,
    activityMessage: String?,
    onSaveSettings: (AiSettings) -> Unit,
    onResetApiKey: () -> Unit,
    onStartRecording: (String?, String?, String) -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onImportAudio: (String?, String?, String, Uri) -> Unit,
    onOpenRecording: (String) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onAskQuestion: (String, List<String>, String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onMoveToTrash: (String) -> Unit,
    onRestoreFromTrash: (String) -> Unit,
    onUpdateTitle: (String, String) -> Unit,
    onUpdateFolder: (String, String?) -> Unit,
    onRetryAnalysis: (String) -> Unit,
    onRegenerateSummary: (String) -> Unit,
    onDeleteAudio: (String) -> Unit,
    onDismissMessage: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NovitaDestination.HOME.route
    val isDetailRoute = currentRoute.startsWith(DETAIL_ROUTE)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(activityMessage) {
        val message = activityMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onDismissMessage()
    }

    MaterialTheme(colorScheme = NotivaColors) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                NotivaTopBar(
                    currentRoute = currentRoute,
                    detail = selectedDetail,
                    onBack = { navController.popBackStack() },
                )
            },
            bottomBar = {
                if (!isDetailRoute) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        NovitaDestination.entries.forEach { destination ->
                            NavigationBarItem(
                                selected = currentRoute == destination.route,
                                onClick = {
                                    navController.navigate(destination.route) {
                                        launchSingleTop = true
                                        restoreState = true
                                        popUpTo(navController.graph.startDestinationId) {
                                            saveState = true
                                        }
                                    }
                                },
                                icon = { Box(modifier = Modifier.width(1.dp)) },
                                label = { Text(destination.label) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = NovitaDestination.HOME.route,
                modifier = Modifier.fillMaxSize(),
            ) {
                composable(NovitaDestination.HOME.route) {
                    HomeScreen(
                        innerPadding = innerPadding,
                        recordings = recordings,
                        activeSession = activeSession,
                        onStartRecording = onStartRecording,
                        onPauseRecording = onPauseRecording,
                        onResumeRecording = onResumeRecording,
                        onStopRecording = onStopRecording,
                        onImportAudio = onImportAudio,
                        onOpenRecording = { recordingId ->
                            onOpenRecording(recordingId)
                            navController.navigate("$DETAIL_ROUTE/$recordingId")
                        },
                    )
                }
                composable(NovitaDestination.LIBRARY.route) {
                    LibraryScreen(
                        innerPadding = innerPadding,
                        recordings = recordings,
                        trashRecordings = trashRecordings,
                        onGoCreate = {
                            navController.navigate(NovitaDestination.HOME.route) {
                                launchSingleTop = true
                            }
                        },
                        onToggleFavorite = onToggleFavorite,
                        onMoveToTrash = onMoveToTrash,
                        onRestoreFromTrash = onRestoreFromTrash,
                        onUpdateTitle = onUpdateTitle,
                        onUpdateFolder = onUpdateFolder,
                        onOpenRecording = { recordingId ->
                            onOpenRecording(recordingId)
                            navController.navigate("$DETAIL_ROUTE/$recordingId")
                        },
                    )
                }
                composable("$DETAIL_ROUTE/{recordingId}") { entry ->
                    val recordingId = entry.arguments?.getString("recordingId").orEmpty()
                    LaunchedEffect(recordingId) {
                        if (recordingId.isNotBlank()) {
                            onOpenRecording(recordingId)
                        }
                    }
                    RecordingDetailScreen(
                        innerPadding = innerPadding,
                        detail = selectedDetail?.takeIf { it.recording.id == recordingId },
                        onSaveNote = onSaveNote,
                        onAskQuestion = onAskQuestion,
                        onRetryAnalysis = onRetryAnalysis,
                        onRegenerateSummary = onRegenerateSummary,
                        onDeleteAudio = onDeleteAudio,
                        onUpdateTitle = onUpdateTitle,
                        onUpdateFolder = onUpdateFolder,
                    )
                }
                composable(NovitaDestination.SETTINGS.route) {
                    SettingsScreen(
                        innerPadding = innerPadding,
                        settings = settings,
                        onSaveSettings = onSaveSettings,
                        onResetApiKey = onResetApiKey,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotivaTopBar(
    currentRoute: String,
    detail: RecordingDetailItem?,
    onBack: () -> Unit,
) {
    val isDetailRoute = currentRoute.startsWith(DETAIL_ROUTE)
    val title = when {
        isDetailRoute -> detail?.recording?.title ?: "녹음 상세"
        currentRoute == NovitaDestination.LIBRARY.route -> "전체 보드"
        currentRoute == NovitaDestination.SETTINGS.route -> "앱 설정"
        else -> "Notiva"
    }
    val subtitle = when {
        isDetailRoute -> "요약, 스크립트, QA, 메모"
        currentRoute == NovitaDestination.LIBRARY.route -> "녹음 보드 관리, 분류, 정렬"
        currentRoute == NovitaDestination.SETTINGS.route -> "API 키와 내부 고정값"
        else -> "새 녹음과 최근 보드"
    }

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
        ),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        navigationIcon = {
            if (isDetailRoute) {
                TextButton(onClick = onBack) {
                    Text("뒤로")
                }
            }
        },
    )
}

@Composable
private fun HomeScreen(
    innerPadding: PaddingValues,
    recordings: List<RecordingItem>,
    activeSession: RecorderSession?,
    onStartRecording: (String?, String?, String) -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onImportAudio: (String?, String?, String, Uri) -> Unit,
    onOpenRecording: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var titleHint by rememberSaveable { mutableStateOf("") }
    var folderName by rememberSaveable { mutableStateOf("") }
    var memoDraft by rememberSaveable { mutableStateOf("") }
    var memoTabName by rememberSaveable { mutableStateOf(MemoTab.WRITE.name) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onStartRecording(titleHint, folderName, memoDraft)
        }
    }
    val audioImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            onImportAudio(titleHint, folderName, memoDraft, uri)
        }
    }
    val memoTab = remember(memoTabName) { MemoTab.valueOf(memoTabName) }
    val recentRecordings = remember(recordings) {
        recordings.sortedByDescending { it.updatedAtEpochMs }.take(6)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            NewRecordingWorkspaceCard(
                titleHint = titleHint,
                onTitleChange = { titleHint = it },
                folderName = folderName,
                onFolderChange = { folderName = it },
                activeSession = activeSession,
                onImportAudio = { audioImportLauncher.launch("audio/*") },
                onStartRecording = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        onStartRecording(titleHint, folderName, memoDraft)
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onPauseRecording = onPauseRecording,
                onResumeRecording = onResumeRecording,
                onStopRecording = onStopRecording,
            )
        }
        item {
            MemoDraftCard(
                memoTab = memoTab,
                noteDraft = memoDraft,
                onSelectTab = { memoTabName = it.name },
                onNoteChange = { memoDraft = it },
            )
        }
        item {
            SectionTitle(
                title = "최근 녹음",
                subtitle = "웹 대시보드 보드 목록을 모바일 카드 밀도로 정리했습니다.",
            )
        }
        if (recentRecordings.isEmpty()) {
            item {
                EmptyBoardCard(
                    title = "첫 녹음을 시작해보세요",
                    body = "홈에서 녹음을 시작하면 요약과 QA 기록이 보관함으로 이어집니다.",
                )
            }
        } else {
            items(recentRecordings, key = { it.id }) { recording ->
                RecordingBoardCard(
                    recording = recording,
                    onClick = { onOpenRecording(recording.id) },
                )
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    innerPadding: PaddingValues,
    recordings: List<RecordingItem>,
    trashRecordings: List<RecordingItem>,
    onGoCreate: () -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onMoveToTrash: (String) -> Unit,
    onRestoreFromTrash: (String) -> Unit,
    onUpdateTitle: (String, String) -> Unit,
    onUpdateFolder: (String, String?) -> Unit,
    onOpenRecording: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf(LibraryFilter.ALL.name) }
    val selectedFilter = remember(filterName) { LibraryFilter.valueOf(filterName) }
    val stats = remember(recordings) { recordings.toDashboardStats() }
    val sourceRecordings = remember(recordings, trashRecordings, selectedFilter) {
        if (selectedFilter == LibraryFilter.TRASH) trashRecordings else recordings
    }
    val filteredRecordings = remember(sourceRecordings, query, selectedFilter) {
        sourceRecordings
            .filter { recording ->
                when (selectedFilter) {
                    LibraryFilter.ALL -> true
                    LibraryFilter.FAVORITE -> recording.isFavorite
                    LibraryFilter.PROCESSING -> recording.status in setOf(
                        RecordingStatus.UPLOADED,
                        RecordingStatus.TRANSCRIBING,
                        RecordingStatus.TRANSCRIBED,
                        RecordingStatus.SUMMARIZING,
                    )
                    LibraryFilter.READY -> recording.status == RecordingStatus.READY
                    LibraryFilter.TRASH -> true
                }
            }
            .filter { recording ->
                val keyword = query.trim()
                if (keyword.isBlank()) return@filter true
                listOf(
                    recording.title,
                    recording.folderName.orEmpty(),
                    recording.noteMd,
                    recording.errorMessage.orEmpty(),
                ).any { it.contains(keyword, ignoreCase = true) }
            }
            .sortedByDescending { it.updatedAtEpochMs }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DashboardHeaderCard(
                title = "전체 보드",
                subtitle = "녹음 보드 관리, 분류, 정렬, 상태를 확인합니다.",
                primaryAction = "새 녹음",
                secondaryAction = "${filteredRecordings.size}개 보드",
                onPrimaryAction = onGoCreate,
            )
        }
        item {
            FilterPanelCard(
                query = query,
                onQueryChange = { query = it },
                selectedFilter = selectedFilter,
                onSelectFilter = { filterName = it.name },
            )
        }
        item {
            CompactStatsStrip(stats = stats)
        }
        item {
            SectionTitle(
                title = selectedFilter.label,
                subtitle = "${filteredRecordings.size}개의 항목이 현재 조건에 맞습니다.",
            )
        }
        if (filteredRecordings.isEmpty()) {
            item {
                EmptyBoardCard(
                    title = "조건에 맞는 녹음이 없습니다",
                    body = "검색어를 지우거나 필터를 바꾸면 다른 항목을 볼 수 있습니다.",
                )
            }
        } else {
            items(filteredRecordings, key = { it.id }) { recording ->
                RecordingBoardCard(
                    recording = recording,
                    isTrash = selectedFilter == LibraryFilter.TRASH,
                    onToggleFavorite = { onToggleFavorite(recording.id, !recording.isFavorite) },
                    onMoveToTrash = { onMoveToTrash(recording.id) },
                    onRestoreFromTrash = { onRestoreFromTrash(recording.id) },
                    onRename = { nextTitle -> onUpdateTitle(recording.id, nextTitle) },
                    onMoveFolder = { nextFolder -> onUpdateFolder(recording.id, nextFolder) },
                    onClick = { onOpenRecording(recording.id) },
                )
            }
        }
    }
}

@Composable
private fun RecordingDetailScreen(
    innerPadding: PaddingValues,
    detail: RecordingDetailItem?,
    onSaveNote: (String, String) -> Unit,
    onAskQuestion: (String, List<String>, String) -> Unit,
    onRetryAnalysis: (String) -> Unit,
    onRegenerateSummary: (String) -> Unit,
    onDeleteAudio: (String) -> Unit,
    onUpdateTitle: (String, String) -> Unit,
    onUpdateFolder: (String, String?) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedTabName by rememberSaveable { mutableStateOf(DetailTab.SUMMARY.name) }
    var memoTabName by rememberSaveable { mutableStateOf(MemoTab.WRITE.name) }
    var question by rememberSaveable { mutableStateOf("") }
    var noteDraft by rememberSaveable { mutableStateOf("") }
    var exportContent by remember { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null && exportContent.isNotBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    output.write(exportContent.toByteArray())
                } ?: error("파일을 저장할 수 없습니다.")
            }
        }
    }

    LaunchedEffect(detail?.recording?.id, detail?.recording?.noteMd) {
        noteDraft = detail?.recording?.noteMd.orEmpty()
        selectedTabName = DetailTab.SUMMARY.name
        memoTabName = MemoTab.WRITE.name
    }

    val selectedTab = remember(selectedTabName) { DetailTab.valueOf(selectedTabName) }
    val memoTab = remember(memoTabName) { MemoTab.valueOf(memoTabName) }
    val summarySections = remember(detail?.summary?.summaryMd) {
        parseSummarySections(detail?.summary?.summaryMd.orEmpty())
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (detail == null) {
            item {
                EmptyBoardCard(
                    title = "상세 정보를 불러오는 중입니다",
                    body = "선택한 녹음의 스크립트, 요약, QA 이력을 준비하고 있습니다.",
                )
            }
            return@LazyColumn
        }

        item {
            DetailHeroCard(
                detail = detail,
                onUpdateTitle = { onUpdateTitle(detail.recording.id, it) },
                onUpdateFolder = { onUpdateFolder(detail.recording.id, it) },
                onRetryAnalysis = { onRetryAnalysis(detail.recording.id) },
                onRegenerateSummary = { onRegenerateSummary(detail.recording.id) },
                onDeleteAudio = { onDeleteAudio(detail.recording.id) },
                onExportText = {
                    exportContent = buildExportText(detail)
                    exportLauncher.launch("${sanitizeFilename(detail.recording.title)}-summary.txt")
                },
            )
        }
        item {
            KeywordCard(detail.summary)
        }
        item {
            TabSwitch(
                tabs = DetailTab.entries.map { it.label to (selectedTab == it) },
                onSelect = { index -> selectedTabName = DetailTab.entries[index].name },
            )
        }
        when (selectedTab) {
            DetailTab.SUMMARY -> {
                item { SummaryOverviewCard(detail.summary, summarySections) }
                item { SummaryBreakdownCard(summarySections) }
                item { ActionItemsCard(detail.summary) }
                item { TimelineCard(detail.summary) }
            }
            DetailTab.TRANSCRIPT -> {
                item { TranscriptCard(detail.transcript) }
                item { TranscriptChunksCard(detail.transcript) }
            }
            DetailTab.QA -> {
                item {
                    AskQuestionCard(
                        question = question,
                        onQuestionChange = { question = it },
                        onAsk = {
                            onAskQuestion(
                                detail.recording.id,
                                detail.transcript?.chunks.orEmpty(),
                                question,
                            )
                            question = ""
                        },
                    )
                }
                if (detail.qaMessages.isEmpty()) {
                    item {
                        EmptyBoardCard(
                            title = "아직 질문 이력이 없습니다",
                            body = "스크립트가 준비되면 회의 내용에 대해 바로 질문할 수 있습니다.",
                        )
                    }
                } else {
                    items(detail.qaMessages, key = { it.id }) { message ->
                        QaMessageCard(message)
                    }
                }
            }
            DetailTab.MEMO -> {
                item {
                    MemoEditorCard(
                        memoTab = memoTab,
                        noteDraft = noteDraft,
                        onNoteChange = { noteDraft = it },
                        onSelectTab = { memoTabName = it.name },
                        onSave = { onSaveNote(detail.recording.id, noteDraft) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    innerPadding: PaddingValues,
    settings: AiSettings,
    onSaveSettings: (AiSettings) -> Unit,
    onResetApiKey: () -> Unit,
) {
    var apiKey by rememberSaveable { mutableStateOf(settings.openAiApiKey) }

    LaunchedEffect(settings) {
        apiKey = settings.openAiApiKey
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ElevatedBoardCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("OpenAI 연결", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Android는 웹 UI 구조를 따르되 내부 처리는 로컬 저장소와 OpenAI 직접 호출 방식으로 고정했습니다. 입력값은 API 키 하나만 받습니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LabelChip(text = "OpenAI Cloud", color = Color(0xFFE0F2FE), textColor = Color(0xFF075985))
                        LabelChip(text = "gpt-4o-mini-transcribe", color = Color(0xFFECFDF5), textColor = Color(0xFF065F46))
                        LabelChip(text = "gpt-4.1-mini", color = Color(0xFFEEF2FF), textColor = Color(0xFF4338CA))
                        LabelChip(text = "웹 요약 규칙 반영", color = Color(0xFFF8FAFC), textColor = Color(0xFF475569))
                    }
                }
            }
        }
        item {
            ElevatedBoardCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("OpenAI API Key", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("sk-...") },
                        minLines = 4,
                        shape = SoftShape,
                    )
                    Text(
                        text = "요약 스타일과 모델 값은 웹 프로젝트 방향에 맞춰 내부 고정 프롬프트로 동작합니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        onSaveSettings(
                            AiSettings(
                                openAiApiKey = apiKey,
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("설정 저장")
                }
                OutlinedButton(
                    onClick = onResetApiKey,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("API 키 삭제")
                }
            }
        }
    }
}

@Composable
private fun NewRecordingWorkspaceCard(
    titleHint: String,
    onTitleChange: (String) -> Unit,
    folderName: String,
    onFolderChange: (String) -> Unit,
    activeSession: RecorderSession?,
    onImportAudio: () -> Unit,
    onStartRecording: () -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onStopRecording: () -> Unit,
) {
    ElevatedBoardCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(2.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "새 녹음 업로드",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "파일 업로드 또는 기기 녹음으로 바로 분석을 시작할 수 있습니다.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = titleHint,
                onValueChange = onTitleChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("예: 주간 운영 회의") },
                shape = SoftShape,
            )
            OutlinedTextField(
                value = folderName,
                onValueChange = onFolderChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("예: 2026 봄학기 / 업무") },
                shape = SoftShape,
            )
            Surface(
                shape = SoftShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "기기 녹음",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedButton(onClick = onImportAudio) {
                        Text("오디오 파일 업로드")
                    }
                    if (activeSession == null) {
                        OutlinedButton(onClick = onStartRecording) {
                            Text("웹 녹음 시작")
                        }
                        Text(
                            text = "녹음을 시작하면 업로드 후 처리 흐름 대신 바로 로컬 분석으로 이어집니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = onStartRecording) {
                            Text("업로드 후 처리 시작")
                        }
                    } else {
                        Text(
                            text = "현재 세션 ${activeSession.recordingId.take(8)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "녹음 시작 ${formatCompactDate(activeSession.startedAtEpochMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = if (activeSession.isPaused) onResumeRecording else onPauseRecording,
                            ) {
                                Text(if (activeSession.isPaused) "녹음 계속" else "녹음 일시정지")
                            }
                            FilledTonalButton(onClick = onStopRecording) {
                                Text("녹음 저장 후 처리 시작")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeaderCard(
    title: String,
    subtitle: String,
    primaryAction: String? = null,
    secondaryAction: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
) {
    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!primaryAction.isNullOrBlank() && onPrimaryAction != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                    FilledTonalButton(onClick = onPrimaryAction) {
                        Text(primaryAction)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabelChip(
                    text = "웹 구조 반영",
                    color = Color(0xFFE0F2FE),
                    textColor = Color(0xFF075985),
                )
                if (!secondaryAction.isNullOrBlank()) {
                    LabelChip(
                        text = secondaryAction,
                        color = Color(0xFFF1F5F9),
                        textColor = Color(0xFF475569),
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoDraftCard(
    memoTab: MemoTab,
    noteDraft: String,
    onSelectTab: (MemoTab) -> Unit,
    onNoteChange: (String) -> Unit,
) {
    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle(
                    title = "메모",
                    subtitle = "웹 새 녹음 화면처럼 작성과 보기 탭을 분리했습니다.",
                )
                TabSwitch(
                    tabs = MemoTab.entries.map { it.label to (memoTab == it) },
                    onSelect = { index -> onSelectTab(MemoTab.entries[index]) },
                )
            }
            Surface(
                shape = SoftShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            ) {
                if (memoTab == MemoTab.WRITE) {
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = onNoteChange,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 8,
                        label = { Text("회의 메모") },
                        placeholder = { Text("# 핵심 메모\n- 결정 사항\n- 질문할 내용\n- 액션 아이템") },
                        shape = SoftShape,
                    )
                } else {
                    Text(
                        text = noteDraft.ifBlank { "메모가 없습니다." },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterPanelCard(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedFilter: LibraryFilter,
    onSelectFilter: (LibraryFilter) -> Unit,
) {
    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("제목, 폴더, 메모 검색") },
                shape = SoftShape,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(filter.label) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactStatsStrip(
    stats: DashboardStats,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MetricPill(label = "전체", value = stats.total.toString(), accent = Color(0xFF0F766E))
        MetricPill(label = "완료", value = stats.ready.toString(), accent = Color(0xFF059669))
        MetricPill(label = "진행중", value = stats.processing.toString(), accent = Color(0xFFD97706))
        MetricPill(label = "중요", value = stats.favorites.toString(), accent = Color(0xFF2563EB))
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun RecordingBoardCard(
    recording: RecordingItem,
    isTrash: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onMoveToTrash: (() -> Unit)? = null,
    onRestoreFromTrash: (() -> Unit)? = null,
    onRename: ((String) -> Unit)? = null,
    onMoveFolder: ((String?) -> Unit)? = null,
    onClick: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var titleDialogOpen by remember { mutableStateOf(false) }
    var folderDialogOpen by remember { mutableStateOf(false) }
    var titleDraft by remember(recording.id, recording.title) { mutableStateOf(recording.title) }
    var folderDraft by remember(recording.id, recording.folderName) { mutableStateOf(recording.folderName.orEmpty()) }

    ElevatedBoardCard(
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = recording.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildBoardSubtitle(recording),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusBadge(
                        status = recording.status,
                        progress = recording.progress,
                    )
                    Box {
                        TextButton(onClick = { menuOpen = true }) {
                            Text("...")
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            if (!isTrash && onRename != null) {
                                DropdownMenuItem(
                                    text = { Text("제목변경") },
                                    onClick = {
                                        titleDraft = recording.title
                                        titleDialogOpen = true
                                        menuOpen = false
                                    },
                                )
                            }
                            if (!isTrash && onMoveFolder != null) {
                                DropdownMenuItem(
                                    text = { Text("폴더 이동") },
                                    onClick = {
                                        folderDraft = recording.folderName.orEmpty()
                                        folderDialogOpen = true
                                        menuOpen = false
                                    },
                                )
                            }
                            if (isTrash && onRestoreFromTrash != null) {
                                DropdownMenuItem(
                                    text = { Text("복구하기") },
                                    onClick = {
                                        onRestoreFromTrash()
                                        menuOpen = false
                                    },
                                )
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabelChip(
                    text = recording.folderName ?: "미분류",
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    textColor = MaterialTheme.colorScheme.onSurface,
                )
                if (recording.isFavorite) {
                    LabelChip(
                        text = "중요",
                        color = Color(0xFFDBEAFE),
                        textColor = Color(0xFF1D4ED8),
                    )
                }
                LabelChip(
                    text = formatCompactDate(recording.updatedAtEpochMs),
                    color = Color(0xFFF1F5F9),
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!recording.errorMessage.isNullOrBlank()) {
                Text(
                    text = recording.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isTrash && onToggleFavorite != null) {
                    OutlinedButton(onClick = onToggleFavorite) {
                        Text(if (recording.isFavorite) "★ 중요보드" else "☆ 중요보드")
                    }
                }
                if (!isTrash && onMoveToTrash != null) {
                    OutlinedButton(onClick = onMoveToTrash) {
                        Text("휴지통")
                    }
                }
                if (isTrash && onRestoreFromTrash != null) {
                    FilledTonalButton(onClick = onRestoreFromTrash) {
                        Text("복구")
                    }
                }
            }
        }
    }

    if (titleDialogOpen && onRename != null) {
        ValueEditDialog(
            title = "제목변경",
            value = titleDraft,
            placeholder = "새 제목",
            onValueChange = { titleDraft = it },
            onDismiss = { titleDialogOpen = false },
            onConfirm = {
                onRename(titleDraft)
                titleDialogOpen = false
            },
        )
    }

    if (folderDialogOpen && onMoveFolder != null) {
        ValueEditDialog(
            title = "폴더 이동",
            value = folderDraft,
            placeholder = "폴더명 (비우면 해제)",
            onValueChange = { folderDraft = it },
            onDismiss = { folderDialogOpen = false },
            onConfirm = {
                onMoveFolder(folderDraft.ifBlank { null })
                folderDialogOpen = false
            },
        )
    }
}

@Composable
private fun DetailHeroCard(
    detail: RecordingDetailItem,
    onUpdateTitle: (String) -> Unit,
    onUpdateFolder: (String?) -> Unit,
    onRetryAnalysis: () -> Unit,
    onRegenerateSummary: () -> Unit,
    onDeleteAudio: () -> Unit,
    onExportText: () -> Unit,
) {
    val recording = detail.recording
    var menuOpen by remember { mutableStateOf(false) }
    var titleDialogOpen by remember { mutableStateOf(false) }
    var folderDialogOpen by remember { mutableStateOf(false) }
    var titleDraft by remember(recording.id, recording.title) { mutableStateOf(recording.title) }
    var folderDraft by remember(recording.id, recording.folderName) { mutableStateOf(recording.folderName.orEmpty()) }

    Card(
        shape = AppShape,
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFFCFCFD),
        ),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = recording.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "스크립트와 요약, QA, 메모를 하나의 상세 플로우로 묶었습니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusBadge(status = recording.status, progress = recording.progress)
                    Box {
                        TextButton(onClick = { menuOpen = true }) {
                            Text("...")
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("제목변경") },
                                onClick = {
                                    titleDraft = recording.title
                                    titleDialogOpen = true
                                    menuOpen = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("폴더 이동") },
                                onClick = {
                                    folderDraft = recording.folderName.orEmpty()
                                    folderDialogOpen = true
                                    menuOpen = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("AI 재분석") },
                                onClick = {
                                    onRetryAnalysis()
                                    menuOpen = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("요약만 재생성") },
                                onClick = {
                                    onRegenerateSummary()
                                    menuOpen = false
                                },
                            )
                            if (recording.audioUri.isNotBlank()) {
                                DropdownMenuItem(
                                    text = { Text("음성 파일 삭제") },
                                    onClick = {
                                        onDeleteAudio()
                                        menuOpen = false
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("파일 저장") },
                                onClick = {
                                    onExportText()
                                    menuOpen = false
                                },
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LabelChip(
                    text = recording.folderName ?: "미분류",
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    textColor = MaterialTheme.colorScheme.onSurface,
                )
                LabelChip(
                    text = formatDuration(recording.durationMs),
                    color = Color(0xFFF1F5F9),
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LabelChip(
                    text = formatCompactDate(recording.updatedAtEpochMs),
                    color = Color(0xFFF1F5F9),
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (titleDialogOpen) {
        ValueEditDialog(
            title = "제목변경",
            value = titleDraft,
            placeholder = "새 제목",
            onValueChange = { titleDraft = it },
            onDismiss = { titleDialogOpen = false },
            onConfirm = {
                onUpdateTitle(titleDraft)
                titleDialogOpen = false
            },
        )
    }

    if (folderDialogOpen) {
        ValueEditDialog(
            title = "폴더 이동",
            value = folderDraft,
            placeholder = "폴더명 (비우면 해제)",
            onValueChange = { folderDraft = it },
            onDismiss = { folderDialogOpen = false },
            onConfirm = {
                onUpdateFolder(folderDraft.ifBlank { null })
                folderDialogOpen = false
            },
        )
    }
}

@Composable
private fun ValueEditDialog(
    title: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(placeholder) },
                shape = SoftShape,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("저장")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("취소")
            }
        },
    )
}

@Composable
private fun SummaryOverviewCard(
    summary: SummaryItem?,
    sections: ParsedSummarySections,
) {
    if (summary == null) {
        EmptyBoardCard(
            title = "요약을 준비 중입니다",
            body = "전사와 요약 작업이 끝나면 개요, 액션 아이템, 키워드가 채워집니다.",
        )
        return
    }

    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(
                title = "요약 개요",
                subtitle = "웹 상세의 한 줄 요약과 총 요약 블록을 모바일 카드로 옮겼습니다.",
            )
            if (sections.oneLiner.isNotBlank()) {
                Surface(
                    shape = SoftShape,
                    color = Color(0xFFECFDF5),
                ) {
                    Text(
                        text = sections.oneLiner,
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFF065F46),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Text(
                text = sections.overview.ifBlank { extractOverviewSection(summary.summaryMd).ifBlank { summary.summaryMd } },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SummaryBreakdownCard(sections: ParsedSummarySections) {
    val blocks = listOf(
        "상세 요약" to sections.detailed,
        "핵심 포인트" to sections.keyPoints,
        "주제별 요약" to sections.topics,
        "결정 사항" to sections.decisions,
        "열린 질문" to sections.openQuestions,
        "놓치기 쉬운 세부 내용" to sections.notableDetails,
    ).filter { it.second.isNotBlank() }

    if (blocks.isEmpty()) {
        return
    }

    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(
                title = "상세 요약",
                subtitle = "웹 상세 탭의 요약 하위 섹션을 그대로 분리했습니다.",
            )
            blocks.forEach { (title, body) ->
                Surface(
                    shape = SoftShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionItemsCard(summary: SummaryItem?) {
    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(
                title = "액션 아이템",
                subtitle = "웹 상세 요약 탭의 액션 아이템 리스트 구조를 유지했습니다.",
            )
            val items = summary?.actionItems.orEmpty()
            if (items.isEmpty()) {
                Text(
                    text = "액션 아이템이 없습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                items.forEachIndexed { index, item ->
                    Surface(
                        shape = SoftShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    ) {
                        Text(
                            text = "${index + 1}. $item",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineCard(summary: SummaryItem?) {
    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(
                title = "타임라인",
                subtitle = "회의 흐름을 모바일에서 빠르게 훑어볼 수 있게 유지했습니다.",
            )
            if (summary == null || summary.timeline.isEmpty()) {
                Text(
                    text = "아직 구조화된 타임라인이 없습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                summary.timeline.forEach { entry ->
                    Surface(
                        shape = SoftShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = entry.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeywordCard(summary: SummaryItem?) {
    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(
                title = "키워드",
                subtitle = "웹의 키워드 섹션을 칩 형태로 그대로 옮겼습니다.",
            )
            if (summary == null || summary.keywords.isEmpty()) {
                Text(
                    text = "추출된 키워드가 없습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    summary.keywords.forEach { keyword ->
                        LabelChip(
                            text = keyword,
                            color = Color(0xFFDCFCE7),
                            textColor = Color(0xFF166534),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TranscriptCard(transcript: TranscriptItem?) {
    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(
                title = "전체 스크립트",
                subtitle = "웹 상세의 스크립트 탭을 읽기 우선형으로 재배치했습니다.",
            )
            Text(
                text = transcript?.fullText ?: "전사가 아직 없습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TranscriptChunksCard(transcript: TranscriptItem?) {
    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(
                title = "청크 보기",
                subtitle = "QA 근거 확인용 세부 청크입니다.",
            )
            val chunks = transcript?.chunks.orEmpty()
            if (chunks.isEmpty()) {
                Text(
                    text = "청크 데이터가 아직 없습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                chunks.forEachIndexed { index, chunk ->
                    Surface(
                        shape = SoftShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Chunk ${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = chunk,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AskQuestionCard(
    question: String,
    onQuestionChange: (String) -> Unit,
    onAsk: () -> Unit,
) {
    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(
                title = "질문하기",
                subtitle = "웹 QA 카드처럼 질문 입력과 답변 영역을 분리했습니다.",
            )
            OutlinedTextField(
                value = question,
                onValueChange = onQuestionChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("회의 내용을 질문하세요") },
                minLines = 3,
                shape = SoftShape,
            )
            Button(
                onClick = onAsk,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("질문 보내기")
            }
        }
    }
}

@Composable
private fun MemoEditorCard(
    memoTab: MemoTab,
    noteDraft: String,
    onNoteChange: (String) -> Unit,
    onSelectTab: (MemoTab) -> Unit,
    onSave: () -> Unit,
) {
    ElevatedBoardCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle(
                    title = "메모",
                    subtitle = "웹 메모 탭처럼 작성과 보기 탭을 유지했습니다.",
                )
                TabSwitch(
                    tabs = MemoTab.entries.map { it.label to (memoTab == it) },
                    onSelect = { index -> onSelectTab(MemoTab.entries[index]) },
                )
            }
            if (memoTab == MemoTab.WRITE) {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = onNoteChange,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 8,
                    label = { Text("회의 메모") },
                    shape = SoftShape,
                )
            } else {
                Surface(
                    shape = SoftShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                ) {
                    Text(
                        text = noteDraft.ifBlank { "메모가 없습니다." },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("메모 저장")
            }
        }
    }
}

@Composable
private fun QaMessageCard(message: QaMessageItem) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 8.dp),
                color = Color(0xFF0F172A),
            ) {
                Column(
                    modifier = Modifier
                        .width(300.dp)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "질문",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1),
                    )
                    Text(
                        text = message.question,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "답변",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = message.answer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (message.citations.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "근거 청크",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        message.citations.forEach { citation ->
                            Surface(
                                shape = SoftShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            ) {
                                Text(
                                    text = "Chunk ${citation.chunkIndex} · ${citation.excerpt}",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabSwitch(
    tabs: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    ) {
        Row(
            modifier = Modifier
                .padding(4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tabs.forEachIndexed { index, (label, selected) ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                    modifier = Modifier.clickable { onSelect(index) },
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun ElevatedBoardCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = AppShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun SectionTitle(
    title: String,
    subtitle: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyBoardCard(
    title: String,
    body: String,
) {
    ElevatedBoardCard {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatusBadge(
    status: RecordingStatus,
    progress: Int,
) {
    val (background, foreground) = when (status) {
        RecordingStatus.UPLOADED -> Color(0xFFE2E8F0) to Color(0xFF334155)
        RecordingStatus.TRANSCRIBING,
        RecordingStatus.TRANSCRIBED,
        RecordingStatus.SUMMARIZING -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        RecordingStatus.READY -> Color(0xFFDCFCE7) to Color(0xFF166534)
        RecordingStatus.FAILED -> Color(0xFFFFE4E6) to Color(0xFFBE123C)
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = background,
    ) {
        Text(
            text = "${status.toDisplayLabel()} ${progress.coerceIn(0, 100)}%",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = foreground,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun LabelChip(
    text: String,
    color: Color,
    textColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun List<RecordingItem>.toDashboardStats(): DashboardStats = DashboardStats(
    total = size,
    ready = count { it.status == RecordingStatus.READY },
    processing = count {
        it.status in setOf(
            RecordingStatus.UPLOADED,
            RecordingStatus.TRANSCRIBING,
            RecordingStatus.TRANSCRIBED,
            RecordingStatus.SUMMARIZING,
        )
    },
    favorites = count { it.isFavorite },
)

private fun RecordingStatus.toDisplayLabel(): String = when (this) {
    RecordingStatus.UPLOADED -> "업로드"
    RecordingStatus.TRANSCRIBING -> "전사중"
    RecordingStatus.TRANSCRIBED -> "전사완료"
    RecordingStatus.SUMMARIZING -> "요약중"
    RecordingStatus.READY -> "완료"
    RecordingStatus.FAILED -> "실패"
}

private fun buildBoardSubtitle(recording: RecordingItem): String {
    val folder = recording.folderName ?: "미분류"
    val duration = formatDuration(recording.durationMs)
    return "폴더 $folder · 길이 $duration · 업데이트 ${formatCompactDate(recording.updatedAtEpochMs)}"
}

private fun buildExportText(detail: RecordingDetailItem): String {
    val recording = detail.recording
    val summary = detail.summary
    val lines = mutableListOf<String>()
    lines += "제목: ${recording.title}"
    lines += "폴더: ${recording.folderName ?: "미분류"}"
    lines += "생성일: ${formatCompactDate(recording.createdAtEpochMs)}"
    lines += ""
    lines += "# 요약"
    lines += summary?.summaryMd ?: "요약 없음"
    lines += ""
    lines += "# 액션 아이템"
    lines += if (summary?.actionItems?.isNotEmpty() == true) {
        summary.actionItems.mapIndexed { index, item -> "${index + 1}. $item" }
    } else {
        listOf("없음")
    }
    lines += ""
    lines += "# 키워드"
    lines += summary?.keywords?.joinToString(", ").orEmpty().ifBlank { "없음" }
    lines += ""
    lines += "# 메모"
    lines += recording.noteMd.ifBlank { "없음" }
    return lines.joinToString("\n")
}

private fun sanitizeFilename(raw: String): String {
    return raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "recording" }
}

private fun formatDuration(durationMs: Long?): String {
    if (durationMs == null || durationMs <= 0L) return "길이 미확인"
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.KOREA, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.KOREA, "%02d:%02d", minutes, seconds)
    }
}

private fun formatCompactDate(epochMs: Long): String {
    return SimpleDateFormat("MM.dd HH:mm", Locale.KOREA).format(Date(epochMs))
}

private fun extractOverviewSection(summaryMd: String): String {
    val lines = summaryMd.lines()
    val collected = mutableListOf<String>()
    var inOverview = false

    lines.forEach { rawLine ->
        val line = rawLine.trim()
        if (line.startsWith("#")) {
            val heading = line.lowercase()
            inOverview = heading.contains("overview") ||
                heading.contains("summary") ||
                heading.contains("요약")
            return@forEach
        }
        if (inOverview && line.isNotBlank()) {
            collected += line.removePrefix("- ").trim()
        }
    }

    if (collected.isNotEmpty()) {
        return collected.joinToString(separator = "\n")
    }

    return lines
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .take(3)
        .joinToString(separator = "\n")
}

private data class ParsedSummarySections(
    val oneLiner: String = "",
    val overview: String = "",
    val detailed: String = "",
    val keyPoints: String = "",
    val topics: String = "",
    val decisions: String = "",
    val openQuestions: String = "",
    val notableDetails: String = "",
)

private fun parseSummarySections(summaryMd: String): ParsedSummarySections {
    if (summaryMd.isBlank()) return ParsedSummarySections()

    val headings = linkedMapOf(
        "oneLiner" to listOf("한 줄", "한줄", "one liner", "one-liner"),
        "overview" to listOf("overview", "총 요약", "개요", "summary"),
        "detailed" to listOf("상세 요약", "detailed"),
        "keyPoints" to listOf("핵심 포인트", "key points"),
        "topics" to listOf("주제별", "topics"),
        "decisions" to listOf("결정", "decision"),
        "openQuestions" to listOf("열린 질문", "open question"),
        "notableDetails" to listOf("세부", "notable"),
    )

    val buckets = linkedMapOf<String, MutableList<String>>()
    var currentKey = "overview"
    buckets.getOrPut(currentKey) { mutableListOf() }

    summaryMd.lines().forEach { raw ->
        val line = raw.trim()
        if (line.startsWith("#")) {
            val normalized = line.removePrefix("#").trim().lowercase()
            currentKey = headings.entries.firstOrNull { (_, markers) ->
                markers.any { normalized.contains(it) }
            }?.key ?: currentKey
            buckets.getOrPut(currentKey) { mutableListOf() }
        } else if (line.isNotBlank()) {
            buckets.getOrPut(currentKey) { mutableListOf() } += line.removePrefix("- ").trim()
        }
    }

    fun content(key: String): String = buckets[key].orEmpty().joinToString("\n").trim()

    val fallbackOverview = extractOverviewSection(summaryMd)
    return ParsedSummarySections(
        oneLiner = content("oneLiner"),
        overview = content("overview").ifBlank { fallbackOverview },
        detailed = content("detailed"),
        keyPoints = content("keyPoints"),
        topics = content("topics"),
        decisions = content("decisions"),
        openQuestions = content("openQuestions"),
        notableDetails = content("notableDetails"),
    )
}
