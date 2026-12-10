package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.Send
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DoubtItem
import com.example.data.model.HomeworkItem
import com.example.data.model.HomeworkSubmission
import com.example.data.model.StudentPortalSnapshot
import com.example.data.security.CryptoUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.YouNexCard
import com.example.ui.components.ZoomableImageDialog
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalYouNexColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeworkAndDoubtsScreen(
    snapshot: StudentPortalSnapshot,
    initialTab: Int = 0,
    uploadProgress: Float?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenPdfInApp: (PdfViewerTarget) -> Unit,
    onSubmitHomework: (String, String, Uri?, (Boolean) -> Unit) -> Unit,
    onAskDoubt: (String, String, String, Uri?, (Boolean) -> Unit) -> Unit,
    onReopenDoubt: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current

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
            // Compact Segmented Toggle: Homework | Ask Doubt
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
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
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (snapshot.homework.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Rounded.Assignment,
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
                                    if (CryptoUtils.safeHttpUrl(hw.fileUrl) != null) {
                                        onOpenPdfInApp(
                                            PdfViewerTarget(
                                                title = hw.title,
                                                subtitle = hw.subject,
                                                url = hw.fileUrl
                                            )
                                        )
                                    } else {
                                        onShowMessage("Worksheet link unavailable.")
                                    }
                                },
                                onUploadClick = { activeHwForUpload = hw }
                            )
                        }
                    }
                    item { Spacer(Modifier.height(6.dp)) }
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
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color.White else ext.textMuted,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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

    YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = homework.title,
                style = MaterialTheme.typography.titleSmall,
                color = ext.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            StatusPill(badgeLabel, badgeBg, badgeFg)
        }

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            StatusPill(homework.subject, ext.secondarySoft, ext.secondaryAccent)
            if (homework.dueDate.isNotBlank()) {
                StatusPill("Due: ${homework.dueDate}", ext.cardBorder, ext.textPrimary)
            }
        }

        if (homework.description.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = homework.description,
                style = MaterialTheme.typography.bodySmall,
                color = ext.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isChecked && submission != null) {
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ext.successSoft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ext.success, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Marks: ${submission.marks?.roundToInt() ?: 0}/${homework.maxMarks}" +
                            if (submission.teacherRemark.isNotBlank()) " • ${submission.teacherRemark}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.success,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (homework.fileUrl.startsWith("http")) {
                OutlinedButton(
                    onClick = onViewWorksheet,
                    modifier = Modifier.weight(1f).height(36.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.viewWorksheet, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            Button(
                onClick = onUploadClick,
                modifier = Modifier.weight(1f).height(36.dp).testTag("upload_hw_${homework.id}"),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isSubmitted) (if (s.isHindi) "अपडेट" else "Update") else s.uploadAnswer,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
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
            selectedLabel = "Image attached (~55KB JPEG)"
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
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(homework.title, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            OutlinedTextField(
                value = textAnswer,
                onValueChange = { textAnswer = it },
                label = { Text(if (s.isHindi) "उत्तर सारांश लिखें" else "Answer Summary / Notes") },
                minLines = 2,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("hw_answer_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f).height(40.dp),
                    shape = RoundedCornerShape(9.dp)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (s.isHindi) "फ़ोटो चुनें" else "Pick Photo", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf", "image/*")) },
                    modifier = Modifier.weight(1f).height(40.dp),
                    shape = RoundedCornerShape(9.dp)
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("PDF / File", style = MaterialTheme.typography.labelSmall)
                }
            }

            if (selectedLabel.isNotBlank()) {
                StatusPill(selectedLabel, ext.successSoft, ext.success)
            }

            if (uploadProgress != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Uploading ${(uploadProgress * 100).roundToInt()}%...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LinearProgressIndicator(
                        progress = { uploadProgress },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp))
                    )
                }
            }

            Button(
                onClick = { onSubmit(textAnswer, selectedUri) },
                enabled = uploadProgress == null && (textAnswer.isNotBlank() || selectedUri != null),
                modifier = Modifier.fillMaxWidth().height(44.dp).testTag("hw_submit_button"),
                shape = RoundedCornerShape(10.dp)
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
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                Text(s.askDoubtTitle, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text(if (s.isHindi) "विषय" else "Subject", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("doubt_subject_input")
                    )
                    OutlinedTextField(
                        value = chapter,
                        onValueChange = { chapter = it },
                        label = { Text(if (s.isHindi) "अध्याय" else "Chapter", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("doubt_chapter_input")
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text(if (s.isHindi) "अपना प्रश्न लिखें..." else "Write your question...", style = MaterialTheme.typography.labelSmall) },
                    minLines = 2,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("doubt_question_input")
                )
                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(0.75f).height(38.dp),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (s.isHindi) "फ़ोटो" else "Photo", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("application/pdf", "image/*")) },
                        modifier = Modifier.weight(0.65f).height(38.dp),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelSmall)
                    }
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
                        modifier = Modifier.weight(1f).height(38.dp).testTag("submit_doubt_button"),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.submitDoubtBtn, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }

                if (selectedUri != null) {
                    Spacer(Modifier.height(6.dp))
                    StatusPill(
                        text = if (s.isHindi) "फ़ाइल संलग्न है" else "Attachment ready",
                        containerColor = ext.successSoft,
                        contentColor = ext.success
                    )
                }

                if (uploadProgress != null) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { uploadProgress },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }

        item {
            Text(s.myDoubtsTitle, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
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
        item { Spacer(Modifier.height(6.dp)) }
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

    YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                StatusPill(doubt.subject.ifBlank { "General" }, ext.primarySoft, MaterialTheme.colorScheme.primary)
                if (doubt.chapter.isNotBlank()) {
                    StatusPill(doubt.chapter, ext.secondarySoft, ext.secondaryAccent)
                }
            }
            StatusPill(doubt.status, statusBg, statusFg)
        }

        Spacer(Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(9.dp),
            color = if (ext.isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (doubt.questionText.isNotBlank()) {
                    Text(doubt.questionText, style = MaterialTheme.typography.bodySmall, color = ext.textPrimary)
                }
                if (doubt.questionImg.startsWith("http")) {
                    AsyncImage(
                        model = doubt.questionImg,
                        contentDescription = "Question attachment",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onZoomImage(doubt.questionImg, "Your Question") }
                    )
                }
            }
        }

        if (hasSolution) {
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = ext.successSoft,
                border = BorderStroke(1.dp, ext.success.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = doubt.teacherName.ifBlank { "Faculty Solution" },
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.success,
                        fontWeight = FontWeight.Bold
                    )
                    if (doubt.solutionText.isNotBlank()) {
                        Text(doubt.solutionText, style = MaterialTheme.typography.bodySmall, color = ext.textPrimary)
                    }
                    if (doubt.solutionImg.startsWith("http")) {
                        AsyncImage(
                            model = doubt.solutionImg,
                            contentDescription = "Teacher solution image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onZoomImage(doubt.solutionImg, "Teacher Solution") }
                        )
                    }
                }
            }

            if (!doubt.status.equals("Reopened", ignoreCase = true)) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onReopen,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp).testTag("reopen_doubt_${doubt.id}"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(reopenLabel, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
