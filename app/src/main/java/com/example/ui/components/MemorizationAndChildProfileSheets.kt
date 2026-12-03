package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CardEvent
import com.example.data.model.CardType
import com.example.data.model.ChildNote
import com.example.data.model.ChildNoteType
import com.example.data.model.ServantBlock
import com.example.data.model.Student
import com.example.ui.theme.KamSemanticColors
import com.example.ui.theme.LocalKamExtendedColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemorizationNotesSheet(
    student: Student,
    blockName: String,
    blockAccent: Color,
    memorizationNotes: List<ChildNote>,
    alreadyHasMemorizationCardThisWeek: Boolean,
    isAdmin: Boolean,
    currentUserId: String,
    onAddMemorizationNote: (text: String, awardCard: Boolean) -> Unit,
    onToggleMemorizationCardOnly: () -> Unit,
    onDeleteNote: (ChildNote) -> Unit,
    onDismiss: () -> Unit
) {
    var noteInput by rememberSaveable(student.id) { mutableStateOf("") }
    var awardCardChecked by rememberSaveable(student.id) { mutableStateOf(!alreadyHasMemorizationCardThisWeek) }
    val timeFormatter = remember { SimpleDateFormat("dd/MM hh:mm a", Locale.getDefault()) }
    val memColor = KamSemanticColors.NotificationMemorization
    val extColors = LocalKamExtendedColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extColors.hairline),
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .testTag("memorization_notes_sheet")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(memColor.copy(alpha = 0.12f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        StudentAvatarCircle(
                            student = student,
                            blockAccent = blockAccent,
                            size = 44.dp,
                            onClick = {},
                            blockLabel = blockName
                        )
                        Column {
                            Text(
                                text = "كارت المحفوظات • ${student.name}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = blockName,
                                style = MaterialTheme.typography.labelMedium,
                                color = blockAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق")
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Highlight Card: "آخر حاجة سمّعها الطفل"
                    item(key = "last_memorized_highlight") {
                        Surface(
                            color = memColor.copy(alpha = 0.11f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, memColor.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoStories,
                                        contentDescription = null,
                                        tint = memColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "آخر حاجة سمّعها الطفل:",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = memColor
                                    )
                                }
                                if (student.lastMemorizedText.isNotBlank()) {
                                    Text(
                                        text = student.lastMemorizedText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val dateStr = if (student.lastMemorizedAtMillis > 0L) {
                                        timeFormatter.format(Date(student.lastMemorizedAtMillis))
                                    } else {
                                        ""
                                    }
                                    val meta = buildString {
                                        if (student.lastMemorizedBy.isNotBlank()) append("بواسطة ${student.lastMemorizedBy}")
                                        if (dateStr.isNotBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append(dateStr)
                                        }
                                    }
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "لم يُسجَّل تسميع لهذا الطفل بعد — اكتب أول تسميع بالأسفل.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Quick Toggle Award Card only without note OR keep switch
                    item(key = "quick_mem_card_toggle") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (alreadyHasMemorizationCardThisWeek) {
                                            "تم تسجيل كارت المحفوظات هذا الأسبوع"
                                        } else {
                                            "تسجيل كارت المحفوظات بضغطة واحدة"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${CardType.MEMORIZATION.badgeSymbol} +${CardType.MEMORIZATION.points} نقاط",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = memColor
                                    )
                                }
                                OutlinedButton(onClick = onToggleMemorizationCardOnly) {
                                    Text(
                                        text = if (alreadyHasMemorizationCardThisWeek) "إلغاء الكارت" else "منح الكارت الآن"
                                    )
                                }
                            }
                        }
                    }

                    // Composer for new Memorization Note
                    item(key = "memorization_composer") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = noteInput,
                                onValueChange = { noteInput = it.take(ChildNote.MAX_TEXT_LENGTH) },
                                label = { Text("اكتب ما سمّعه الطفل الآن أو ملاحظة...") },
                                placeholder = { Text("مثال: مزمور ٢٣ كامل مع الشرح") },
                                maxLines = 4,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("memorization_note_input")
                            )
                            if (!alreadyHasMemorizationCardThisWeek) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "منح كارت المحفوظات مع الحفظ (+${CardType.MEMORIZATION.points})",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = awardCardChecked,
                                        onCheckedChange = { awardCardChecked = it }
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    if (noteInput.trim().isNotBlank()) {
                                        onAddMemorizationNote(noteInput.trim(), !alreadyHasMemorizationCardThisWeek && awardCardChecked)
                                        noteInput = ""
                                    }
                                },
                                enabled = noteInput.trim().isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = memColor,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("save_memorization_note_button")
                            ) {
                                Text("حفظ ملاحظة المحفوظات وإرسالها للجروب", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    item(key = "memorization_history_header") {
                        Text(
                            text = "سجل ملاحظات المحفوظات (${memorizationNotes.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    if (memorizationNotes.isEmpty()) {
                        item(key = "memorization_history_empty") {
                            Text(
                                text = "لا توجد ملاحظات تسميع سابقة لهذا الطفل.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(memorizationNotes, key = { it.id }) { note ->
                            val dateStr = remember(note.effectiveTimestampMillis) {
                                if (note.effectiveTimestampMillis > 0L) {
                                    timeFormatter.format(Date(note.effectiveTimestampMillis))
                                } else {
                                    "الآن"
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, memColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = note.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${note.authorName} • $dateStr",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isAdmin || note.authorUid == currentUserId) {
                                        IconButton(onClick = { onDeleteNote(note) }) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "حذف الملاحظة",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChildProfileFullSheet(
    student: Student,
    blocks: List<ServantBlock>,
    resolvedServantName: (ServantBlock) -> String,
    monthKey: String,
    monthPoints: Long,
    leaderboardRank: Int?,
    totalStudentsCount: Int,
    events: List<CardEvent>,
    comments: List<ChildNote>,
    isAdmin: Boolean,
    currentUserId: String,
    canServantUndoOwnEvents: Boolean,
    lockStudentTransfer: Boolean = false,
    onDismiss: () -> Unit,
    onSaveEdits: (
        newName: String,
        newNumber: Int,
        newBlockId: String,
        newPhoneNumber: String,
        newWhatsappNumber: String,
        newPersonalNote: String,
        newWearingTunic: Boolean
    ) -> Unit,
    onDeleteStudent: () -> Unit,
    onUndoCardEvent: (CardEvent) -> Unit,
    onOpenPhotoPickerDialog: () -> Unit,
    onUpdateStudentAvatar: (String) -> Unit,
    onAddChildComment: (String) -> Unit,
    onDeleteNote: (ChildNote) -> Unit,
    onOpenMemorizationSheet: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val canChangePositionOrBlock = !lockStudentTransfer
    var isEditing by rememberSaveable(student.id) { mutableStateOf(false) }
    var editedName by rememberSaveable(student.id) { mutableStateOf(student.name) }
    var editedNumber by rememberSaveable(student.id) { mutableStateOf(student.studentNumber.toString()) }
    var editedBlockId by rememberSaveable(student.id) { mutableStateOf(student.blockId) }
    var editedPhoneNumber by rememberSaveable(student.id) { mutableStateOf(student.phoneNumber) }
    var editedWhatsappNumber by rememberSaveable(student.id) { mutableStateOf(student.whatsappNumber) }
    var editedPersonalNote by rememberSaveable(student.id) { mutableStateOf(student.personalNote) }
    var editedWearingTunic by rememberSaveable(student.id) { mutableStateOf(student.wearingTunic) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var commentInput by rememberSaveable(student.id) { mutableStateOf("") }

    // Sync draft fields from student ONLY when not actively editing so live Firestore snapshots never interrupt typing
    LaunchedEffect(
        student.id,
        student.name,
        student.studentNumber,
        student.blockId,
        student.phoneNumber,
        student.whatsappNumber,
        student.personalNote,
        student.wearingTunic,
        isEditing
    ) {
        if (!isEditing) {
            editedName = student.name
            editedNumber = student.studentNumber.toString()
            editedBlockId = student.blockId
            editedPhoneNumber = student.phoneNumber
            editedWhatsappNumber = student.whatsappNumber
            editedPersonalNote = student.personalNote
            editedWearingTunic = student.wearingTunic
        }
    }

    fun launchDirectCall(rawPhone: String) {
        val clean = com.example.data.model.PhoneNumberFormatHelper.normalizeDigits(rawPhone).trim()
        if (clean.isBlank()) return
        runCatching {
            val intent = android.content.Intent(
                android.content.Intent.ACTION_DIAL,
                android.net.Uri.parse("tel:$clean")
            ).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            android.widget.Toast.makeText(context, "تعذر فتح تطبيق الاتصال", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun launchWhatsAppChat(rawWhatsapp: String) {
        val formatted = com.example.data.model.PhoneNumberFormatHelper.toInternationalPhone(rawWhatsapp)
        val digits = com.example.data.model.PhoneNumberFormatHelper.toWhatsAppDigits(
            formatted.ifBlank { rawWhatsapp }
        )
        if (digits.isBlank()) return
        runCatching {
            val intent = android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("https://wa.me/$digits")
            ).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            android.widget.Toast.makeText(context, "تعذر فتح تطبيق واتساب", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val timeFormatter = remember { SimpleDateFormat("dd/MM hh:mm a", Locale.getDefault()) }
    val ownerBlock = blocks.firstOrNull { it.id == student.blockId }
    val blockAccent = if (ownerBlock != null) {
        KamSemanticColors.blockColor(ownerBlock.colorHex)
    } else {
        KamSemanticColors.unassignedBlock
    }
    val blockLabel = ownerBlock?.let { "بلوك ${resolvedServantName(it)}" } ?: "بدون بلوك"
    val extColors = LocalKamExtendedColors.current
    val tunicGoldColor = Color(0xFFD97706)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extColors.hairline),
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .testTag("child_profile_full_sheet")
        ) {
            val profileListState = rememberLazyListState()
            LaunchedEffect(isEditing) {
                if (isEditing) {
                    profileListState.scrollToItem(0)
                }
            }

            fun saveCurrentStudentEdits() {
                val cleanName = editedName.trim()
                if (cleanName.isNotEmpty()) {
                    val num = (editedNumber.toIntOrNull() ?: student.studentNumber.toInt())
                        .coerceIn(1, 2000)
                    onSaveEdits(
                        cleanName,
                        num,
                        editedBlockId,
                        editedPhoneNumber.trim(),
                        editedWhatsappNumber.trim(),
                        editedPersonalNote.trim(),
                        editedWearingTunic
                    )
                    isEditing = false
                }
            }

            fun cancelCurrentStudentEdits() {
                editedName = student.name
                editedNumber = student.studentNumber.toString()
                editedBlockId = student.blockId
                editedPhoneNumber = student.phoneNumber
                editedWhatsappNumber = student.whatsappNumber
                editedPersonalNote = student.personalNote
                editedWearingTunic = student.wearingTunic
                isEditing = false
            }

            val cleanDraftName = editedName.trim()
            val parsedDraftNum = (editedNumber.toIntOrNull() ?: student.studentNumber.toInt()).coerceIn(1, 2000)
            val hasUnsavedChanges = isEditing && cleanDraftName.isNotEmpty() && (
                cleanDraftName != student.name.trim() ||
                    parsedDraftNum != student.studentNumber.toInt() ||
                    editedBlockId != student.blockId ||
                    editedPhoneNumber.trim() != student.phoneNumber.trim() ||
                    editedWhatsappNumber.trim() != student.whatsappNumber.trim() ||
                    editedPersonalNote.trim() != student.personalNote.trim() ||
                    editedWearingTunic != student.wearingTunic
                )

            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Spacious Scale-Safe 2-Line Header:
                // Line 1: Photo (46.dp, taps to change photo from inside profile) + Full Student Name (never squeezed) + Close button
                // Line 2: #Number + Block Badge + Tunic Badge on the right, Edit & Delete pills on the left
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(blockAccent.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                StudentAvatarCircle(
                                    student = student,
                                    blockAccent = blockAccent,
                                    size = 46.dp,
                                    onClick = onOpenPhotoPickerDialog,
                                    testTag = "details_dialog_student_avatar_${student.id}",
                                    blockLabel = blockLabel
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.size(17.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "📷",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                            Text(
                                text = student.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "#${student.studentNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                color = blockAccent.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, blockAccent)
                            ) {
                                Text(
                                    text = blockLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            if (student.wearingTunic) {
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, tunicGoldColor)
                                ) {
                                    Text(
                                        text = "🥼 لابس تونية",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = tunicGoldColor,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val activeEditButtonColor = when {
                                hasUnsavedChanges -> extColors.onlineGreen
                                isEditing -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            }
                            val activeEditBorderColor = when {
                                hasUnsavedChanges -> extColors.onlineGreen
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            }
                            val activeEditContentColor = when {
                                hasUnsavedChanges -> Color.White
                                isEditing -> MaterialTheme.colorScheme.onPrimary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = activeEditButtonColor,
                                border = BorderStroke(1.dp, activeEditBorderColor),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        when {
                                            !isEditing -> isEditing = true
                                            hasUnsavedChanges -> saveCurrentStudentEdits()
                                            else -> cancelCurrentStudentEdits()
                                        }
                                    }
                                    .testTag("toggle_edit_student_profile_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (hasUnsavedChanges) Icons.Default.Check else Icons.Default.Edit,
                                        contentDescription = "تعديل بيانات الطفل",
                                        tint = activeEditContentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = when {
                                            !isEditing -> "تعديل"
                                            hasUnsavedChanges -> "حفظ التعديلات"
                                            else -> "إغلاق التعديل"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = activeEditContentColor,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (isAdmin) {
                                IconButton(
                                    onClick = { showDeleteConfirm = true },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("admin_delete_student_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "حذف الطفل",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                LazyColumn(
                    state = profileListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 2. FULL PROFILE EDITING SECTION AT THE VERY TOP
                    if (isEditing) {
                        item(key = "edit_section") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "✏️ تعديل بيانات الطفل",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (hasUnsavedChanges) {
                                            Text(
                                                text = "اضغط «حفظ التعديلات» بالأعلى للحفظ",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extColors.onlineGreen,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = editedName,
                                            onValueChange = { if (it.length <= 100) editedName = it },
                                            label = { Text("اسم الطفل", maxLines = 1) },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(2.2f)
                                                .testTag("edit_student_name_input")
                                        )
                                        OutlinedTextField(
                                            value = editedNumber,
                                            onValueChange = { raw ->
                                                if (canChangePositionOrBlock) {
                                                    val digits = raw.filter { ch -> ch.isDigit() }.take(4)
                                                    editedNumber = digits
                                                }
                                            },
                                            enabled = canChangePositionOrBlock,
                                            readOnly = !canChangePositionOrBlock,
                                            label = { Text("الرقم #", maxLines = 1) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(0.95f)
                                                .testTag("edit_student_number_input")
                                        )
                                    }

                                    OutlinedTextField(
                                        value = editedPhoneNumber,
                                        onValueChange = { if (it.length <= 32) editedPhoneNumber = it },
                                        label = {
                                            Text(
                                                text = "📞 رقم الموبايل للاتصال",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        placeholder = { Text("مثال: 012XXXXXXXX") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("edit_student_phone_input")
                                    )

                                    OutlinedTextField(
                                        value = editedWhatsappNumber,
                                        onValueChange = { if (it.length <= 32) editedWhatsappNumber = it },
                                        label = {
                                            Text(
                                                text = "💬 رقم الواتساب (أو اتركه فارغاً)",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        placeholder = { Text("مثال: 010XXXXXXXX") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("edit_student_whatsapp_input")
                                    )

                                    OutlinedTextField(
                                        value = editedPersonalNote,
                                        onValueChange = { if (it.length <= 500) editedPersonalNote = it },
                                        label = {
                                            Text(
                                                text = "📌 ملحوظة الطفل الشخصية",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        placeholder = { Text("اكتب ملحوظة شخصية ثابتة عن الطفل...") },
                                        maxLines = 2,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("edit_student_personal_note_input")
                                    )

                                    // Tunic Switch inside Edit Mode
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, if (editedWearingTunic) tunicGoldColor else extColors.hairline),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 3.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "🥼 الطفل لابس تونية (جلابية بيضاء)",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Switch(
                                                checked = editedWearingTunic,
                                                onCheckedChange = { editedWearingTunic = it }
                                            )
                                        }
                                    }

                                    // Block / Group Position Picker (Compact)
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "البلوك (مكان الطفل في المجموعات):",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (!canChangePositionOrBlock) {
                                            Text(
                                                text = "🔒 نقل الطفل أو تغيير رقمه مقفول حالياً بقرار أمين المجموعة",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            blocks.forEach { blk ->
                                                val blkColor = KamSemanticColors.blockColor(blk.colorHex)
                                                val isPicked = editedBlockId == blk.id
                                                Surface(
                                                    shape = RoundedCornerShape(9.dp),
                                                    color = if (isPicked) blkColor.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surface,
                                                    border = BorderStroke(
                                                        width = if (isPicked) 1.5.dp else 1.dp,
                                                        color = if (isPicked) blkColor else extColors.hairline
                                                    ),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .clickable(enabled = canChangePositionOrBlock) { editedBlockId = blk.id }
                                                        .testTag("edit_student_block_option_${blk.id}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(blkColor)
                                                        )
                                                        Text(
                                                            text = "${if (isPicked) "✓ " else ""}${resolvedServantName(blk)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = if (isPicked) FontWeight.ExtraBold else FontWeight.Medium,
                                                            color = if (isPicked) blkColor else MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }
                                            val isUnassignedPicked = editedBlockId.isBlank()
                                            val unassignedColor = KamSemanticColors.unassignedBlock
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (isUnassignedPicked) unassignedColor.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(
                                                    width = if (isUnassignedPicked) 1.5.dp else 1.dp,
                                                    color = if (isUnassignedPicked) unassignedColor else extColors.hairline
                                                ),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .clickable(enabled = canChangePositionOrBlock) { editedBlockId = "" }
                                                    .testTag("edit_student_block_option_unassigned")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(unassignedColor)
                                                    )
                                                    Text(
                                                        text = "${if (isUnassignedPicked) "✓ " else ""}بدون بلوك",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (isUnassignedPicked) FontWeight.ExtraBold else FontWeight.Medium,
                                                        color = if (isUnassignedPicked) unassignedColor else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. TOP CONTACT & TUNIC SECTION: Phone Number (1-tap Call) + WhatsApp Number (1-tap WhatsApp) + White Tunic Toggle Button
                    item(key = "top_contact_and_tunic_section") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, extColors.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Phone Number Row (Directly under #Number) -> 1-tap Call
                                val hasPhone = student.phoneNumber.isNotBlank()
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (hasPhone) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (hasPhone) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else extColors.hairline
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            if (hasPhone) {
                                                launchDirectCall(student.phoneNumber)
                                            } else {
                                                isEditing = true
                                            }
                                        }
                                        .testTag("profile_phone_call_row")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 9.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(text = "📞", style = MaterialTheme.typography.bodyMedium)
                                            Column {
                                                Text(
                                                    text = "رقم الهاتف (اتصال مباشر)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = student.phoneNumber.ifBlank { "اضغط لإضافة رقم موبايل الطفل" },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (hasPhone) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            }
                                        }
                                        Surface(
                                            color = if (hasPhone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(7.dp)
                                        ) {
                                            Text(
                                                text = if (hasPhone) "اتصال الآن" else "+ إضافة",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (hasPhone) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }

                                // WhatsApp Number Row (Directly under Phone Number) -> 1-tap WhatsApp
                                val effectiveWhatsapp = student.whatsappNumber.ifBlank { student.phoneNumber }
                                val hasWhatsapp = effectiveWhatsapp.isNotBlank()
                                val whatsappGreen = extColors.onlineGreen
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (hasWhatsapp) {
                                        whatsappGreen.copy(alpha = 0.12f)
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (hasWhatsapp) whatsappGreen.copy(alpha = 0.5f) else extColors.hairline
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            if (hasWhatsapp) {
                                                launchWhatsAppChat(effectiveWhatsapp)
                                            } else {
                                                isEditing = true
                                            }
                                        }
                                        .testTag("profile_whatsapp_row")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 9.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(text = "💬", style = MaterialTheme.typography.bodyMedium)
                                            Column {
                                                Text(
                                                    text = "رقم الواتساب",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = when {
                                                        student.whatsappNumber.isNotBlank() -> student.whatsappNumber
                                                        student.phoneNumber.isNotBlank() -> "${student.phoneNumber} (نفس الهاتف)"
                                                        else -> "اضغط لإضافة رقم واتساب"
                                                    },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (hasWhatsapp) {
                                                        whatsappGreen
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            }
                                        }
                                        Surface(
                                            color = if (hasWhatsapp) whatsappGreen else MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(7.dp)
                                        ) {
                                            Text(
                                                text = if (hasWhatsapp) "فتح واتساب" else "+ إضافة",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (hasWhatsapp) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }

                                // White Tunic / Galabeya Toggle Button (زرار التونية / الجلابية البيضاء)
                                val isTunicActive = student.wearingTunic
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isTunicActive) {
                                        Color.White.copy(alpha = 0.95f)
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                                    },
                                    border = BorderStroke(
                                        width = if (isTunicActive) 1.5.dp else 1.dp,
                                        color = if (isTunicActive) tunicGoldColor else extColors.hairline
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            val toggled = !student.wearingTunic
                                            editedWearingTunic = toggled
                                            onSaveEdits(
                                                student.name,
                                                student.studentNumber.toInt(),
                                                student.blockId,
                                                student.phoneNumber,
                                                student.whatsappNumber,
                                                student.personalNote,
                                                toggled
                                            )
                                        }
                                        .testTag("profile_toggle_tunic_button")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 9.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (isTunicActive) tunicGoldColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                                border = BorderStroke(1.dp, if (isTunicActive) tunicGoldColor else extColors.hairline),
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(text = "🥼", style = MaterialTheme.typography.bodyMedium)
                                                }
                                            }
                                            Column {
                                                Text(
                                                    text = if (isTunicActive) {
                                                        "الطفل لابس تونية (جلابية بيضاء) ✓"
                                                    } else {
                                                        "زرار التونية (الجلابية البيضاء)"
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isTunicActive) Color(0xFF92400E) else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = if (isTunicActive) {
                                                        "يظهر آخر الطابور في السحب السريع بعد كارت التونية وبجواره علامة 🥼 في الرسائل"
                                                    } else {
                                                        "اضغط لتحديد أن الطفل لابس تونية ليكون في مجموعة التونية آخر السحب السريع"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isTunicActive) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Surface(
                                            color = if (isTunicActive) tunicGoldColor else MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(7.dp)
                                        ) {
                                            Text(
                                                text = if (isTunicActive) "لابس 🥼" else "تفعيل",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isTunicActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. TOP PERSONAL NOTE SECTION (ملحوظة الطفل الشخصية فوق — منفصلة تماماً عن ملحوظات كارت المحفوظات اللي تحت)
                    item(key = "top_personal_note_section") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isEditing = true }
                                .testTag("profile_personal_note_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "📌 ملحوظة الطفل الشخصية (ثابتة في البروفايل):",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = student.personalNote.ifBlank {
                                            "لا توجد ملحوظة شخصية مضافة — اضغط هنا أو على زر التعديل ✏️ لإضافة ملحوظة خاصة بالطفل"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (student.personalNote.isNotBlank()) FontWeight.Bold else FontWeight.Normal,
                                        color = if (student.personalNote.isNotBlank()) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "تعديل الملحوظة الشخصية",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    // 5. BOTTOM SECTION: Compact Monthly Summary + Memorization Card (كارت المحفوظات بالأسفل منفصل عن الملحوظة الشخصية)
                    item(key = "monthly_summary_and_memorization_card") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "ملخص $monthKey:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "$monthPoints نقطة • ${events.size} كارت",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (leaderboardRank != null && totalStudentsCount > 0) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "الترتيب #$leaderboardRank/$totalStudentsCount",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    color = KamSemanticColors.NotificationMemorization.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, KamSemanticColors.NotificationMemorization.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onOpenMemorizationSheet)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "📖 ملحوظات كارت المحفوظات (آخر تسميع):",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = KamSemanticColors.NotificationMemorization
                                            )
                                            Text(
                                                text = student.lastMemorizedText.ifBlank { "اضغط لتسجيل تسميع أو فتح سجل كارت المحفوظات" },
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Surface(
                                            color = KamSemanticColors.NotificationMemorization,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "فتح المحفوظات",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Compact Card History Section
                    item(key = "card_history_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "سجل الكروت التفصيلي (${events.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    if (events.isEmpty()) {
                        item(key = "card_history_empty") {
                            Text(
                                text = "لا توجد كروت مسجلة لهذا الطفل في شهر $monthKey.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(events, key = { it.id }) { evt ->
                            val cardType = CardType.fromId(evt.cardType)
                            val canUndoThis = isAdmin || (canServantUndoOwnEvents && evt.servantId == currentUserId)
                            val dateStr = evt.createdAt?.toDate()?.let { timeFormatter.format(it) } ?: "الآن"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${cardType?.badgeSymbol.orEmpty()} ${cardType?.arabicTitle ?: evt.cardType} (+${evt.points})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "بواسطة: ${evt.servantName} • $dateStr",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (canUndoThis) {
                                    IconButton(
                                        onClick = { onUndoCardEvent(evt) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = "إلغاء الكارت",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "comments_divider") { HorizontalDivider() }

                    // 7. Compact Servant Comments Section + Inline Composer
                    item(key = "child_comments_header_and_composer") {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Comment,
                                    contentDescription = null,
                                    tint = KamSemanticColors.NotificationChildComment,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "تعليقات الخدّام اليومية (${comments.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = commentInput,
                                    onValueChange = { commentInput = it.take(ChildNote.MAX_TEXT_LENGTH) },
                                    placeholder = { Text("أضف تعليقاً سريعاً...", style = MaterialTheme.typography.labelMedium) },
                                    maxLines = 2,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_child_comment_input")
                                )
                                Button(
                                    onClick = {
                                        if (commentInput.trim().isNotBlank()) {
                                            onAddChildComment(commentInput.trim())
                                            commentInput = ""
                                        }
                                    },
                                    enabled = commentInput.trim().isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KamSemanticColors.NotificationChildComment,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .testTag("profile_send_comment_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "إرسال التعليق",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (comments.isEmpty()) {
                        item(key = "child_comments_empty") {
                            Text(
                                text = "لا توجد تعليقات مضافة لهذا الطفل بعد.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(comments, key = { it.id }) { comment ->
                            val dateStr = remember(comment.effectiveTimestampMillis) {
                                if (comment.effectiveTimestampMillis > 0L) {
                                    timeFormatter.format(Date(comment.effectiveTimestampMillis))
                                } else {
                                    "الآن"
                                }
                            }
                            Surface(
                                color = KamSemanticColors.NotificationChildComment.copy(alpha = 0.09f),
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, KamSemanticColors.NotificationChildComment.copy(alpha = 0.32f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = comment.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${comment.authorName} • $dateStr",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isAdmin || comment.authorUid == currentUserId) {
                                        IconButton(
                                            onClick = { onDeleteNote(comment) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "حذف التعليق",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "album_divider") { HorizontalDivider() }

                    // 8. Photo Album
                    item(key = "photo_album") {
                        StudentPhotoAlbumSection(
                            student = student,
                            isAdmin = isAdmin,
                            onUpdatePackedAvatarField = onUpdateStudentAvatar
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("تأكيد حذف الطفل", fontWeight = FontWeight.ExtraBold) },
            text = { Text("هل أنت متأكد من حذف '${student.name}' نهائياً من المجموعة؟") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteStudent()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("حذف نهائي")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

