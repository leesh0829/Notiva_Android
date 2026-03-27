package com.novita.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novita.android.core.model.RecordingItem
import com.novita.android.core.model.RecordingStatus
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovitaAndroidApp() {
    val sampleItems = listOf(
        RecordingItem(
            id = UUID.randomUUID().toString(),
            title = "주간 회의 녹음",
            audioUri = "",
            durationMs = 1_860_000,
            status = RecordingStatus.READY,
            progress = 100,
            isFavorite = true,
            folderName = "업무",
            noteMd = "",
            createdAtEpochMs = System.currentTimeMillis(),
            updatedAtEpochMs = System.currentTimeMillis(),
            errorMessage = null,
        ),
        RecordingItem(
            id = UUID.randomUUID().toString(),
            title = "강의 녹음",
            audioUri = "",
            durationMs = 3_240_000,
            status = RecordingStatus.TRANSCRIBING,
            progress = 42,
            isFavorite = false,
            folderName = "학습",
            noteMd = "",
            createdAtEpochMs = System.currentTimeMillis(),
            updatedAtEpochMs = System.currentTimeMillis(),
            errorMessage = null,
        ),
    )

    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Novita Android") },
                    colors = TopAppBarDefaults.topAppBarColors(),
                )
            },
        ) { innerPadding ->
            HomeScreen(
                items = sampleItems,
                contentPadding = innerPadding,
            )
        }
    }
}

@Composable
private fun HomeScreen(
    items: List<RecordingItem>,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Button(onClick = {}) {
                Text("새 녹음")
            }
        }
        items(items) { item ->
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text("상태: ${item.status}", style = MaterialTheme.typography.bodyMedium)
                    Text("폴더: ${item.folderName ?: "미분류"}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
