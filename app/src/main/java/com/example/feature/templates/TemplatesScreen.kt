package com.example.feature.templates

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.MainUiState
import com.example.core.designsystem.BbmCard
import com.example.core.designsystem.BbmGoldDark
import com.example.core.designsystem.BbmGoldSoft
import com.example.core.designsystem.BbmNavy
import com.example.core.designsystem.BbmTeal
import com.example.core.designsystem.MetaChip
import com.example.core.designsystem.SectionHeader
import com.example.data.model.PedagogicalDocType
import com.example.data.model.TemplateFormat

@Composable
fun TemplatesScreen(
    uiState: MainUiState,
    onAddTemplate: (String, String, PedagogicalDocType, TemplateFormat, Boolean) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onDeleteShare: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionHeader(
                    title = "القوالب الجاهزة والشخصية",
                    subtitle = "تنسيقات رسمية RTL قابلة للاستخدام والمشاركة مع الزملاء",
                )
            }

            items(uiState.templates, key = { it.id }) { tpl ->
                val type = PedagogicalDocType.fromName(tpl.docType)
                BbmCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (tpl.isBuiltIn) BbmNavy.copy(alpha = 0.1f) else BbmTeal.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Layers,
                                contentDescription = null,
                                tint = if (tpl.isBuiltIn) BbmNavy else BbmTeal,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tpl.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = tpl.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!tpl.isBuiltIn) {
                            IconButton(onClick = { onDeleteTemplate(tpl.id) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "حذف القالب",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MetaChip(text = type.labelAr)
                        MetaChip(text = tpl.sourceFormat, containerColor = BbmNavy.copy(alpha = 0.08f), contentColor = BbmNavy)
                        MetaChip(
                            text = if (tpl.isBuiltIn) "رسمي جاهز" else "شخصي",
                            containerColor = if (tpl.isBuiltIn) BbmGoldSoft else BbmTeal.copy(alpha = 0.12f),
                            contentColor = if (tpl.isBuiltIn) BbmGoldDark else BbmTeal,
                        )
                        if (tpl.isShared) {
                            MetaChip(text = "مشترك", icon = Icons.Outlined.Share)
                        }
                    }
                }
            }

            item {
                val subjectName = uiState.subjects
                    .firstOrNull { it.id == uiState.profile?.primarySubjectId }?.nameAr
                    ?: uiState.profile?.assignedSubjectsCsv?.ifBlank { "مادتك" }
                    ?: "مادتك"
                Spacer(modifier = Modifier.height(6.dp))
                SectionHeader(
                    title = "سجل مشاركات $subjectName (${uiState.shares.size})",
                    subtitle = "الوثائق المجهزة للمشاركة مع أساتذة مادتك فقط",
                )
            }

            if (uiState.shares.isEmpty()) {
                item {
                    BbmCard {
                        Text(
                            text = "لم تُسجَّل أي مشاركات بعد. افتح أي وثيقة واضغط زر المشاركة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(uiState.shares, key = { it.id }) { share ->
                    BbmCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(share.documentTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${share.sharedWithLabel} • صلاحية: نسخ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onDeleteShare(share.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "إزالة المشاركة")
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = BbmTeal,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
                .testTag("add_template_fab"),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "قالب جديد")
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var docType by remember { mutableStateOf(PedagogicalDocType.LESSON_PLAN) }
        var format by remember { mutableStateOf(TemplateFormat.DOCX) }
        var isShared by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("إنشاء قالب شخصي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم القالب") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("وصف التنسيق") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Text("النوع", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PedagogicalDocType.entries) { t ->
                            FilterChip(selected = docType == t, onClick = { docType = t }, label = { Text(t.labelAr) })
                        }
                    }
                    Text("الصيغة", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TemplateFormat.entries) { f ->
                            FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f.label) })
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("إتاحة للمجتمع المحلي", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = isShared, onCheckedChange = { isShared = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddTemplate(
                            name.ifBlank { "قالب ${docType.labelAr} مخصص" },
                            desc.ifBlank { "قالب شخصي بتنسيق عربي RTL." },
                            docType,
                            format,
                            isShared,
                        )
                        showCreateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
                ) { Text("حفظ القالب") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("إلغاء") } },
        )
    }
}
