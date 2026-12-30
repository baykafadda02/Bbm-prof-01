package com.example.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SmsFailed
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.auth.AuthMethod
import com.example.core.auth.SessionManager
import com.example.core.database.ProfileEntity
import com.example.core.database.SubjectEntity
import com.example.core.designsystem.BbmCard
import com.example.core.designsystem.BbmGold
import com.example.core.designsystem.BbmGoldDark
import com.example.core.designsystem.BbmNavy
import com.example.core.designsystem.BbmTeal
import com.example.core.designsystem.PrivacyPolicyDialog

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneAuthScreen(
    existingProfiles: List<ProfileEntity>,
    subjects: List<SubjectEntity>,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onSignIn: (
        authMethod: AuthMethod,
        identifier: String,
        primarySubjectId: String,
        primarySubjectName: String,
        fullName: String,
        schoolName: String,
        directorate: String,
        onError: (String) -> Unit,
    ) -> Unit,
) {
    var authMethod by remember { mutableStateOf(AuthMethod.PHONE) }
    var phoneInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var selectedSubjectId by remember { mutableStateOf<String?>(null) }
    var schoolName by remember { mutableStateOf("") }
    var directorate by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val normalizedPhone = remember(phoneInput) { SessionManager.normalizePhone(phoneInput) }
    val normalizedEmail = remember(emailInput) { SessionManager.normalizeEmail(emailInput) }

    val isIdentifierValid = remember(authMethod, phoneInput, emailInput) {
        when (authMethod) {
            AuthMethod.PHONE -> SessionManager.isValidPhone(phoneInput)
            AuthMethod.EMAIL -> SessionManager.isValidEmail(emailInput)
        }
    }

    val matchingAccount = remember(authMethod, normalizedPhone, normalizedEmail, existingProfiles) {
        when (authMethod) {
            AuthMethod.PHONE -> if (normalizedPhone.isBlank()) null else existingProfiles.firstOrNull { it.phoneNumber == normalizedPhone }
            AuthMethod.EMAIL -> if (normalizedEmail.isBlank()) null else existingProfiles.firstOrNull { it.email == normalizedEmail }
        }
    }

    val isNewTeacher = isIdentifierValid && matchingAccount == null
    val selectedSubject = remember(selectedSubjectId, subjects) {
        subjects.firstOrNull { it.id == selectedSubjectId }
    }
    val subjectNameById = remember(subjects) {
        subjects.associate { it.id to it.nameAr }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(colors = listOf(BbmNavy, BbmTeal)))
                            .padding(20.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (LocalInspectionMode.current) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(BbmGold.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.School,
                                        contentDescription = "شعار تطبيق bbm-prof",
                                        tint = Color.White,
                                    )
                                }
                            } else {
                                AsyncImage(
                                    model = R.drawable.ic_bbm_icon_1798550841375,
                                    contentDescription = "شعار تطبيق bbm-prof",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(16.dp)),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "bbm-prof",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Text(
                                    text = "حساب خاص لكل أستاذ بالهاتف أو البريد الإلكتروني مع تحديد مادة التدريس",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.9f),
                                )
                            }
                        }
                    }
                }

                // Honest privacy & local account notice (Play Store compliant)
                item {
                    Surface(
                        color = Color(0xFFFAF1DF),
                        border = BorderStroke(1.dp, BbmGold.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VerifiedUser,
                                    contentDescription = null,
                                    tint = BbmGoldDark,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "حسابات محلية خاصة وآمنة",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BbmNavy,
                                    )
                                    Text(
                                        text = "يُحفظ حسابك ووثائقك على هذا الجهاز فقط دون إرسال رسائل SMS أو مشاركة رقم هاتفك أو بريدك مع أي خادم خارجي. يمكنك حذف بياناتك نهائياً في أي وقت من الإعدادات.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF5D4011),
                                    )
                                }
                            }
                            TextButton(
                                onClick = { showPrivacyDialog = true },
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .heightIn(min = 48.dp)
                                    .testTag("auth_privacy_policy_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.privacy_policy_open_button),
                                    color = BbmNavy,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                item {
                    BbmCard {
                        Text(
                            text = "اختر طريقة الدخول",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BbmNavy,
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        // Phone vs Email switcher
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AuthModeButton(
                                label = "برقم الهاتف",
                                icon = Icons.Outlined.Phone,
                                selected = authMethod == AuthMethod.PHONE,
                                onClick = {
                                    authMethod = AuthMethod.PHONE
                                    errorMessage = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_mode_phone"),
                            )
                            AuthModeButton(
                                label = "بالبريد الإلكتروني",
                                icon = Icons.Outlined.Email,
                                selected = authMethod == AuthMethod.EMAIL,
                                onClick = {
                                    authMethod = AuthMethod.EMAIL
                                    errorMessage = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_mode_email"),
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (authMethod == AuthMethod.PHONE) {
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = {
                                    phoneInput = it
                                    errorMessage = null
                                },
                                label = { Text("رقم الهاتف") },
                                placeholder = { Text("مثال: 0660123456") },
                                leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                supportingText = {
                                    if (phoneInput.isNotBlank() && normalizedPhone != phoneInput.trim()) {
                                        Text("الرقم الموحّد: $normalizedPhone")
                                    } else {
                                        Text("سيُسجَّل كحساب محلي معزول (غير مؤكد عبر SMS بعد).")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_phone_input"),
                            )
                        } else {
                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = {
                                    emailInput = it
                                    errorMessage = null
                                },
                                label = { Text("البريد الإلكتروني") },
                                placeholder = { Text("مثال: teacher@domain.dz") },
                                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                supportingText = {
                                    Text("سيُسجَّل كحساب محلي معزول مربوط بهذا البريد.")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_email_input"),
                            )
                        }

                        if (matchingAccount != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val matchedSubject = subjectNameById[matchingAccount.primarySubjectId]
                                ?: matchingAccount.assignedSubjectsCsv.ifBlank { "غير محددة" }
                            Surface(
                                color = BbmTeal.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = BbmTeal)
                                    Column {
                                        Text(
                                            text = "تم العثور على حسابك: ${matchingAccount.fullName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = BbmNavy,
                                        )
                                        Text(
                                            text = "مادة التدريس: $matchedSubject",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BbmTeal,
                                        )
                                    }
                                }
                            }
                        }

                        if (isNewTeacher) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Outlined.Info, contentDescription = null, tint = BbmTeal, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "حساب جديد — أدخل الاسم واختر مادة التدريس (مطلوب)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BbmTeal,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = {
                                    fullName = it
                                    errorMessage = null
                                },
                                label = { Text("الاسم واللقب (مطلوب)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_name_input"),
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "مادة التدريس (مطلوب) *",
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
                                    val isSelected = selectedSubjectId == subject.id
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedSubjectId = subject.id
                                            errorMessage = null
                                        },
                                        label = { Text(subject.nameAr) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BbmTeal.copy(alpha = 0.18f),
                                            selectedLabelColor = BbmNavy,
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("auth_subject_${subject.id}"),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = schoolName,
                                onValueChange = { schoolName = it },
                                label = { Text("المؤسسة التعليمية (اختياري)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = directorate,
                                onValueChange = { directorate = it },
                                label = { Text("مديرية التربية (اختياري)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                val identifier = if (authMethod == AuthMethod.PHONE) phoneInput else emailInput
                                onSignIn(
                                    authMethod,
                                    identifier,
                                    selectedSubject?.id.orEmpty(),
                                    selectedSubject?.nameAr.orEmpty(),
                                    fullName,
                                    schoolName,
                                    directorate,
                                ) { err -> errorMessage = err }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BbmNavy),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("auth_submit_button"),
                        ) {
                            Icon(
                                imageVector = if (matchingAccount != null) {
                                    Icons.AutoMirrored.Outlined.Login
                                } else {
                                    Icons.Outlined.PersonAdd
                                },
                                contentDescription = null,
                            )
                            Text(
                                text = when {
                                    matchingAccount != null -> "  الدخول إلى حسابي"
                                    isNewTeacher -> "  إنشاء حساب الأستاذ"
                                    else -> "  متابعة"
                                },
                            )
                        }
                    }
                }

                item {
                    Surface(
                        color = BbmTeal.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = BbmTeal, modifier = Modifier.size(18.dp))
                            Text(
                                text = "كل حساب يملك مساحة عمل ومراجع ومذكرات معزولة تماماً على هذا الجهاز.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BbmNavy,
                            )
                        }
                    }
                }

                if (existingProfiles.isNotEmpty()) {
                    item {
                        Text(
                            text = "الحسابات المسجلة على هذا الجهاز",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BbmNavy,
                        )
                    }
                    items(existingProfiles, key = { it.id }) { profile ->
                        val method = AuthMethod.fromName(profile.authMethod)
                        val identifier = if (method == AuthMethod.EMAIL) {
                            profile.email.orEmpty()
                        } else {
                            profile.phoneNumber.orEmpty()
                        }
                        val subjectLabel = subjectNameById[profile.primarySubjectId]
                            ?: profile.assignedSubjectsCsv.ifBlank { "غير محددة" }

                        Surface(
                            onClick = {
                                onSignIn(
                                    method,
                                    identifier,
                                    profile.primarySubjectId,
                                    subjectLabel,
                                    profile.fullName,
                                    profile.schoolName,
                                    profile.educationDirectorate,
                                ) { err -> errorMessage = err }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .testTag("quick_account_${profile.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(BbmGold.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = BbmNavy,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.fullName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BbmNavy,
                                    )
                                    Text(
                                        text = "$subjectLabel • $identifier",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (method == AuthMethod.PHONE && !profile.isPhoneVerified) {
                                        Text(
                                            text = "رقم محلي غير مؤكد برسالة SMS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BbmGoldDark,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Login,
                                    contentDescription = "دخول لحساب ${profile.fullName}",
                                    tint = BbmTeal,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }
}

@Composable
private fun AuthModeButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) BbmNavy else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, if (selected) BbmNavy else MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else BbmNavy,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else BbmNavy,
                maxLines = 1,
            )
        }
    }
}
