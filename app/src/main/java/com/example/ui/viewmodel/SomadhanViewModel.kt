package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseApp
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import com.example.data.database.AppDatabase
import com.example.data.entity.AdditionalChargeEntity
import com.example.data.entity.BidEntity
import com.example.data.entity.CategoryEntity
import com.example.data.entity.EscrowEntity
import com.example.data.entity.MessageEntity
import com.example.data.entity.NotificationEntity
import com.example.data.entity.ProblemEntity
import com.example.data.entity.RatingEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.UserEntity
import com.example.data.entity.WithdrawalEntity
import com.example.data.repository.FirebaseSyncManager
import com.example.data.repository.FirestoreAdminMetrics
import com.example.data.repository.SomadhanRepository
import com.example.data.security.PasswordHasher
import com.example.util.AiMatcherUtil
import com.example.util.DistanceUtil
import com.example.util.OtpSendResult
import com.example.util.OtpService
import com.example.util.OtpVerifyResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SomadhanViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SomadhanRepository(AppDatabase.getDatabase(application))
    private val sharedPrefs = application.getSharedPreferences("somadhan_session", Context.MODE_PRIVATE)

    // Current User Session
    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

    // Refreshing state
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    // Categories
    val allCategories: StateFlow<List<CategoryEntity>> = repository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // All Problems
    val allProblems: StateFlow<List<ProblemEntity>> = repository.getAllProblems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Open Problems
    val openProblems: StateFlow<List<ProblemEntity>> = repository.getOpenProblems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Completed Problems
    val completedProblems: StateFlow<List<ProblemEntity>> = repository.getCompletedProblems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // User Home Category Filter (Single-select category filter for User Home)
    private val _userFilterCategory = MutableStateFlow<String?>(null)
    val userFilterCategory: StateFlow<String?> = _userFilterCategory.asStateFlow()

    // Solver Search Query
    private val _solverSearchQuery = MutableStateFlow("")
    val solverSearchQuery: StateFlow<String> = _solverSearchQuery.asStateFlow()

    // Solver All-Posts Feed Filter Category
    private val _solverFeedFilterCategory = MutableStateFlow<String?>(null)
    val solverFeedFilterCategory: StateFlow<String?> = _solverFeedFilterCategory.asStateFlow()

    // Solver Matched Categories set
    val solverSelectedCategoryIds: StateFlow<List<String>> = _currentUser.combine(allCategories) { user, _ ->
        user?.solverCategories?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Solver Matched Active Problems
    val solverMatchedProblems: StateFlow<List<ProblemEntity>> = combine(
        _currentUser,
        openProblems,
        _solverSearchQuery,
        allCategories
    ) { user, problems, searchQuery, categories ->
        if (user == null || user.role != "SOLVER") return@combine emptyList()

        val selectedCatIds = user.solverCategories.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (selectedCatIds.isEmpty()) return@combine emptyList()

        val categoryMatched = problems.filter { selectedCatIds.contains(it.categoryId) }

        val locationFiltered = categoryMatched.filter { post ->
            if (post.isPhysical) {
                val distance = DistanceUtil.calculateDistanceKm(
                    lat1 = user.latitude,
                    lon1 = user.longitude,
                    lat2 = post.latitude,
                    lon2 = post.longitude
                )
                distance <= 10.0
            } else {
                true
            }
        }

        if (searchQuery.isNotBlank()) {
            AiMatcherUtil.searchSimilarProblems(searchQuery, locationFiltered, categories)
        } else {
            locationFiltered
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Alias for solver matched problems feed
    val solverFilteredProblems: StateFlow<List<ProblemEntity>> = solverMatchedProblems

    // Solver Matched Completed Problems (Rule 6.1 & 6.2)
    val solverMatchedCompletedProblems: StateFlow<List<ProblemEntity>> = combine(
        _currentUser,
        completedProblems
    ) { user, compList ->
        if (user == null || user.role != "SOLVER") return@combine emptyList()
        val selectedCatIds = user.solverCategories.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
        compList.filter { selectedCatIds.contains(it.categoryId) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Solver All Posts Feed (Rule 11.1 - 11.4)
    val solverAllPostsFeed: StateFlow<List<ProblemEntity>> = combine(
        openProblems,
        _solverFeedFilterCategory,
        _solverSearchQuery,
        allCategories,
        _currentUser
    ) { problems, filterCat, searchQuery, categories, user ->
        var list = problems
        if (!filterCat.isNullOrBlank()) {
            list = list.filter { it.categoryId == filterCat }
        } else {
            val myCats = user?.solverCategories?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
            if (myCats.isNotEmpty()) {
                list = list.filter { it.categoryId in myCats }
            }
        }
        if (searchQuery.isNotBlank()) {
            list = AiMatcherUtil.searchSimilarProblems(searchQuery, list, categories)
        }
        list
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // User Filtered Open Problems
    val userFilteredProblems: StateFlow<List<ProblemEntity>> = combine(
        openProblems,
        _userFilterCategory
    ) { problems, filterCat ->
        if (filterCat.isNullOrBlank()) {
            problems
        } else {
            problems.filter { it.categoryId == filterCat }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Notifications
    private val _notifications = MutableStateFlow<List<NotificationEntity>>(emptyList())
    val notifications: StateFlow<List<NotificationEntity>> = _notifications.asStateFlow()

    val allAdminNotifications: StateFlow<List<NotificationEntity>> = repository.getAllNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _unreadNotificationCount = MutableStateFlow(0)
    val unreadNotificationCount: StateFlow<Int> = _unreadNotificationCount.asStateFlow()

    // Active problem & detail
    private val _selectedProblem = MutableStateFlow<ProblemEntity?>(null)
    val selectedProblem: StateFlow<ProblemEntity?> = _selectedProblem.asStateFlow()

    private val _problemBids = MutableStateFlow<List<BidEntity>>(emptyList())
    val problemBids: StateFlow<List<BidEntity>> = _problemBids.asStateFlow()

    private val _problemMessages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val problemMessages: StateFlow<List<MessageEntity>> = _problemMessages.asStateFlow()

    // All messages for conversation list
    private val _userConversations = MutableStateFlow<List<MessageEntity>>(emptyList())
    val userConversations: StateFlow<List<MessageEntity>> = _userConversations.asStateFlow()

    // Reviews given by User
    private val _userGivenReviews = MutableStateFlow<List<RatingEntity>>(emptyList())
    val userGivenReviews: StateFlow<List<RatingEntity>> = _userGivenReviews.asStateFlow()

    // Reviews received by Solver
    private val _solverReceivedReviews = MutableStateFlow<List<RatingEntity>>(emptyList())
    val solverReceivedReviews: StateFlow<List<RatingEntity>> = _solverReceivedReviews.asStateFlow()

    // Completed jobs by Solver
    private val _solverCompletedJobs = MutableStateFlow<List<ProblemEntity>>(emptyList())
    val solverCompletedJobs: StateFlow<List<ProblemEntity>> = _solverCompletedJobs.asStateFlow()

    // Platform Recent Completed Jobs (matching solver skills/categories, top 3)
    val platformRecentCompletedJobs: StateFlow<List<ProblemEntity>> = combine(
        allProblems,
        _currentUser
    ) { problems: List<ProblemEntity>, user: UserEntity? ->
        val myCats = user?.solverCategories?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        problems.filter { problem ->
            problem.status == "COMPLETED" && (myCats.isEmpty() || problem.categoryId in myCats)
        }
            .sortedByDescending { it.completedAt ?: it.createdAt }
            .take(3)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Platform Matched Completed Jobs (all completed jobs in solver's categories)
    val platformMatchedCompletedJobs: StateFlow<List<ProblemEntity>> = combine(
        allProblems,
        _currentUser
    ) { problems: List<ProblemEntity>, user: UserEntity? ->
        val myCats = user?.solverCategories?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        problems.filter { problem ->
            problem.status == "COMPLETED" && (myCats.isEmpty() || problem.categoryId in myCats)
        }
            .sortedByDescending { it.completedAt ?: it.createdAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Solver Bids
    private val _solverBids = MutableStateFlow<List<BidEntity>>(emptyList())
    val solverBids: StateFlow<List<BidEntity>> = _solverBids.asStateFlow()

    // Solver Withdrawals
    private val _solverWithdrawals = MutableStateFlow<List<WithdrawalEntity>>(emptyList())
    val solverWithdrawals: StateFlow<List<WithdrawalEntity>> = _solverWithdrawals.asStateFlow()

    // Admin Withdrawals
    val allWithdrawals: StateFlow<List<WithdrawalEntity>> = repository.getAllWithdrawals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin Users List
    val allUsers: StateFlow<List<UserEntity>> = repository.getAllUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin Transactions List
    val allTransactions: StateFlow<List<TransactionEntity>> = repository.getAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin All Bids
    val allBids: StateFlow<List<BidEntity>> = repository.getAllBids()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHeldEscrows: StateFlow<List<EscrowEntity>> = repository.getAllHeldEscrows()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAdditionalCharges: StateFlow<List<AdditionalChargeEntity>> = repository.getAllAdditionalCharges()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Real-time Firestore Admin Metrics (Dynamically updating without manual reload)
    val firestoreAdminMetrics: StateFlow<FirestoreAdminMetrics> = combine(
        FirebaseSyncManager.liveMetrics,
        allUsers,
        allProblems,
        allBids,
        allWithdrawals
    ) { live, localUsers, localProblems, localBids, localWithdrawals ->
        if (live.totalUsers > 0 || live.totalProblems > 0 || live.totalBids > 0) {
            live
        } else {
            val totalUsers = localUsers.size
            val totalSolvers = localUsers.count { it.role == "SOLVER" }
            val totalProblems = localProblems.size
            val openProblems = localProblems.count { it.status == "OPEN" }
            val completedProblems = localProblems.count { it.status == "COMPLETED" }
            val inProgressProblems = localProblems.count { it.status == "IN_PROGRESS" }
            val totalBids = localBids.size
            val pendingBids = localBids.count { it.status == "PENDING" }
            val acceptedBids = localBids.count { it.status == "ACCEPTED" }
            val totalVolume = localProblems.filter { it.status == "COMPLETED" }.sumOf { it.acceptedAmount ?: 0.0 }
            val platformRev = totalVolume * 0.10
            val pendingWith = localWithdrawals.count { it.status == "PENDING" }
            val compWith = localWithdrawals.filter { it.status == "COMPLETED" }.sumOf { it.amount }

            val catProbCounts = mutableMapOf<String, Int>()
            localProblems.forEach { p ->
                val name = p.categoryName.ifBlank { "অন্যান্য" }
                catProbCounts[name] = (catProbCounts[name] ?: 0) + 1
            }

            val catBidCounts = mutableMapOf<String, Int>()
            localBids.forEach { b ->
                val prob = localProblems.find { it.id == b.problemId }
                val name = prob?.categoryName?.ifBlank { "সাধারণ" } ?: "সাধারণ"
                catBidCounts[name] = (catBidCounts[name] ?: 0) + 1
            }

            FirestoreAdminMetrics(
                totalUsers = totalUsers,
                totalSolvers = totalSolvers,
                totalClients = totalUsers - totalSolvers,
                totalProblems = totalProblems,
                openProblems = openProblems,
                completedProblems = completedProblems,
                inProgressProblems = inProgressProblems,
                totalBids = totalBids,
                pendingBids = pendingBids,
                acceptedBids = acceptedBids,
                totalTransactionVolume = totalVolume,
                platformRevenue = platformRev,
                pendingWithdrawals = pendingWith,
                completedWithdrawals = compWith,
                isConnected = live.isConnected,
                lastSyncTimestamp = System.currentTimeMillis(),
                syncStatusMessage = if (live.isConnected) "Firestore ক্লাউড রিয়েল-টাইম লাইভ" else "লোকাল সিঙ্ক সক্রিয়",
                categoryProblemCounts = catProbCounts,
                categoryBidCounts = catBidCounts
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FirestoreAdminMetrics())

    // UI Message / Toast state
    private val _uiToast = MutableStateFlow<String?>(null)
    val uiToast: StateFlow<String?> = _uiToast.asStateFlow()

    init {
        restoreSession()
    }

    private fun restoreSession() {
        viewModelScope.launch {
            val savedUserId = sharedPrefs.getString("saved_user_id", null)
            if (!savedUserId.isNullOrBlank()) {
                val user = repository.getUserById(savedUserId)
                if (user != null) {
                    _currentUser.value = user
                    observeUserData(user.id)
                }
            }
        }
    }

    fun refreshData() {
        viewModelScope.launch {
            _isRefreshing.value = true
            val userId = _currentUser.value?.id
            if (userId != null) {
                val freshUser = repository.getUserById(userId)
                if (freshUser != null) {
                    _currentUser.value = freshUser
                }
            }
            _selectedProblem.value?.id?.let { probId ->
                selectProblem(probId)
            }
            kotlinx.coroutines.delay(600)
            _isRefreshing.value = false
            showToast("ডেটা রিফ্রেশ সম্পন্ন হয়েছে।")
        }
    }

    fun clearToast() {
        _uiToast.value = null
    }

    fun showToast(message: String) {
        _uiToast.value = message
    }

    fun triggerCloudSync() {
        viewModelScope.launch {
            _isRefreshing.value = true
            val users = repository.getAllUsers().firstOrNull() ?: emptyList()
            val problems = repository.getAllProblems().firstOrNull() ?: emptyList()
            val bids = repository.getAllBids().firstOrNull() ?: emptyList()
            val withdrawals = repository.getAllWithdrawals().firstOrNull() ?: emptyList()

            FirebaseSyncManager.syncAllLocalToFirestore(users, problems, bids, withdrawals)
            FirebaseSyncManager.startRealtimeListeners()
            _isRefreshing.value = false
            showToast("ক্লাউড সিঙ্ক সফলভাবে সম্পন্ন হয়েছে!")
        }
    }

    fun setUserFilterCategory(categoryId: String?) {
        _userFilterCategory.value = categoryId
    }

    fun setSolverFeedFilterCategory(categoryId: String?) {
        _solverFeedFilterCategory.value = categoryId
    }

    fun setSolverSearchQuery(query: String) {
        _solverSearchQuery.value = query
    }

    // ---------------- AUTH METHODS ----------------

    /**
     * Checks [enteredPass] against the user's stored password, which may be
     * either a bcrypt hash (new accounts) or plaintext (legacy accounts
     * created before hashing was introduced). On a successful legacy match,
     * transparently re-saves the password as a bcrypt hash — locally and in
     * Firestore — so the account is migrated the moment the owner proves
     * they know the password.
     */
    private suspend fun verifyPassword(user: UserEntity, enteredPass: String): Boolean {
        return if (PasswordHasher.isHashed(user.password)) {
            PasswordHasher.verify(enteredPass, user.password)
        } else {
            val matches = user.password == enteredPass
            if (matches) {
                repository.migrateLegacyPlaintextPassword(user, enteredPass)
            }
            matches
        }
    }

    /**
     * Step 1: Validate login credentials (phone/password) without creating a session.
     * Returns the user entity if credentials are valid so the caller can send OTP.
     */
    fun validateLoginCredentials(
        phone: String,
        pass: String,
        onSuccess: (UserEntity) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val user = repository.getUserByPhone(phone.trim())
            if (user == null) {
                onError("এই ফোন নম্বরে কোনো অ্যাকাউন্ট পাওয়া যায়নি। অনুগ্রহ করে রেজিস্ট্রেশন করুন।")
                return@launch
            }
            if (!verifyPassword(user, pass)) {
                onError("পাসওয়ার্ড সঠিক নয়। আবার চেষ্টা করুন।")
                return@launch
            }
            if (user.isBanned) {
                onError("আপনার অ্যাকাউন্টটি সাময়িকভাবে স্থগিত করা হয়েছে। অ্যাডমিনের সাথে যোগাযোগ করুন।")
                return@launch
            }
            onSuccess(user)
        }
    }

    /**
     * Step 2: Complete login session creation after OTP is verified successfully.
     * Saves user ID to SharedPreferences for persistent session across app restarts.
     */
    fun completeLoginAfterOtp(
        user: UserEntity,
        onSuccess: () -> Unit
    ) {
        _currentUser.value = user
        sharedPrefs.edit().putString("saved_user_id", user.id).apply()
        observeUserData(user.id)
        clearOtp(user.phone)
        onSuccess()
    }

    fun login(phone: String, pass: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            // 1. Fast path: check this device's local database first.
            var user = repository.getUserByPhone(phone.trim())

            // 2. Not found locally — this account may have been created on a
            // different device. Check Firestore before giving up.
            if (user == null) {
                val cloudUser = FirebaseSyncManager.fetchUserByCredentialFromCloud(phone.trim(), "")
                if (cloudUser != null) {
                    // Cache it locally so this device can log in offline next time.
                    repository.cacheUserLocally(cloudUser)
                    user = cloudUser
                }
            }

            if (user == null) {
                onError("এই ফোন নম্বরে কোনো অ্যাকাউন্ট পাওয়া যায়নি। অনুগ্রহ করে রেজিস্ট্রেশন করুন।")
                return@launch
            }
            if (!verifyPassword(user, pass)) {
                onError("পাসওয়ার্ড সঠিক নয়। আবার চেষ্টা করুন।")
                return@launch
            }
            if (user.isBanned) {
                onError("আপনার অ্যাকাউন্টটি সাময়িকভাবে স্থগিত করা হয়েছে। অ্যাডমিনের সাথে যোগাযোগ করুন।")
                return@launch
            }

            _currentUser.value = user
            sharedPrefs.edit().putString("saved_user_id", user.id).apply()
            observeUserData(user.id)
            onSuccess()
        }
    }

    fun register(
        name: String,
        phone: String,
        email: String,
        pass: String,
        role: String,
        lat: Double,
        lon: Double,
        address: String,
        solverCategories: List<String>,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            if (name.isBlank() || phone.isBlank() || email.isBlank() || pass.isBlank() || address.isBlank()) {
                onError("সকল তথ্য প্রদান করা আবশ্যক।")
                return@launch
            }
            if (role == "SOLVER" && (solverCategories.isEmpty() || solverCategories.size > 3)) {
                onError("সমাধানকারী হিসেবে সর্বনিম্ন ১টি এবং সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করতে হবে।")
                return@launch
            }

            val result = repository.registerUser(
                name = name,
                phone = phone,
                email = email,
                password = pass,
                role = role,
                latitude = lat,
                longitude = lon,
                address = address,
                solverCategories = solverCategories
            )

            result.onSuccess { user ->
                _currentUser.value = user
                sharedPrefs.edit().putString("saved_user_id", user.id).apply()
                observeUserData(user.id)
                onSuccess()
            }.onFailure {
                onError(it.message ?: "রেজিস্ট্রেশন ব্যর্থ হয়েছে।")
            }
        }
    }

    fun logout() {
        sharedPrefs.edit().remove("saved_user_id").apply()
        _currentUser.value = null
        _selectedProblem.value = null
        _problemBids.value = emptyList()
        _problemMessages.value = emptyList()
    }

    private fun observeUserData(userId: String) {
        viewModelScope.launch {
            repository.getUserByIdFlow(userId).collect { user ->
                if (user != null) {
                    _currentUser.value = user
                }
            }
        }

        viewModelScope.launch {
            repository.getNotificationsForUser(userId).collect {
                _notifications.value = it
            }
        }

        viewModelScope.launch {
            repository.getUnreadNotificationCount(userId).collect {
                _unreadNotificationCount.value = it
            }
        }

        viewModelScope.launch {
            repository.getAllUserMessages(userId).collect {
                _userConversations.value = it
            }
        }

        viewModelScope.launch {
            repository.getRatingsByUserId(userId).collect {
                _userGivenReviews.value = it
            }
        }

        viewModelScope.launch {
            repository.getRatingsForSolver(userId).collect {
                _solverReceivedReviews.value = it
            }
        }

        viewModelScope.launch {
            repository.getCompletedProblemsBySolver(userId).collect {
                _solverCompletedJobs.value = it
            }
        }

        viewModelScope.launch {
            repository.getBidsBySolver(userId).collect {
                _solverBids.value = it
            }
        }

        viewModelScope.launch {
            repository.getWithdrawalsForSolver(userId).collect {
                _solverWithdrawals.value = it
            }
        }
    }

    // ---------------- ROLE SWITCHING ----------------

    fun requestSwitchRole(
        onShowCategoryPicker: () -> Unit,
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val user = _currentUser.value ?: return
        if (user.role == "SOLVER") {
            // Currently Solver -> Switch to User directly
            switchRoleToUser(onSuccess = onSuccess)
        } else {
            // Currently User -> Check if solver setup was already completed once
            viewModelScope.launch {
                val hasExisting = repository.hasExistingSolverProfile(user)
                if (hasExisting) {
                    // Already configured categories in the past -> switch directly without asking!
                    switchRoleToSolver(
                        newCategories = emptyList(),
                        onSuccess = onSuccess,
                        onError = {
                            showToast(it)
                            onError(it)
                        }
                    )
                } else {
                    // Very first time switching to Solver -> prompt category selection
                    onShowCategoryPicker()
                }
            }
        }
    }

    fun switchRoleToSolver(newCategories: List<String>, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val hasExistingSolver = repository.hasExistingSolverProfile(user)
            if (!hasExistingSolver && (newCategories.isEmpty() || newCategories.size > 3)) {
                onError("Solver হতে সর্বনিম্ন ১টি এবং সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করতে হবে।")
                return@launch
            }
            if (newCategories.isNotEmpty() && newCategories.size > 3) {
                onError("সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করতে পারবেন।")
                return@launch
            }

            val updated = repository.switchRole(user, "SOLVER", newCategories)
            _currentUser.value = updated
            sharedPrefs.edit().putString("saved_user_id", updated.id).apply()
            observeUserData(updated.id)
            showToast("আপনার রোল সফলভাবে 'সমাধানকারী' তে পরিবর্তিত হয়েছে।")
            onSuccess()
        }
    }

    fun switchRoleToUser(onSuccess: () -> Unit) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val updated = repository.switchRole(user, "USER")
            _currentUser.value = updated
            sharedPrefs.edit().putString("saved_user_id", updated.id).apply()
            observeUserData(updated.id)
            showToast("আপনার রোল সফলভাবে 'ইউজার' এ পরিবর্তিত হয়েছে।")
            onSuccess()
        }
    }

    fun updateSolverSkills(newCategories: List<String>, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val user = _currentUser.value ?: return
        if (newCategories.isEmpty() || newCategories.size > 3) {
            onError("সর্বনিম্ন ১টি এবং সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করতে হবে।")
            return
        }

        viewModelScope.launch {
            val updated = user.copy(
                solverCategories = newCategories.joinToString(","),
                updatedAt = System.currentTimeMillis()
            )
            repository.updateUser(updated)
            _currentUser.value = updated
            showToast("ক্যাটাগরি সফলভাবে আপডেট করা হয়েছে।")
            onSuccess()
        }
    }

    fun updatePhoneNumber(newPhone: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val user = _currentUser.value ?: return@launch
            val existing = repository.getUserByPhoneOrEmail(newPhone.trim(), "")
            if (existing != null && existing.id != user.id) {
                onError("এই নম্বরে ইতোমধ্যে অন্য একটি অ্যাকাউন্ট আছে।")
                return@launch
            }
            val updated = user.copy(phone = newPhone.trim(), updatedAt = System.currentTimeMillis())
            repository.updateUser(updated)
            FirebaseSyncManager.syncUser(updated)
            _currentUser.value = updated
            showToast("মোবাইল নম্বর সফলভাবে পরিবর্তন হয়েছে ✅")
            onSuccess()
        }
    }

    fun updateProfile(
        name: String,
        email: String,
        address: String,
        lat: Double? = null,
        lon: Double? = null,
        profileImage: String? = null,
        onSuccess: () -> Unit
    ) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val updated = user.copy(
                name = name.trim(),
                email = email.trim(),
                address = address.trim(),
                latitude = lat ?: user.latitude,
                longitude = lon ?: user.longitude,
                profileImageUri = profileImage ?: user.profileImageUri,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateUser(updated)
            _currentUser.value = updated
            showToast("প্রোফাইল তথ্য আপডেট সম্পন্ন হয়েছে।")
            onSuccess()
        }
    }

    // Profile photo upload loading state
    private val _isUploadingProfileImage = MutableStateFlow(false)
    val isUploadingProfileImage: StateFlow<Boolean> = _isUploadingProfileImage.asStateFlow()

    suspend fun uploadProfileImageToFirebase(uri: Uri, userId: String): Result<String> {
        return try {
            val downloadUrl = kotlinx.coroutines.withTimeoutOrNull(2500L) {
                val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
                val storage = if (app != null) FirebaseStorage.getInstance(app) else FirebaseStorage.getInstance()
                val storageRef = storage.reference.child("profile_images/${userId}.jpg")
                
                // Upload to Firebase Storage
                storageRef.putFile(uri).await()
                storageRef.downloadUrl.await().toString()
            }
            if (!downloadUrl.isNullOrBlank()) {
                Result.success(downloadUrl)
            } else {
                Result.success(uri.toString())
            }
        } catch (e: Exception) {
            Log.w("SomadhanViewModel", "Fallback to local image URI: ${e.message}")
            Result.success(uri.toString())
        }
    }

    fun uploadAndSaveProfileImage(
        uri: Uri,
        onSuccess: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val user = _currentUser.value
        if (user == null) {
            val err = "অনুগ্রহ করে প্রথমে লগইন করুন।"
            showToast(err)
            onError(err)
            return
        }

        _isUploadingProfileImage.value = true
        viewModelScope.launch {
            val result = uploadProfileImageToFirebase(uri, user.id)
            _isUploadingProfileImage.value = false
            result.onSuccess { downloadUrl ->
                updateProfileImage(downloadUrl)
                onSuccess(downloadUrl)
            }.onFailure { error ->
                val msg = "ছবি আপলোড ব্যর্থ হয়েছে: ${error.localizedMessage ?: "নেটওয়ার্ক বা ফায়ারবেস সমস্যা"}"
                showToast(msg)
                onError(msg)
            }
        }
    }

    fun updateProfileImage(imageUri: String) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val updated = user.copy(
                profileImageUri = imageUri,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateUser(updated)
            _currentUser.value = updated
            showToast("প্রোফাইল ছবি সফলভাবে আপডেট করা হয়েছে!")
        }
    }

    // ---------------- PROBLEM CREATION & DETAILS ----------------

    fun createProblem(
        title: String,
        description: String,
        category: CategoryEntity,
        latitude: Double,
        longitude: Double,
        address: String,
        minBudget: Double,
        maxBudget: Double,
        urgency: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = _currentUser.value
        if (user == null) {
            onError("অনুগ্রহ করে প্রথমে লগইন করুন।")
            return
        }
        if (user.isBanned) {
            onError("আপনার অ্যাকাউন্টটি ব্যান করা হয়েছে।")
            return
        }
        if (user.isRestricted) {
            onError("আপনার অ্যাকাউন্টটি সাময়িকভাবে রেস্ট্রিক্ট (সীমিত) করা হয়েছে। আপনি নতুন কোনো সমস্যা পোস্ট করতে পারবেন না।")
            return
        }
        if (title.isBlank() || description.isBlank() || address.isBlank()) {
            onError("সকল ফিল্ড পূরণ করা বাধ্যতামূলক।")
            return
        }
        if (minBudget <= 0 || maxBudget < minBudget) {
            onError("সঠিক বাজেট রেঞ্জ প্রদান করুন। (সর্বোচ্চ বাজেট সর্বনিম্ন বাজেটের সমান বা বেশি হতে হবে)")
            return
        }

        viewModelScope.launch {
            repository.createProblem(
                user = user,
                title = title,
                description = description,
                category = category,
                latitude = latitude,
                longitude = longitude,
                address = address,
                minBudget = minBudget,
                maxBudget = maxBudget,
                urgency = urgency
            )
            showToast("সমস্যা সফলভাবে পোস্ট করা হয়েছে!")
            onSuccess()
        }
    }

    fun selectProblem(problemId: String) {
        val cleanId = problemId.trim()
        if (cleanId.isBlank()) {
            _selectedProblem.value = null
            return
        }

        // 1. Immediately populate from in-memory cached problems if available
        val cached = allProblems.value.find { 
            it.id.trim() == cleanId || it.id.equals(cleanId, ignoreCase = true) 
        }
        if (cached != null) {
            _selectedProblem.value = cached
        }

        // 2. Observe local database in real-time
        viewModelScope.launch {
            repository.getProblemByIdFlow(cleanId).collect { problem ->
                if (problem != null) {
                    _selectedProblem.value = problem
                } else if (_selectedProblem.value == null) {
                    val fallback = allProblems.value.find { 
                        it.id.trim() == cleanId || it.id.contains(cleanId) || cleanId.contains(it.id)
                    }
                    if (fallback != null) {
                        _selectedProblem.value = fallback
                    }
                }
            }
        }

        viewModelScope.launch {
            repository.getBidsForProblem(cleanId).collect {
                _problemBids.value = it
            }
        }
        viewModelScope.launch {
            repository.getMessagesForProblem(cleanId).collect {
                _problemMessages.value = it
            }
        }
    }

    fun placeBid(
        problem: ProblemEntity,
        amount: Double,
        message: String,
        estimatedTime: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val solver = _currentUser.value
        if (solver == null || solver.role != "SOLVER") {
            onError("শুধুমাত্র সমাধানকারীরা বিড করতে পারেন।")
            return
        }
        if (solver.isBanned) {
            onError("আপনার অ্যাকাউন্টটি ব্যান করা হয়েছে।")
            return
        }
        if (solver.isRestricted) {
            onError("আপনার অ্যাকাউন্টটি সাময়িকভাবে রেস্ট্রিক্ট করা হয়েছে। আপনি কোনো বিড বা সমাধান প্রস্তাব পাঠাতে পারবেন না।")
            return
        }
        if (!solver.isKycVerified) {
            onError("বিড করার পূর্বে KYC ভেরিফিকেশন সম্পন্ন করা আবশ্যক।")
            return
        }
        if (amount <= 0 || message.isBlank() || estimatedTime.isBlank()) {
            onError("সঠিক মূল্য, আনুমানিক সময় ও বার্তা লিখুন।")
            return
        }

        viewModelScope.launch {
            val result = repository.placeBid(
                problem = problem,
                solver = solver,
                amount = amount,
                message = message,
                estimatedTime = estimatedTime
            )
            result.onSuccess {
                showToast("বিড সফলভাবে জমা দেওয়া হয়েছে!")
                onSuccess()
            }.onFailure {
                onError(it.message ?: "বিড জমা দিতে সমস্যা হয়েছে।")
            }
        }
    }

    fun acceptBid(problem: ProblemEntity, bid: BidEntity, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.acceptBid(problem, bid)
            val updated = repository.getProblemById(problem.id)
            _selectedProblem.value = updated
            showToast("${bid.solverName}-এর বিড গ্রহণ করা হয়েছে!")
            onSuccess()
        }
    }

    fun markProblemCompleted(
        problem: ProblemEntity,
        stars: Int,
        reviewComment: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.markProblemCompleted(problem, stars, reviewComment)
            val updated = repository.getProblemById(problem.id)
            _selectedProblem.value = updated
            showToast("কাজটি সম্পন্ন হিসেবে চিহ্নিত হয়েছে এবং রেটিং জমা হয়েছে!")
            onSuccess()
        }
    }

    fun sendMessage(problemId: String, receiverId: String, content: String) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            repository.sendMessage(
                problemId = problemId,
                senderId = user.id,
                receiverId = receiverId,
                senderName = user.name,
                content = content
            )
        }
    }

    // ---------------- KYC SUBMISSION (RULE 10.1 - 10.3) ----------------

    fun submitKyc(
        documentType: String,
        documentNumber: String,
        docFrontUri: String,
        docBackUri: String,
        selfieUri: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = _currentUser.value ?: run {
            onError("অনুগ্রহ করে প্রথমে লগইন করুন।")
            return
        }
        if (documentNumber.isBlank()) {
            onError("ডকুমেন্ট নম্বর পূরণ করা বাধ্যতামূলক।")
            return
        }
        if (docFrontUri.isBlank() || docBackUri.isBlank() || selfieUri.isBlank()) {
            onError("ডকুমেন্টের সামনের ছবি, পেছনের ছবি এবং সেলফি - তিনটি ছবিই আপলোড করতে হবে।")
            return
        }

        viewModelScope.launch {
            repository.submitKyc(
                user = user,
                firstName = user.name.split(" ").firstOrNull() ?: user.name,
                lastName = user.name.split(" ").drop(1).joinToString(" ").ifBlank { "N/A" },
                address = user.address,
                documentType = documentType,
                documentNumber = documentNumber,
                docFrontUri = docFrontUri,
                docBackUri = docBackUri,
                selfieUri = selfieUri
            )
            showToast("KYC আবেদন পর্যালোচনার জন্য সফলভাবে জমা হয়েছে!")
            onSuccess()
        }
    }

    fun submitKyc(
        documentType: String,
        documentNumber: String,
        documentImage: String? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = _currentUser.value ?: return
        if (documentNumber.isBlank()) {
            onError("ডকুমেন্ট নম্বর পূরণ করা বাধ্যতামূলক।")
            return
        }

        viewModelScope.launch {
            repository.submitKyc(
                user = user,
                firstName = user.name.split(" ").firstOrNull() ?: user.name,
                lastName = user.name.split(" ").drop(1).joinToString(" ").ifBlank { "N/A" },
                address = user.address,
                documentType = documentType,
                documentNumber = documentNumber,
                docFrontUri = documentImage ?: "default_doc_front.png",
                docBackUri = "default_doc_back.png",
                selfieUri = user.profileImageUri ?: "default_selfie.png"
            )
            showToast("KYC আবেদন পর্যালোচনার জন্য সফলভাবে জমা হয়েছে!")
            onSuccess()
        }
    }

    fun submitKyc(
        firstName: String,
        lastName: String,
        address: String,
        documentType: String,
        documentNumber: String,
        docFrontUri: String,
        docBackUri: String,
        selfieUri: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = _currentUser.value ?: return
        if (firstName.isBlank() || lastName.isBlank() || address.isBlank() || documentNumber.isBlank()) {
            onError("সকল ফিল্ড পূরণ করা বাধ্যতামূলক।")
            return
        }
        if (docFrontUri.isBlank() || docBackUri.isBlank() || selfieUri.isBlank()) {
            onError("ডকুমেন্টের সামনের ছবি, পেছনের ছবি এবং সেলফি - তিনটি ছবিই আপলোড করতে হবে।")
            return
        }

        viewModelScope.launch {
            repository.submitKyc(
                user = user,
                firstName = firstName,
                lastName = lastName,
                address = address,
                documentType = documentType,
                documentNumber = documentNumber,
                docFrontUri = docFrontUri,
                docBackUri = docBackUri,
                selfieUri = selfieUri
            )
            showToast("KYC আবেদন পর্যালোচনার জন্য সফলভাবে জমা হয়েছে!")
            onSuccess()
        }
    }

    // ---------------- OTP & PASSWORD RESET ----------------

    private val _otpTarget = MutableStateFlow<String?>(null)
    val otpTarget: StateFlow<String?> = _otpTarget.asStateFlow()

    private val _isSendingOtp = MutableStateFlow(false)
    val isSendingOtp: StateFlow<Boolean> = _isSendingOtp.asStateFlow()

    /**
     * Send real SMS/Email OTP to target with 60s cooldown and 5-min expiry.
     * Never exposes OTP code in client UI state.
     */
    fun sendOtp(
        target: String,
        purpose: String = "verification",
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (target.isBlank()) {
            onError("সঠিক মোবাইল নম্বর বা ইমেইল প্রদান করুন।")
            return
        }

        viewModelScope.launch {
            _isSendingOtp.value = true
            when (val result = OtpService.requestOtp(target, purpose)) {
                is OtpSendResult.Success -> {
                    _otpTarget.value = target
                    _isSendingOtp.value = false
                    showToast(result.message)
                    onSuccess(result.message)
                }
                is OtpSendResult.RateLimited -> {
                    _isSendingOtp.value = false
                    onError(result.message)
                }
                is OtpSendResult.Error -> {
                    _isSendingOtp.value = false
                    onError(result.message)
                }
            }
        }
    }

    /**
     * Verify the user-entered OTP against the stored challenge without UI leak.
     */
    fun verifyOtp(
        target: String,
        enteredOtp: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (enteredOtp.isBlank() || enteredOtp.length < 6) {
            onError("৬ ডিজিটের সঠিক OTP প্রদান করুন।")
            return
        }

        when (val result = OtpService.verifyOtp(target, enteredOtp)) {
            is OtpVerifyResult.Success -> {
                onSuccess()
            }
            is OtpVerifyResult.InvalidCode -> {
                onError(result.message)
            }
            is OtpVerifyResult.Expired -> {
                onError(result.message)
            }
            is OtpVerifyResult.TooManyAttempts -> {
                onError(result.message)
            }
            is OtpVerifyResult.NotFound -> {
                onError(result.message)
            }
        }
    }

    /**
     * Helper to initiate password recovery OTP flow after checking account existence
     */
    fun sendForgotPasswordOtp(
        phoneOrEmail: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val user = repository.getUserByPhoneOrEmail(phoneOrEmail.trim(), phoneOrEmail.trim())
            if (user == null) {
                onError("এই ফোন নম্বর বা ইমেইলে কোনো অ্যাকাউন্ট পাওয়া যায়নি।")
                return@launch
            }
            sendOtp(
                target = phoneOrEmail,
                purpose = "password_reset",
                onSuccess = onSuccess,
                onError = onError
            )
        }
    }

    fun clearOtp(target: String? = null) {
        if (target != null) {
            OtpService.clearOtp(target)
        }
        _otpTarget.value = null
    }

    fun resetPassword(
        phoneOrEmail: String,
        newPass: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val user = repository.getUserByPhoneOrEmail(phoneOrEmail.trim(), phoneOrEmail.trim())
            if (user == null) {
                onError("এই ফোন নম্বর বা ইমেইলে কোনো অ্যাকাউন্ট পাওয়া যায়নি।")
                return@launch
            }
            repository.updateUserPassword(user.id, newPass)
            clearOtp(phoneOrEmail)
            showToast("পাসওয়ার্ড সফলভাবে পরিবর্তন করা হয়েছে! নতুন পাসওয়ার্ড দিয়ে লগইন করুন।")
            onSuccess()
        }
    }

    // ---------------- WITHDRAWALS ----------------

    fun requestWithdrawal(
        amount: Double,
        method: String,
        accountNumber: String,
        bankName: String? = null,
        branchName: String? = null,
        accountHolderName: String? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = _currentUser.value ?: return
        if (accountNumber.isBlank()) {
            onError("অ্যাকাউন্ট নম্বর আবশ্যক।")
            return
        }
        if (method == "ব্যাংক" && (bankName.isNullOrBlank() || branchName.isNullOrBlank() || accountHolderName.isNullOrBlank())) {
            onError("ব্যাংকের সকল তথ্য পূরণ করুন।")
            return
        }

        viewModelScope.launch {
            val result = repository.requestWithdrawal(
                solver = user,
                amount = amount,
                method = method,
                accountNumber = accountNumber,
                bankName = bankName,
                branchName = branchName,
                accountHolderName = accountHolderName
            )
            result.onSuccess {
                showToast("উইথড্র রিকোয়েস্ট সফলভাবে জমা দেওয়া হয়েছে!")
                onSuccess()
            }.onFailure {
                onError(it.message ?: "উইথড্র ব্যর্থ হয়েছে।")
            }
        }
    }

    fun markAllNotificationsRead() {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            repository.markAllNotificationsAsRead(user.id)
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationAsRead(notificationId)
        }
    }

    // ---------------- ADMIN CONTROLS ----------------

    fun adminApproveKyc(userId: String) {
        viewModelScope.launch {
            repository.adminApproveKyc(userId)
            showToast("KYC অনুমোদিত হয়েছে ✅ (+৫ Reputation)")
        }
    }

    fun adminRejectKyc(userId: String, reason: String) {
        viewModelScope.launch {
            repository.adminRejectKyc(userId, reason)
            showToast("সলভারের KYC আবেদন বাতিল করা হয়েছে।")
        }
    }

    fun adminUpdateWithdrawalStatus(withdrawal: WithdrawalEntity, status: String, trxId: String? = null) {
        viewModelScope.launch {
            repository.updateWithdrawalStatus(withdrawal, status, trxId)
            showToast("উইথড্র স্ট্যাটাস আপডেট হয়েছে: $status")
        }
    }

    fun adminDeleteProblem(problemId: String) {
        viewModelScope.launch {
            repository.deleteProblem(problemId)
            showToast("সমস্যাটি মুছে ফেলা হয়েছে।")
        }
    }

    fun adminDeleteUser(userId: String) {
        viewModelScope.launch {
            repository.deleteUser(userId)
            showToast("ব্যবহারকারী মুছে ফেলা হয়েছে।")
        }
    }

    fun adminAddCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.insertCategory(category)
            showToast("নতুন ক্যাটাগরি যুক্ত হয়েছে।")
        }
    }

    fun adminDeleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            showToast("ক্যাটাগরি মুছে ফেলা হয়েছে এবং সম্পর্কিত সলভারদের আপডেট করা হয়েছে।")
        }
    }

    fun adminSendManualNotification(
        targetRole: String, // "ALL", "USER", "SOLVER"
        title: String,
        message: String,
        targetType: String = "general",
        onSuccess: (Int) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (title.isBlank()) {
            onError("বিজ্ঞপ্তির শিরোনাম লিখুন।")
            return
        }
        if (message.isBlank()) {
            onError("বিজ্ঞপ্তির বার্তা লিখুন।")
            return
        }
        viewModelScope.launch {
            try {
                val count = repository.sendManualNotification(
                    targetRole = targetRole,
                    title = title,
                    message = message,
                    targetType = targetType
                )
                if (count > 0) {
                    val roleLabel = when (targetRole.uppercase()) {
                        "USER" -> "সকল গ্রাহক ($count জন)"
                        "SOLVER" -> "সকল সমাধানকারী ($count জন)"
                        else -> "সকল অ্যাকাউন্ট ($count জন)"
                    }
                    showToast("$roleLabel-এর কাছে সফলভাবে বিজ্ঞপ্তি পাঠানো হয়েছে!")
                    onSuccess(count)
                } else {
                    onError("কোনো প্রাপক অ্যাকাউন্ট পাওয়া যায়নি।")
                }
            } catch (e: Exception) {
                onError(e.message ?: "বিজ্ঞপ্তি প্রেরণ ব্যর্থ হয়েছে।")
            }
        }
    }

    // ---------------- PUBLIC PROFILE ----------------

    fun getPublicUserFlow(userId: String): Flow<UserEntity?> {
        return repository.getAllUsers().map { users -> users.find { it.id == userId } }
    }

    fun getUserByIdFlow(userId: String): Flow<UserEntity?> = repository.getUserByIdFlow(userId)

    fun getRatingsForUserFlow(userId: String): Flow<List<RatingEntity>> {
        return repository.getRatingsForSolver(userId)
    }

    suspend fun getPublicUserById(userId: String): UserEntity? {
        return repository.getUserById(userId)
    }

    // ---------------- ESCROW ----------------

    fun getEscrowForProblem(problemId: String): Flow<EscrowEntity?> {
        return repository.getEscrowForProblem(problemId)
    }

    // ---------------- ADDITIONAL CHARGES ----------------

    fun requestAdditionalCharge(problem: ProblemEntity, reason: String, amount: Double) {
        val solverId = _currentUser.value?.id ?: return
        viewModelScope.launch {
            repository.requestAdditionalCharge(problem, solverId, reason, amount)
        }
    }

    fun respondToAdditionalCharge(charge: AdditionalChargeEntity, accept: Boolean) {
        viewModelScope.launch {
            repository.respondToAdditionalCharge(charge, accept)
        }
    }

    fun getPendingAdditionalCharges(problemId: String): Flow<List<AdditionalChargeEntity>> =
        repository.getPendingAdditionalCharges(problemId)

    fun getAllAdditionalCharges(problemId: String): Flow<List<AdditionalChargeEntity>> =
        repository.getAllAdditionalCharges(problemId)

    // ---------------- REPUTATION EVENTS ----------------

    fun getRecentReputationEvents(userId: String, limit: Int = 20): Flow<List<com.example.data.entity.ReputationEventEntity>> =
        repository.getRecentReputationEvents(userId, limit)

    fun getReputationHistory(userId: String): Flow<List<com.example.data.entity.ReputationEventEntity>> =
        repository.getReputationHistory(userId)
}
