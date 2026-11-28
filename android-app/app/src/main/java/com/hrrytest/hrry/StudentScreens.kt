package com.hrrytest.hrry

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val BgCard = Color(0xD9121826)
private val BorderSubtle = Color(0x14FFFFFF)
private val Primary = Color(0xFF6366F1)
private val PrimaryGlow = Color(0xFF818CF8)
private val Cyan = Color(0xFF06B6D4)
private val Emerald = Color(0xFF10B981)
private val Rose = Color(0xFFF43F5E)
private val Amber = Color(0xFFF59E0B)
private val Gold = Color(0xFFFFD700)
private val Muted = Color(0xFF94A3B8)

@Composable
fun HomeScreen(state: HrryUiState, vm: MainViewModel) {
    val user = state.userProfile
    val solvedSet = remember(user?.history) {
        val set = mutableSetOf<String>()
        user?.history?.forEach { attempt ->
            attempt.questionsSnapshot.forEachIndexed { i, q ->
                if (attempt.answers.getOrNull(i) == q.ans) set.add(q.q)
            }
        }
        set.size
    }
    var selectedTopper by remember { mutableStateOf<LeaderboardEntry?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(Primary, Cyan))),
                    contentAlignment = Alignment.Center
                ) {
                    if (!user?.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = user?.photoUrl,
                            contentDescription = "Avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = (user?.name ?: "S").take(1).uppercase(),
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user?.name ?: "Student",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Color.White
                    )
                    Text(
                        text = user?.email?.ifBlank { "Signed In" } ?: "Signed In",
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Muted
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0x26F59E0B))
                        .border(1.dp, Color(0x66F59E0B), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("🪙 ${user?.coins ?: 0} PTS", color = Gold, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
                if (state.isAdmin) {
                    SmallIconBtn("⚙️") { vm.navigate(AppScreen.ADMIN_SUBJECTS) }
                }
                SmallIconBtn("↪") { vm.signOut() }
            }
        }

        // My Test History strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x0AFFFFFF))
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                .clickable { vm.navigate(AppScreen.HISTORY) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📜  My Test History", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("View All →", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Cyan)
        }

        Spacer(Modifier.height(10.dp))

        // Metrics Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BgCard)
                .border(1.dp, Color(0x4D6366F1), RoundedCornerShape(20.dp))
                .padding(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("100% FREE PLATFORM", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryGlow)
                Text("● Live Sync", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Emerald)
            }
            Text("Available Tests Database", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("${state.subjects.size}", "SUBJECTS", Modifier.weight(1f))
                MetricTile("FREE", "ALL TESTS", Modifier.weight(1f))
                MetricTile("$solvedSet / ${state.allQuestions.size}", "QS SOLVED", Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(10.dp))

        // Real-Time Leaderboard
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0x660F172A))
                .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
                .padding(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🏆 GLOBAL TOPPERS (REAL-TIME)", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Muted)
                Text("● Live", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Emerald)
            }
            Spacer(Modifier.height(8.dp))

            if (state.leaderboard.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No toppers recorded yet. Be the first!", color = Muted, fontSize = 13.sp)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.leaderboard) { index, item ->
                        val rank = index + 1
                        val isMe = user?.uid == item.uid
                        val medal = when (rank) {
                            1 -> "🥇"
                            2 -> "🥈"
                            3 -> "🥉"
                            else -> "$rank"
                        }
                        val badgeLabel = when (rank) {
                            1 -> "⚡ GRANDMASTER TOPPER"
                            2 -> "🔥 HEROIC MASTER"
                            3 -> "💎 ELITE RANKER"
                            else -> null
                        }
                        val timeText = if (item.bestTimeSeconds > 0) "${item.bestTimeSeconds / 60}m ${item.bestTimeSeconds % 60}s" else "N/A"
                        val pctText = "${(item.bestPct * 100).toInt()}%"

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (rank == 1) Color(0x28F59E0B) else Color(0x08FFFFFF))
                                .border(
                                    1.dp,
                                    if (isMe) PrimaryGlow else if (rank == 1) Color(0x80F59E0B) else BorderSubtle,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { selectedTopper = item }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (rank <= 3) Amber else Primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(medal, fontWeight = FontWeight.Black, fontSize = 14.sp, color = Color.White)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.name}${if (isMe) " (You)" else ""}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.5.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (badgeLabel != null) {
                                    Text(badgeLabel, fontSize = 9.sp, fontWeight = FontWeight.Black, color = Gold)
                                }
                                Text("🎯 $pctText • ⏱️ $timeText • ${item.attemptsCount} Test(s)", fontSize = 10.sp, color = Muted)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${item.bestScore} / ${item.bestTotal}", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, color = Cyan)
                                Text("🪙 ${item.totalCoins} PTS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Gold)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Button(
            onClick = { vm.navigate(AppScreen.SUBJECTS) },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary)
        ) {
            Text("▶  START TEST (FREE)", fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
        Text(
            text = "Hrry Test • Developed by Himanshu Raj Yadav",
            fontSize = 10.sp,
            color = Muted,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 6.dp)
        )
    }

    selectedTopper?.let { topper ->
        AlertDialog(
            onDismissRequest = { selectedTopper = null },
            containerColor = Color(0xFF0F172A),
            title = { Text(topper.name, fontWeight = FontWeight.Black, color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Best Score: ${topper.bestScore} / ${topper.bestTotal}", color = Cyan, fontWeight = FontWeight.Bold)
                    Text("Total Coins: 🪙 ${topper.totalCoins} PTS", color = Gold, fontWeight = FontWeight.Bold)
                    Text("Tests Given: ${topper.attemptsCount} | Correct: ${topper.totalCorrect} | Wrong: ${topper.totalWrong}", color = Muted, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedTopper = null }) { Text("Close", color = Cyan) }
            }
        )
    }
}

@Composable
fun SubjectsScreen(state: HrryUiState, vm: MainViewModel) {
    val icons = listOf("📚", "🧪", "📐", "🧮", "💻", "🌍")
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        ScreenHeader("Select Subject") { vm.navigate(AppScreen.HOME) }
        if (state.subjects.isEmpty()) {
            EmptyBox("No subjects available yet.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(state.subjects) { idx, sub ->
                    SelectionCard(
                        icon = icons[idx % icons.size],
                        title = sub.name,
                        subtitle = "Tap to view Chapters",
                        badge = "→",
                        badgeColor = Cyan
                    ) { vm.openSubject(sub) }
                }
            }
        }
    }
}

@Composable
fun ChaptersScreen(state: HrryUiState, vm: MainViewModel) {
    val subjectId = state.activeSubject?.id ?: ""
    val chapters = state.chapters.filter { it.subjectId == subjectId }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        ScreenHeader(state.activeSubject?.name ?: "Select Chapter") { vm.navigate(AppScreen.SUBJECTS) }
        if (chapters.isEmpty()) {
            EmptyBox("No chapters added yet.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(chapters) { idx, chap ->
                    SelectionCard(
                        icon = "📖",
                        title = chap.name,
                        subtitle = "Chapter #${idx + 1}",
                        badge = "→",
                        badgeColor = Cyan
                    ) { vm.openChapter(chap) }
                }
            }
        }
    }
}

@Composable
fun TestsScreen(state: HrryUiState, vm: MainViewModel) {
    val chapterId = state.activeChapter?.id ?: ""
    val tests = state.tests.filter { it.chapterId == chapterId }
    val history = state.userProfile?.history.orEmpty()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        ScreenHeader(state.activeChapter?.name ?: "Select Test") { vm.navigate(AppScreen.CHAPTERS) }
        if (tests.isEmpty()) {
            EmptyBox("No tests available yet.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(tests) { test ->
                    val recs = history.filter { it.testId == test.id || it.testName == test.name }
                    val done = recs.isNotEmpty()
                    val best = recs.maxByOrNull { it.score }
                    SelectionCard(
                        icon = if (done) "🏆" else "📝",
                        title = test.name,
                        subtitle = if (done && best != null) "Best: ${best.score}/${best.total} • Tap to Retry Free" else "🆓 Free • Direct Start",
                        badge = if (done) "✓ DONE" else "▶ FREE",
                        badgeColor = if (done) Emerald else Cyan
                    ) { vm.startFreeTest(test) }
                }
            }
        }
    }
}

@Composable
fun QuizScreen(state: HrryUiState, vm: MainViewModel) {
    val qs = state.quizQuestions
    val idx = state.currentQuestionIndex
    val q = qs.getOrNull(idx) ?: return
    val revealed = state.revealedAnswers.getOrNull(idx) == true
    val selected = state.userAnswers.getOrNull(idx)
    val letters = listOf("A", "B", "C", "D")

    var showPalette by remember { mutableStateOf(false) }
    var showExitWarning by remember { mutableStateOf(false) }
    var pickWarning by remember { mutableStateOf(false) }

    LaunchedEffect(idx) { pickWarning = false }

    val mins = state.timeTakenSeconds / 60
    val secs = state.timeTakenSeconds % 60
    val timeFormatted = "%02d:%02d".format(mins, secs)

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallIconBtn("←") { showExitWarning = true }
                SmallIconBtn("☷") { showPalette = true }
            }
            Text("Q ${idx + 1} / ${qs.size}", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = Muted)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x1FF43F5E))
                    .border(1.dp, Color(0x4DF43F5E), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("⏱️ $timeFormatted", color = Rose, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { (idx + 1).toFloat() / qs.size.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(10.dp)),
            color = Cyan,
            trackColor = Color(0x14FFFFFF)
        )
        Spacer(Modifier.height(12.dp))

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            // Question Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(BgCard)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "QUESTION ${idx + 1}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = PrimaryGlow,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x266366F1))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (state.autoVoiceEnabled) Color(0x2206B6D4) else Color(0x0DFFFFFF))
                                .border(1.dp, if (state.autoVoiceEnabled) Cyan else BorderSubtle, RoundedCornerShape(10.dp))
                                .clickable { vm.toggleAutoVoice() }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (state.autoVoiceEnabled) "Auto: ON" else "Auto: OFF",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (state.autoVoiceEnabled) Cyan else Muted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (state.isSpeaking) Color(0x3306B6D4) else Color(0x226366F1))
                                .border(1.dp, if (state.isSpeaking) Cyan else Primary, RoundedCornerShape(10.dp))
                                .clickable { vm.speakCurrentQuestion() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🔊", fontSize = 16.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(q.question, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, lineHeight = 22.sp)
            }

            Spacer(Modifier.height(12.dp))

            // Options
            q.optionsList.forEachIndexed { optIdx, optText ->
                if (optText.isBlank()) return@forEachIndexed
                val isSel = selected == optIdx
                val isCorrect = optIdx == q.correctIndex
                val bg = when {
                    revealed && isCorrect -> Color(0x2810B981)
                    revealed && isSel && !isCorrect -> Color(0x28F43F5E)
                    isSel -> Color(0x266366F1)
                    else -> Color(0x08FFFFFF)
                }
                val brd = when {
                    revealed && isCorrect -> Emerald
                    revealed && isSel && !isCorrect -> Rose
                    isSel -> Primary
                    else -> BorderSubtle
                }
                val ind = when {
                    revealed && isCorrect -> "✓"
                    revealed && isSel && !isCorrect -> "✕"
                    else -> letters[optIdx]
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bg)
                        .border(1.5.dp, brd, RoundedCornerShape(14.dp))
                        .clickable(enabled = !revealed) { vm.selectAnswer(optIdx) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (revealed && isCorrect) Emerald else if (revealed && isSel) Rose else Color(0x10FFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(ind, fontWeight = FontWeight.Black, fontSize = 12.sp, color = Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(optText, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }

            if (revealed) {
                val rightLabel = "${letters[q.correctIndex]}. ${q.optionsList.getOrElse(q.correctIndex) { "" }}"
                val ok = selected == q.correctIndex
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (ok) Color(0x1F10B981) else Color(0x1FF43F5E))
                        .border(1.dp, if (ok) Emerald else Rose, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = if (ok) "✅ सही उत्तर!\nCorrect Answer: $rightLabel" else "❌ आपका उत्तर गलत है।\n✅ सही उत्तर: $rightLabel",
                        color = if (ok) Color(0xFF6EE7B7) else Color(0xFFFDA4AF),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else if (pickWarning) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x1FF43F5E))
                        .border(1.dp, Rose, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text("⚠️ पहले इस प्रश्न का उत्तर चुनें।", color = Color(0xFFFDA4AF), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (idx == qs.lastIndex) {
            Button(
                onClick = { vm.submitQuiz() },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald)
            ) {
                Text("✓ FINAL SUBMIT", fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { if (idx > 0) vm.goToQuestion(idx - 1) },
                enabled = idx > 0,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("← PREV", fontWeight = FontWeight.ExtraBold)
            }
            if (idx < qs.lastIndex) {
                Button(
                    onClick = {
                        if (selected == null) pickWarning = true
                        else vm.goToQuestion(idx + 1)
                    },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                ) {
                    Text("NEXT →", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }

    if (showPalette) {
        AlertDialog(
            onDismissRequest = { showPalette = false },
            containerColor = Color(0xFF0F172A),
            title = { Text("Question Navigator", color = Color.White, fontWeight = FontWeight.Black) },
            text = {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 260.dp)
                ) {
                    itemsIndexed(qs) { qIdx, _ ->
                        val answered = state.userAnswers.getOrNull(qIdx) != null
                        val current = qIdx == idx
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (answered) Primary else Color(0x0DFFFFFF))
                                .border(2.dp, if (current) Cyan else BorderSubtle, RoundedCornerShape(10.dp))
                                .clickable {
                                    vm.goToQuestion(qIdx)
                                    showPalette = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${qIdx + 1}", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPalette = false }) { Text("Close", color = Cyan) } }
        )
    }

    if (showExitWarning) {
        AlertDialog(
            onDismissRequest = { showExitWarning = false },
            containerColor = Color(0xFF1F1218),
            title = { Text("⚠️ Test से बाहर निकलें?", color = Color(0xFFFDA4AF), fontWeight = FontWeight.Black) },
            text = { Text("अगर आप अभी बाहर निकलते हैं, तो यह test submit नहीं होगा।", color = Color.White) },
            confirmButton = {
                Button(
                    onClick = {
                        showExitWarning = false
                        vm.navigate(AppScreen.TESTS)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Rose)
                ) { Text("बंद करें") }
            },
            dismissButton = {
                TextButton(onClick = { showExitWarning = false }) { Text("जारी रखें", color = Color.White) }
            }
        )
    }
}

@Composable
fun ResultScreen(state: HrryUiState, vm: MainViewModel) {
    val res = state.quizResult
    val animatedEarned by animateIntAsState(
        targetValue = res.earnedCoins,
        animationSpec = tween(durationMillis = 1000),
        label = "earnedCoins"
    )
    val animatedTotalCoins by animateIntAsState(
        targetValue = res.newCoins.toInt(),
        animationSpec = tween(durationMillis = 1200),
        label = "totalCoins"
    )

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🏆 TEST COMPLETED", fontSize = 17.sp, fontWeight = FontWeight.Black, color = Color.White)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x26F59E0B))
                    .border(1.dp, Color(0x66F59E0B), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("🪙 $animatedTotalCoins PTS", color = Gold, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BgCard)
                .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("STUDENT: ${(state.userProfile?.name ?: "STUDENT").uppercase()}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Muted)
            Spacer(Modifier.height(6.dp))
            Text("${res.correct} / ${res.total}", fontSize = 38.sp, fontWeight = FontWeight.Black, color = Cyan)
            Text("Accuracy: ${res.accuracy}%", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Emerald)
            Spacer(Modifier.height(8.dp))
            Text("+$animatedEarned PTS Earned!${res.bonusMsg}", fontSize = 13.sp, fontWeight = FontWeight.Black, color = Gold)
        }

        Spacer(Modifier.height(14.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("${res.correct}", "CORRECT", Modifier.weight(1f), Emerald)
            MetricTile("${res.wrong}", "WRONG", Modifier.weight(1f), Rose)
            MetricTile("${res.skipped}", "SKIPPED", Modifier.weight(1f), Amber)
        }

        Spacer(Modifier.weight(1f))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { vm.retryActiveTest() },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("🔄 RETRY", fontWeight = FontWeight.ExtraBold)
            }
            Button(
                onClick = { vm.navigate(AppScreen.HOME) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("🏠 DASHBOARD", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
fun HistoryScreen(state: HrryUiState, vm: MainViewModel) {
    val history = state.userProfile?.history.orEmpty()
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        ScreenHeader("My Test History") { vm.navigate(AppScreen.HOME) }
        if (history.isEmpty()) {
            EmptyBox("You have not completed any tests yet.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(history) { item ->
                    SelectionCard(
                        icon = "📝",
                        title = item.testName,
                        subtitle = item.date,
                        badge = "${item.score} / ${item.total}",
                        badgeColor = if (item.score > item.total / 2) Emerald else Rose
                    ) { vm.openHistoryDetail(item) }
                }
            }
        }
    }
}

@Composable
fun HistoryDetailScreen(state: HrryUiState, vm: MainViewModel) {
    val attempt = state.selectedHistoryAttempt ?: return
    val letters = listOf("A", "B", "C", "D")
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        ScreenHeader("Attempt Review") { vm.navigate(AppScreen.HISTORY) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(BgCard)
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(attempt.testName, fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 14.sp)
            Text(attempt.date, fontSize = 10.sp, color = Muted)
            Text("${attempt.score} / ${attempt.total}", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Cyan)
        }
        Spacer(Modifier.height(12.dp))
        Text("🔍 QUESTION ANALYSIS", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Muted)
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(attempt.questionsSnapshot) { idx, q ->
                val userAns = attempt.answers.getOrNull(idx)
                val ok = userAns == q.ans
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x0AFFFFFF))
                        .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text("Q${idx + 1}: ${q.q}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(4.dp))
                    if (userAns == null) {
                        Text("⚪ Not Attempted (Skipped)", fontSize = 11.sp, color = Amber)
                    } else {
                        Text(
                            text = "${if (ok) "✓" else "✖"} Your Answer: ${letters.getOrElse(userAns) { "?" }}. ${q.opts.getOrElse(userAns) { "" }}",
                            fontSize = 11.sp,
                            color = if (ok) Emerald else Rose
                        )
                    }
                    if (!ok) {
                        Text(
                            text = "✓ Correct: ${letters.getOrElse(q.ans) { "A" }}. ${q.opts.getOrElse(q.ans) { "" }}",
                            fontSize = 11.sp,
                            color = Emerald
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SmallIconBtn("←", onBack)
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
        )
        Image(
            painter = painterResource(id = R.drawable.app_logo),
            contentDescription = null,
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
        )
    }
}

@Composable
private fun SmallIconBtn(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x10FFFFFF))
            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MetricTile(value: String, label: String, modifier: Modifier, valueColor: Color = Cyan) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x08FFFFFF))
            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Black, color = valueColor)
        Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Muted)
    }
}

@Composable
private fun SelectionCard(
    icon: String,
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BgCard)
            .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(Color(0x266366F1)),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, fontSize = 20.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 11.sp, color = Muted)
        }
        Text(badge, fontSize = 12.sp, fontWeight = FontWeight.Black, color = badgeColor)
    }
}

@Composable
private fun EmptyBox(msg: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(msg, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
