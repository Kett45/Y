package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.cache.LocalClassroomCache
import com.example.data.model.ActiveChatRoom
import com.example.data.model.CardEvent
import com.example.data.model.CardType
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageType
import com.example.data.model.CustomCardConfig
import com.example.data.model.Group
import com.example.data.model.NotificationCategory
import com.example.data.model.ServantBlock
import com.example.data.model.Student
import com.example.data.model.UserProfile
import com.example.data.media.InlineFirestoreChatMediaStorageProvider
import com.example.ui.components.ChildProfileFullSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartAttendanceScreen
import com.example.ui.theme.AppAppearanceController
import com.example.ui.theme.KamLiteTheme
import com.example.ui.theme.UiScaleController
import com.example.ui.viewmodel.ChatUiState
import com.example.ui.viewmodel.KamScreenState
import com.example.ui.viewmodel.PrecomputedClassroomIndices
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class NewFeaturesQaRobolectricTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private lateinit var appContext: Context
    private lateinit var screenshotDir: File

    @Before
    fun setUp() {
        appContext = ApplicationProvider.getApplicationContext()
        LocalClassroomCache.init(appContext)
        AppAppearanceController.loadFromContext(appContext)
        UiScaleController.loadFromContext(appContext)
        ensureTestFirebaseInitialized(appContext)

        val userDir = File(System.getProperty("user.dir") ?: ".")
        val workspaceRoot = if (userDir.name == "app") userDir.parentFile ?: userDir else userDir
        screenshotDir = File(
            workspaceRoot,
            ".aistudio/artifacts/brain/69ef64c0-fb21-4e5d-8c5b-9e185b0c9dc1/qa_screenshots"
        )
        screenshotDir.mkdirs()
    }

    private fun ensureTestFirebaseInitialized(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:123456789000:android:abcdef123456")
                    .setApiKey("AIzaSyRobolectricTestKeyOnly00000000")
                    .setProjectId("qa-robolectric-project")
                    .build()
            )
        }
    }

    private fun saveScreenshot(
        name: String,
        activity: Activity? = null,
        node: SemanticsNodeInteraction? = null
    ) {
        val outFile = File(screenshotDir, "$name.png")
        // 1. Try drawing the topmost WindowManagerGlobal root view (captures both Dialogs and Activities in Robolectric NATIVE mode)
        val wmgAttempt = runCatching {
            val wmgClass = Class.forName("android.view.WindowManagerGlobal")
            val wmgInstance = wmgClass.getMethod("getInstance").invoke(null)
            val mViewsField = wmgClass.getDeclaredField("mViews").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val views = (mViewsField.get(wmgInstance) as? List<View>).orEmpty()
            val targetView = views.lastOrNull { it.width > 0 && it.height > 0 }
                ?: requireNotNull(activity).window.decorView
            val w = targetView.width.coerceAtLeast(780)
            val h = targetView.height.coerceAtLeast(1688)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            targetView.draw(canvas)
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            "wmg(${views.size}):${bmp.width}x${bmp.height}"
        }
        if (wmgAttempt.isSuccess) {
            println("QA_SCREENSHOT_OK: $name -> ${outFile.absolutePath} (${wmgAttempt.getOrNull()})")
            return
        }
        val composeAttempt = runCatching {
            val targetNode = node ?: composeTestRule.onRoot(useUnmergedTree = true)
            val bitmap = targetNode.captureToImage().asAndroidBitmap()
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            "compose:${bitmap.width}x${bitmap.height}"
        }
        if (composeAttempt.isSuccess) {
            println("QA_SCREENSHOT_OK: $name -> ${outFile.absolutePath} (${composeAttempt.getOrNull()})")
        } else {
            println(
                "QA_SCREENSHOT_FAIL: $name wmgErr=${wmgAttempt.exceptionOrNull()?.message} " +
                    "composeErr=${composeAttempt.exceptionOrNull()?.message}"
            )
        }
    }

    private fun buildQaFixture(lockStudentTransfer: Boolean = false, isAdmin: Boolean = true): Triple<KamScreenState, List<Student>, List<ServantBlock>> {
        val blocks = listOf(
            ServantBlock(
                id = "blk_1",
                groupId = "QA_GRP",
                servantId = "srv_admin",
                servantName = "أبانوب",
                colorHex = "#3B82F6",
                sortOrder = 0L
            ),
            ServantBlock(
                id = "blk_2",
                groupId = "QA_GRP",
                servantId = "srv_2",
                servantName = "مينا",
                colorHex = "#10B981",
                sortOrder = 1L
            )
        )
        val students = listOf(
            Student(
                id = "stu_1",
                groupId = "QA_GRP",
                name = "مينا سامح",
                studentNumber = 1L,
                blockId = "blk_1",
                sortOrder = 0L,
                position = 1000.0,
                phoneNumber = "01234567890",
                whatsappNumber = "01098765432",
                personalNote = "يحب الترانيم ويحتاج تشجيع",
                wearingTunic = false,
                lastMemorizedText = "مزمور 23 حتى آية 4"
            ),
            Student(
                id = "stu_2",
                groupId = "QA_GRP",
                name = "كيرلس عماد",
                studentNumber = 2L,
                blockId = "blk_1",
                sortOrder = 1L,
                position = 2000.0,
                phoneNumber = "01112223334",
                whatsappNumber = "",
                personalNote = "شماس في الكنيسة",
                wearingTunic = true,
                lastMemorizedText = "أبانا الذي في السموات"
            ),
            Student(
                id = "stu_3",
                groupId = "QA_GRP",
                name = "يوسف هاني",
                studentNumber = 3L,
                blockId = "blk_1",
                sortOrder = 2L,
                position = 3000.0,
                wearingTunic = false
            ),
            Student(
                id = "stu_4",
                groupId = "QA_GRP",
                name = "بيشوي ناجي",
                studentNumber = 4L,
                blockId = "blk_2",
                sortOrder = 0L,
                position = 1000.0,
                wearingTunic = true
            )
        )
        val userId = if (isAdmin) "srv_admin" else "srv_2"
        val profile = UserProfile(
            id = userId,
            userId = userId,
            displayName = if (isAdmin) "الأمين أبانوب" else "الخادم مينا",
            groupId = "QA_GRP"
        )
        val group = Group(
            id = "QA_GRP",
            inviteCode = "QA_GRP",
            name = "فصل ابتدائي بنين",
            adminId = "srv_admin",
            adminName = "الأمين أبانوب",
            memberUids = listOf("srv_admin", "srv_2"),
            lockStudentTransfer = lockStudentTransfer
        )
        val precomputed = PrecomputedClassroomIndices(
            userProfile = profile,
            students = students,
            cardEvents = emptyList(),
            monthlyBalances = emptyList(),
            selectedWeekKey = "2026-11-W4",
            dismissedDuplicateNames = emptySet()
        ).also { it.prewarmAll() }

        val state = KamScreenState(
            isLoading = false,
            userProfile = profile,
            group = group,
            isAdmin = isAdmin,
            blocks = blocks,
            students = students,
            cardEvents = emptyList(),
            selectedMonthKey = "2026-11",
            selectedWeekKey = "2026-11-W4",
            currentWeekKey = "2026-11-W4",
            precomputedIndices = precomputed
        )
        return Triple(state, students, blocks)
    }

    @Test
    fun qa01_childProfile_phoneWhatsapp_tunicToggle_personalNoteSeparation_fullEdit_andCache() {
        val (state, students, blocks) = buildQaFixture()
        var currentStudent by mutableStateOf(students.first())
        var lastSavedArgs: List<Any>? = null

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KamLiteTheme {
                    ChildProfileFullSheet(
                        student = currentStudent,
                        blocks = blocks,
                        resolvedServantName = { it.servantName },
                        monthKey = "2026-11",
                        monthPoints = 25L,
                        leaderboardRank = 1,
                        totalStudentsCount = students.size,
                        events = emptyList(),
                        comments = emptyList(),
                        isAdmin = true,
                        currentUserId = "srv_admin",
                        canServantUndoOwnEvents = true,
                        lockStudentTransfer = false,
                        onDismiss = {},
                        onSaveEdits = { name, num, blkId, phone, whatsapp, personalNote, wearingTunic ->
                            lastSavedArgs = listOf(name, num, blkId, phone, whatsapp, personalNote, wearingTunic)
                            currentStudent = currentStudent.copy(
                                name = name,
                                studentNumber = num.toLong(),
                                blockId = blkId,
                                phoneNumber = phone,
                                whatsappNumber = whatsapp,
                                personalNote = personalNote,
                                wearingTunic = wearingTunic
                            )
                        },
                        onDeleteStudent = {},
                        onUndoCardEvent = {},
                        onOpenPhotoPickerDialog = {},
                        onUpdateStudentAvatar = {},
                        onAddChildComment = {},
                        onDeleteNote = {},
                        onOpenMemorizationSheet = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        saveScreenshot("01_child_profile_view", activity = activity, node = composeTestRule.onNodeWithTag("child_profile_full_sheet"))

        // 1. Verify sequential number + phone + WhatsApp + tunic toggle + personal note + bottom memorization card
        composeTestRule.onNodeWithText("#1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_phone_call_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_whatsapp_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_toggle_tunic_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_personal_note_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("يحب الترانيم ويحتاج تشجيع").assertIsDisplayed()
        composeTestRule.onNodeWithText("📖 ملحوظات كارت المحفوظات (آخر تسميع):").assertIsDisplayed()

        // Verify Personal Note is strictly ABOVE Memorization Card
        val personalNoteTop = composeTestRule.onNodeWithTag("profile_personal_note_card")
            .fetchSemanticsNode().boundsInRoot.top
        val memoTop = composeTestRule.onNodeWithText("📖 ملحوظات كارت المحفوظات (آخر تسميع):")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Expected personal note (y=$personalNoteTop) to be above memorization card (y=$memoTop)",
            personalNoteTop < memoTop
        )

        // 2. Tap Phone row -> verify direct dialer Intent
        composeTestRule.onNodeWithTag("profile_phone_call_row").performClick()
        composeTestRule.waitForIdle()
        val dialIntent = Shadows.shadowOf(activity).nextStartedActivity
        assertNotNull("Expected ACTION_DIAL intent on phone tap", dialIntent)
        assertEquals(Intent.ACTION_DIAL, dialIntent.action)
        assertEquals(Uri.parse("tel:01234567890"), dialIntent.data)

        // 3. Tap WhatsApp row -> verify direct WhatsApp Intent
        composeTestRule.onNodeWithTag("profile_whatsapp_row").performClick()
        composeTestRule.waitForIdle()
        val waIntent = Shadows.shadowOf(activity).nextStartedActivity
        assertNotNull("Expected ACTION_VIEW WhatsApp intent on WhatsApp tap", waIntent)
        assertEquals(Intent.ACTION_VIEW, waIntent.action)
        assertEquals(Uri.parse("https://wa.me/201098765432"), waIntent.data)

        // 4. Tap White Tunic toggle -> verify immediate activation + header badge
        composeTestRule.onNodeWithTag("profile_toggle_tunic_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected wearingTunic to toggle true", currentStudent.wearingTunic)
        composeTestRule.onNodeWithText("🥼 لابس تونية").assertIsDisplayed()

        // 5. Open Full Edit Profile -> verify all fields editable and saved
        composeTestRule.onNodeWithTag("toggle_edit_student_profile_button").performClick()
        composeTestRule.waitForIdle()
        saveScreenshot("02_child_profile_edit", activity = activity, node = composeTestRule.onNodeWithTag("child_profile_full_sheet"))

        composeTestRule.onNodeWithTag("edit_student_phone_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("edit_student_phone_input").performScrollTo().performTextInput("01555556666")
        composeTestRule.onNodeWithTag("edit_student_whatsapp_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("edit_student_whatsapp_input").performScrollTo().performTextInput("01222223333")
        composeTestRule.onNodeWithTag("edit_student_personal_note_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("edit_student_personal_note_input").performScrollTo().performTextInput("ملحوظة شخصية محدثة")
        composeTestRule.onNodeWithText("حفظ التعديلات").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_edit_student_profile_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("01555556666", currentStudent.phoneNumber)
        assertEquals("01222223333", currentStudent.whatsappNumber)
        assertEquals("ملحوظة شخصية محدثة", currentStudent.personalNote)
        assertEquals(true, currentStudent.wearingTunic)
        assertNotNull(lastSavedArgs)

        // 6. Verify LocalClassroomCache persists and restores all 4 new student fields to disk
        val cacheUserId = "qa_cache_user_1"
        LocalClassroomCache.saveClassroomSnapshot(
            userId = cacheUserId,
            userProfile = state.userProfile!!,
            group = state.group,
            userGroups = listOfNotNull(state.group),
            blocks = blocks,
            students = listOf(currentStudent),
            cardEvents = emptyList(),
            monthlyBalances = emptyList()
        )
        runBlocking { delay(3400L) }
        val reloaded = runBlocking { LocalClassroomCache.loadSnapshotFromDiskAsync(cacheUserId) }
        val cachedStudent = reloaded?.students?.firstOrNull { it.id == currentStudent.id }
        assertNotNull("Expected student reloaded from disk cache", cachedStudent)
        assertEquals("01555556666", cachedStudent?.phoneNumber)
        assertEquals("01222223333", cachedStudent?.whatsappNumber)
        assertEquals("ملحوظة شخصية محدثة", cachedStudent?.personalNote)
        assertEquals(true, cachedStudent?.wearingTunic)
        println("QA_PASS: qa01_childProfile_phoneWhatsapp_tunicToggle_personalNoteSeparation_fullEdit_andCache")
    }

    @Test
    fun qa02_smartSwipe_skipWrapAround_tunicSeparatorAndEndGrouping_andExitPersistence() {
        val (state, _, _) = buildQaFixture()
        val groupId = "QA_GRP"
        val weekKey = "2026-11-W4"
        val userId = "srv_admin"

        // Pre-mark spotlight seen and select GOLDEN card mode so swipe queue is active immediately
        appContext.getSharedPreferences("kam_smart_swipe_onboarding_v1", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("seen_star_spotlight_$userId", true)
            .commit()
        LocalClassroomCache.saveSmartSwipeSelectedMode(groupId, weekKey, CardType.GOLD.id)
        LocalClassroomCache.saveSmartSwipeSkippedOrder(groupId, weekKey, CardType.GOLD.id, emptyList())
        LocalClassroomCache.saveWeeklyAttendance(
            groupId,
            com.example.data.model.AttendanceRecord.buildCardSwipeWeekKey(weekKey, CardType.GOLD),
            emptyList()
        )

        var awardedEvents by mutableStateOf<List<CardEvent>>(emptyList())
        var activeState by mutableStateOf(state)
        var screenOpen by mutableStateOf(true)

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KamLiteTheme {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        if (screenOpen) {
                            SmartAttendanceScreen(
                                state = activeState,
                                currentUserId = userId,
                                onAwardCard = { stu, card ->
                                    val ev = CardEvent(
                                        id = "ev_${awardedEvents.size + 1}",
                                        groupId = groupId,
                                        studentId = stu.id,
                                        studentName = stu.name,
                                        cardType = card.id,
                                        points = card.points.toLong(),
                                        servantId = userId,
                                        servantName = "الأمين أبانوب",
                                        monthKey = "2026-11",
                                        weekKey = weekKey
                                    )
                                    awardedEvents = awardedEvents + ev
                                    activeState = activeState.copy(cardEvents = awardedEvents)
                                },
                                onUndoCardEvent = { ev ->
                                    awardedEvents = awardedEvents.filterNot { it.id == ev.id }
                                    activeState = activeState.copy(cardEvents = awardedEvents)
                                },
                                onClose = { screenOpen = false }
                            )
                        }
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        // 1. First student must be #1 مينا (regular), NOT #2 كيرلس (tunic)
        composeTestRule.onNodeWithText("مينا سامح").assertIsDisplayed()
        composeTestRule.onNodeWithText("رقم #1").assertIsDisplayed()
        saveScreenshot("03_smart_swipe_regular_student", activity = activity)

        // 2. Skip #1 مينا -> should advance to #3 يوسف (regular), keeping tunic #2 كيرلس at the very end!
        composeTestRule.onNodeWithTag("btn_skip_student_to_end").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("يوسف هاني").assertIsDisplayed()
        composeTestRule.onNodeWithText("رقم #3").assertIsDisplayed()

        // 3. Mark #3 يوسف as Present (received GOLDEN card) -> #1 مينا wraps back with same #1 & skipped badge
        composeTestRule.onNodeWithTag("btn_mark_present").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("مينا سامح").assertIsDisplayed()
        composeTestRule.onNodeWithText("رقم #1").assertIsDisplayed()
        composeTestRule.onNodeWithText("⏭ عاد من التخطي").assertIsDisplayed()

        // 4. Mark #1 مينا as Absent -> all regular students done -> White Tunic Separator Card MUST appear!
        composeTestRule.onNodeWithTag("btn_mark_absent").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_attendance_tunic_separator_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("مجموعة أطفال التونية (الجلابية البيضاء)").assertIsDisplayed()
        composeTestRule.onNodeWithText("#2 — كيرلس عماد").assertIsDisplayed()
        composeTestRule.onNodeWithText("#4 — بيشوي ناجي").assertIsDisplayed()
        saveScreenshot("04_smart_swipe_tunic_separator", activity = activity)

        // 5. Start tunic group -> #2 كيرلس appears with "🥼 لابس تونية" badge
        composeTestRule.onNodeWithTag("btn_start_tunic_group").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("كيرلس عماد").assertIsDisplayed()
        composeTestRule.onNodeWithText("🥼 لابس تونية").assertIsDisplayed()
        saveScreenshot("05_smart_swipe_tunic_student", activity = activity)

        // 6. Mark #2 كيرلس Present -> #4 بيشوي remains. Now EXIT and RE-ENTER SmartAttendanceScreen!
        composeTestRule.onNodeWithTag("btn_mark_present").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("بيشوي ناجي").assertIsDisplayed()

        // Simulate closing SmartAttendanceScreen and reopening it
        screenOpen = false
        composeTestRule.waitForIdle()
        screenOpen = true
        composeTestRule.waitForIdle()

        // Upon reopening, ONLY #4 بيشوي should remain (swiped #1, #2, #3 must NOT reappear!).
        // Because #4 is a tunic child and all regular children are done, separator card shows 1 remaining tunic child (#4 بيشوي)
        composeTestRule.onNodeWithTag("smart_attendance_tunic_separator_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("#4 — بيشوي ناجي").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_start_tunic_group").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("بيشوي ناجي").assertIsDisplayed()
        composeTestRule.onNodeWithText("المتبقي في الطابور: 1 من 4").assertIsDisplayed()
        println("QA_PASS: qa02_smartSwipe_skipWrapAround_tunicSeparatorAndEndGrouping_andExitPersistence")
    }

    @Test
    fun qa03_messagesScreen_tunicBadgeOnChildNotificationAndReports() {
        val (_, students, blocks) = buildQaFixture()
        val nowMs = System.currentTimeMillis()

        val msgTunicNotification = ChatMessage(
            id = "msg_tunic_notif",
            groupId = "QA_GRP",
            senderUid = "srv_admin",
            senderName = "الأمين أبانوب",
            type = ChatMessageType.SYSTEM.id,
            text = "تسميع ممتاز اليوم",
            notificationCategory = NotificationCategory.MEMORIZATION.id,
            childId = "stu_2",
            childName = "كيرلس عماد",
            childBlockName = "بلوك أبانوب",
            clientCreatedAtMillis = nowMs - 3000L
        )
        val msgRegularNotification = ChatMessage(
            id = "msg_reg_notif",
            groupId = "QA_GRP",
            senderUid = "srv_admin",
            senderName = "الأمين أبانوب",
            type = ChatMessageType.SYSTEM.id,
            text = "تعليق عام للطفل",
            notificationCategory = NotificationCategory.CHILD_COMMENT.id,
            childId = "stu_1",
            childName = "مينا سامح",
            childBlockName = "بلوك أبانوب",
            clientCreatedAtMillis = nowMs - 2000L
        )
        val attendanceV3Text = buildString {
            append(ChatMessage.ATTENDANCE_REPORT_V3_PREFIX).append('\n')
            append("📋 تقرير حضور عادي (بواسطة الأمين أبانوب) — حاضر: 1 | غائب: 2\n")
            append("W|2026-11-W4\n")
            append("T|ATTENDANCE\n")
            append("TL|حضور عادي\n")
            append("IC|📋\n")
            append("CK|EMERALD\n")
            append("S|الأمين أبانوب\n")
            append("SU|srv_admin\n")
            append("A|stu_1|1|مينا سامح\n")
            append("A|stu_2|2|كيرلس عماد\n")
            append("PID|stu_4")
        }
        val msgAttendanceReport = ChatMessage(
            id = "msg_att_report",
            groupId = "QA_GRP",
            senderUid = "srv_admin",
            senderName = "الأمين أبانوب",
            type = ChatMessageType.SYSTEM.id,
            text = attendanceV3Text,
            clientCreatedAtMillis = nowMs - 1000L
        )

        val chatState = ChatUiState(
            activeGroupId = "QA_GRP",
            activeGroupName = "فصل ابتدائي بنين",
            ownDisplayName = "الأمين أبانوب",
            activeRoom = ActiveChatRoom.GroupRoom(groupId = "QA_GRP", groupName = "فصل ابتدائي بنين"),
            activeRoomMessages = listOf(msgTunicNotification, msgRegularNotification, msgAttendanceReport)
        )

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KamLiteTheme {
                    MessagesScreen(
                        chatState = chatState,
                        memberProfiles = emptyList(),
                        students = students,
                        blocks = blocks,
                        customCardConfig = CustomCardConfig(),
                        currentUserId = "srv_admin",
                        mediaStorage = InlineFirestoreChatMediaStorageProvider,
                        onOpenGroupChat = {},
                        onOpenDirectChat = { _, _ -> },
                        onCloseActiveChat = {},
                        onSendMessage = {},
                        onDeleteOwnMessage = {},
                        onLoadOlderMessages = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        saveScreenshot("06_messages_tunic_badges", activity = activity)

        // Verify tunic badges appear for stu_2 (in notification & report) and stu_4 (present row in report)
        val tunicBadgesCount = composeTestRule.onAllNodesWithText("🥼 تونية").fetchSemanticsNodes().size
        assertTrue("Expected at least 2 visible '🥼 تونية' badges in MessagesScreen, found $tunicBadgesCount", tunicBadgesCount >= 2)
        composeTestRule.onNodeWithTag("child_notification_card_msg_tunic_notif").assertIsDisplayed()
        composeTestRule.onNodeWithTag("attendance_visual_report_card_msg_att_report").assertIsDisplayed()

        // Tap Child Notification Card -> verify Quick Child Card opens with Block, Phone Call, WhatsApp, and Full Profile Button
        composeTestRule.onNodeWithTag("child_notification_card_msg_tunic_notif").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_child_quick_profile_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_child_quick_block_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_child_quick_call_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_child_quick_whatsapp_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_open_full_child_profile_button").assertIsDisplayed()

        // Tap Open Full Child Profile -> verify ChildProfileFullSheet opens directly from chat!
        composeTestRule.onNodeWithTag("chat_open_full_child_profile_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("child_profile_full_sheet").assertIsDisplayed()
        println("QA_PASS: qa03_messagesScreen_tunicBadgeOnChildNotificationAndReports (tunicBadgesVisible=$tunicBadgesCount)")
    }

    @Test
    fun qa04a_settings_adminSeesAndTogglesLockTransfer() {
        val (adminStateInit, _, _) = buildQaFixture(lockStudentTransfer = false, isAdmin = true)
        var adminState by mutableStateOf(adminStateInit)
        var savedLockState: Boolean? = null

        val adminSettingsActivity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        adminSettingsActivity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KamLiteTheme {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        SettingsScreen(
                            state = adminState,
                            onToggleCardVisibility = { _, _ -> },
                            onSaveGroupPolicies = { allowUndo, enforceWeekly, maxPts, attOnly, showLb, autoNum, lockTransfer ->
                                savedLockState = lockTransfer
                                adminState = adminState.copy(
                                    group = adminState.group?.copy(
                                        allowServantUndo = allowUndo,
                                        enforceWeeklyCardLimit = enforceWeekly,
                                        maxMonthlyPoints = maxPts,
                                        attendanceIsCardOnly = attOnly,
                                        showLeaderboard = showLb,
                                        autoStudentNumber = autoNum,
                                        lockStudentTransfer = lockTransfer
                                    )
                                )
                            },
                            onLeaveGroup = {},
                            onSignOut = {}
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("switch_policy_lock_student_transfer"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("switch_policy_lock_student_transfer")
            .assertIsDisplayed()
            .assertIsEnabled()
        saveScreenshot("07_settings_admin_lock_visible", activity = adminSettingsActivity)

        composeTestRule.onNodeWithTag("switch_policy_lock_student_transfer").performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, savedLockState)
        assertEquals(true, adminState.group?.lockStudentTransfer)
        println("QA_PASS: qa04a_settings_adminSeesAndTogglesLockTransfer")
    }

    @Test
    fun qa04b_settings_servantDoesNotSeeLockTransfer() {
        val (servantState, _, _) = buildQaFixture(lockStudentTransfer = true, isAdmin = false)
        val servantSettingsActivity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        servantSettingsActivity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KamLiteTheme {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        SettingsScreen(
                            state = servantState,
                            onToggleCardVisibility = { _, _ -> },
                            onSaveGroupPolicies = { _, _, _, _, _, _, _ -> },
                            onLeaveGroup = {},
                            onSignOut = {}
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("switch_policy_show_leaderboard"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("switch_policy_show_leaderboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_policy_lock_student_transfer").assertDoesNotExist()
        saveScreenshot("08_settings_servant_lock_hidden", activity = servantSettingsActivity)
        println("QA_PASS: qa04b_settings_servantDoesNotSeeLockTransfer")
    }

    @Test
    fun qa04c_homeScreen_lockHidesMoveButtonsForAdminAndServant() {
        val (lockedAdminHomeState, _, _) = buildQaFixture(lockStudentTransfer = true, isAdmin = true)
        var homeState by mutableStateOf(lockedAdminHomeState)
        var currentUid by mutableStateOf("srv_admin")

        val homeActivity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        homeActivity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KamLiteTheme {
                    HomeScreen(
                        state = homeState,
                        currentUserId = currentUid,
                        onSearchQueryChange = {},
                        onMonthOffset = {},
                        onAwardCard = { _, _ -> },
                        onUndoCardEvent = {},
                        onAddSingleStudent = { _, _, _ -> },
                        onAnalyzeBulkImport = { emptyList() },
                        onConfirmBulkImport = {},
                        onCreateBlock = { _, _, _ -> },
                        onMoveStudentToBlock = { _, _ -> },
                        onReorderStudent = { _, _ -> },
                        onUpdateStudent = { _, _, _, _, _, _, _, _ -> },
                        onDeleteStudent = {}
                    )
                }
            }
        }

        // 0. By default on fresh open, all blocks are collapsed (students hidden until servant taps block header)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("student_row_stu_1").assertDoesNotExist()
        composeTestRule.onNodeWithText("بلوك أبانوب").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("student_row_stu_1").assertIsDisplayed()

        // 1. Locked as Admin -> student move & reorder buttons MUST be hidden
        saveScreenshot("09_home_locked_no_move_buttons", activity = homeActivity)
        composeTestRule.onNodeWithTag("move_student_button_stu_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("move_student_button_stu_2").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("تحريك لأعلى").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("تحريك لأسفل").assertDoesNotExist()

        // 2. Locked as Servant -> student move & reorder buttons MUST also be hidden
        val (lockedServantHomeState, _, _) = buildQaFixture(lockStudentTransfer = true, isAdmin = false)
        currentUid = "srv_2"
        homeState = lockedServantHomeState
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("move_student_button_stu_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("move_student_button_stu_4").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("تحريك لأعلى").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("تحريك لأسفل").assertDoesNotExist()

        // 3. Unlocked as Admin -> move buttons reappear immediately!
        val (unlockedAdminHomeState, _, _) = buildQaFixture(lockStudentTransfer = false, isAdmin = true)
        currentUid = "srv_admin"
        homeState = unlockedAdminHomeState
        composeTestRule.waitForIdle()
        saveScreenshot("10_home_unlocked_move_buttons", activity = homeActivity)
        composeTestRule.onNodeWithTag("move_student_button_stu_1").assertIsDisplayed()

        // 4. Tapping student avatar on HomeScreen opens full ChildProfileFullSheet (NOT photo picker!)
        composeTestRule.onNodeWithTag("student_avatar_stu_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("child_profile_full_sheet").assertIsDisplayed()
        println("QA_PASS: qa04c_homeScreen_lockHidesMoveButtonsForAdminAndServant")
    }
}
