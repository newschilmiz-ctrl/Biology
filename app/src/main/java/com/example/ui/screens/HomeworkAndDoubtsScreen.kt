package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DoubtItem
import com.example.data.model.HomeworkItem
import com.example.data.model.HomeworkSubmission
import com.example.data.model.StudentPortalSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.YouNexCard
import com.example.ui.components.ZoomableImageDialog
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalYouNexColors
import com.example.util.QrAndPdfUtils
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeworkAndDoubtsScreen(
    snapshot: StudentPortalSnapshot,
    initialTab: Int = 0,
    uploadProgress: Float?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onSubmitHomework: (String, String, Uri?, (Boolean) -> Unit) -> Unit,
    onAskDoubt: (String, String, String, Uri?, (Boolean) -> Unit) -> Unit,
    onReopenDoubt: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) { selectedTab = initialTab }

    var activeHwForUpload by remember { mutableStateOf<HomeworkItem?>(null) }
    var zoomImageUrl by remember { mutableStateOf<Pair<String, String>?>(null) }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Segmented Toggle: Homework | Ask Doubt
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkTabPill(
                    label = "${s.tabHomework} (${snapshot.homework.size})",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f).testTag("work_tab_homework")
                )
                WorkTabPill(
                    label = "${s.tabAskDoubt} (${snapshot.doubts.size})",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f).testTag("work_tab_doubts")
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (snapshot.homework.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Assignment,
                                title = s.tabHomework,
                                subtitle = s.noHomework
                            )
                        }
                    } else {
                        items(snapshot.homework, key = { it.id }) { hw ->
                            val submission = snapshot.homeworkSubmissions[hw.id]
                            HomeworkCard(
                                homework = hw,
                                submission = submission,
                                onViewWorksheet = {
                                    if (!QrAndPdfUtils.openSafeUrl(context, hw.fileUrl)) {
                                        onShowMessage("Worksheet link unavailable.")
                                    }
                                },
                                onUploadClick = { activeHwForUpload = hw }
                            )
                        }
                    }
                }
            } else {
                DoubtsSection(
                    doubts = snapshot.doubts,
                    uploadProgress = uploadProgress,
                    onAskDoubt = onAskDoubt,
                    onReopenDoubt = onReopenDoubt,
                    onZoomImage = { url, title -> zoomImageUrl = url to title }
                )
            }
        }
    }

    activeHwForUpload?.let { hw ->
        UploadHomeworkBottomSheet(
            homework = hw,
            existingSubmission = snapshot.homeworkSubmissions[hw.id],
            uploadProgress = uploadProgress,
            onDismiss = { activeHwForUpload = null },
            onSubmit = { textAnswer, uri ->
                onSubmitHomework(hw.id, textAnswer, uri) { success ->
                    if (success) activeHwForUpload = null
                }
            }
        )
    }

    zoomImageUrl?.let { (url, title) ->
        ZoomableImageDialog(
            imageUrl = url,
            title = title,
            onDismiss = { zoomImageUrl = null }
        )
    }
}

@Composable
private fun WorkTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else ext.cardSurface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else ext.textPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun HomeworkCard(
    homework: HomeworkItem,
    submission: HomeworkSubmission?,
    onViewWorksheet: () -> Unit,
    onUploadClick: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current

    val isChecked = submission?.status.equals("Checked", ignoreCase = true) || submission?.marks != null
    val isSubmitted = submission != null

    val (badgeLabel, badgeBg, badgeFg) = when {
        isChecked -> Triple(s.checked, ext.successSoft, ext.success)
        isSubmitted -> Triple(s.submitted, ext.primarySoft, MaterialTheme.colorScheme.primary)
        else -> Triple(s.pending, ext.warningSoft, ext.warning)
    }

    YouNexCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(homework.title, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(homework.subject, ext.secondarySoft, ext.secondaryAccent)
                    if (homework.dueDate.isNotBlank()) {
                        StatusPill("Due: ${homework.dueDate}", ext.cardBorder, ext.textPrimary)
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(badgeLabel, badgeBg, badgeFg)
        }

        if (homework.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(homework.description, style = MaterialTheme.typography.bodyMedium, color = ext.textMuted)
        }

        if (isChecked && submission != null) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ext.successSoft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ext.success, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Marks: ${submission.marks?.roundToInt() ?: 0}/${homework.maxMarks}",
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.success,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (submission.teacherRemark.isNotBlank()) {
                        Text(
                            text = "Remark: ${submission.teacherRemark}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textPrimary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (homework.fileUrl.startsWith("http")) {
                OutlinedButton(
                    onClick = onViewWorksheet,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.viewWorksheet, style = MaterialTheme.typography.labelMedium)
                }
            }
            Button(
                onClick = onUploadClick,
                modifier = Modifier.weight(1f).testTag("upload_hw_${homework.id}"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isSubmitted) (if (s.isHindi) "अपडेट करें" else "Update Answer") else s.uploadAnswer,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UploadHomeworkBottomSheet(
    homework: HomeworkItem,
    existingSubmission: HomeworkSubmission?,
    uploadProgress: Float?,
    onDismiss: () -> Unit,
    onSubmit: (String, Uri?) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    var textAnswer by remember { mutableStateOf(existingSubmission?.textAnswer.orEmpty()) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedLabel by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            selectedLabel = "Image attached (compressed to ~55KB JPEG)"
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            selectedLabel = "Document/PDF attached (max 12MB)"
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ext.cardSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(homework.title, style = MaterialTheme.typography.titleLarge, color = ext.textPrimary)
            OutlinedTextField(
                value = textAnswer,
                onValueChange = { textAnswer = it },
                label = { Text(if (s.isHindi) "उत्तर सारांश लिखें" else "Answer Summary / Notes") },
                minLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("hw_answer_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (s.isHindi) "फ़ोटो चुनें" else "Pick Photo")
                }
                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf", "image/*")) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF / File")
                }
            }

            if (selectedLabel.isNotBlank()) {
                StatusPill(selectedLabel, ext.successSoft, ext.success)
            }

            if (uploadProgress != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Uploading ${(uploadProgress * 100).roundToInt()}%...",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LinearProgressIndicator(
                        progress = { uploadProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
                    )
                }
            }

            Button(
                onClick = { onSubmit(textAnswer, selectedUri) },
                enabled = uploadProgress == null && (textAnswer.isNotBlank() || selectedUri != null),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("hw_submit_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(s.uploadAnswer, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DoubtsSection(
    doubts: List<DoubtItem>,
    uploadProgress: Float?,
    onAskDoubt: (String, String, String, Uri?, (Boolean) -> Unit) -> Unit,
    onReopenDoubt: (String) -> Unit,
    onZoomImage: (String, String) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current

    var subject by remember { mutableStateOf("") }
    var chapter by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) selectedUri = uri }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) selectedUri = uri }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Ask Doubt Composer Card
        item {
            YouNexCard(modifier = Modifier.fillMaxWidth()) {
                Text(s.askDoubtTitle, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text(if (s.isHindi) "विषय" else "Subject") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("doubt_subject_input")
                    )
                    OutlinedTextField(
                        value = chapter,
                        onValueChange = { chapter = it },
                        label = { Text(if (s.isHindi) "अध्याय" else "Chapter") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("doubt_chapter_input")
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text(if (s.isHindi) "अपना प्रश्न यहां लिखें..." else "Write your question clearly...") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("doubt_question_input")
                )
                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (s.isHindi) "फ़ोटो" else "Photo")
                    }
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("application/pdf", "image/*")) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF")
                    }
                }

                if (selectedUri != null) {
                    Spacer(Modifier.height(8.dp))
                    StatusPill(
                        text = if (s.isHindi) "फ़ाइल संलग्न है" else "Attachment ready to upload",
                        containerColor = ext.successSoft,
                        contentColor = ext.success
                    )
                }

                if (uploadProgress != null) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { uploadProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
                    )
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        onAskDoubt(subject, chapter, question, selectedUri) { ok ->
                            if (ok) {
                                question = ""
                                selectedUri = null
                            }
                        }
                    },
                    enabled = uploadProgress == null && (question.isNotBlank() || selectedUri != null),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_doubt_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.submitDoubtBtn, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        item {
            Text(s.myDoubtsTitle, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
        }

        if (doubts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Forum,
                    title = s.myDoubtsTitle,
                    subtitle = s.noDoubts
                )
            }
        } else {
            items(doubts, key = { it.id }) { doubt ->
                DoubtThreadCard(
                    doubt = doubt,
                    reopenLabel = s.reopenDoubtBtn,
                    onReopen = { onReopenDoubt(doubt.id) },
                    onZoomImage = onZoomImage
                )
            }
        }
    }
}

@Composable
private fun DoubtThreadCard(
    doubt: DoubtItem,
    reopenLabel: String,
    onReopen: () -> Unit,
    onZoomImage: (String, String) -> Unit
) {
    val ext = LocalYouNexColors.current
    val hasSolution = doubt.solutionText.isNotBlank() || doubt.solutionImg.startsWith("http")
    val (statusBg, statusFg) = when {
        doubt.status.equals("Resolved", ignoreCase = true) || doubt.status.equals("Answered", ignoreCase = true) ->
            ext.successSoft to ext.success
        doubt.status.equals("Reopened", ignoreCase = true) ->
            ext.secondarySoft to ext.secondaryAccent
        else -> ext.warningSoft to ext.warning
    }

    YouNexCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(doubt.subject.ifBlank { "General" }, ext.primarySoft, MaterialTheme.colorScheme.primary)
                if (doubt.chapter.isNotBlank()) {
                    StatusPill(doubt.chapter, ext.secondarySoft, ext.secondaryAccent)
                }
            }
            StatusPill(doubt.status, statusBg, statusFg)
        }

        Spacer(Modifier.height(10.dp))
        // Student question bubble
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (ext.isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (doubt.questionText.isNotBlank()) {
                    Text(doubt.questionText, style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
                }
                if (doubt.questionImg.startsWith("http")) {
                    AsyncImage(
                        model = doubt.questionImg,
                        contentDescription = "Question attachment",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onZoomImage(doubt.questionImg, "Your Question") }
                    )
                }
            }
        }

        // Teacher Solution bubble
        if (hasSolution) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ext.successSoft,
                border = BorderStroke(1.dp, ext.success.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = doubt.teacherName.ifBlank { "Faculty Solution" },
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.success,
                        fontWeight = FontWeight.Bold
                    )
                    if (doubt.solutionText.isNotBlank()) {
                        Text(doubt.solutionText, style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
                    }
                    if (doubt.solutionImg.startsWith("http")) {
                        AsyncImage(
                            model = doubt.solutionImg,
                            contentDescription = "Teacher solution image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onZoomImage(doubt.solutionImg, "Teacher Solution") }
                        )
                    }
                }
            }

            if (!doubt.status.equals("Reopened", ignoreCase = true)) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onReopen,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("reopen_doubt_${doubt.id}")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(reopenLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
