package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageType
import com.example.data.model.ChildNote
import com.example.data.model.ChildNoteType
import com.example.data.model.NotificationCategory
import com.example.data.model.SaturdayCalendarHelper
import com.example.data.model.Student
import com.example.data.model.VisitationStatus
import com.example.data.repository.ChatRepository
import com.example.ui.components.StudentAvatarImageHelper
import com.example.ui.theme.KamBackgroundDark
import com.example.ui.theme.KamPrimaryContainerDark
import com.example.ui.theme.KamSemanticColors
import com.example.ui.theme.KamSurfaceDark
import com.example.ui.theme.LocalKamExtendedColors
import com.example.ui.viewmodel.KamScreenState
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val visitationIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private data class VisitationSwipeDecision(
    val student: Student,
    val status: VisitationStatus?,
    val noteText: String,
    val isSkipped: Boolean = false
)

private fun formatMergedVisitationSystemMessage(
    weekKey: String,
    servantName: String,
    scopeLabel: String,
    decisions: List<VisitationSwipeDecision>,
    allBlockStudents: List<Student> = emptyList()
): String {
    if (decisions.isEmpty()) return ""
    // Keep latest decision per student while preserving chronological / numeric clarity
    val latestByStudentId = LinkedHashMap<String, VisitationSwipeDecision>()
    for (d in decisions) {
        if (d.student.id.isNotBlank()) {
            latestByStudentId[d.student.id] = d
        }
    }
    if (latestByStudentId.isEmpty()) return ""

    for (stu in allBlockStudents) {
        if (stu.id.isNotBlank() && !latestByStudentId.containsKey(stu.id)) {
            latestByStudentId[stu.id] = VisitationSwipeDecision(
                student = stu,
                status = null,
                noteText = "",
                isSkipped = true
            )
        }
    }

    fun clean(raw: String): String =
        raw.replace("|", " ").replace("\n", " ").replace("\r", " ").trim()

    val visitedList = latestByStudentId.values
        .filter { !it.isSkipped && it.status == VisitationStatus.VISITED }
        .sortedBy { it.student.studentNumber }
    val followupList = latestByStudentId.values
        .filter { !it.isSkipped && it.status == VisitationStatus.FOLLOWUP }
        .sortedBy { it.student.studentNumber }
    val notVisitedList = latestByStudentId.values
        .filter { it.isSkipped || it.status == null }
        .sortedBy { it.student.studentNumber }

    val safeServant = clean(servantName).ifBlank { "خادم" }
    val safeScope = clean(scopeLabel)
    val summaryParts = buildList {
        if (visitedList.isNotEmpty()) add("تم افتقاده: ${visitedList.size}")
        if (followupList.isNotEmpty()) add("مشكلة/متابعة: ${followupList.size}")
        if (notVisitedList.isNotEmpty()) add("لم يتم افتقاده: ${notVisitedList.size}")
    }

    val sb = StringBuilder()
    sb.append(ChatMessage.VISITATION_REPORT_V1_PREFIX).append('\n')
    sb.append("🏠 تقرير الافتقاد (بواسطة ").append(safeServant).append(")")
    if (summaryParts.isNotEmpty()) {
        sb.append(" — ").append(summaryParts.joinToString(" | "))
    }
    if (weekKey.isNotBlank()) {
        sb.append('\n').append("W|").append(clean(weekKey))
    }
    sb.append('\n').append("S|").append(safeServant)
    if (safeScope.isNotBlank()) {
        sb.append('\n').append("B|").append(safeScope)
    }

    val maxLen = ChatMessage.MAX_SYSTEM_TEXT_LENGTH
    // Prioritize problem/follow-up & not-visited entries, while reserving ample space for visited names
    val issueLines = buildList {
        for (item in followupList) {
            val defaultFollowup = "يحتاج متابعة وافتقاد خلال الأسبوع 🔔"
            val customNote = clean(item.noteText).let { if (it == defaultFollowup) "" else it }.take(120)
            add("\nF|${clean(item.student.id)}|${item.student.studentNumber}|${clean(item.student.name)}|$customNote")
        }
        for (item in notVisitedList) {
            add("\nU|${clean(item.student.id)}|${item.student.studentNumber}|${clean(item.student.name)}")
        }
    }
    val visitedLines = visitedList.map { item ->
        "\nV|${clean(item.student.id)}|${item.student.studentNumber}|${clean(item.student.name)}"
    }

    val issueTotalLen = issueLines.sumOf { it.length }.coerceAtMost(maxLen / 2)
    val visitedBudget = (maxLen - issueTotalLen).coerceAtLeast(800)

    for (line in visitedLines) {
        if (sb.length + line.length <= visitedBudget) {
            sb.append(line)
        }
    }
    for (line in issueLines) {
        if (sb.length + line.length <= maxLen) {
            sb.append(line)
        }
    }
    return sb.toString().take(maxLen)
}

@Composable
fun VisitationSwipeScreen(
    state: KamScreenState,
    currentUserId: String,
    onRecordVisitation: (student: Student, status: VisitationStatus, noteText: String, notifyGroup: Boolean) -> Unit,
    onUpdateStudent: (student: Student, newName: String, newNumber: Int, newBlockId: String) -> Unit = { _, _, _, _ -> },
    onDeleteNote: (ChildNote) -> Unit = {},
    initialScopeRequest: String? = null,
    onConsumeInitialScopeRequest: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Filter to children belonging to the current servant's block(s),
    // with an optional block selector for the Admin so the Admin can inspect any block or all blocks.
    val ownBlocks = remember(state.blocks, currentUserId) {
        state.blocks.filter { it.servantId == currentUserId }
    }
    var selectedAdminBlockFilter by rememberSaveable(state.isAdmin) {
        mutableStateOf("OWN") // "OWN", "ALL", or specific block.id
    }

    val activeBlocks = remember(state.blocks, ownBlocks, state.isAdmin, selectedAdminBlockFilter) {
        if (!state.isAdmin) {
            ownBlocks
        } else {
            when (selectedAdminBlockFilter) {
                "ALL" -> state.blocks
                "OWN" -> if (ownBlocks.isNotEmpty()) ownBlocks else state.blocks
                else -> state.blocks.filter { it.id == selectedAdminBlockFilter }.ifEmpty {
                    if (ownBlocks.isNotEmpty()) ownBlocks else state.blocks
                }
            }
        }
    }

    val activeBlockIds = remember(activeBlocks) {
        activeBlocks.map { it.id }.toSet()
    }
    val blockStudents = remember(state.students, activeBlockIds) {
        state.students
            .filter { it.blockId.isNotBlank() && it.blockId in activeBlockIds }
            .sortedBy { it.studentNumber }
    }

    val groupId = state.group?.inviteCode?.ifBlank { state.group.id }.orEmpty()
    val memberUids = remember(state.group, currentUserId) {
        (state.group?.memberUids.orEmpty() + currentUserId).filter { it.isNotBlank() }.distinct()
    }
    val activeWeekKey = remember(state.selectedWeekKey) {
        state.selectedWeekKey?.takeIf { it.isNotBlank() } ?: SaturdayCalendarHelper.currentWeekKey()
    }
    val servantDisplayName = remember(state.blocks, state.userProfile, currentUserId) {
        state.blocks.firstOrNull { it.servantId == currentUserId }?.servantName?.takeIf { it.isNotBlank() }
            ?: state.userProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: "خادم"
    }
    val firestoreDb = remember(context) {
        val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
        require(databaseId.isNotBlank()) { "Missing firestore_database_id string resource" }
        FirebaseFirestore.getInstance(databaseId)
    }
    val chatRepository = remember(firestoreDb) { ChatRepository(firestoreDb) }
    val liveReportMutex = remember { Mutex() }
    var liveVisitationMsgId by rememberSaveable(groupId, activeBlockIds.toString()) {
        mutableStateOf<String?>(null)
    }

    val sessionDecisions = remember { mutableStateListOf<VisitationSwipeDecision>() }
    val skippedStudentIds = remember { mutableStateListOf<String>() }
    val deletedCurrentWeekStudentIds = remember { mutableStateListOf<String>() }
    var showSummaryView by rememberSaveable(activeBlockIds.toString()) {
        mutableStateOf(false)
    }
    var resumeFollowupMode by rememberSaveable(activeBlockIds.toString()) {
        mutableStateOf(false)
    }

    val visitationNotes = remember(state.childNotes, blockStudents) {
        val ownStudentIds = blockStudents.map { it.id }.toSet()
        state.childNotes.filter { note ->
            note.noteType == ChildNoteType.VISITATION && note.studentId in ownStudentIds
        }
    }

    // Active week recorded decisions (persisted in state.childNotes for activeWeekKey + current session decisions)
    val recordedDecisionsByStudentId = remember(
        visitationNotes,
        activeWeekKey,
        sessionDecisions.toList(),
        deletedCurrentWeekStudentIds.toList(),
        blockStudents
    ) {
        val studentById = blockStudents.associateBy { it.id }
        val map = LinkedHashMap<String, VisitationSwipeDecision>()
        // Oldest to newest from persisted activeWeekKey notes
        visitationNotes
            .filter { note ->
                note.studentId !in deletedCurrentWeekStudentIds &&
                    (note.effectiveTimeMillis <= 0L ||
                        SaturdayCalendarHelper.currentWeekKey(
                            java.util.Calendar.getInstance().apply { timeInMillis = note.effectiveTimeMillis }
                        ) == activeWeekKey)
            }
            .sortedBy { it.effectiveTimeMillis }
            .forEach { note ->
                val stu = studentById[note.studentId] ?: return@forEach
                val st = VisitationStatus.fromId(note.status)
                map[stu.id] = VisitationSwipeDecision(
                    student = stu,
                    status = st,
                    noteText = note.text,
                    isSkipped = false
                )
            }
        // Session decisions override
        sessionDecisions.forEach { dec ->
            if (!dec.isSkipped && dec.status != null && dec.student.id !in deletedCurrentWeekStudentIds) {
                map[dec.student.id] = dec
            }
        }
        map
    }

    // Remaining queue: unrecorded students (or follow-up students when resumeFollowupMode is active),
    // with skipped students wrapped around to the end of the group!
    val remainingStudentsQueue = remember(
        blockStudents,
        recordedDecisionsByStudentId,
        skippedStudentIds.toList(),
        resumeFollowupMode
    ) {
        val uncompleted = blockStudents.filter { stu ->
            val rec = recordedDecisionsByStudentId[stu.id]
            rec == null || (resumeFollowupMode && rec.status == VisitationStatus.FOLLOWUP)
        }
        val (skipped, notSkipped) = uncompleted.partition { it.id in skippedStudentIds }
        val skippedOrderMap = skippedStudentIds.withIndex().associate { it.value to it.index }
        notSkipped + skipped.sortedBy { skippedOrderMap[it.id] ?: Int.MAX_VALUE }
    }

    // Handle external "▶️ استكمال المهمة" request from group chat report
    LaunchedEffect(initialScopeRequest, state.blocks, blockStudents.size) {
        val reqScope = initialScopeRequest ?: return@LaunchedEffect
        if (state.isAdmin && reqScope.isNotBlank()) {
            val matchedBlock = state.blocks.firstOrNull { blk ->
                blk.servantName.isNotBlank() && reqScope.contains(blk.servantName)
            }
            if (matchedBlock != null) {
                selectedAdminBlockFilter = matchedBlock.id
            }
        }
        val hasUnrecorded = blockStudents.any { !recordedDecisionsByStudentId.containsKey(it.id) }
        resumeFollowupMode = !hasUnrecorded && blockStudents.any {
            recordedDecisionsByStudentId[it.id]?.status == VisitationStatus.FOLLOWUP
        }
        showSummaryView = false
        onConsumeInitialScopeRequest()
    }

    fun syncLiveVisitationGroupReport() {
        if (groupId.isBlank()) return
        val combinedDecisions = buildList {
            addAll(recordedDecisionsByStudentId.values)
            addAll(sessionDecisions.filter { it.isSkipped && !recordedDecisionsByStudentId.containsKey(it.student.id) })
        }
        if (combinedDecisions.isEmpty()) return
        val scopeLabel = activeBlocks.joinToString(" • ") { it.servantName }
        val reportText = formatMergedVisitationSystemMessage(
            weekKey = activeWeekKey,
            servantName = servantDisplayName,
            scopeLabel = scopeLabel,
            decisions = combinedDecisions,
            allBlockStudents = blockStudents
        )
        if (reportText.isBlank()) return
        val targetGroupId = groupId
        val targetMembers = memberUids
        val targetSenderName = servantDisplayName
        visitationIoScope.launch {
            liveReportMutex.withLock {
                val existingId = liveVisitationMsgId
                if (existingId.isNullOrBlank()) {
                    val sent = chatRepository.sendGroupMessage(
                        groupId = targetGroupId,
                        senderName = targetSenderName,
                        text = reportText,
                        memberUids = targetMembers,
                        type = ChatMessageType.SYSTEM,
                        notificationCategory = NotificationCategory.VISITATION.id,
                        waitForServerAck = false
                    )
                    sent.onSuccess { createdMsg ->
                        liveVisitationMsgId = createdMsg.id
                    }
                } else {
                    chatRepository.updateGroupSystemMessageText(
                        groupId = targetGroupId,
                        messageId = existingId,
                        newText = reportText,
                        waitForServerAck = false
                    )
                }
            }
        }
    }

    // Preload ONLY visible child + next 1 child (Smart Local Images Rule)
    val upcomingStudents = remember(remainingStudentsQueue) {
        remainingStudentsQueue.take(2)
    }
    LaunchedEffect(upcomingStudents) {
        if (upcomingStudents.isNotEmpty()) {
            StudentAvatarImageHelper.preloadNextAttendancePhotosAsync(
                context = context,
                upcomingStudents = upcomingStudents,
                count = 2
            )
        }
    }

    var noteDialogStudent by remember { mutableStateOf<Student?>(null) }
    var noteDraftText by remember { mutableStateOf("") }
    var noteSelectedStatus by remember { mutableStateOf(VisitationStatus.VISITED) }
    var editNameStudent by remember { mutableStateOf<Student?>(null) }
    var editNameDraft by remember { mutableStateOf("") }

    val visitedCount = recordedDecisionsByStudentId.values.count { it.status == VisitationStatus.VISITED }
    val followupCount = recordedDecisionsByStudentId.values.count { it.status == VisitationStatus.FOLLOWUP }

    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }

    fun handleVisitationDecision(
        student: Student,
        status: VisitationStatus,
        noteText: String
    ) {
        val defaultText = when (status) {
            VisitationStatus.VISITED -> "تم افتقاده والاطمئنان عليه ✓"
            VisitationStatus.FOLLOWUP -> "يحتاج متابعة وافتقاد خلال الأسبوع 🔔"
        }
        val finalNote = noteText.trim().ifBlank { defaultText }
        deletedCurrentWeekStudentIds.remove(student.id)
        skippedStudentIds.remove(student.id)
        sessionDecisions.removeAll { it.student.id == student.id }
        sessionDecisions.add(VisitationSwipeDecision(student, status, finalNote, isSkipped = false))
        if (resumeFollowupMode && status == VisitationStatus.FOLLOWUP) {
            // Move to end of remaining follow-up queue so servant advances to the next child
            skippedStudentIds.add(student.id)
        }
        // Record visitation note in Firestore WITHOUT spamming individual cards in group chat;
        // instead, live-update ONE merged [VISITATION_V1] report message in the group chat.
        onRecordVisitation(student, status, finalNote, false)
        syncLiveVisitationGroupReport()
    }

    fun handleSkipStudent(student: Student) {
        skippedStudentIds.remove(student.id)
        skippedStudentIds.add(student.id)
        if (!recordedDecisionsByStudentId.containsKey(student.id)) {
            sessionDecisions.removeAll { it.student.id == student.id && it.isSkipped }
            sessionDecisions.add(
                VisitationSwipeDecision(
                    student = student,
                    status = null,
                    noteText = "",
                    isSkipped = true
                )
            )
        }
        syncLiveVisitationGroupReport()
    }

    val extColors = LocalKamExtendedColors.current
    val visitationAccent = KamSemanticColors.NotificationVisitation

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("visitation_swipe_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        val isCompactMobileHeight = maxHeight < 640.dp
        val isCompactMobileWidth = maxWidth < 370.dp

        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(
                    start = 10.dp,
                    end = 10.dp,
                    top = if (isCompactMobileHeight) 4.dp else 6.dp,
                    bottom = if (isCompactMobileHeight) 6.dp else 8.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (isCompactMobileHeight) 4.dp else 6.dp)
        ) {
            // Compact Top Header + Live Counters Row combined to give maximum vertical screen space to the photo card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extColors.hairline),
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 10.dp,
                            vertical = if (isCompactMobileHeight) 6.dp else 7.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isCompactMobileHeight) 28.dp else 30.dp)
                                    .clip(CircleShape)
                                    .background(visitationAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = visitationAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "الافتقاد الذكي بالسحب",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val blockTitles = activeBlocks.joinToString(" • ") { it.servantName }
                                Text(
                                    text = if (blockTitles.isNotBlank()) "البلوك: $blockTitles" else "خاص بأطفال بلوكك فقط",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Compact inline counters formatted so they never wrap or squish the header title on mobile
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = visitationAccent.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = if (isCompactMobileWidth) "${blockStudents.size}" else "${blockStudents.size} طفل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = visitationAccent,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = KamSemanticColors.onlineIndicator.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "✓ $visitedCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KamSemanticColors.onlineIndicator,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = KamSemanticColors.offlineIndicator.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "🔔 $followupCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KamSemanticColors.offlineIndicator,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }

                            if (recordedDecisionsByStudentId.isNotEmpty() || visitationNotes.isNotEmpty()) {
                                Surface(
                                    onClick = { showSummaryView = !showSummaryView },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (showSummaryView) visitationAccent else visitationAccent.copy(alpha = 0.14f),
                                    modifier = Modifier.testTag("visitation_toggle_summary_button")
                                ) {
                                    Text(
                                        text = if (showSummaryView) "السحب" else "السجلات",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (showSummaryView) Color.White else visitationAccent,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Admin quick block filter strip so the Admin can inspect any servant's block
                    if (state.isAdmin && state.blocks.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (ownBlocks.isNotEmpty()) {
                                val isOwnSelected = selectedAdminBlockFilter == "OWN"
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isOwnSelected) visitationAccent else visitationAccent.copy(alpha = 0.10f),
                                    modifier = Modifier.clickable {
                                        selectedAdminBlockFilter = "OWN"
                                        showSummaryView = false
                                    }
                                ) {
                                    Text(
                                        text = "بلوكي",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOwnSelected) Color.White else visitationAccent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            val isAllSelected = selectedAdminBlockFilter == "ALL" || (selectedAdminBlockFilter == "OWN" && ownBlocks.isEmpty())
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isAllSelected) visitationAccent else visitationAccent.copy(alpha = 0.10f),
                                modifier = Modifier.clickable {
                                    selectedAdminBlockFilter = "ALL"
                                    showSummaryView = false
                                }
                            ) {
                                Text(
                                    text = "كل البلوكات",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAllSelected) Color.White else visitationAccent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            state.blocks.forEach { blk ->
                                val isSelected = selectedAdminBlockFilter == blk.id
                                val blkColor = KamSemanticColors.blockColor(blk.colorHex)
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isSelected) blkColor else blkColor.copy(alpha = 0.12f),
                                    modifier = Modifier.clickable {
                                        selectedAdminBlockFilter = blk.id
                                        showSummaryView = false
                                    }
                                ) {
                                    Text(
                                        text = blk.servantName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) Color.White else blkColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeBlocks.isEmpty()) {
                // No block assigned to current servant
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("visitation_empty_no_block"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, extColors.hairline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = visitationAccent,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "لا يوجد بلوك مربوط بحسابك حالياً",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "شاشة الافتقاد تعرض أطفال بلوكك فقط لسرعة المتابعة والتركيز. اطلب من الأمين ربط حسابك بالبلوك الخاص بك من تبويب «المجموعة».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (blockStudents.isEmpty()) {
                // Servant has block(s), but no children assigned yet
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("visitation_empty_no_students"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, extColors.hairline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = visitationAccent,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "لا يوجد أطفال مسجلين في هذا البلوك بعد",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "أضف أطفالاً إلى البلوك من الشاشة الرئيسية ليظهروا هنا فوراً في قائمة الافتقاد الذكي.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (!showSummaryView && remainingStudentsQueue.isNotEmpty()) {
                val currentStudent = remainingStudentsQueue.first()
                val studentBlock = state.blocks.firstOrNull { it.id == currentStudent.blockId }
                val studentBlockColor = KamSemanticColors.blockColor(studentBlock?.colorHex ?: "#8B5CF6")
                val completedCount = (blockStudents.size - remainingStudentsQueue.size).coerceAtLeast(0)
                val progress = ((completedCount + 1).toFloat() / blockStudents.size.toFloat()).coerceIn(0f, 1f)

                var largePhoto by remember(currentStudent.id, currentStudent.effectiveAvatarKey) {
                    mutableStateOf(StudentAvatarImageHelper.getCachedLargeAttendancePhoto(currentStudent))
                }
                LaunchedEffect(currentStudent.id, currentStudent.effectiveAvatarKey) {
                    if (largePhoto == null && (currentStudent.effectiveHasAvatar || currentStudent.avatarBase64.isNotBlank())) {
                        largePhoto = StudentAvatarImageHelper.loadLargeAttendancePhotoBitmap(context, currentStudent)
                    }
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = visitationAccent
                )

                val tintOverlay by animateColorAsState(
                    targetValue = when {
                        offsetX.value > 90f -> KamSemanticColors.onlineIndicator.copy(alpha = 0.28f)
                        offsetX.value < -90f -> KamSemanticColors.offlineIndicator.copy(alpha = 0.28f)
                        offsetY.value > 90f -> visitationAccent.copy(alpha = 0.28f)
                        else -> Color.Transparent
                    },
                    animationSpec = tween(120),
                    label = "visitationSwipeTint"
                )

                // Full-Bleed Edge-to-Edge Photo Swipe Card filling the screen
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .graphicsLayer {
                            // Use physical screen translation so RTL layout never reverses horizontal drag direction
                            translationX = offsetX.value
                            translationY = offsetY.value
                            rotationZ = (offsetX.value / 28f).coerceIn(-12f, 12f)
                        }
                        .pointerInput(currentStudent.id) {
                            detectDragGestures(
                                onDragEnd = {
                                    val dx = offsetX.value
                                    val dy = offsetY.value
                                    scope.launch {
                                        when {
                                            dx > 160f -> {
                                                offsetX.animateTo(900f, tween(160))
                                                offsetX.snapTo(0f)
                                                offsetY.snapTo(0f)
                                                handleVisitationDecision(
                                                    student = currentStudent,
                                                    status = VisitationStatus.VISITED,
                                                    noteText = ""
                                                )
                                            }
                                            dx < -160f -> {
                                                offsetX.animateTo(-900f, tween(160))
                                                offsetX.snapTo(0f)
                                                offsetY.snapTo(0f)
                                                handleVisitationDecision(
                                                    student = currentStudent,
                                                    status = VisitationStatus.FOLLOWUP,
                                                    noteText = ""
                                                )
                                            }
                                            dy > 140f && abs(dy) > abs(dx) -> {
                                                offsetX.animateTo(0f, tween(140))
                                                offsetY.animateTo(0f, tween(140))
                                                noteDialogStudent = currentStudent
                                                noteDraftText = ""
                                                noteSelectedStatus = VisitationStatus.VISITED
                                            }
                                            else -> {
                                                offsetX.animateTo(0f, tween(150))
                                                offsetY.animateTo(0f, tween(150))
                                            }
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        offsetX.animateTo(0f, tween(150))
                                        offsetY.animateTo(0f, tween(150))
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch {
                                        offsetX.snapTo(offsetX.value + dragAmount.x)
                                        offsetY.snapTo((offsetY.value + dragAmount.y).coerceAtLeast(-40f))
                                    }
                                }
                            )
                        }
                        .testTag("visitation_active_student_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = KamSurfaceDark
                    ),
                    border = BorderStroke(1.dp, extColors.hairline),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // 1. Full-screen edge-to-edge child photo filling 100% of the card
                        val bmp = largePhoto
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = currentStudent.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            // Full-bleed artistic gradient backdrop when child has no photo yet
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                studentBlockColor.copy(alpha = 0.85f),
                                                KamPrimaryContainerDark,
                                                KamBackgroundDark
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(180.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .border(3.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = currentStudent.avatarInitials,
                                        fontSize = 64.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // 2. Top gradient scrim for crisp badge readability over bright photos
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isCompactMobileHeight) 82.dp else 96.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.68f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        // 3. Bottom gradient scrim for child name, memorization, and last visitation note
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isCompactMobileHeight) 185.dp else 225.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.65f),
                                            Color.Black.copy(alpha = 0.92f)
                                        )
                                    )
                                )
                        )

                        // 4. Live Swipe Tint Overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(tintOverlay)
                        )

                        // 5. Live Swipe Direction Stamp in Center
                        val swipeStamp = when {
                            offsetX.value > 95f -> Triple("تم افتقاده ✓", KamSemanticColors.onlineIndicator, true)
                            offsetX.value < -95f -> Triple("محتاج متابعة 🔔", KamSemanticColors.offlineIndicator, true)
                            offsetY.value > 95f -> Triple("ملاحظة افتقاد 📝", visitationAccent, true)
                            else -> Triple("", Color.Transparent, false)
                        }
                        if (swipeStamp.third) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = swipeStamp.second.copy(alpha = 0.92f),
                                border = BorderStroke(2.dp, Color.White),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = swipeStamp.first,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                                )
                            }
                        }

                        // 6. Top Overlay Bar (Block name, Child index, Points) — single-line ellipsis so badges never collide
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Text(
                                    text = "بلوك ${studentBlock?.servantName ?: "بلوكي"} • المتبقي ${remainingStudentsQueue.size}/${blockStudents.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(
                                        horizontal = 10.dp,
                                        vertical = 5.dp
                                    )
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            val studentPts = state.pointsForStudentInSelectedMonth(currentStudent.id)
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = "#${currentStudent.studentNumber} • $studentPts نقطة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(
                                        horizontal = 10.dp,
                                        vertical = 5.dp
                                    )
                                )
                            }
                        }

                        // 7. Bottom Overlay Info (Child Name, Last Memorization, Last Visitation Note, Swipe Hint)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(
                                    horizontal = 14.dp,
                                    vertical = if (isCompactMobileHeight) 10.dp else 13.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(if (isCompactMobileHeight) 4.dp else 5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = currentStudent.name,
                                    style = if (isCompactMobileHeight) {
                                        MaterialTheme.typography.titleLarge
                                    } else {
                                        MaterialTheme.typography.headlineSmall
                                    },
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.20f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.38f)),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            editNameStudent = currentStudent
                                            editNameDraft = currentStudent.name
                                        }
                                        .testTag("visitation_edit_student_name_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "تعديل اسم الطفل",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            if (currentStudent.lastMemorizedText.isNotBlank()) {
                                Text(
                                    text = "📖 آخر تسميع: ${currentStudent.lastMemorizedText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = if (isCompactMobileHeight) 1 else 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val lastChildVisitation = remember(visitationNotes, currentStudent.id) {
                                visitationNotes.firstOrNull { it.studentId == currentStudent.id }
                            }
                            if (lastChildVisitation != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "آخر افتقاد مسجل:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extColors.notifyVisitation,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = lastChildVisitation.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White,
                                            maxLines = if (isCompactMobileHeight) 1 else 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "اسحب يميناً (تم ✓) • لأسفل (ملاحظة 📝) • يساراً (متابعة 🔔)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // 1-Handed Bottom Action Bar (Visited, Note, Skip/Next, Needs Follow-up) positioned with safe clearance above floating bottom nav bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val actionBtnHeight = 48.dp
                    Button(
                        onClick = {
                            handleVisitationDecision(
                                student = currentStudent,
                                status = VisitationStatus.VISITED,
                                noteText = ""
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KamSemanticColors.onlineIndicator,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(actionBtnHeight)
                            .testTag("visitation_btn_visited")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "تم افتقاده",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "تم ✓",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            noteDialogStudent = currentStudent
                            noteDraftText = ""
                            noteSelectedStatus = VisitationStatus.VISITED
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(actionBtnHeight)
                            .testTag("visitation_btn_note")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "كتابة ملاحظة",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "ملاحظة",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            handleSkipStudent(currentStudent)
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(actionBtnHeight)
                            .testTag("visitation_btn_skip")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "تخطي للتالي",
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "تخطي",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = {
                            handleVisitationDecision(
                                student = currentStudent,
                                status = VisitationStatus.FOLLOWUP,
                                noteText = ""
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KamSemanticColors.offlineIndicator,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.05f)
                            .height(actionBtnHeight)
                            .testTag("visitation_btn_followup")
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "يحتاج متابعة",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "متابعة",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            } else {
                // Completed or Paused Visitation Session Summary + Records Editor (صفحة السجلات)
                val remainingCount = remainingStudentsQueue.size
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("visitation_session_summary_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, extColors.hairline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (remainingCount > 0) {
                                        "سجلات الافتقاد (متبقي $remainingCount طفل)"
                                    } else {
                                        "اكتملت جولة الافتقاد لأطفال بلوكك!"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "يمكنك تعديل حالة أي طفل أو حذفه من السجلات بالأسفل، ويتم تحديث التقرير في الشات تلقائياً ✓",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    sessionDecisions.clear()
                                    skippedStudentIds.clear()
                                    deletedCurrentWeekStudentIds.clear()
                                    deletedCurrentWeekStudentIds.addAll(blockStudents.map { it.id })
                                    resumeFollowupMode = false
                                    showSummaryView = false
                                    liveVisitationMsgId = null
                                },
                                modifier = Modifier.testTag("visitation_restart_session_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("بدء جولة جديدة")
                            }
                        }

                        if (remainingCount > 0) {
                            Button(
                                onClick = { showSummaryView = false },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = visitationAccent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("visitation_resume_remaining_button")
                            ) {
                                Text(
                                    text = "▶️ استكمال المهمة (متبقي $remainingCount طفل)",
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        } else if (followupCount > 0) {
                            OutlinedButton(
                                onClick = {
                                    resumeFollowupMode = true
                                    showSummaryView = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("visitation_resume_followup_button")
                            ) {
                                Text(
                                    text = "▶️ استكمال متابعة الأطفال المحتاجين متابعة ($followupCount)",
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        HorizontalDivider()

                        Text(
                            text = "سجل الافتقاد لأطفال بلوكك (${visitationNotes.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        if (visitationNotes.isEmpty() && recordedDecisionsByStudentId.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "لا توجد ملاحظات افتقاد سابقة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            val dateFormatter = remember {
                                SimpleDateFormat("dd/MM hh:mm a", Locale("ar"))
                            }
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(visitationNotes, key = { it.id }) { note ->
                                    val visStatus = VisitationStatus.fromId(note.status)
                                    val statusColor = if (visStatus == VisitationStatus.FOLLOWUP) {
                                        KamSemanticColors.offlineIndicator
                                    } else {
                                        KamSemanticColors.onlineIndicator
                                    }
                                    val matchedStudent = blockStudents.firstOrNull { it.id == note.studentId }
                                    val canModify = state.isAdmin || note.authorUid.isBlank() || note.authorUid == currentUserId
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(
                                                width = 1.dp,
                                                color = statusColor.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = note.studentName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Surface(
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = statusColor.copy(alpha = 0.16f)
                                                        ) {
                                                            Text(
                                                                text = if (visStatus == VisitationStatus.FOLLOWUP) {
                                                                    "محتاج متابعة 🔔"
                                                                } else {
                                                                    "تم افتقاده ✓"
                                                                },
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = statusColor,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(
                                                                    horizontal = 8.dp,
                                                                    vertical = 2.dp
                                                                )
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = note.text,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                    Text(
                                                        text = "${note.authorName} • ${dateFormatter.format(Date(note.effectiveTimeMillis))}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (canModify) {
                                                    IconButton(
                                                        onClick = {
                                                            deletedCurrentWeekStudentIds.add(note.studentId)
                                                            sessionDecisions.removeAll { it.student.id == note.studentId }
                                                            onDeleteNote(note)
                                                            syncLiveVisitationGroupReport()
                                                        },
                                                        modifier = Modifier.testTag("delete_visitation_note_${note.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = "حذف الملاحظة",
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }

                                            if (canModify && matchedStudent != null) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Surface(
                                                        onClick = {
                                                            handleVisitationDecision(
                                                                student = matchedStudent,
                                                                status = VisitationStatus.VISITED,
                                                                noteText = ""
                                                            )
                                                        },
                                                        color = if (visStatus == VisitationStatus.VISITED) {
                                                            KamSemanticColors.onlineIndicator
                                                        } else {
                                                            KamSemanticColors.onlineIndicator.copy(alpha = 0.12f)
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, KamSemanticColors.onlineIndicator.copy(alpha = 0.6f)),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("visitation_summary_set_visited_${note.id}")
                                                    ) {
                                                        Text(
                                                            text = "✓ تم افتقاده",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (visStatus == VisitationStatus.VISITED) Color.White else KamSemanticColors.onlineIndicator,
                                                            textAlign = TextAlign.Center,
                                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
                                                        )
                                                    }
                                                    Surface(
                                                        onClick = {
                                                            handleVisitationDecision(
                                                                student = matchedStudent,
                                                                status = VisitationStatus.FOLLOWUP,
                                                                noteText = ""
                                                            )
                                                        },
                                                        color = if (visStatus == VisitationStatus.FOLLOWUP) {
                                                            KamSemanticColors.offlineIndicator
                                                        } else {
                                                            KamSemanticColors.offlineIndicator.copy(alpha = 0.12f)
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, KamSemanticColors.offlineIndicator.copy(alpha = 0.6f)),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("visitation_summary_set_followup_${note.id}")
                                                    ) {
                                                        Text(
                                                            text = "🔔 محتاج متابعة",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (visStatus == VisitationStatus.FOLLOWUP) Color.White else KamSemanticColors.offlineIndicator,
                                                            textAlign = TextAlign.Center,
                                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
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
        }
    }

    // Visitation Custom Note Dialog (Down Swipe / Note Button)
    val targetStudent = noteDialogStudent
    if (targetStudent != null) {
        AlertDialog(
            onDismissRequest = { noteDialogStudent = null },
            title = {
                Text(
                    text = "ملاحظة افتقاد — ${targetStudent.name}",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isVisited = noteSelectedStatus == VisitationStatus.VISITED
                        FilterStatusButton(
                            text = "تم افتقاده ✓",
                            selected = isVisited,
                            color = KamSemanticColors.onlineIndicator,
                            onClick = { noteSelectedStatus = VisitationStatus.VISITED },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_visitation_status_visited")
                        )
                        FilterStatusButton(
                            text = "محتاج متابعة 🔔",
                            selected = !isVisited,
                            color = KamSemanticColors.offlineIndicator,
                            onClick = { noteSelectedStatus = VisitationStatus.FOLLOWUP },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_visitation_status_followup")
                        )
                    }
                    OutlinedTextField(
                        value = noteDraftText,
                        onValueChange = { noteDraftText = it },
                        label = { Text("اكتب تفاصيل الافتقاد أو سبب المتابعة") },
                        singleLine = false,
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_visitation_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        handleVisitationDecision(
                            student = targetStudent,
                            status = noteSelectedStatus,
                            noteText = noteDraftText
                        )
                        noteDialogStudent = null
                    },
                    modifier = Modifier.testTag("dialog_visitation_save_button")
                ) {
                    Text("حفظ وتحديث التقرير")
                }
            },
            dismissButton = {
                TextButton(onClick = { noteDialogStudent = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Inline Edit Child Name Dialog directly from the Visitation Card
    val targetEditNameStudent = editNameStudent
    if (targetEditNameStudent != null) {
        AlertDialog(
            onDismissRequest = { editNameStudent = null },
            title = {
                Text(
                    text = "تعديل اسم الطفل",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "يمكنك تصحيح أو تحديث اسم الطفل مباشرة دون مغادرة شاشة الافتقاد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editNameDraft,
                        onValueChange = { editNameDraft = it.take(120) },
                        label = { Text("اسم الطفل") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("visitation_edit_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editNameDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            onUpdateStudent(
                                targetEditNameStudent,
                                trimmed,
                                targetEditNameStudent.studentNumber.toInt(),
                                targetEditNameStudent.blockId
                            )
                            editNameStudent = null
                        }
                    },
                    enabled = editNameDraft.trim().isNotEmpty(),
                    modifier = Modifier.testTag("visitation_save_name_button")
                ) {
                    Text("حفظ الاسم")
                }
            },
            dismissButton = {
                TextButton(onClick = { editNameStudent = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun VisitationCounterChip(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FilterStatusButton(
    text: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) color else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(12.dp)
            ),
        color = if (selected) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
        )
    }
}
