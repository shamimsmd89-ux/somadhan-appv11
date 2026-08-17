package com.example.data.repository

import android.util.Log
import com.example.data.dao.UserDao
import com.example.data.entity.BidEntity
import com.example.data.entity.MessageEntity
import com.example.data.entity.ProblemEntity
import com.example.data.entity.UserEntity
import com.example.data.entity.WithdrawalEntity
import com.example.data.security.PasswordHasher
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Real-time Admin Metrics Model
 */
data class FirestoreAdminMetrics(
    val totalUsers: Int = 0,
    val totalSolvers: Int = 0,
    val totalClients: Int = 0,
    val totalProblems: Int = 0,
    val openProblems: Int = 0,
    val completedProblems: Int = 0,
    val inProgressProblems: Int = 0,
    val totalBids: Int = 0,
    val pendingBids: Int = 0,
    val acceptedBids: Int = 0,
    val totalTransactionVolume: Double = 0.0,
    val platformRevenue: Double = 0.0,
    val pendingWithdrawals: Int = 0,
    val completedWithdrawals: Double = 0.0,
    val isConnected: Boolean = true,
    val lastSyncTimestamp: Long = System.currentTimeMillis(),
    val syncStatusMessage: String = "Firestore ক্লাউড রিয়েল-টাইম লাইভ",
    val categoryProblemCounts: Map<String, Int> = emptyMap(),
    val categoryBidCounts: Map<String, Int> = emptyMap()
)

/**
 * FirebaseSyncManager
 * Syncs local Room database actions directly with Firebase Cloud Firestore in realtime.
 * All cloud operations run asynchronously in background to ensure 100% offline-first
 * instant responsiveness for local UI actions without blocking.
 */
object FirebaseSyncManager {
    private const val TAG = "FirebaseSyncManager"

    // Dedicated supervisor scope for non-blocking cloud synchronization
    private val syncScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val firestore: FirebaseFirestore?
        get() {
            return try {
                val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
                if (app != null) {
                    FirebaseFirestore.getInstance(app)
                } else {
                    null
                }
            } catch (e: Exception) {
                Log.d(TAG, "Firestore not available: ${e.message}")
                null
            }
        }

    private val firebaseAuth: FirebaseAuth?
        get() {
            return try {
                val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
                app?.let { FirebaseAuth.getInstance(it) }
            } catch (e: Exception) {
                Log.d(TAG, "FirebaseAuth not available: ${e.message}")
                null
            }
        }

    /**
     * Firestore security rules (see firestore.rules) require request.auth
     * to be non-null for every read/write. The app has no real login
     * backend, so we use Firebase Anonymous Auth purely as a gate that
     * keeps Firestore from being readable by anyone who isn't going
     * through this app's SDK — it does NOT identify which app-level user
     * (phone/password account) is making the request. Anonymous sessions
     * persist across app restarts once created, so this only runs the
     * network round-trip once per install.
     */
    private suspend fun ensureSignedIn(): Boolean {
        val auth = firebaseAuth ?: return false
        if (auth.currentUser != null) return true
        return try {
            auth.signInAnonymously().await()
            Log.d(TAG, "Signed in anonymously for Firestore access")
            true
        } catch (e: Exception) {
            Log.w(TAG, "Anonymous sign-in failed, Firestore calls will be rejected by rules: ${e.message}")
            false
        }
    }

    /** Returns Firestore only after making sure we're authenticated. */
    private suspend fun requireDb(): FirebaseFirestore? {
        ensureSignedIn()
        return firestore
    }

    /**
     * Public entry point so callers outside this file (e.g. SomadhanApp at
     * process start) can proactively warm up the anonymous Firestore
     * session without needing to know about ensureSignedIn()/requireDb().
     */
    suspend fun ensureFirestoreAuthReady() {
        ensureSignedIn()
    }

    private val _liveMetrics = MutableStateFlow(FirestoreAdminMetrics())
    val liveMetrics: StateFlow<FirestoreAdminMetrics> = _liveMetrics.asStateFlow()

    private var usersListener: ListenerRegistration? = null
    private var problemsListener: ListenerRegistration? = null
    private var bidsListener: ListenerRegistration? = null
    private var withdrawalsListener: ListenerRegistration? = null

    private var rawUsers = listOf<Map<String, Any?>>()
    private var rawProblems = listOf<Map<String, Any?>>()
    private var rawBids = listOf<Map<String, Any?>>()
    private var rawWithdrawals = listOf<Map<String, Any?>>()

    // Local Room DAO reference used to pull role changes made in the cloud
    // (e.g. via Firestore Console) back down into the on-device database.
    // Attach this once at app startup via attachLocalUserDao().
    private var localUserDao: UserDao? = null

    init {
        syncScope.launch {
            ensureSignedIn()
            startRealtimeListeners()
        }
    }

    /**
     * Call once (e.g. from SomadhanRepository's init block) so this manager
     * can reconcile remote role changes into the local database.
     */
    fun attachLocalUserDao(dao: UserDao) {
        localUserDao = dao
    }

    /**
     * Compares each remote user document's "role" field against the local
     * copy and, if they differ, updates the local row. Room's Flow-based
     * queries (getUserByIdFlow) will automatically re-emit, so any screen
     * observing currentUser (including the admin-button visibility check)
     * updates in real time without requiring the user to log out/in.
     */
    private fun reconcileRolesFromCloud() {
        val dao = localUserDao ?: return
        val usersSnapshot = rawUsers
        syncScope.launch {
            for (remote in usersSnapshot) {
                val id = remote["id"] as? String ?: continue
                val remoteRole = remote["role"] as? String ?: continue
                try {
                    val local = dao.getUserById(id) ?: continue
                    if (local.role != remoteRole) {
                        dao.updateUserRole(id, remoteRole)
                        Log.d(TAG, "Synced role change for $id: ${local.role} -> $remoteRole")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Role reconcile failed for $id: ${e.message}")
                }
            }
        }
    }

    /**
     * Looks up a user in Firestore by phone or email — used as a fallback
     * during login when no matching account exists in this device's local
     * Room database (e.g. the account was created on a different device).
     * Returns null if Firestore isn't configured, the lookup times out, or
     * no matching document is found. Does NOT touch the local database —
     * the caller decides whether/how to cache the result locally.
     */
    suspend fun fetchUserByCredentialFromCloud(phone: String, email: String): UserEntity? {
        val db = requireDb() ?: return null
        return try {
            withTimeoutOrNull(4000L) {
                val byPhone = if (phone.isNotBlank()) {
                    db.collection("users").whereEqualTo("phone", phone).limit(1).get().await()
                } else null
                val doc = byPhone?.documents?.firstOrNull()
                    ?: if (email.isNotBlank()) {
                        db.collection("users").whereEqualTo("email", email).limit(1).get().await()
                            .documents.firstOrNull()
                    } else null
                doc?.data?.let { mapToUserEntity(it) }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cloud user lookup failed: ${e.message}")
            null
        }
    }

    private fun mapToUserEntity(m: Map<String, Any?>): UserEntity? {
        return try {
            UserEntity(
                id = m["id"] as? String ?: return null,
                name = m["name"] as? String ?: "",
                displayUid = m["displayUid"] as? String ?: "",
                phone = m["phone"] as? String ?: "",
                email = m["email"] as? String ?: "",
                password = m["password"] as? String ?: "",
                role = m["role"] as? String ?: "USER",
                latitude = (m["latitude"] as? Number)?.toDouble() ?: 0.0,
                longitude = (m["longitude"] as? Number)?.toDouble() ?: 0.0,
                address = m["address"] as? String ?: "",
                profileImageUri = (m["profileImageUri"] as? String)?.takeIf { it.isNotBlank() },
                isKycVerified = m["isKycVerified"] as? Boolean ?: false,
                kycStatus = m["kycStatus"] as? String ?: "none",
                kycDocumentType = (m["kycDocumentType"] as? String)?.takeIf { it.isNotBlank() },
                kycDocumentNumber = (m["kycDocumentNumber"] as? String)?.takeIf { it.isNotBlank() },
                kycDocumentImage = (m["kycDocumentImage"] as? String)?.takeIf { it.isNotBlank() },
                kycDocumentFrontImage = (m["kycDocumentFrontImage"] as? String)?.takeIf { it.isNotBlank() },
                kycDocumentBackImage = (m["kycDocumentBackImage"] as? String)?.takeIf { it.isNotBlank() },
                kycSelfieImage = (m["kycSelfieImage"] as? String)?.takeIf { it.isNotBlank() },
                kycSubmissionDate = (m["kycSubmissionDate"] as? Number)?.toLong()?.takeIf { it > 0L },
                hasCompletedSolverSetup = m["hasCompletedSolverSetup"] as? Boolean ?: false,
                solverCategories = m["solverCategories"] as? String
                    ?: (m["skills"] as? List<*>)?.joinToString(",") { it.toString() } ?: "",
                balance = (m["balance"] as? Number)?.toDouble() ?: 0.0,
                isVerifiedBadge = m["isVerifiedBadge"] as? Boolean ?: true,
                isBanned = m["isBanned"] as? Boolean ?: false,
                isRestricted = m["isRestricted"] as? Boolean ?: false,
                hasUserRole = m["hasUserRole"] as? Boolean ?: true,
                hasSolverRole = m["hasSolverRole"] as? Boolean ?: false,
                linkedAccountId = (m["linkedAccountId"] as? String)?.takeIf { it.isNotBlank() },
                reputationScore = (m["reputationScore"] as? Number)?.toDouble() ?: 50.0,
                createdAt = (m["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to map Firestore user document: ${e.message}")
            null
        }
    }

    suspend fun startRealtimeListeners() {
        val db = requireDb() ?: run {
            _liveMetrics.value = _liveMetrics.value.copy(
                isConnected = false,
                syncStatusMessage = "অফলাইন ক্যাশ সক্রিয় (লোকাল ডেটাবেস প্রস্তুত)"
            )
            return
        }

        try {
            // 1. Users real-time listener
            usersListener?.remove()
            usersListener = db.collection("users").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Users listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    rawUsers = snapshot.documents.mapNotNull { it.data }
                    recalculateMetrics()
                    reconcileRolesFromCloud()
                }
            }

            // 2. Problems real-time listener
            problemsListener?.remove()
            problemsListener = db.collection("problems").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Problems listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    rawProblems = snapshot.documents.mapNotNull { it.data }
                    recalculateMetrics()
                }
            }

            // 3. Bids real-time listener
            bidsListener?.remove()
            bidsListener = db.collection("bids").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Bids listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    rawBids = snapshot.documents.mapNotNull { it.data }
                    recalculateMetrics()
                }
            }

            // 4. Withdrawals real-time listener
            withdrawalsListener?.remove()
            withdrawalsListener = db.collection("withdrawals").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Withdrawals listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    rawWithdrawals = snapshot.documents.mapNotNull { it.data }
                    recalculateMetrics()
                }
            }

            _liveMetrics.value = _liveMetrics.value.copy(
                isConnected = true,
                syncStatusMessage = "Firestore ক্লাউড রিয়েল-টাইম লাইভ",
                lastSyncTimestamp = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start snapshot listeners: ${e.message}")
            _liveMetrics.value = _liveMetrics.value.copy(
                isConnected = false,
                syncStatusMessage = "অফলাইন ক্যাশ সক্রিয়"
            )
        }
    }

    private fun recalculateMetrics() {
        val totalUsers = rawUsers.size
        val totalSolvers = rawUsers.count { it["role"] == "SOLVER" }
        val totalClients = totalUsers - totalSolvers

        val totalProblems = rawProblems.size
        val openProblems = rawProblems.count { it["status"] == "OPEN" }
        val completedProblems = rawProblems.count { it["status"] == "COMPLETED" }
        val inProgressProblems = rawProblems.count { it["status"] == "IN_PROGRESS" }

        val totalBids = rawBids.size
        val pendingBids = rawBids.count { it["status"] == "PENDING" }
        val acceptedBids = rawBids.count { it["status"] == "ACCEPTED" }

        val totalTransactionVolume = rawProblems
            .filter { it["status"] == "COMPLETED" }
            .sumOf { (it["acceptedAmount"] as? Number)?.toDouble() ?: 0.0 }
        
        // 10% platform revenue commission
        val platformRevenue = totalTransactionVolume * 0.10

        val pendingWithdrawals = rawWithdrawals.count { it["status"] == "PENDING" }
        val completedWithdrawals = rawWithdrawals
            .filter { it["status"] == "COMPLETED" }
            .sumOf { (it["amount"] as? Number)?.toDouble() ?: 0.0 }

        val categoryProblemCounts = mutableMapOf<String, Int>()
        rawProblems.forEach { p ->
            val catName = (p["categoryName"] as? String)?.takeIf { it.isNotBlank() } ?: "অন্যান্য"
            categoryProblemCounts[catName] = (categoryProblemCounts[catName] ?: 0) + 1
        }

        val categoryBidCounts = mutableMapOf<String, Int>()
        rawBids.forEach { b ->
            val probId = b["problemId"] as? String
            val matchedProblem = rawProblems.find { it["id"] == probId }
            val catName = (matchedProblem?.get("categoryName") as? String)?.takeIf { it.isNotBlank() } ?: "সাধারণ"
            categoryBidCounts[catName] = (categoryBidCounts[catName] ?: 0) + 1
        }

        _liveMetrics.value = FirestoreAdminMetrics(
            totalUsers = totalUsers,
            totalSolvers = totalSolvers,
            totalClients = totalClients,
            totalProblems = totalProblems,
            openProblems = openProblems,
            completedProblems = completedProblems,
            inProgressProblems = inProgressProblems,
            totalBids = totalBids,
            pendingBids = pendingBids,
            acceptedBids = acceptedBids,
            totalTransactionVolume = totalTransactionVolume,
            platformRevenue = platformRevenue,
            pendingWithdrawals = pendingWithdrawals,
            completedWithdrawals = completedWithdrawals,
            isConnected = true,
            lastSyncTimestamp = System.currentTimeMillis(),
            syncStatusMessage = "Firestore ক্লাউড রিয়েল-টাইম লাইভ",
            categoryProblemCounts = categoryProblemCounts,
            categoryBidCounts = categoryBidCounts
        )
    }

    // Sync User Registration & KYC update to Cloud (Non-blocking asynchronous background execution)
    fun syncUser(user: UserEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                // Safety net: user.password is normally already a bcrypt hash
                // by this point (see PasswordHasher / registerUser /
                // updateUserPassword / migrateLegacyPlaintextPassword). But a
                // legacy account created before hashing was introduced only
                // gets migrated at its next successful LOGIN — if something
                // else (profile edit, admin action, KYC update) syncs that
                // account first, user.password here would still be its old
                // plaintext value. firestore.rules now rejects any Firestore
                // write where "password" isn't a bcrypt hash, so we hash it
                // here if needed to keep both the sync working and Firestore
                // hash-only, without requiring a separate migration pass.
                val safePassword = if (PasswordHasher.isHashed(user.password)) {
                    user.password
                } else {
                    PasswordHasher.hash(user.password)
                }
                val userMap = hashMapOf(
                    "id" to user.id,
                    "name" to user.name,
                    "displayUid" to user.displayUid,
                    "phone" to user.phone,
                    "email" to user.email,
                    "password" to safePassword,
                    "role" to user.role,
                    "latitude" to user.latitude,
                    "longitude" to user.longitude,
                    "address" to user.address,
                    "profileImageUri" to (user.profileImageUri ?: ""),
                    "isKycVerified" to user.isKycVerified,
                    "kycStatus" to user.kycStatus,
                    "isVerifiedBadge" to user.isVerifiedBadge,
                    "isBanned" to user.isBanned,
                    "isRestricted" to user.isRestricted,
                    "balance" to user.balance,
                    "linkedAccountId" to (user.linkedAccountId ?: ""),
                    "solverCategories" to user.solverCategories,
                    "skills" to user.solverCategories.split(",").filter { it.isNotBlank() },
                    "hasCompletedSolverSetup" to user.hasCompletedSolverSetup,
                    "hasUserRole" to user.hasUserRole,
                    "hasSolverRole" to user.hasSolverRole,
                    "reputationScore" to user.reputationScore,
                    "kycDocumentType" to (user.kycDocumentType ?: ""),
                    "kycDocumentNumber" to (user.kycDocumentNumber ?: ""),
                    "kycDocumentImage" to (user.kycDocumentImage ?: user.kycDocumentFrontImage ?: ""),
                    "kycDocumentFrontImage" to (user.kycDocumentFrontImage ?: user.kycDocumentImage ?: ""),
                    "kycDocumentBackImage" to (user.kycDocumentBackImage ?: ""),
                    "kycSelfieImage" to (user.kycSelfieImage ?: ""),
                    "kycSubmissionDate" to (user.kycSubmissionDate ?: 0L),
                    "createdAt" to user.createdAt,
                    "lastUpdated" to System.currentTimeMillis()
                )
                withTimeoutOrNull(2500L) {
                    db.collection("users").document(user.id).set(userMap, SetOptions.merge()).await()
                }
                Log.d(TAG, "User synced to Firestore: ${user.id}")

                // If user has submitted KYC, also update/create kycRequests collection for Web Admin
                if (user.role == "SOLVER" && !user.kycDocumentNumber.isNullOrBlank()) {
                    val kycMap = hashMapOf(
                        "id" to user.id,
                        "userId" to user.id,
                        "userName" to user.name,
                        "phone" to user.phone,
                        "nidNumber" to (user.kycDocumentNumber ?: ""),
                        "category" to user.solverCategories,
                        "address" to user.address,
                        "nidFrontImg" to (user.kycDocumentFrontImage ?: user.kycDocumentImage ?: ""),
                        "nidBackImg" to (user.kycDocumentBackImage ?: ""),
                        "selfieImg" to (user.kycSelfieImage ?: ""),
                        "status" to if (user.isKycVerified) "APPROVED" else "PENDING",
                        "date" to "লাইভ অ্যাপ থেকে জমা",
                        "timestamp" to (user.kycSubmissionDate ?: System.currentTimeMillis())
                    )
                    withTimeoutOrNull(2500L) {
                        db.collection("kycRequests").document(user.id).set(kycMap, SetOptions.merge()).await()
                    }
                    Log.d(TAG, "KYC request synced to Firestore: ${user.id}")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync user to Firestore: ${e.message}")
            }
        }
    }

    // Sync Problem Post to Cloud (Non-blocking asynchronous background execution)
    fun syncProblem(problem: ProblemEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val problemMap = hashMapOf(
                    "id" to problem.id,
                    "userId" to problem.userId,
                    "userName" to problem.userName,
                    "userPhone" to problem.userPhone,
                    "userAddress" to problem.userAddress,
                    "title" to problem.title,
                    "description" to problem.description,
                    "categoryId" to problem.categoryId,
                    "categoryName" to problem.categoryName,
                    "isPhysical" to problem.isPhysical,
                    "latitude" to problem.latitude,
                    "longitude" to problem.longitude,
                    "minBudget" to problem.minBudget,
                    "maxBudget" to problem.maxBudget,
                    "urgency" to problem.urgency,
                    "status" to problem.status,
                    "acceptedBidId" to (problem.acceptedBidId ?: ""),
                    "acceptedSolverId" to (problem.acceptedSolverId ?: ""),
                    "acceptedSolverName" to (problem.acceptedSolverName ?: ""),
                    "acceptedAmount" to (problem.acceptedAmount ?: 0.0),
                    "bidsCount" to problem.bidsCount,
                    "createdAt" to problem.createdAt,
                    "completedAt" to (problem.completedAt ?: 0L)
                )
                withTimeoutOrNull(2500L) {
                    db.collection("problems").document(problem.id).set(problemMap, SetOptions.merge()).await()
                }
                Log.d(TAG, "Problem synced to Firestore: ${problem.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync problem to Firestore: ${e.message}")
            }
        }
    }

    // Sync Bid (Non-blocking asynchronous background execution)
    fun syncBid(bid: BidEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val bidMap = hashMapOf(
                    "id" to bid.id,
                    "problemId" to bid.problemId,
                    "solverId" to bid.solverId,
                    "solverName" to bid.solverName,
                    "solverPhone" to bid.solverPhone,
                    "amount" to bid.amount,
                    "message" to bid.message,
                    "estimatedTime" to bid.estimatedTime,
                    "status" to bid.status,
                    "createdAt" to bid.createdAt
                )
                withTimeoutOrNull(2500L) {
                    db.collection("bids").document(bid.id).set(bidMap, SetOptions.merge()).await()
                }
                Log.d(TAG, "Bid synced to Firestore: ${bid.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync bid to Firestore: ${e.message}")
            }
        }
    }

    // Sync Withdrawal Request (Non-blocking asynchronous background execution)
    fun syncWithdrawal(withdrawal: WithdrawalEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val withdrawalMap = hashMapOf(
                    "id" to withdrawal.id,
                    "solverId" to withdrawal.solverId,
                    "solverName" to withdrawal.solverName,
                    "amount" to withdrawal.amount,
                    "method" to withdrawal.method,
                    "accountNumber" to withdrawal.accountNumber,
                    "bankName" to (withdrawal.bankName ?: ""),
                    "branchName" to (withdrawal.branchName ?: ""),
                    "accountHolderName" to (withdrawal.accountHolderName ?: ""),
                    "status" to withdrawal.status,
                    "createdAt" to withdrawal.createdAt
                )
                withTimeoutOrNull(2500L) {
                    db.collection("withdrawals").document(withdrawal.id).set(withdrawalMap, SetOptions.merge()).await()
                }
                Log.d(TAG, "Withdrawal synced to Firestore: ${withdrawal.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync withdrawal to Firestore: ${e.message}")
            }
        }
    }

    // Sync Chat Message (Non-blocking asynchronous background execution)
    fun syncMessage(message: MessageEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val msgMap = hashMapOf(
                    "id" to message.id,
                    "problemId" to message.problemId,
                    "senderId" to message.senderId,
                    "receiverId" to message.receiverId,
                    "senderName" to message.senderName,
                    "content" to message.content,
                    "timestamp" to message.timestamp
                )
                withTimeoutOrNull(2500L) {
                    db.collection("messages").document(message.id).set(msgMap, SetOptions.merge()).await()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync message to Firestore: ${e.message}")
            }
        }
    }

    // Batch seed all local database entities to Firestore
    fun syncAllLocalToFirestore(
        users: List<UserEntity>,
        problems: List<ProblemEntity>,
        bids: List<BidEntity>,
        withdrawals: List<WithdrawalEntity>
    ) {
        syncScope.launch {
            try {
                users.forEach { syncUser(it) }
                problems.forEach { syncProblem(it) }
                bids.forEach { syncBid(it) }
                withdrawals.forEach { syncWithdrawal(it) }
                Log.d(TAG, "Batch sync of all local data to Firestore initiated.")
            } catch (e: Exception) {
                Log.w(TAG, "Batch sync failed: ${e.message}")
            }
        }
    }
}
