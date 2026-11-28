package com.hrrytest.hrry

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val IosBg = Color(0xFF0A0A0C)
private val IosCard = Color(0x991C1C1E)
private val IosBorder = Color(0x14FFFFFF)
private val IosPrimary = Color(0xFF5E5CE6)
private val IosCyan = Color(0xFF64D2FF)
private val IosEmerald = Color(0xFF32D74B)
private val IosRose = Color(0xFFFF453A)
private val IosMuted = Color(0xFF8E8E93)

@Composable
fun AdminRouterScreen(state: HrryUiState, vm: MainViewModel) {
    if (!state.isAdmin) {
        Box(
            modifier = Modifier.fillMaxSize().background(IosBg).padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(IosCard)
                    .border(1.dp, IosBorder, RoundedCornerShape(24.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("🔐", fontSize = 36.sp)
                Spacer(Modifier.height(10.dp))
                Text("Admin Panel Locked", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.White)
                Spacer(Modifier.height(6.dp))
                Text("Only Admin UID ($ADMIN_UID) can access this panel.", fontSize = 12.sp, color = IosMuted)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { vm.navigate(AppScreen.HOME) }, colors = ButtonDefaults.buttonColors(containerColor = IosPrimary)) {
                    Text("Back to Student App")
                }
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(IosBg)) {
        when (state.screen) {
            AppScreen.ADMIN_SUBJECTS -> AdminSubjectsScreen(state, vm)
            AppScreen.ADMIN_CHAPTERS -> AdminChaptersScreen(state, vm)
            AppScreen.ADMIN_TESTS -> AdminTestsScreen(state, vm)
            AppScreen.ADMIN_QUESTIONS -> AdminQuestionsScreen(state, vm)
            else -> AdminSubjectsScreen(state, vm)
        }

        if (state.uploadProgress.active) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xC0000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xFF1C1C20))
                        .border(1.dp, IosBorder, RoundedCornerShape(26.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = IosEmerald)
                    Spacer(Modifier.height(12.dp))
                    Text(state.uploadProgress.title, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${state.uploadProgress.uploaded} / ${state.uploadProgress.total}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = IosEmerald
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (state.uploadProgress.total > 0)
                                state.uploadProgress.uploaded.toFloat() / state.uploadProgress.total
                            else 0f
                        },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                        color = IosEmerald,
                        trackColor = Color(0x14FFFFFF)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(state.uploadProgress.subtitle, fontSize = 12.sp, color = IosMuted)
                }
            }
        }
    }
}

@Composable
private fun AdminSubjectsScreen(state: HrryUiState, vm: MainViewModel) {
    var showAdd by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<SubjectItem?>(null) }

    Scaffold(
        containerColor = IosBg,
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }, containerColor = IosPrimary, contentColor = Color.White) {
                Icon(Icons.Default.Add, contentDescription = "Add Subject")
            }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Subjects", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Text("Manage all subjects", fontSize = 12.sp, color = IosMuted)
                }
                TextButton(onClick = { vm.navigate(AppScreen.HOME) }) {
                    Text("🏠 Student", color = IosCyan, fontWeight = FontWeight.Bold)
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.subjects) { sub ->
                    AdminRowCard(
                        badge = "📚",
                        title = sub.name,
                        onOpen = { vm.openAdminSubject(sub) },
                        onEdit = { editTarget = sub },
                        onDelete = { vm.deleteSubject(sub.id) }
                    )
                }
            }
        }
    }

    if (showAdd) {
        TextInputDialog(
            title = "नया विषय (Subject) जोड़ें",
            initial = "",
            onDismiss = { showAdd = false },
            onSave = { name -> vm.addSubject(name); showAdd = false }
        )
    }
    editTarget?.let { sub ->
        TextInputDialog(
            title = "विषय संपादित करें",
            initial = sub.name,
            onDismiss = { editTarget = null },
            onSave = { name -> vm.editSubject(sub.id, name); editTarget = null }
        )
    }
}

@Composable
private fun AdminChaptersScreen(state: HrryUiState, vm: MainViewModel) {
    val subId = state.activeSubject?.id ?: ""
    val chapters = state.chapters.filter { it.subjectId == subId }
    var showAdd by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<ChapterItem?>(null) }

    Scaffold(
        containerColor = IosBg,
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }, containerColor = IosPrimary, contentColor = Color.White) {
                Icon(Icons.Default.Add, contentDescription = "Add Chapter")
            }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp)) {
            AdminTopBar(state.activeSubject?.name ?: "Chapters", "Subject Chapters") {
                vm.navigate(AppScreen.ADMIN_SUBJECTS)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(chapters) { chap ->
                    AdminRowCard(
                        badge = "📖",
                        title = chap.name,
                        onOpen = { vm.openAdminChapter(chap) },
                        onEdit = { editTarget = chap },
                        onDelete = { vm.deleteChapter(chap.id) }
                    )
                }
            }
        }
    }

    if (showAdd) {
        TextInputDialog("नया अध्याय (Chapter) जोड़ें", "", { showAdd = false }) { name ->
            vm.addChapter(name); showAdd = false
        }
    }
    editTarget?.let { chap ->
        TextInputDialog("चैप्टर संपादित करें", chap.name, { editTarget = null }) { name ->
            vm.editChapter(chap.id, name); editTarget = null
        }
    }
}

@Composable
private fun AdminTestsScreen(state: HrryUiState, vm: MainViewModel) {
    val chapId = state.activeChapter?.id ?: ""
    val tests = state.tests.filter { it.chapterId == chapId }
    var showAdd by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<TestItem?>(null) }

    var rawText by remember { mutableStateOf("") }
    var perTestText by remember { mutableStateOf("10") }
    var prefixText by remember { mutableStateOf("Test") }

    val parsedPreview = remember(rawText) { McqParser.parse(rawText) }
    val perTestNum = perTestText.toIntOrNull()?.coerceAtLeast(1) ?: 10
    val batchesPreview = remember(parsedPreview.parsed, perTestNum, prefixText, tests.size) {
        McqParser.buildBatches(parsedPreview.parsed, perTestNum, prefixText, tests.size + 1)
    }

    Scaffold(
        containerColor = IosBg,
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }, containerColor = IosPrimary, contentColor = Color.White) {
                Icon(Icons.Default.Add, contentDescription = "Add Test")
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AdminTopBar(state.activeChapter?.name ?: "Tests", "Chapter Tests (All Free)") {
                    vm.navigate(AppScreen.ADMIN_CHAPTERS)
                }
            }

            // Bulk Auto-Split MCQs Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(IosCard)
                        .border(1.dp, IosBorder, RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("📦 BULK AUTO-SPLIT MCQS", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = IosMuted)
                        Text("${parsedPreview.parsed.size} detected", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = IosCyan)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        placeholder = { Text("Paste raw MCQs here...", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth().height(130.dp),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = perTestText,
                            onValueChange = { perTestText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Qs Per Test", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = prefixText,
                            onValueChange = { prefixText = it },
                            label = { Text("Series Prefix", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10, 15, 20, 25, 50).forEach { preset ->
                            FilterChip(
                                selected = perTestText == preset.toString(),
                                onClick = { perTestText = preset.toString() },
                                label = { Text("${preset}Q", fontSize = 11.sp) }
                            )
                        }
                    }

                    if (batchesPreview.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "✨ ${batchesPreview.size} Series: " + batchesPreview.take(3).joinToString(", ") { it.testName },
                            fontSize = 11.sp,
                            color = IosCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            vm.uploadAutoSplitChapterTests(rawText, perTestNum, prefixText) {
                                rawText = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IosEmerald)
                    ) {
                        Text("⚡ Auto-Create Tests & Upload", fontWeight = FontWeight.Black, color = Color.Black)
                    }

                    state.uploadReport?.let { rep ->
                        Spacer(Modifier.height(10.dp))
                        Text(rep, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IosEmerald)
                    }
                }
            }

            item {
                Text("Existing Chapter Tests (${tests.size})", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }

            items(tests) { test ->
                AdminRowCard(
                    badge = "📝",
                    title = test.name,
                    onOpen = { vm.openAdminTest(test) },
                    onEdit = { editTarget = test },
                    onDelete = { vm.deleteTest(test.id) }
                )
            }
        }
    }

    if (showAdd) {
        TextInputDialog("नया टेस्ट (Test) जोड़ें", "", { showAdd = false }) { name ->
            vm.addTest(name); showAdd = false
        }
    }
    editTarget?.let { t ->
        TextInputDialog("टेस्ट संपादित करें", t.name, { editTarget = null }) { name ->
            vm.editTest(t.id, name); editTarget = null
        }
    }
}

@Composable
private fun AdminQuestionsScreen(state: HrryUiState, vm: MainViewModel) {
    val testId = state.activeTest?.id ?: ""
    val qs = state.allQuestions.filter { it.testId == testId }
    var rawText by remember { mutableStateOf("") }
    val preview = remember(rawText) { McqParser.parse(rawText, testId) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(IosBg).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminTopBar(state.activeTest?.name ?: "Questions", "Auto-Parser Import") {
                vm.navigate(AppScreen.ADMIN_TESTS)
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(IosCard)
                    .border(1.dp, IosBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("PASTE RAW MCQS", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = IosMuted)
                    Text("${preview.parsed.size} detected", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = IosCyan)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = { Text("1. Question...\n(A) ...\n(B) ...\nउत्तर: (A)", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    shape = RoundedCornerShape(16.dp)
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { vm.uploadBulkToSingleTest(rawText) { rawText = "" } },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IosEmerald)
                ) {
                    Text("Auto-Detect & Upload", fontWeight = FontWeight.Black, color = Color.Black)
                }
                state.uploadReport?.let { rep ->
                    Spacer(Modifier.height(8.dp))
                    Text(rep, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IosEmerald)
                }
            }
        }

        item {
            Text("Existing Questions (${qs.size})", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }

        itemsIndexed(qs) { idx, q ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(IosCard)
                    .border(1.dp, IosBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Q${idx + 1} • Ans: ${q.correctAnswer}", fontSize = 12.sp, fontWeight = FontWeight.Black, color = IosEmerald)
                    IconButton(onClick = { vm.deleteQuestion(q.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = IosRose)
                    }
                }
                Text(q.question, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}

@Composable
private fun AdminTopBar(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0x14FFFFFF))
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 12.sp, color = IosMuted)
        }
    }
}

@Composable
private fun AdminRowCard(
    badge: String,
    title: String,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(IosCard)
            .border(1.dp, IosBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x265E5CE6)),
            contentAlignment = Alignment.Center
        ) {
            Text(badge, fontSize = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = IosCyan) }
        IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = IosRose) }
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C20),
        title = { Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold) },
        text = {
            OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onSave(text) },
                colors = ButtonDefaults.buttonColors(containerColor = IosPrimary)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = IosMuted) }
        }
    )
}
