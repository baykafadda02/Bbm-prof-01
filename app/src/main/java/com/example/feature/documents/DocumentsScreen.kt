package com.example.feature.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.MainUiState
import com.example.core.database.PedagogicalDocumentEntity
import com.example.core.designsystem.BbmCard
import com.example.core.designsystem.BbmTeal
import com.example.core.designsystem.SectionHeader
import com.example.data.model.PedagogicalDocType
import com.example.domain.usecase.PedagogicalQualityAuditor
import com.example.feature.dashboard.RecentDocumentCard

@Composable
fun DocumentsScreen(
    uiState: MainUiState,
    onOpenEditor: (String) -> Unit,
    onSyncChild: (PedagogicalDocumentEntity) -> Unit,
    onDeleteDocument: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var filterType by remember { mutableStateOf<PedagogicalDocType?>(null) }
    val parentMap = remember(uiState.pedagogicalDocuments) {
        uiState.pedagogicalDocuments.associateBy { it.id }
    }
    val filtered = remember(uiState.pedagogicalDocuments, filterType) {
        uiState.pedagogicalDocuments.filter { filterType == null || it.docType == filterType?.name }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            val subjectName = uiState.subjects
                .firstOrNull { it.id == uiState.profile?.primarySubjectId }?.nameAr
                ?: uiState.profile?.assignedSubjectsCsv?.ifBlank { "مادتك" }
                ?: "مادتك"
            SectionHeader(
                title = "وثائق $subjectName",
                subtitle = "المذكرات، بطاقات العمل الفوجي، والعروض المرتبطة بمادتك فقط",
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterType == null,
                        onClick = { filterType = null },
                        label = { Text("الكل (${uiState.pedagogicalDocuments.size})") },
                    )
                }
                items(PedagogicalDocType.entries) { type ->
                    FilterChip(
                        selected = filterType == type,
                        onClick = { filterType = if (filterType == type) null else type },
                        label = { Text(type.pluralAr) },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                BbmCard {
                    Text(
                        text = "لا توجد وثائق في هذا التصنيف حالياً.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { doc ->
                val isDrifted = PedagogicalQualityAuditor.isChildOutOfSync(doc, parentMap)
                RecentDocumentCard(
                    doc = doc,
                    isDrifted = isDrifted,
                    onClick = { onOpenEditor(doc.id) },
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isDrifted) {
                        TextButton(onClick = { onSyncChild(doc) }) {
                            Icon(Icons.Outlined.Sync, contentDescription = null, tint = BbmTeal)
                            Text("مزامنة مع الأم", color = BbmTeal)
                        }
                    }
                    IconButton(onClick = { onDeleteDocument(doc.id) }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "حذف الوثيقة",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}
