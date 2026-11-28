package com.hrrytest.hrry

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirebaseRepository {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseDatabase.getInstance(FIREBASE_DB_URL)

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun observeAuthUser(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signInWithEmail(email: String, password: String): FirebaseUser {
        val res = auth.signInWithEmailAndPassword(email.trim(), password).await()
        return res.user ?: throw IllegalStateException("Sign in failed")
    }

    suspend fun signUpWithEmail(name: String, email: String, password: String): FirebaseUser {
        val res = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = res.user ?: throw IllegalStateException("Account creation failed")
        val profileReq = UserProfileChangeRequest.Builder()
            .setDisplayName(name.trim())
            .build()
        user.updateProfile(profileReq).await()
        ensureUserProfile(user, explicitName = name.trim())
        return user
    }

    suspend fun signInWithGoogleToken(idToken: String): FirebaseUser {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val res = auth.signInWithCredential(credential).await()
        val user = res.user ?: throw IllegalStateException("Google Sign-In failed")
        ensureUserProfile(user)
        return user
    }

    fun signOut() {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            db.getReference("users/$uid").updateChildren(
                mapOf("online" to false, "lastOnline" to ServerValue.TIMESTAMP)
            )
        }
        auth.signOut()
    }

    suspend fun ensureUserProfile(user: FirebaseUser, explicitName: String? = null) {
        val ref = db.getReference("users/${user.uid}")
        val snap = ref.get().await()
        val existingName = snap.child("name").getValue(String::class.java)
        val name = explicitName?.takeIf { it.isNotBlank() }
            ?: existingName?.takeIf { it.isNotBlank() }
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Student"

        val updates = mutableMapOf<String, Any>(
            "uid" to user.uid,
            "name" to name,
            "email" to (user.email ?: ""),
            "photoUrl" to (user.photoUrl?.toString() ?: ""),
            "online" to true,
            "lastOnline" to ServerValue.TIMESTAMP,
            "appName" to "hrry.test"
        )
        if (!snap.child("coins").exists()) {
            updates["coins"] = 0L
        }
        ref.updateChildren(updates).await()
        ref.onDisconnect().updateChildren(
            mapOf("online" to false, "lastOnline" to ServerValue.TIMESTAMP)
        )
    }

    fun registerFcmToken(uid: String) {
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            if (!token.isNullOrBlank()) {
                db.getReference("users/$uid").updateChildren(
                    mapOf("fcmToken" to token, "fcmUpdatedAt" to ServerValue.TIMESTAMP)
                )
            }
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile> = callbackFlow {
        val ref = db.getReference("users/$uid")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val name = snapshot.child("name").getValue(String::class.java) ?: "Student"
                val email = snapshot.child("email").getValue(String::class.java) ?: ""
                val photoUrl = snapshot.child("photoUrl").getValue(String::class.java) ?: ""
                val coins = snapshot.child("coins").getValue(Long::class.java) ?: 0L

                val attempts = mutableMapOf<String, Int>()
                snapshot.child("attempts").children.forEach { child ->
                    val k = child.key ?: return@forEach
                    val v = child.getValue(Int::class.java) ?: 0
                    attempts[k] = v
                }

                val history = snapshot.child("history").children.mapNotNull { parseHistoryAttempt(it) }
                    .sortedByDescending { it.timestamp }

                trySend(UserProfile(uid, name, email, photoUrl, coins, attempts, history))
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeSubjects(): Flow<List<SubjectItem>> = callbackFlow {
        val ref = db.getReference("subjects")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { child ->
                    val id = child.key ?: return@mapNotNull null
                    val name = child.child("name").getValue(String::class.java) ?: return@mapNotNull null
                    SubjectItem(id, name)
                }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeChapters(): Flow<List<ChapterItem>> = callbackFlow {
        val ref = db.getReference("Searies")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { child ->
                    val id = child.key ?: return@mapNotNull null
                    val subjectId = child.child("subjectId").getValue(String::class.java) ?: ""
                    val name = child.child("name").getValue(String::class.java) ?: ""
                    ChapterItem(id, subjectId, name)
                }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeTests(): Flow<List<TestItem>> = callbackFlow {
        val ref = db.getReference("tests")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { child ->
                    val id = child.key ?: return@mapNotNull null
                    val chapterId = child.child("chapterId").getValue(String::class.java) ?: ""
                    val name = child.child("name").getValue(String::class.java) ?: ""
                    TestItem(id, chapterId, name)
                }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeQuestions(): Flow<List<QuestionItem>> = callbackFlow {
        val ref = db.getReference("questions")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { child ->
                    val id = child.key ?: return@mapNotNull null
                    QuestionItem(
                        id = id,
                        testId = child.child("testId").getValue(String::class.java) ?: "",
                        question = child.child("question").getValue(String::class.java) ?: "",
                        optionA = child.child("optionA").getValue(String::class.java) ?: "",
                        optionB = child.child("optionB").getValue(String::class.java) ?: "",
                        optionC = child.child("optionC").getValue(String::class.java) ?: "",
                        optionD = child.child("optionD").getValue(String::class.java) ?: "",
                        correctAnswer = child.child("correctAnswer").getValue(String::class.java) ?: "A"
                    )
                }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeResults(): Flow<List<HistoryAttempt>> = callbackFlow {
        val ref = db.getReference("results")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { parseHistoryAttempt(it) }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun submitTestAttempt(
        user: UserProfile,
        attempt: HistoryAttempt,
        updatedCoins: Long,
        updatedAttempts: Map<String, Int>,
        updatedHistory: List<HistoryAttempt>
    ) {
        val resultMap = mapOf(
            "uid" to attempt.uid,
            "testId" to attempt.testId,
            "name" to attempt.name,
            "email" to attempt.email,
            "photoUrl" to attempt.photoUrl,
            "date" to attempt.date,
            "score" to attempt.score,
            "total" to attempt.total,
            "timeTaken" to attempt.timeTaken,
            "coins" to attempt.coins,
            "answers" to attempt.answers.map { it ?: -1 },
            "testName" to attempt.testName,
            "subjectName" to attempt.subjectName,
            "questionsSnapshot" to attempt.questionsSnapshot.map {
                mapOf("q" to it.q, "opts" to it.opts, "ans" to it.ans)
            },
            "timestamp" to attempt.timestamp
        )
        db.getReference("results").push().setValue(resultMap).await()

        val historyMaps = updatedHistory.take(100).map { h ->
            mapOf(
                "uid" to h.uid,
                "testId" to h.testId,
                "name" to h.name,
                "date" to h.date,
                "score" to h.score,
                "total" to h.total,
                "timeTaken" to h.timeTaken,
                "coins" to h.coins,
                "answers" to h.answers.map { it ?: -1 },
                "testName" to h.testName,
                "subjectName" to h.subjectName,
                "questionsSnapshot" to h.questionsSnapshot.map {
                    mapOf("q" to it.q, "opts" to it.opts, "ans" to it.ans)
                },
                "timestamp" to h.timestamp
            )
        }

        db.getReference("users/${user.uid}").updateChildren(
            mapOf(
                "coins" to updatedCoins,
                "attempts" to updatedAttempts,
                "history" to historyMaps,
                "lastResultAt" to System.currentTimeMillis()
            )
        ).await()
    }

    // ===== ADMIN CRUD =====
    suspend fun addSubject(name: String) {
        db.getReference("subjects").push().setValue(mapOf("name" to name.trim())).await()
    }

    suspend fun updateSubject(id: String, name: String) {
        db.getReference("subjects/$id").updateChildren(mapOf("name" to name.trim())).await()
    }

    suspend fun deleteSubject(id: String) {
        db.getReference("subjects/$id").removeValue().await()
    }

    suspend fun addChapter(subjectId: String, name: String) {
        db.getReference("Searies").push()
            .setValue(mapOf("subjectId" to subjectId, "name" to name.trim())).await()
    }

    suspend fun updateChapter(id: String, name: String) {
        db.getReference("Searies/$id").updateChildren(mapOf("name" to name.trim())).await()
    }

    suspend fun deleteChapter(id: String) {
        db.getReference("Searies/$id").removeValue().await()
    }

    suspend fun addTest(chapterId: String, name: String): String {
        val ref = db.getReference("tests").push()
        ref.setValue(mapOf("chapterId" to chapterId, "name" to name.trim())).await()
        return ref.key ?: ""
    }

    suspend fun updateTest(id: String, name: String) {
        db.getReference("tests/$id").updateChildren(mapOf("name" to name.trim())).await()
    }

    suspend fun deleteTest(id: String) {
        db.getReference("tests/$id").removeValue().await()
    }

    suspend fun addQuestion(item: QuestionItem) {
        db.getReference("questions").push().setValue(
            mapOf(
                "testId" to item.testId,
                "question" to item.question,
                "optionA" to item.optionA,
                "optionB" to item.optionB,
                "optionC" to item.optionC,
                "optionD" to item.optionD,
                "correctAnswer" to item.correctAnswer
            )
        ).await()
    }

    suspend fun deleteQuestion(id: String) {
        db.getReference("questions/$id").removeValue().await()
    }

    private fun parseHistoryAttempt(snapshot: DataSnapshot): HistoryAttempt? {
        val total = snapshot.child("total").getValue(Int::class.java) ?: 0
        val name = snapshot.child("name").getValue(String::class.java) ?: ""
        if (total <= 0 || name.isBlank()) return null

        val answers = snapshot.child("answers").children.map { child ->
            val v = child.getValue(Int::class.java)
            if (v == null || v < 0) null else v
        }

        val qs = snapshot.child("questionsSnapshot").children.map { qChild ->
            val q = qChild.child("q").getValue(String::class.java) ?: ""
            val opts = qChild.child("opts").children.mapNotNull { it.getValue(String::class.java) }
            val ans = qChild.child("ans").getValue(Int::class.java) ?: 0
            QuestionSnapshot(q, opts, ans)
        }

        val tsAny = snapshot.child("timestamp").value
        val ts = when (tsAny) {
            is Long -> tsAny
            is Number -> tsAny.toLong()
            else -> 0L
        }

        return HistoryAttempt(
            uid = snapshot.child("uid").getValue(String::class.java) ?: "",
            testId = snapshot.child("testId").getValue(String::class.java) ?: "",
            testName = snapshot.child("testName").getValue(String::class.java) ?: "MCQ Test",
            subjectName = snapshot.child("subjectName").getValue(String::class.java) ?: "",
            name = name,
            email = snapshot.child("email").getValue(String::class.java) ?: "",
            photoUrl = snapshot.child("photoUrl").getValue(String::class.java) ?: "",
            date = snapshot.child("date").getValue(String::class.java) ?: "",
            score = snapshot.child("score").getValue(Int::class.java) ?: 0,
            total = total,
            timeTaken = snapshot.child("timeTaken").getValue(Int::class.java) ?: 0,
            coins = snapshot.child("coins").getValue(Int::class.java) ?: 0,
            answers = answers,
            questionsSnapshot = qs,
            timestamp = ts
        )
    }
}
