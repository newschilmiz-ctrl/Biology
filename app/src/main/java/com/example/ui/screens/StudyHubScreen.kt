package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StudentPortalSnapshot
import com.example.data.model.StudyMaterial
import com.example.data.security.CryptoUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeeLockedCard
import com.example.ui.components.StatusPill
import com.example.ui.components.YouNexCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalYouNexColors
import com.example.ui.theme.RoyalBlue
import com.example.util.OfflineNoteRecord
import com.example.util.OfflineNotesManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyHubScreen(
    snapshot: StudentPortalSnapshot,
    offlineNotes: List<OfflineNoteRecord>,
    downloadingMaterialIds: Set<String>,
    initialTab: Int = 0,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenPdfInApp: (PdfViewerTarget) -> Unit,
    onDownloadNote: (StudyMaterial) -> Unit,
    onDeleteOfflineNote: (String) -> Unit,
    onToggleBookmark: (String, Boolean) -> Unit,
    onToggleChapterRevised: (String, Boolean) -> Unit,
    onAddStudyGoal: (String, String, String) -> Unit,
    onToggleStudyGoal: (String, Boolean) -> Unit,
    onDeleteStudyGoal: (String) -> Unit,
    onOpenFeeLedger: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current

    var selectedTab by remember { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) { selectedTab = initialTab }

    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("") }
    var showAddGoalSheet by remember { mutableStateOf(false) }

    val savedMaterials = remember(snapshot.materials, snapshot.bookmarkedMaterialIds) {
        snapshot.materials.filter { it.id in snapshot.bookmarkedMaterialIds }
    }
    val subjects = remember(snapshot.materials) {
        snapshot.materials.map { it.subject }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filteredMaterials = remember(snapshot.materials, searchQuery, selectedSubject) {
        snapshot.materials.filter { mat ->
            val matchSub = selectedSubject.isBlank() || mat.subject.equals(selectedSubject, ignoreCase = true)
            val q = searchQuery.trim().lowercase()
            val matchSearch = q.isEmpty() ||
                mat.title.lowercase().contains(q) ||
                mat.subject.lowercase().contains(q) ||
                mat.chapter.lowercase().contains(q)
            matchSub && matchSearch
        }
    }

    val offlineById = remember(offlineNotes) { offlineNotes.associateBy { it.materialId } }

    fun openMaterialInApp(mat: StudyMaterial) {
        val localRec = offlineById[mat.id]
        val subtitle = listOf(mat.subject, mat.chapter).filter { it.isNotBlank() }.joinToString(" • ")
        if (localRec != null) {
            onOpenPdfInApp(
                PdfViewerTarget(
                    title = mat.title,
                    subtitle = subtitle,
                    url = mat.fileUrl,
                    localPath = localRec.localPath
                )
            )
            return
        }
        if (CryptoUtils.safeHttpUrl(mat.fileUrl) != null) {
            onOpenPdfInApp(PdfViewerTarget(title = mat.title, subtitle = subtitle, url = mat.fileUrl))
        } else {
            onShowMessage(
                if (s.isHindi) "मान्य PDF लिंक उपलब्ध नहीं है।"
                else "No valid HTTPS document URL available."
            )
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact 4-Pill Segmented Bar: Notes | Syllabus | Saved | Offline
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
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    StudyTabPill(
                        label = if (s.isHindi) "नोट्स (${snapshot.materials.size})" else "Notes (${snapshot.materials.size})",
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1.05f).testTag("study_tab_notes")
                    )
                    StudyTabPill(
                        label = if (s.isHindi) "सिलेबस" else "Syllabus",
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.weight(0.9f).testTag("study_tab_syllabus")
                    )
                    StudyTabPill(
                        label = if (s.isHindi) "सेव (${savedMaterials.size})" else "Saved (${savedMaterials.size})",
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        modifier = Modifier.weight(0.95f).testTag("study_tab_saved")
                    )
                    StudyTabPill(
                        label = if (s.isHindi) "ऑफ़लाइन (${offlineNotes.size})" else "Offline (${offlineNotes.size})",
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        modifier = Modifier.weight(1.08f).testTag("study_tab_offline")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    if (snapshot.isFeeLocked) {
                        Box(modifier = Modifier.padding(12.dp)) {
                            FeeLockedCard(
                                dueAmount = snapshot.dueFee,
                                onViewFeeLedger = onOpenFeeLedger
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            // Compact Search Bar
                            item {
                                CompactSearchField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = s.searchNotesHint,
                                    modifier = Modifier.testTag("study_search_input")
                                )
                            }

                            // Compact Subject Filter Pills
                            if (subjects.isNotEmpty()) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CompactFilterPill(
                                            label = s.allSubjects,
                                            selected = selectedSubject.isBlank(),
                                            onClick = { selectedSubject = "" }
                                        )
                                        subjects.forEach { subj ->
                                            CompactFilterPill(
                                                label = subj,
                                                selected = selectedSubject == subj,
                                                onClick = { selectedSubject = if (selectedSubject == subj) "" else subj }
                                            )
                                        }
                                    }
                                }
                            }

                            if (filteredMaterials.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.Description,
                                        title = s.tabPdfNotes,
                                        subtitle = s.noNotesFound
                                    )
                                }
                            } else {
                                items(filteredMaterials, key = { it.id }) { mat ->
                                    MaterialNoteCard(
                                        material = mat,
                                        isBookmarked = mat.id in snapshot.bookmarkedMaterialIds,
                                        isDownloadedOffline = offlineById.containsKey(mat.id),
                                        isDownloading = mat.id in downloadingMaterialIds,
                                        onOpen = { openMaterialInApp(mat) },
                                        onDownload = { onDownloadNote(mat) },
                                        onToggleBookmark = {
                                            onToggleBookmark(mat.id, mat.id in snapshot.bookmarkedMaterialIds)
                                        }
                                    )
                                }
                            }
                            item { Spacer(Modifier.height(6.dp)) }
                        }
                    }
                }

                1 -> {
                    // Compact Syllabus & Study Planner Tab
                    val totalChapters = snapshot.lessonPlans.size
                    val doneChapters = snapshot.lessonPlans.count { item ->
                        val k = CryptoUtils.sanitizeFirebaseKey("${item.subject}_${item.chapter}")
                        snapshot.revisedChapters[k] == true || snapshot.revisedChapters[item.id] == true
                    }
                    val progressFraction = if (totalChapters == 0) 0f else doneChapters.toFloat() / totalChapters.toFloat()

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        item {
                            YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = s.chapterRevisionTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ext.textPrimary
                                    )
                                    Text(
                                        text = "$doneChapters/$totalChapters • ${(progressFraction * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.success,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(ext.cardBorder)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Brush.horizontalGradient(listOf(RoyalBlue, EmeraldSuccess)))
                                    )
                                }
                            }
                        }

                        if (snapshot.lessonPlans.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Checklist,
                                    title = s.chapterRevisionTitle,
                                    subtitle = if (s.isHindi) "कोचिंग द्वारा सिलेबस अपडेट होने पर यहां दिखेगा।" else "Syllabus chapters published by your coaching will appear here."
                                )
                            }
                        } else {
                            items(snapshot.lessonPlans, key = { it.id }) { plan ->
                                val sanitizedKey = CryptoUtils.sanitizeFirebaseKey("${plan.subject}_${plan.chapter}")
                                val isRevised = snapshot.revisedChapters[sanitizedKey] == true || snapshot.revisedChapters[plan.id] == true
                                YouNexCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onToggleChapterRevised(sanitizedKey, !isRevised) },
                                    contentPadding = 8.dp
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = isRevised,
                                            onCheckedChange = { onToggleChapterRevised(sanitizedKey, it) },
                                            colors = CheckboxDefaults.colors(checkedColor = ext.success),
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = plan.chapter,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ext.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textDecoration = if (isRevised) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                            val details = listOf(plan.subject, plan.topic, plan.targetDate)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" • ")
                                            if (details.isNotBlank()) {
                                                Text(
                                                    text = details,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ext.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (isRevised) {
                                            StatusPill(
                                                text = if (s.isHindi) "पूर्ण" else "Done",
                                                containerColor = ext.successSoft,
                                                contentColor = ext.success
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Daily Study Goals Header
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.dailyGoalsTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.textPrimary
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showAddGoalSheet = true }
                                        .testTag("add_study_goal_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(s.addGoalBtn, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (snapshot.studyGoals.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.TrackChanges,
                                    title = s.dailyGoalsTitle,
                                    subtitle = s.noGoalsYet
                                )
                            }
                        } else {
                            items(snapshot.studyGoals, key = { it.id }) { goal ->
                                YouNexCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onToggleStudyGoal(goal.id, !goal.done) },
                                    contentPadding = 8.dp
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = goal.done,
                                            onCheckedChange = { onToggleStudyGoal(goal.id, it) },
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = goal.task,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = ext.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textDecoration = if (goal.done) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                            val meta = listOf(goal.subject, goal.targetDate)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" • ")
                                            if (meta.isNotBlank()) {
                                                Text(meta, style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDeleteStudyGoal(goal.id) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete Goal",
                                                tint = ext.textMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                    }
                }

                2 -> {
                    // Compact Saved Library Tab
                    if (snapshot.isFeeLocked) {
                        Box(modifier = Modifier.padding(12.dp)) {
                            FeeLockedCard(dueAmount = snapshot.dueFee, onViewFeeLedger = onOpenFeeLedger)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            if (savedMaterials.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.Bookmark,
                                        title = s.tabSavedLibrary,
                                        subtitle = s.noSavedItems
                                    )
                                }
                            } else {
                                items(savedMaterials, key = { it.id }) { mat ->
                                    MaterialNoteCard(
                                        material = mat,
                                        isBookmarked = true,
                                        isDownloadedOffline = offlineById.containsKey(mat.id),
                                        isDownloading = mat.id in downloadingMaterialIds,
                                        onOpen = { openMaterialInApp(mat) },
                                        onDownload = { onDownloadNote(mat) },
                                        onToggleBookmark = { onToggleBookmark(mat.id, true) }
                                    )
                                }
                            }
                            item { Spacer(Modifier.height(6.dp)) }
                        }
                    }
                }

                3 -> {
                    // 100% Offline Downloaded Notes Manager Tab
                    val totalSizeBytes = remember(offlineNotes) { offlineNotes.sumOf { it.sizeBytes } }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        if (offlineNotes.isNotEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ext.successSoft,
                                    border = BorderStroke(1.dp, ext.success.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.OfflinePin, contentDescription = null, tint = ext.success, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (s.isHindi) "${offlineNotes.size} नोट्स बिना इंटरनेट के उपलब्ध" else "${offlineNotes.size} notes ready without internet",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ext.success,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Text(
                                            text = OfflineNotesManager.formatFileSize(totalSizeBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.success,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        if (offlineNotes.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.OfflinePin,
                                    title = if (s.isHindi) "ऑफ़लाइन डाउनलोड्स" else "Offline Downloads",
                                    subtitle = if (s.isHindi) "किसी भी नोट्स पर डाउनलोड आइकन दबाएं — वे यहाँ बिना इंटरनेट के खुलेंगे।" else "Tap the download icon on any note to save it here for 100% offline reading."
                                )
                            }
                        } else {
                            items(offlineNotes, key = { it.materialId }) { rec ->
                                OfflineNoteCard(
                                    record = rec,
                                    onOpen = {
                                        val sub = listOf(rec.subject, rec.chapter).filter { it.isNotBlank() }.joinToString(" • ")
                                        onOpenPdfInApp(
                                            PdfViewerTarget(
                                                title = rec.title,
                                                subtitle = sub,
                                                url = rec.sourceUrl,
                                                localPath = rec.localPath
                                            )
                                        )
                                    },
                                    onDelete = { onDeleteOfflineNote(rec.materialId) }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                    }
                }
            }
        }
    }

    if (showAddGoalSheet) {
        AddStudyGoalBottomSheet(
            onDismiss = { showAddGoalSheet = false },
            onSave = { subject, task, targetDate ->
                onAddStudyGoal(subject, task, targetDate)
                showAddGoalSheet = false
            }
        )
    }
}

@Composable
private fun StudyTabPill(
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
private fun CompactSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    Surface(
        modifier = modifier.fillMaxWidth().height(38.dp),
        shape = RoundedCornerShape(10.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                tint = ext.textMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        color = ext.textPrimary,
                        fontSize = 13.sp
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = ext.textMuted,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onValueChange("") }
                )
            }
        }
    }
}

@Composable
private fun CompactFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ext = LocalYouNexColors.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) ext.secondaryAccent else ext.cardSurface,
        border = BorderStroke(1.dp, if (selected) ext.secondaryAccent else ext.cardBorder),
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color.White else ext.textPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MaterialNoteCard(
    material: StudyMaterial,
    isBookmarked: Boolean,
    isDownloadedOffline: Boolean,
    isDownloading: Boolean,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val ext = LocalYouNexColors.current
    YouNexCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("open_material_${material.id}"),
        onClick = onOpen,
        contentPadding = 10.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Compact PDF Icon Badge
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(ext.dangerSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.PictureAsPdf,
                    contentDescription = "Open PDF",
                    tint = ext.danger,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.width(10.dp))

            // Title + Compact Meta Line
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = material.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ext.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    StatusPill(
                        text = material.subject,
                        containerColor = ext.primarySoft,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    val meta = listOf(material.chapter, material.createdAt)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            // Offline Download Icon Button
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (isDownloadedOffline) ext.successSoft else ext.primarySoft,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable(enabled = !isDownloading, onClick = onDownload)
                    .testTag("download_material_${material.id}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = if (isDownloadedOffline) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                            contentDescription = if (isDownloadedOffline) "Saved Offline" else "Download Note Offline",
                            tint = if (isDownloadedOffline) ext.success else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            // Bookmark Icon Button
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (isBookmarked) ext.warningSoft else Color.Transparent,
                border = if (isBookmarked) null else BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable(onClick = onToggleBookmark)
                    .testTag("bookmark_material_${material.id}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = if (isBookmarked) ext.warning else ext.textMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineNoteCard(
    record: OfflineNoteRecord,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalYouNexColors.current
    YouNexCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_note_${record.materialId}"),
        onClick = onOpen,
        contentPadding = 10.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(ext.successSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.OfflinePin,
                    contentDescription = "Open Offline",
                    tint = ext.success,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ext.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (record.subject.isNotBlank()) {
                        StatusPill(record.subject, ext.primarySoft, MaterialTheme.colorScheme.primary)
                    }
                    StatusPill(
                        OfflineNotesManager.formatFileSize(record.sizeBytes),
                        ext.successSoft,
                        ext.success
                    )
                    if (record.chapter.isNotBlank()) {
                        Text(
                            text = record.chapter,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = ext.dangerSoft,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable(onClick = onDelete)
                    .testTag("delete_offline_${record.materialId}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete Offline File",
                        tint = ext.danger,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddStudyGoalBottomSheet(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val taskFocus = remember { FocusRequester() }
    val dateFocus = remember { FocusRequester() }
    var subject by remember { mutableStateOf("") }
    var task by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ext.cardSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(s.addGoalBtn, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text(if (s.isHindi) "विषय (उदा. Maths, Reasoning)" else "Subject (e.g., Maths, Reasoning)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { taskFocus.requestFocus() }),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("goal_subject_input")
            )
            OutlinedTextField(
                value = task,
                onValueChange = { task = it },
                label = { Text(if (s.isHindi) "अध्ययन लक्ष्य" else "Study Target / Task") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { dateFocus.requestFocus() }),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(taskFocus)
                    .testTag("goal_task_input")
            )
            OutlinedTextField(
                value = targetDate,
                onValueChange = { targetDate = it },
                label = { Text(if (s.isHindi) "लक्ष्य तिथि (YYYY-MM-DD)" else "Target Date (YYYY-MM-DD)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        keyboardController?.hide()
                        if (task.isNotBlank()) onSave(subject, task, targetDate)
                    }
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(dateFocus)
                    .testTag("goal_date_input")
            )
            Button(
                onClick = {
                    keyboardController?.hide()
                    if (task.isNotBlank()) onSave(subject, task, targetDate)
                },
                enabled = task.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(44.dp).testTag("goal_save_button"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(s.addGoalBtn, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
