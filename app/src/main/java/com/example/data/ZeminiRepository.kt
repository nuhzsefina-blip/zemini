package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.CaseMessage
import com.example.model.DraftType
import com.example.model.GeminiModelOption
import com.example.model.LegalCase
import com.example.model.StyleDoc
import com.example.model.UserWorkspace
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class ZeminiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google መለያ መግባት ያስፈልጋል።")
    }

    private fun assertMatchingUser(expectedUserId: String) {
        val uid = requireUserId()
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
    }

    fun observeWorkspace(userId: String): Flow<UserWorkspace?> = flow {
        assertMatchingUser(userId)
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserWorkspace::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamFailureIfSameUser(userId, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeCases(userId: String): Flow<List<LegalCase>> = flow {
        assertMatchingUser(userId)
        val path = "users/$userId/cases"
        emitAll(
            db.collection("users").document(userId).collection("cases")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LegalCase::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamFailureIfSameUser(userId, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMessages(userId: String, caseId: String): Flow<List<CaseMessage>> = flow {
        assertMatchingUser(userId)
        val path = "users/$userId/cases/$caseId/messages"
        emitAll(
            db.collection("users").document(userId)
                .collection("cases").document(caseId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CaseMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamFailureIfSameUser(userId, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeStyleDocs(userId: String): Flow<List<StyleDoc>> = flow {
        assertMatchingUser(userId)
        val path = "users/$userId/styleDocs"
        emitAll(
            db.collection("users").document(userId).collection("styleDocs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StyleDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamFailureIfSameUser(userId, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    private fun logStreamFailureIfSameUser(
        userId: String,
        error: Throwable,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    suspend fun ensureWorkspaceInitialized(userId: String): Result<Unit> {
        val userDocPath = "users/$userId"
        return try {
            assertMatchingUser(userId)
            val userRef = db.collection("users").document(userId)
            val snapshot = userRef.get().await()
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to userId,
                    "courtName" to "ፍርድ ቤት",
                    "preferredModel" to GeminiModelOption.HYDROGEN.modelId,
                    "styleGuide" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()
            }

            val casesSnap = userRef.collection("cases").limit(1).get().await()
            if (casesSnap.isEmpty) {
                val sampleRef = userRef.collection("cases").document()
                val sampleCase = mapOf(
                    "userId" to userId,
                    "title" to "መዝገብ ቁጥር — የናሙና ጉዳይ",
                    "category" to "ፍትሐብሔር / ምክክር",
                    "summary" to "",
                    "draft" to "",
                    "draftType" to DraftType.RULING.storedValue,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                sampleRef.set(sampleCase).await()

                val msgRef = sampleRef.collection("messages").document()
                val welcomeMsg = mapOf(
                    "userId" to userId,
                    "role" to "bot",
                    "text" to "ሰላም ወዳጄ! እኔ ዘመናይ (Zemini) ነኝ። አሁን ብዙ ፎቶዎችን በአንድ ጊዜ በማያያዝ፣ በድምጽ በመነጋገር፣ እንዲሁም በ «የአጻጻፍ መመሪያ» ክፍል የሰራናቸውን ዶክመንቶች ጭነህ በአንተ የአጻጻፍ ስልት የክስና መልስ ማጠቃለያ እና የውሳኔ/ብይን ረቂቅ ማዘጋጀት እንችላለን።",
                    "imageCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                msgRef.set(welcomeMsg).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDocPath)
            Result.failure(e)
        }
    }

    suspend fun createCase(
        userId: String,
        title: String,
        category: String
    ): Result<String> {
        val cleanTitle = title.trim().take(200)
        val cleanCategory = category.trim().ifEmpty { "አጠቃላይ" }.take(100)
        val casesPath = "users/$userId/cases"
        return try {
            assertMatchingUser(userId)
            require(cleanTitle.isNotEmpty()) { "የመዝገቡ ርዕስ ባዶ መሆን አይችልም።" }
            val docRef = db.collection("users").document(userId).collection("cases").document()
            val payload = mapOf(
                "userId" to userId,
                "title" to cleanTitle,
                "category" to cleanCategory,
                "summary" to "",
                "draft" to "",
                "draftType" to DraftType.RULING.storedValue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, casesPath)
            Result.failure(e)
        }
    }

    suspend fun updateCaseSummary(userId: String, caseId: String, summary: String): Result<Unit> {
        val docPath = "users/$userId/cases/$caseId"
        return try {
            assertMatchingUser(userId)
            require(caseId.isNotBlank()) { "Case ID is required" }
            val boundedSummary = summary.take(100_000)
            db.document(docPath).update(
                mapOf(
                    "summary" to boundedSummary,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCaseDraft(
        userId: String,
        caseId: String,
        draft: String,
        draftType: DraftType
    ): Result<Unit> {
        val docPath = "users/$userId/cases/$caseId"
        return try {
            assertMatchingUser(userId)
            require(caseId.isNotBlank()) { "Case ID is required" }
            val boundedDraft = draft.take(150_000)
            db.document(docPath).update(
                mapOf(
                    "draft" to boundedDraft,
                    "draftType" to draftType.storedValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCase(userId: String, caseId: String): Result<Unit> {
        val docPath = "users/$userId/cases/$caseId"
        return try {
            assertMatchingUser(userId)
            require(caseId.isNotBlank()) { "Case ID is required" }
            val caseRef = db.document(docPath)
            val msgs = caseRef.collection("messages").get().await()
            for (doc in msgs.documents) {
                doc.reference.delete().await()
            }
            caseRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        userId: String,
        caseId: String,
        role: String,
        text: String,
        imageCount: Int = 0
    ): Result<Unit> {
        val path = "users/$userId/cases/$caseId/messages"
        return try {
            assertMatchingUser(userId)
            require(caseId.isNotBlank()) { "Case ID is required" }
            val validRole = if (role == "bot") "bot" else "user"
            val boundedText = text.trim().ifEmpty { "..." }.take(100_000)
            val boundedImages = imageCount.coerceIn(0, 10)
            val msgRef = db.collection("users").document(userId)
                .collection("cases").document(caseId)
                .collection("messages").document()
            val payload = mapOf(
                "userId" to userId,
                "role" to validRole,
                "text" to boundedText,
                "imageCount" to boundedImages,
                "createdAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(payload).await()
            db.document("users/$userId/cases/$caseId")
                .update("updatedAt", FieldValue.serverTimestamp())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addStyleDoc(userId: String, name: String, content: String): Result<Unit> {
        val path = "users/$userId/styleDocs"
        return try {
            assertMatchingUser(userId)
            val cleanName = name.trim().ifEmpty { "document.txt" }.take(200)
            val cleanContent = content.trim().take(50_000)
            require(cleanContent.isNotEmpty()) { "የዶክመንቱ ይዘት ባዶ መሆን አይችልም።" }
            val docRef = db.collection("users").document(userId).collection("styleDocs").document()
            val payload = mapOf(
                "userId" to userId,
                "name" to cleanName,
                "content" to cleanContent,
                "charCount" to cleanContent.length,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStyleDoc(userId: String, docId: String): Result<Unit> {
        val path = "users/$userId/styleDocs/$docId"
        return try {
            assertMatchingUser(userId)
            require(docId.isNotBlank()) { "Doc ID is required" }
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        userId: String,
        courtName: String,
        preferredModel: GeminiModelOption
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            assertMatchingUser(userId)
            val cleanCourt = courtName.trim().ifEmpty { "ፍርድ ቤት" }.take(120)
            db.document(path).update(
                mapOf(
                    "courtName" to cleanCourt,
                    "preferredModel" to preferredModel.modelId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStyleGuide(userId: String, styleGuide: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            assertMatchingUser(userId)
            db.document(path).update(
                mapOf(
                    "styleGuide" to styleGuide.take(50_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun exportWorkspaceToJson(
        userId: String,
        workspace: UserWorkspace?,
        cases: List<LegalCase>,
        styleDocs: List<StyleDoc>
    ): Result<String> {
        return try {
            assertMatchingUser(userId)
            val root = JSONObject()
            root.put("app", "zemini")
            root.put("version", 2)
            root.put("courtName", workspace?.courtName ?: "ፍርድ ቤት")
            root.put("styleGuide", workspace?.styleGuide ?: "")

            val docsArr = JSONArray()
            styleDocs.forEach { d ->
                docsArr.put(JSONObject().apply {
                    put("name", d.name)
                    put("content", d.content)
                })
            }
            root.put("styleDocs", docsArr)

            val casesArr = JSONArray()
            for (c in cases) {
                val msgsSnap = db.collection("users").document(userId)
                    .collection("cases").document(c.id)
                    .collection("messages")
                    .orderBy("createdAt", Query.Direction.ASCENDING)
                    .get().await()
                val msgsArr = JSONArray()
                msgsSnap.toObjects(CaseMessage::class.java).forEach { m ->
                    msgsArr.put(JSONObject().apply {
                        put("role", m.role)
                        put("text", m.text)
                    })
                }
                casesArr.put(JSONObject().apply {
                    put("id", c.id)
                    put("title", c.title)
                    put("category", c.category)
                    put("summary", c.summary)
                    put("draft", c.draft)
                    put("draftType", c.draftType)
                    put("messages", msgsArr)
                })
            }
            root.put("cases", casesArr)
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importWorkspaceFromJson(userId: String, jsonText: String): Result<Pair<Int, Int>> {
        val path = "users/$userId"
        return try {
            assertMatchingUser(userId)
            val parsed = JSONObject(jsonText)
            val incomingStyleGuide = parsed.optString("styleGuide", "")
            val incomingCourt = parsed.optString("courtName", "")
            if (incomingStyleGuide.isNotBlank()) {
                updateStyleGuide(userId, incomingStyleGuide)
            }
            if (incomingCourt.isNotBlank()) {
                db.document(path).update(
                    mapOf(
                        "courtName" to incomingCourt.take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val incomingDocs = parsed.optJSONArray("styleDocs")
            var docsAdded = 0
            if (incomingDocs != null) {
                for (i in 0 until incomingDocs.length()) {
                    val obj = incomingDocs.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "")
                    val content = obj.optString("content", "")
                    if (name.isNotBlank() && content.isNotBlank()) {
                        addStyleDoc(userId, name, content)
                        docsAdded++
                    }
                }
            }

            val incomingCases = parsed.optJSONArray("cases")
                ?: throw IllegalArgumentException("ትክክለኛ የመዛግብት JSON ፋይል አይደለም።")

            var casesAdded = 0
            for (i in 0 until incomingCases.length()) {
                val obj = incomingCases.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim().take(200)
                if (title.isEmpty()) continue
                val category = obj.optString("category", "አጠቃላይ").trim().ifEmpty { "አጠቃላይ" }.take(100)
                val summary = obj.optString("summary", "").take(100_000)
                val draft = obj.optString("draft", "").take(150_000)
                val draftType = DraftType.fromStored(obj.optString("draftType", DraftType.RULING.storedValue)).storedValue

                val caseRef = db.collection("users").document(userId).collection("cases").document()
                caseRef.set(
                    mapOf(
                        "userId" to userId,
                        "title" to title,
                        "category" to category,
                        "summary" to summary,
                        "draft" to draft,
                        "draftType" to draftType,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                casesAdded++

                val msgs = obj.optJSONArray("messages")
                if (msgs != null) {
                    for (j in 0 until msgs.length()) {
                        val mObj = msgs.optJSONObject(j) ?: continue
                        val mText = mObj.optString("text", "").trim().take(100_000)
                        if (mText.isEmpty()) continue
                        val mRole = if (mObj.optString("role") == "bot") "bot" else "user"
                        caseRef.collection("messages").document().set(
                            mapOf(
                                "userId" to userId,
                                "role" to mRole,
                                "text" to mText,
                                "imageCount" to 0,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(casesAdded to docsAdded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
