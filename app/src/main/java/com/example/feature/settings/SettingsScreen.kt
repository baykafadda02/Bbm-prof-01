package com.example.feature.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SmsFailed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.core.auth.AuthMethod
import com.example.core.database.CurriculumPackCatalog
import com.example.core.database.ProfileEntity
import com.example.core.database.SubjectEntity
import com.example.core.designsystem.AmiriFontFamily
import com.example.core.designsystem.BbmCard
import com.example.core.designsystem.BbmGold
import com.example.core.designsystem.BbmGoldDark
import com.example.core.designsystem.BbmNavy
import com.example.core.designsystem.BbmTeal
import com.example.core.designsystem.PrivacyPolicyDialog
import com.example.core.designsystem.SectionHeader
import com.example.core.export.WorkspaceBackupBundle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: ProfileEntity?,
    subjects: List<SubjectEntity>,
    refsCount: Int,
    docsCount: Int,
    onBack: () -> Unit,
    onSaveProfile: (ProfileEntity) -> Unit,
    onImportStarterPack: (List<String>) -> Unit,
    onExportBackupUri: (Uri) -> Unit,
    onReadBackupUri: (Uri, (WorkspaceBackupBundle) -> Unit) -> Unit,
    onConfirmRestoreBackup: (WorkspaceBackupBundle) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onResetDemoData: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var packLevelSelection by remember { mutableStateOf("ALL") }
    var pendingRestoreBundle by remember { mutableStateOf<WorkspaceBackupBundle?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) onExportBackupUri(uri)
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onReadBackupUri(uri) { bundle ->
                pendingRestoreBundle = bundle
            }
        }
    }

    var fullName by remember(profile?.id, profile?.fullName) { mutableStateOf(profile?.fullName ?: "") }
    var selectedSubjectId by remember(profile?.id, profile?.primarySubjectId) {
        mutableStateOf(profile?.primarySubjectId ?: "subj_snv")
    }
    var schoolName by remember(profile?.id, profile?.schoolName) { mutableStateOf(profile?.schoolName ?: "") }
    var directorate by remember(profile?.id, profile?.educationDirectorate) { mutableStateOf(profile?.educationDirectorate ?: "") }
    var subjectsCsv by remember(profile?.id, profile?.assignedSubjectsCsv) { mutableStateOf(profile?.assignedSubjectsCsv ?: "") }
    var levels by remember(profile?.id, profile?.assignedLevelsCsv) { mutableStateOf(profile?.assignedLevelsCsv ?: "") }
    var year by remember(profile?.id, profile?.academicYear) { mutableStateOf(profile?.academicYear ?: "2026-2027") }

    val authMethod = AuthMethod.fromName(profile?.authMethod)
    val accountIdentifier = if (authMethod == AuthMethod.EMAIL) {
        profile?.email.orEmpty().ifBlank { "—" }
    } else {
        profile?.phoneNumber.orEmpty().ifBlank { "—" }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BbmNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
                title = { Text("الإعدادات وملف الأستاذ") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
                    }
                },
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                SectionHeader(title = "حساب الأستاذ وطريقة الدخول")
                Spacer(modifier = Modifier.height(8.dp))
                BbmCard {
                    Surface(
                        color = BbmTeal.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (authMethod == AuthMethod.EMAIL) Icons.Outlined.Email else Icons.Outlined.Phone,
                                contentDescription = null,
                                tint = BbmTeal,
                            )
                            Column {
                                Text(
                                    text = if (authMethod == AuthMethod.EMAIL) {
                                        "البريد الإلكتروني المرتبط بالحساب"
                                    } else {
                                        "رقم الهاتف المرتبط بالحساب"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = accountIdentifier,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BbmNavy,
                                )
                            }
                        }
                    }

                    if (authMethod == AuthMethod.PHONE && profile?.isPhoneVerified != true) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = Color(0xFFFAF1DF),
                            border = BorderStroke(1.dp, BbmGold.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Outlined.SmsFailed, contentDescription = null, tint = BbmGoldDark)
                                Column {
                                    Text(
                                        text = "حساب محلي معزول على هذا الجهاز",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = BbmNavy,
                                    )
                                    Text(
                                        text = "يُستخدم رقم الهاتف كمُعرّف محلي فقط لفصل ملفاتك عن الحسابات الأخرى على نفس الجهاز، ولا تُرسل رسائل SMS أو بيانات خارجية.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF5D4011),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "جميع المراجع والمذكرات والبطاقات والعروض والقوالب الشخصية في هذا الحساب معزولة تماماً عن بقية الحسابات على هذا الجهاز.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                        Text("  تسجيل الخروج / تبديل الأستاذ")
                    }
                }
            }

            item {
                SectionHeader(title = "البيانات المهنية ومادة التدريس")
                Spacer(modifier = Modifier.height(8.dp))
                BbmCard {
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("الاسم واللقب") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "مادة التدريس الأساسية *",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = BbmNavy,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        subjects.forEach { subject ->
                            FilterChip(
                                selected = selectedSubjectId == subject.id,
                                onClick = {
                                    selectedSubjectId = subject.id
                                    subjectsCsv = subject.nameAr
                                },
                                label = { Text(subject.nameAr) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BbmTeal.copy(alpha = 0.18f),
                                    selectedLabelColor = BbmNavy,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_subject_${subject.id}"),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(value = schoolName, onValueChange = { schoolName = it }, label = { Text("المؤسسة التعليمية") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = directorate, onValueChange = { directorate = it }, label = { Text("مديرية التربية") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = subjectsCsv, onValueChange = { subjectsCsv = it }, label = { Text("المواد المسندة") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = levels, onValueChange = { levels = it }, label = { Text("المستويات المسندة") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("السنة الدراسية الفعالة") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val current = profile ?: return@Button
                            val chosenSubjectName = subjects.firstOrNull { it.id == selectedSubjectId }?.nameAr
                            onSaveProfile(
                                current.copy(
                                    fullName = fullName.trim().ifBlank { current.fullName },
                                    primarySubjectId = selectedSubjectId,
                                    schoolName = schoolName.trim(),
                                    educationDirectorate = directorate.trim(),
                                    assignedSubjectsCsv = subjectsCsv.trim().ifBlank { chosenSubjectName ?: current.assignedSubjectsCsv },
                                    assignedLevelsCsv = levels.trim(),
                                    academicYear = year.trim().ifBlank { "2026-2027" },
                                ),
                            )
                        },
                        enabled = profile != null,
                        colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("save_profile_button"),
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null)
                        Text("  حفظ الملف المهني")
                    }
                }
            }

            item {
                SectionHeader(title = "التخزين المحلي والباقة النموذجية")
                Spacer(modifier = Modifier.height(8.dp))
                BbmCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = BbmTeal)
                        Column {
                            Text("قاعدة Room المحلية نشطة دون إنترنت", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "مراجع حسابك: $refsCount • وثائق حسابك: $docsCount",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    val activeSubjectId = profile?.primarySubjectId ?: "subj_snv"
                    val activeSubjectName = subjects.firstOrNull { it.id == activeSubjectId }?.nameAr
                        ?: CurriculumPackCatalog.subjectNameFor(activeSubjectId)
                    val isStarterAccount = profile?.id == com.example.core.auth.SessionManager.DEFAULT_STARTER_TEACHER_ID
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "يمكنك استيراد مراجع ومذكرات مادة $activeSubjectName الجاهزة لجميع المستويات (1م–4م) أو لمستوى محدد داخل مساحتك الخاصة بنقرة واحدة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilterChip(
                            selected = packLevelSelection == "ALL",
                            onClick = { packLevelSelection = "ALL" },
                            label = { Text("كل المستويات (1م–4م)") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                        CurriculumPackCatalog.allLevelIds.forEach { lvlId ->
                            val (_, shortLabel) = CurriculumPackCatalog.levelNameFor(lvlId)
                            FilterChip(
                                selected = packLevelSelection == lvlId,
                                onClick = { packLevelSelection = lvlId },
                                label = { Text(shortLabel) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val levelsToImport = if (packLevelSelection == "ALL") {
                                CurriculumPackCatalog.allLevelIds
                            } else {
                                listOf(packLevelSelection)
                            }
                            onImportStarterPack(levelsToImport)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BbmTeal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("import_starter_pack_button"),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Text("  استيراد باقة $activeSubjectName الجاهزة لحسابي")
                    }
                    if (isStarterAccount) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onResetDemoData,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null)
                            Text("  إعادة ضبط الحساب النموذجي (0660000000) فقط")
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "النسخ الاحتياطي والاستعادة بملف محلي")
                Spacer(modifier = Modifier.height(8.dp))
                BbmCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "احفظ نسخة احتياطية كاملة لمراجع حسابك ومذكراتك وبطاقاتك وقوالبك بصيغة JSON عبر منتقي ملفات النظام الآمن، أو استعدها لاحقاً دون الحاجة لأذونات تخزين حساسة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val subjCode = profile?.primarySubjectId ?: "teacher"
                            exportBackupLauncher.launch("bbm_prof_backup_$subjCode.json")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("export_backup_button"),
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تصدير نسخة احتياطية شاملة (JSON)")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("restore_backup_button"),
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("استعادة من ملف نسخة احتياطية محلي")
                    }
                }
            }

            item {
                SectionHeader(title = "الخصوصية والأمان وحذف البيانات")
                Spacer(modifier = Modifier.height(8.dp))
                BbmCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("privacy_security_card"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = "الأمان والخصوصية",
                            tint = BbmTeal,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "متوافق مع معايير الخصوصية والأمان",
                                style = MaterialTheme.typography.titleSmall,
                                color = BbmNavy,
                            )
                            Text(
                                text = "لا يطلب التطبيق أي أذونات حساسة، ويعمل محلياً دون إعلانات أو تتبع أو إرسال بياناتك لأطراف خارجية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "• تخزين محلي معزول لكل حساب داخل مساحة التطبيق الخاصة.\n• اختيار الصور والملفات عبر منتقي النظام الآمن دون إذن الوصول للملفات.\n• مشاركة ملفات PDF عبر مزود ملفات محمي وبصلاحية قراءة مؤقتة.\n• تعطيل الاتصال غير المشفّر (HTTP) بالكامل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 20.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showPrivacyDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_privacy_policy_button"),
                    ) {
                        Icon(Icons.Outlined.Security, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.privacy_policy_open_button))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showDeleteAccountDialog = true },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("delete_account_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                        Text("  حذف حسابي وجميع بياناته نهائياً")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(
                            R.string.app_version_format,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }

            item {
                SectionHeader(title = "نبذة عن التطبيق وصاحبه")
                Spacer(modifier = Modifier.height(8.dp))
                BbmCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("about_creator_card"),
                    borderColor = BbmGold.copy(alpha = 0.45f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.HistoryEdu,
                                contentDescription = "نبذة عن صاحب التطبيق",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "bbm-prof — تجربة تربوية جزائرية",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "برج باجي مختار • الجنوب الكبير • الجزائر",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BbmGold.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "هذا التطبيق عبارة عن تجربة متواضعة لأستاذ التعليم المتوسط في برج باجي مختار، درس وتخرّج في الجنوب الكبير، وتوظّف فيه ولا يدّخر جهداً في ما يخدم وطنه المفدى الجزائر، وخاصة في مجال التربية والتعليم.",
                            fontFamily = AmiriFontFamily,
                            fontSize = 16.5.sp,
                            lineHeight = 29.sp,
                            textAlign = TextAlign.Justify,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = BbmGold.copy(alpha = 0.35f))
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(BbmGold),
                            )
                            Text(
                                text = "التوقيع",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "سماعيل أبو أسماء الأنصاري",
                            fontFamily = AmiriFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            lineHeight = 28.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("creator_signature_text"),
                        )
                    }
                }
            }
        }
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("تأكيد حذف الحساب والبيانات") },
            text = {
                Text(
                    text = "سيتم حذف هذا الحساب وجميع المراجع والمذكرات وبطاقات العمل الفوجي والعروض والقوالب والصور المرفقة المرتبطة به نهائياً من هذا الجهاز. لا يمكن التراجع عن هذا الإجراء.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_account_button"),
                ) {
                    Text("حذف نهائي")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }

    pendingRestoreBundle?.let { bundle ->
        val sourceSubjName = CurriculumPackCatalog.subjectNameFor(bundle.sourceSubjectId)
        AlertDialog(
            onDismissRequest = { pendingRestoreBundle = null },
            title = { Text("تأكيد استعادة النسخة الاحتياطية") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "المصدر: ${bundle.teacherName.ifBlank { "أستاذ" }} ($sourceSubjName • ${bundle.academicYear})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "• المراجع: ${bundle.references.size}\n• المقاطع المفهرسة: ${bundle.chunks.size}\n• الوثائق والمذكرات: ${bundle.documents.size}\n• القوالب الخاصة: ${bundle.customTemplates.size}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "سيتم دمج هذه العناصر بأمان داخل مساحة حسابك الحالية دون حذف بياناتك القائمة.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfirmRestoreBackup(bundle)
                        pendingRestoreBundle = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BbmTeal),
                    modifier = Modifier.testTag("confirm_restore_backup_button"),
                ) {
                    Text("استعادة ودمج الآن")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreBundle = null }) {
                    Text("إلغاء")
                }
            },
        )
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }
}
