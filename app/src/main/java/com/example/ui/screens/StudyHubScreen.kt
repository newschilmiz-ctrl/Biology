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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.util.QrAndPdfUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyHubScreen(
    snapshot: StudentPortalSnapshot,
    initialTab: Int = 0,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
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
    val context = LocalContext.current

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

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Segmented Filter Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudyTabPill(
                    label = "${s.tabPdfNotes} (${snapshot.materials.size})",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1.2f).testTag("study_tab_notes")
                )
                StudyTabPill(
                    label = s.tabSyllabusGoals,
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(0.95f).testTag("study_tab_syllabus")
                )
                StudyTabPill(
                    label = "${s.tabSavedLibrary} (${savedMaterials.size})",
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    modifier = Modifier.weight(1f).testTag("study_tab_saved")
                )
            }

            when (selectedTab) {
                0 -> {
                    if (snapshot.isFeeLocked) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            FeeLockedCard(
                                dueAmount = snapshot.dueFee,
                                onViewFeeLedger = onOpenFeeLedger
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text(s.searchNotesHint) },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = ext.cardBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("study_search_input")
                                )
                            }

                            if (subjects.isNotEmpty()) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = selectedSubject.isBlank(),
                                            onClick = { selectedSubject = "" },
                                            label = { Text(s.allSubjects) }
                                        )
                                        subjects.forEach { subj ->
                                            FilterChip(
                                                selected = selectedSubject == subj,
                                                onClick = { selectedSubject = if (selectedSubject == subj) "" else subj },
                                                label = { Text(subj) }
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
                                        openLabel = s.openPdf,
                                        onToggleBookmark = {
                                            onToggleBookmark(mat.id, mat.id in snapshot.bookmarkedMaterialIds)
                                        },
                                        onOpen = {
                                            if (!QrAndPdfUtils.openSafeUrl(context, mat.fileUrl)) {
                                                onShowMessage(
                                                    if (s.isHindi) "मान्य PDF लिंक उपलब्ध नहीं है।"
                                                    else "No valid HTTPS document URL available."
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Syllabus & Study Planner Tab
                    val totalChapters = snapshot.lessonPlans.size
                    val doneChapters = snapshot.lessonPlans.count { item ->
                        val k = CryptoUtils.sanitizeFirebaseKey("${item.subject}_${item.chapter}")
                        snapshot.revisedChapters[k] == true || snapshot.revisedChapters[item.id] == true
                    }
                    val progressFraction = if (totalChapters == 0) 0f else doneChapters.toFloat() / totalChapters.toFloat()

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Progress Bar Card
                        item {
                            YouNexCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = s.chapterRevisionTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ext.textPrimary
                                    )
                                    Text(
                                        text = "$doneChapters/$totalChapters • ${(progressFraction * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ext.success,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(ext.cardBorder)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                                            .height(10.dp)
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
                                    contentPadding = 12.dp
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = isRevised,
                                            onCheckedChange = { onToggleChapterRevised(sanitizedKey, it) },
                                            colors = CheckboxDefaults.colors(checkedColor = ext.success)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = plan.chapter,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = ext.textPrimary,
                                                textDecoration = if (isRevised) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                            val details = listOf(plan.subject, plan.topic, plan.targetDate)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" • ")
                                            if (details.isNotBlank()) {
                                                Text(
                                                    text = details,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ext.textMuted
                                                )
                                            }
                                        }
                                        if (isRevised) {
                                            StatusPill(
                                                text = if (s.isHindi) "पूर्ण" else "Revised",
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
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.dailyGoalsTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.textPrimary
                                )
                                Button(
                                    onClick = { showAddGoalSheet = true },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("add_study_goal_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.addGoalBtn, style = MaterialTheme.typography.labelMedium)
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
                                    contentPadding = 12.dp
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = goal.done,
                                            onCheckedChange = { onToggleStudyGoal(goal.id, it) }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = goal.task,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = ext.textPrimary,
                                                textDecoration = if (goal.done) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                            val meta = listOf(goal.subject, goal.targetDate)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" • ")
                                            if (meta.isNotBlank()) {
                                                Text(meta, style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
                                            }
                                        }
                                        IconButton(onClick = { onDeleteStudyGoal(goal.id) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete Goal",
                                                tint = ext.textMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // Saved Library Tab
                    if (snapshot.isFeeLocked) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            FeeLockedCard(dueAmount = snapshot.dueFee, onViewFeeLedger = onOpenFeeLedger)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        openLabel = s.openPdf,
                                        onToggleBookmark = { onToggleBookmark(mat.id, true) },
                                        onOpen = {
                                            if (!QrAndPdfUtils.openSafeUrl(context, mat.fileUrl)) {
                                                onShowMessage("Invalid document URL.")
                                            }
                                        }
                                    )
                                }
                            }
                        }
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
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else ext.cardSurface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White else ext.textPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MaterialNoteCard(
    material: StudyMaterial,
    isBookmarked: Boolean,
    openLabel: String,
    onToggleBookmark: () -> Unit,
    onOpen: () -> Unit
) {
    val ext = LocalYouNexColors.current
    YouNexCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.dangerSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.PictureAsPdf,
                    contentDescription = "PDF",
                    tint = ext.danger,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = material.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(material.subject, ext.primarySoft, MaterialTheme.colorScheme.primary)
                    if (material.chapter.isNotBlank()) {
                        StatusPill(material.chapter, ext.secondarySoft, ext.secondaryAccent)
                    }
                }
                if (material.description.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = material.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onToggleBookmark,
                modifier = Modifier.testTag("bookmark_material_${material.id}")
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = "Bookmark",
                    tint = if (isBookmarked) ext.warning else ext.textMuted
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = material.createdAt.ifBlank { material.type },
                style = MaterialTheme.typography.bodySmall,
                color = ext.textMuted
            )
            Button(
                onClick = onOpen,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.testTag("open_material_${material.id}")
            ) {
                Text(openLabel, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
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
    var subject by remember { mutableStateOf("") }
    var task by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ext.cardSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(s.addGoalBtn, style = MaterialTheme.typography.headlineSmall, color = ext.textPrimary)
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text(if (s.isHindi) "विषय (उदा. Maths, Reasoning)" else "Subject (e.g., Maths, Reasoning)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("goal_subject_input")
            )
            OutlinedTextField(
                value = task,
                onValueChange = { task = it },
                label = { Text(if (s.isHindi) "अध्ययन लक्ष्य" else "Study Target / Task") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("goal_task_input")
            )
            OutlinedTextField(
                value = targetDate,
                onValueChange = { targetDate = it },
                label = { Text(if (s.isHindi) "लक्ष्य तिथि (YYYY-MM-DD)" else "Target Date (YYYY-MM-DD)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("goal_date_input")
            )
            Button(
                onClick = { if (task.isNotBlank()) onSave(subject, task, targetDate) },
                enabled = task.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("goal_save_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(s.addGoalBtn, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
