package com.hrrytest.hrry

const val ADMIN_UID = "oRbOQHbtK0P34zPCcRY7dIFrYoy2"
const val FIREBASE_DB_URL = "https://hrrytest-93e08-default-rtdb.firebaseio.com"

enum class AppScreen {
    AUTH,
    HOME,
    SUBJECTS,
    CHAPTERS,
    TESTS,
    QUIZ,
    RESULT,
    HISTORY,
    HISTORY_DETAIL,
    ADMIN_SUBJECTS,
    ADMIN_CHAPTERS,
    ADMIN_TESTS,
    ADMIN_QUESTIONS
}

data class UserProfile(
    val uid: String = "",
    val name: String = "Student",
    val email: String = "",
    val photoUrl: String = "",
    val coins: Long = 0L,
    val attempts: Map<String, Int> = emptyMap(),
    val history: List<HistoryAttempt> = emptyList()
)

data class SubjectItem(
    val id: String = "",
    val name: String = ""
)

data class ChapterItem(
    val id: String = "",
    val subjectId: String = "",
    val name: String = ""
)

data class TestItem(
    val id: String = "",
    val chapterId: String = "",
    val name: String = ""
)

data class QuestionItem(
    val id: String = "",
    val testId: String = "",
    val question: String = "",
    val optionA: String = "",
    val optionB: String = "",
    val optionC: String = "",
    val optionD: String = "",
    val correctAnswer: String = "A"
) {
    val optionsList: List<String> get() = listOf(optionA, optionB, optionC, optionD)
    val correctIndex: Int
        get() = when (correctAnswer.trim().uppercase()) {
            "A" -> 0
            "B" -> 1
            "C" -> 2
            "D" -> 3
            else -> 0
        }
}

data class QuestionSnapshot(
    val q: String = "",
    val opts: List<String> = emptyList(),
    val ans: Int = 0
)

data class HistoryAttempt(
    val uid: String = "",
    val testId: String = "",
    val testName: String = "MCQ Test",
    val subjectName: String = "",
    val name: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val date: String = "",
    val score: Int = 0,
    val total: Int = 0,
    val timeTaken: Int = 0,
    val coins: Int = 0,
    val answers: List<Int?> = emptyList(),
    val questionsSnapshot: List<QuestionSnapshot> = emptyList(),
    val timestamp: Long = 0L
)

data class LeaderboardEntry(
    val key: String,
    val uid: String,
    val name: String,
    val photoUrl: String,
    val bestScore: Int,
    val bestTotal: Int,
    val bestPct: Double,
    val bestTimeSeconds: Int,
    val totalCoins: Long,
    val attemptsCount: Int,
    val totalCorrect: Int,
    val totalWrong: Int,
    val history: List<HistoryAttempt>
)

data class ParsedMcqResult(
    val parsed: List<QuestionItem>,
    val skipped: Int
)

data class ChapterTestBatch(
    val testName: String,
    val questions: List<QuestionItem>
)

object McqParser {
    private val splitRegex = Regex("""\n(?=(?:Q\.?\s*|प्रश्न\s*)?\d+[\.\)]\s)""", RegexOption.IGNORE_CASE)
    private val qPrefixRegex = Regex("""^(?:Q\.?\s*|प्रश्न\s*)?\d+[\.\)]\s*""", RegexOption.IGNORE_CASE)
    private val optARegex = Regex("""^(?:\(A\)|A[\.\)]|\(क\)|क[\.\)])\s*""", RegexOption.IGNORE_CASE)
    private val optBRegex = Regex("""^(?:\(B\)|B[\.\)]|\(ख\)|ख[\.\)])\s*""", RegexOption.IGNORE_CASE)
    private val optCRegex = Regex("""^(?:\(C\)|C[\.\)]|\(ग\)|ग[\.\)])\s*""", RegexOption.IGNORE_CASE)
    private val optDRegex = Regex("""^(?:\(D\)|D[\.\)]|\(घ\)|घ[\.\)])\s*""", RegexOption.IGNORE_CASE)
    private val ansPrefixRegex = Regex("""^(?:उत्तर|Answer|Ans|Correct)\s*[:\-–]?\s*""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String, testId: String = ""): ParsedMcqResult {
        val normalized = rawText.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return ParsedMcqResult(emptyList(), 0)

        val blocks = normalized.split(splitRegex)
        val parsed = mutableListOf<QuestionItem>()
        var skipped = 0

        for (block in blocks) {
            val lines = block.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size < 3) {
                skipped++
                continue
            }

            val qLines = mutableListOf<String>()
            var optA = ""
            var optB = ""
            var optC = ""
            var optD = ""
            var correctAns = "A"
            var foundOption = false

            for (line in lines) {
                when {
                    optARegex.containsMatchIn(line) -> {
                        foundOption = true
                        optA = line.replaceFirst(optARegex, "").trim()
                    }
                    optBRegex.containsMatchIn(line) -> {
                        foundOption = true
                        optB = line.replaceFirst(optBRegex, "").trim()
                    }
                    optCRegex.containsMatchIn(line) -> {
                        foundOption = true
                        optC = line.replaceFirst(optCRegex, "").trim()
                    }
                    optDRegex.containsMatchIn(line) -> {
                        foundOption = true
                        optD = line.replaceFirst(optDRegex, "").trim()
                    }
                    ansPrefixRegex.containsMatchIn(line) -> {
                        foundOption = true
                        val ansPart = line.replaceFirst(ansPrefixRegex, "")
                        correctAns = when {
                            Regex("""(\(A\)|\bA\b|\(क\))""", RegexOption.IGNORE_CASE).containsMatchIn(ansPart) -> "A"
                            Regex("""(\(B\)|\bB\b|\(ख\))""", RegexOption.IGNORE_CASE).containsMatchIn(ansPart) -> "B"
                            Regex("""(\(C\)|\bC\b|\(ग\))""", RegexOption.IGNORE_CASE).containsMatchIn(ansPart) -> "C"
                            Regex("""(\(D\)|\bD\b|\(घ\))""", RegexOption.IGNORE_CASE).containsMatchIn(ansPart) -> "D"
                            else -> "A"
                        }
                    }
                    !foundOption -> {
                        val cleaned = if (qLines.isEmpty()) line.replaceFirst(qPrefixRegex, "").trim() else line
                        if (cleaned.isNotEmpty()) qLines.add(cleaned)
                    }
                }
            }

            val qText = qLines.joinToString(" ").trim()
            if (qText.isNotEmpty() && optA.isNotEmpty() && optB.isNotEmpty()) {
                parsed.add(
                    QuestionItem(
                        testId = testId,
                        question = qText,
                        optionA = optA,
                        optionB = optB,
                        optionC = optC,
                        optionD = optD,
                        correctAnswer = correctAns
                    )
                )
            } else {
                skipped++
            }
        }

        return ParsedMcqResult(parsed, skipped)
    }

    fun buildBatches(
        questions: List<QuestionItem>,
        perTest: Int,
        prefix: String,
        startSeriesIndex: Int
    ): List<ChapterTestBatch> {
        val step = perTest.coerceAtLeast(1)
        val cleanPrefix = prefix.trim().ifEmpty { "Test" }
        val batches = mutableListOf<ChapterTestBatch>()
        var idx = 0
        while (idx < questions.size) {
            val end = (idx + step).coerceAtMost(questions.size)
            val slice = questions.subList(idx, end)
            val seriesNum = startSeriesIndex + batches.size
            val qStart = idx + 1
            val qEnd = end
            val name = "$cleanPrefix $seriesNum (Q $qStart-$qEnd)"
            batches.add(ChapterTestBatch(name, slice))
            idx = end
        }
        return batches
    }
}
