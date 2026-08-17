package com.example.data.repository

import com.example.data.database.AppDatabase
import com.example.data.entity.AdditionalChargeEntity
import com.example.data.entity.BidEntity
import com.example.data.entity.CategoryEntity
import com.example.data.entity.EscrowEntity
import com.example.data.entity.MessageEntity
import com.example.data.entity.NotificationEntity
import com.example.data.entity.PlatformSettingEntity
import com.example.data.entity.ProblemEntity
import com.example.data.entity.RatingEntity
import com.example.data.entity.ReputationEventEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.UserEntity
import com.example.data.entity.WithdrawalEntity
import com.example.data.security.PasswordHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import java.util.UUID

class SomadhanRepository(private val db: AppDatabase) {

    private val userDao = db.userDao()
    private val categoryDao = db.categoryDao()
    private val problemDao = db.problemDao()
    private val bidDao = db.bidDao()
    private val messageDao = db.messageDao()
    private val ratingDao = db.ratingDao()
    private val notificationDao = db.notificationDao()
    private val withdrawalDao = db.withdrawalDao()
    private val transactionDao = db.transactionDao()
    private val platformSettingDao = db.platformSettingDao()
    private val escrowDao = db.escrowDao()
    private val additionalChargeDao = db.additionalChargeDao()
    private val reputationEventDao = db.reputationEventDao()

    init {
        // Let FirebaseSyncManager pull down role changes made via Firestore
        // Console (or another device) into this device's local database, so
        // in-app admin access stays in sync with the cloud.
        FirebaseSyncManager.attachLocalUserDao(userDao)
    }

    // ---------------- AUTH & USERS ----------------

    suspend fun getUserByPhone(phone: String): UserEntity? = userDao.getUserByPhone(phone)

    suspend fun getUserByEmail(email: String): UserEntity? = userDao.getUserByEmail(email)

    suspend fun getUserByPhoneOrEmail(phone: String, email: String): UserEntity? = userDao.getUserByPhoneOrEmail(phone, email)

    suspend fun getUserById(id: String): UserEntity? = userDao.getUserById(id)

    fun getUserByIdFlow(id: String): Flow<UserEntity?> = userDao.getUserByIdFlow(id)

    // Caches a user profile fetched from Firestore into the local Room
    // database — used when logging in on a device that doesn't already
    // have this account locally (see cross-device login in the ViewModel).
    suspend fun cacheUserLocally(user: UserEntity) = userDao.insertUser(user)

    fun getAllUsers(): Flow<List<UserEntity>> = userDao.getAllUsers()

    suspend fun updateUser(user: UserEntity, syncLinkedProfiles: Boolean = true) {
        val updated = user.copy(updatedAt = System.currentTimeMillis())
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)

        // Keep linked account (User <-> Solver) basic profile info & photo synchronized
        if (syncLinkedProfiles) {
            val rootId = user.linkedAccountId?.takeIf { it.isNotBlank() } ?: user.id
            val linkedList = userDao.getLinkedAccounts(rootId).filter { it.id != user.id }
            val samePhoneEmailList = userDao.getAllUsersList().filter { 
                it.id != user.id && (it.phone == user.phone || (it.email.isNotBlank() && it.email == user.email)) 
            }
            val allLinkedToSync = (linkedList + samePhoneEmailList).distinctBy { it.id }

            for (linked in allLinkedToSync) {
                val syncedLinked = linked.copy(
                    name = user.name,
                    displayUid = if (user.displayUid.isNotBlank()) user.displayUid else linked.displayUid,
                    phone = user.phone,
                    email = user.email,
                    address = user.address,
                    latitude = user.latitude,
                    longitude = user.longitude,
                    profileImageUri = user.profileImageUri,
                    password = user.password,
                    isVerifiedBadge = user.isVerifiedBadge,
                    linkedAccountId = rootId,
                    updatedAt = System.currentTimeMillis()
                )
                userDao.updateUser(syncedLinked)
                FirebaseSyncManager.syncUser(syncedLinked)
            }
        }
    }

    suspend fun updateUserPassword(userId: String, newPass: String) {
        val user = userDao.getUserById(userId) ?: return
        updateUser(user.copy(password = PasswordHasher.hash(newPass)))
    }

    // One-time, transparent migration for accounts created before password
    // hashing was introduced. Called right after a successful legacy
    // (plaintext) login so the stored password becomes a bcrypt hash going
    // forward, locally and in Firestore. The user never notices this happen.
    suspend fun migrateLegacyPlaintextPassword(user: UserEntity, plainPassword: String) {
        updateUser(user.copy(password = PasswordHasher.hash(plainPassword)))
    }

    suspend fun hasExistingSolverProfile(user: UserEntity): Boolean {
        if (user.role == "SOLVER" && user.hasCompletedSolverSetup && user.solverCategories.isNotBlank()) {
            return true
        }
        val rootAccountId = user.linkedAccountId?.takeIf { it.isNotBlank() } ?: user.id
        val solverAcc = userDao.getLinkedUserByRole(rootAccountId, "SOLVER")
            ?: userDao.getUserByContactAndRole(user.phone, user.email, "SOLVER")
        return solverAcc != null && (solverAcc.hasCompletedSolverSetup || solverAcc.solverCategories.isNotBlank())
    }

    suspend fun registerUser(
        name: String,
        phone: String,
        email: String,
        password: String,
        role: String,
        latitude: Double,
        longitude: Double,
        address: String,
        solverCategories: List<String>
    ): Result<UserEntity> {
        val existing = userDao.getUserByPhoneOrEmail(phone.trim(), email.trim())
        if (existing != null) {
            return Result.failure(Exception("এই মোবাইল নম্বর বা ইমেইল দিয়ে ইতোমধ্যে অ্যাকাউন্ট রয়েছে। অনুগ্রহ করে লগইন করুন।"))
        }
        // Also check the cloud in case this phone/email was registered on a
        // different device — without this, a second device could create a
        // duplicate account with the same phone number.
        val existingInCloud = FirebaseSyncManager.fetchUserByCredentialFromCloud(phone.trim(), email.trim())
        if (existingInCloud != null) {
            cacheUserLocally(existingInCloud)
            return Result.failure(Exception("এই মোবাইল নম্বর বা ইমেইল দিয়ে ইতোমধ্যে অ্যাকাউন্ট রয়েছে। অনুগ্রহ করে লগইন করুন।"))
        }

        val newUser = UserEntity(
            id = "USER_${UUID.randomUUID().toString().take(8)}",
            displayUid = (100000000L + (Math.random() * 899999999L).toLong()).toString(),
            name = name.trim(),
            phone = phone.trim(),
            email = email.trim(),
            password = PasswordHasher.hash(password),
            role = role,
            latitude = latitude,
            longitude = longitude,
            address = address.trim(),
            isKycVerified = false,
            kycStatus = "none",
            hasCompletedSolverSetup = role == "SOLVER",
            solverCategories = solverCategories.joinToString(","),
            hasUserRole = true,
            hasSolverRole = role == "SOLVER",
            balance = 0.0,
            updatedAt = System.currentTimeMillis()
        )
        userDao.insertUser(newUser)
        FirebaseSyncManager.syncUser(newUser)

        // Add welcome notification
        val welcomeNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = newUser.id,
            title = "সমাধান প্ল্যাটফর্মে স্বাগতম!",
            message = if (role == "SOLVER") "আপনার অ্যাকাউন্ট তৈরি হয়েছে। কাজ শুরু করতে প্রোফাইল থেকে KYC সম্পন্ন করুন।"
                      else "আপনার অ্যাকাউন্ট সফলভাবে তৈরি হয়েছে। যেকোনো সমস্যা পোস্ট করুন মুহূর্তেই!",
            targetType = if (role == "SOLVER") "kyc" else "role",
            targetId = newUser.id
        )
        notificationDao.insertNotification(welcomeNotif)

        return Result.success(newUser)
    }

    suspend fun switchRole(user: UserEntity, newRole: String, newCategories: List<String> = emptyList()): UserEntity {
        val rootAccountId = user.linkedAccountId?.takeIf { it.isNotBlank() } ?: user.id

        // Ensure original record retains the common linkedAccountId and synced info
        val updatedOriginal = user.copy(
            linkedAccountId = rootAccountId,
            hasUserRole = true,
            hasSolverRole = if (newRole == "SOLVER" || user.role == "SOLVER") true else user.hasSolverRole,
            updatedAt = System.currentTimeMillis()
        )
        userDao.updateUser(updatedOriginal)
        FirebaseSyncManager.syncUser(updatedOriginal)

        // Check if an existing linked account for this person already exists in the target role
        val existingLinked = userDao.getLinkedUserByRole(rootAccountId, newRole)
            ?: userDao.getUserByContactAndRole(user.phone, user.email, newRole)

        val resultUser: UserEntity = if (existingLinked != null) {
            val finalCategories = if (newRole == "SOLVER") {
                if (newCategories.isNotEmpty()) newCategories.joinToString(",")
                else if (existingLinked.solverCategories.isNotBlank()) existingLinked.solverCategories
                else user.solverCategories
            } else existingLinked.solverCategories

            val updatedLinked = existingLinked.copy(
                name = user.name,
                phone = user.phone,
                email = user.email,
                password = user.password,
                address = user.address,
                latitude = user.latitude,
                longitude = user.longitude,
                profileImageUri = user.profileImageUri,
                isVerifiedBadge = user.isVerifiedBadge,
                linkedAccountId = rootAccountId,
                hasUserRole = true,
                hasSolverRole = true,
                hasCompletedSolverSetup = if (newRole == "SOLVER") true else existingLinked.hasCompletedSolverSetup,
                solverCategories = finalCategories,
                updatedAt = System.currentTimeMillis()
            )
            userDao.updateUser(updatedLinked)
            FirebaseSyncManager.syncUser(updatedLinked)
            updatedLinked
        } else {
            // Create a brand new distinct UserEntity record linked via linkedAccountId
            val newId = if (newRole == "SOLVER") "SOLVER_${UUID.randomUUID().toString().take(8)}" else "USER_${UUID.randomUUID().toString().take(8)}"
            val categoriesToUse = if (newRole == "SOLVER") {
                if (newCategories.isNotEmpty()) newCategories.joinToString(",") else user.solverCategories
            } else ""

            val newEntry = UserEntity(
                id = newId,
                displayUid = if (user.displayUid.isNotBlank()) user.displayUid else (100000000L + (Math.random() * 899999999L).toLong()).toString(),
                name = user.name,
                phone = user.phone,
                email = user.email,
                password = user.password,
                role = newRole,
                latitude = user.latitude,
                longitude = user.longitude,
                address = user.address,
                profileImageUri = user.profileImageUri,
                isKycVerified = if (newRole == "SOLVER") user.isKycVerified else false,
                kycStatus = if (newRole == "SOLVER") user.kycStatus else "none",
                kycDocumentType = user.kycDocumentType,
                kycDocumentNumber = user.kycDocumentNumber,
                kycDocumentImage = user.kycDocumentImage,
                kycDocumentFrontImage = user.kycDocumentFrontImage,
                kycDocumentBackImage = user.kycDocumentBackImage,
                kycSelfieImage = user.kycSelfieImage,
                kycFirstName = user.kycFirstName,
                kycLastName = user.kycLastName,
                kycAddress = user.kycAddress,
                kycSubmissionDate = user.kycSubmissionDate,
                kycRejectReason = user.kycRejectReason,
                hasCompletedSolverSetup = if (newRole == "SOLVER") (categoriesToUse.isNotBlank()) else true,
                solverCategories = categoriesToUse,
                balance = 0.0,
                isVerifiedBadge = user.isVerifiedBadge,
                isBanned = false,
                isRestricted = false,
                hasUserRole = true,
                hasSolverRole = true,
                linkedAccountId = rootAccountId,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            userDao.insertUser(newEntry)
            FirebaseSyncManager.syncUser(newEntry)
            newEntry
        }

        // Send role change notification to the switched profile
        val roleNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = resultUser.id,
            title = "অ্যাকাউন্ট রোল পরিবর্তন",
            message = "আপনার অ্যাকাউন্ট সফলভাবে ${if (newRole == "SOLVER") "সমাধানকারী (Solver)" else "ইউজার (User)"} মোডে পরিবর্তিত হয়েছে।",
            targetType = "profile",
            targetId = resultUser.id
        )
        notificationDao.insertNotification(roleNotif)

        return resultUser
    }

    // ---------------- CATEGORIES ----------------

    fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories()

    suspend fun insertCategory(category: CategoryEntity) {
        categoryDao.insertCategory(category)
    }

    suspend fun deleteCategory(categoryId: String) {
        categoryDao.deleteCategory(categoryId)

        // Cascade removal from Solvers' selected categories and send notification
        val users = userDao.getAllUsers().firstOrNull() ?: emptyList()
        users.forEach { user ->
            if (user.solverCategories.isNotBlank()) {
                val catList = user.solverCategories.split(",").map { it.trim() }.filter { it.isNotBlank() }
                if (catList.contains(categoryId)) {
                    val updatedCats = catList.filter { it != categoryId }.joinToString(",")
                    userDao.updateUser(user.copy(solverCategories = updatedCats, updatedAt = System.currentTimeMillis()))

                    val notif = NotificationEntity(
                        id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                        userId = user.id,
                        title = "স্কিল ক্যাটাগরি আপডেট",
                        message = "আপনার নির্বাচিত একটি স্কিল ক্যাটাগরি প্ল্যাটফর্ম অ্যাডমিন কর্তৃক অপসারিত হয়েছে।",
                        targetType = "solver_skills",
                        targetId = user.id
                    )
                    notificationDao.insertNotification(notif)
                }
            }
        }
    }

    suspend fun ensureCategoriesSeeded() {
        // Handled in AppDatabase callback, but ensure fallback
    }

    // ---------------- PROBLEMS ----------------

    fun getAllProblems(): Flow<List<ProblemEntity>> = problemDao.getAllProblems()

    fun getOpenProblems(): Flow<List<ProblemEntity>> = problemDao.getOpenProblems()

    fun getCompletedProblems(): Flow<List<ProblemEntity>> = problemDao.getCompletedProblems()

    fun getActiveProblemsByUserId(userId: String): Flow<List<ProblemEntity>> = problemDao.getActiveProblemsByUserId(userId)

    fun getCompletedProblemsByUserId(userId: String): Flow<List<ProblemEntity>> = problemDao.getCompletedProblemsByUserId(userId)

    fun getProblemsByUserId(userId: String): Flow<List<ProblemEntity>> = problemDao.getProblemsByUserId(userId)

    fun getCompletedProblemsBySolver(solverId: String): Flow<List<ProblemEntity>> = problemDao.getCompletedProblemsBySolver(solverId)

    suspend fun getProblemById(id: String): ProblemEntity? = problemDao.getProblemById(id)

    fun getProblemByIdFlow(id: String): Flow<ProblemEntity?> = problemDao.getProblemByIdFlow(id)

    suspend fun createProblem(
        user: UserEntity,
        title: String,
        description: String,
        category: CategoryEntity,
        latitude: Double,
        longitude: Double,
        address: String,
        minBudget: Double,
        maxBudget: Double,
        urgency: String
    ): ProblemEntity {
        val problem = ProblemEntity(
            id = "PROB_${UUID.randomUUID().toString().take(8)}",
            userId = user.id,
            userName = user.name,
            userPhone = user.phone,
            categoryId = category.id,
            categoryName = category.nameBangla,
            isPhysical = category.isPhysical,
            title = title.trim(),
            description = description.trim(),
            latitude = latitude,
            longitude = longitude,
            userAddress = address.trim(),
            minBudget = minBudget,
            maxBudget = maxBudget,
            urgency = urgency,
            status = "OPEN",
            createdAt = System.currentTimeMillis()
        )
        problemDao.insertProblem(problem)
        FirebaseSyncManager.syncProblem(problem)

        // Notification to user
        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = user.id,
                title = "সমস্যা পোস্ট নিশ্চিত হয়েছে",
                message = "\"$title\" সমস্যাটি সফলভাবে পোস্ট হয়েছে। শীঘ্রই সমাধানকারীরা বিড করবেন।",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
        )

        return problem
    }

    suspend fun deleteProblem(problemId: String) {
        problemDao.deleteProblem(problemId)
    }

    // ---------------- BIDS ----------------

    fun getBidsForProblem(problemId: String): Flow<List<BidEntity>> = bidDao.getBidsForProblem(problemId)

    fun getBidsBySolver(solverId: String): Flow<List<BidEntity>> = bidDao.getBidsBySolver(solverId)

    fun getAllBids(): Flow<List<BidEntity>> = bidDao.getAllBids()

    suspend fun placeBid(
        problem: ProblemEntity,
        solver: UserEntity,
        amount: Double,
        message: String,
        estimatedTime: String
    ): Result<BidEntity> {
        val bid = BidEntity(
            id = "BID_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            solverId = solver.id,
            solverName = solver.name,
            solverPhone = solver.phone,
            solverRating = 5.0,
            amount = amount,
            message = message.trim(),
            estimatedTime = estimatedTime.trim(),
            status = "PENDING",
            createdAt = System.currentTimeMillis()
        )
        bidDao.insertBid(bid)
        FirebaseSyncManager.syncBid(bid)

        // Increment problem bids count
        val updatedProblem = problem.copy(bidsCount = problem.bidsCount + 1)
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        // Notify problem owner (User)
        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.userId,
                title = "নতুন বিড প্রস্তাব এসেছে!",
                message = "${solver.name} আপনার সমস্যা \"${problem.title}\"-এ ৳${amount.toInt()} প্রস্তাব করেছেন।",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
        )

        return Result.success(bid)
    }

    suspend fun acceptBid(problem: ProblemEntity, bid: BidEntity) {
        // Update bid status
        val acceptedBid = bid.copy(status = "ACCEPTED")
        bidDao.updateBid(acceptedBid)

        // Reject other bids
        bidDao.rejectOtherBids(problem.id, bid.id)

        // Update problem
        val updatedProblem = problem.copy(
            status = "IN_PROGRESS",
            acceptedBidId = bid.id,
            acceptedSolverId = bid.solverId,
            acceptedSolverName = bid.solverName,
            acceptedAmount = bid.amount
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)
        FirebaseSyncManager.syncBid(acceptedBid)

        openEscrow(updatedProblem, acceptedBid)

        // Notify Solver
        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = bid.solverId,
                title = "বিড গৃহীত হয়েছে! 🎉",
                message = "${problem.userName} আপনার ৳${bid.amount.toInt()} মূল্যের প্রস্তাব গ্রহণ করেছেন। কাজ শুরু করুন!",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
        )
    }

    suspend fun markProblemCompleted(
        problem: ProblemEntity,
        stars: Int,
        reviewComment: String
    ) {
        val completedAt = System.currentTimeMillis()
        val updatedProblem = problem.copy(
            status = "COMPLETED",
            completedAt = completedAt
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        val solverId = problem.acceptedSolverId ?: return

        applyReputationChange(solverId, "JOB_COMPLETED", 2.0, problem.id, "কাজ সম্পন্ন করেছেন")
        val starBonus = when (stars) {
            5 -> 1.5
            4 -> 0.5
            else -> -1.0
        }
        applyReputationChange(solverId, "RATING_BONUS", starBonus, problem.id, "${stars} স্টার রেটিং পেয়েছেন")
        applyReputationChange(problem.userId, "JOB_COMPLETED", 2.0, problem.id, "কাজ শেষ পর্যন্ত সম্পন্ন করিয়েছেন")

        val escrow = escrowDao.getByProblemId(problem.id)
        val grossAmount = (escrow?.baseAmount ?: (problem.acceptedAmount ?: 0.0)) + (escrow?.extraAmount ?: 0.0)

        // Commission calculation from Platform Settings (default 10%)
        val commSetting = platformSettingDao.getSetting("commission_percent")?.toDoubleOrNull() ?: 10.0
        val commissionAmount = grossAmount * (commSetting / 100.0)
        val netAmount = grossAmount - commissionAmount

        // Add net earnings to Solver's balance
        userDao.addBalance(solverId, netAmount, completedAt)
        releaseEscrow(problem.id)

        // Insert Transaction Record
        transactionDao.insertTransaction(
            TransactionEntity(
                id = "TRX_${UUID.randomUUID().toString().take(8)}",
                problemId = problem.id,
                problemTitle = problem.title,
                userId = problem.userId,
                solverId = solverId,
                grossAmount = grossAmount,
                commissionPercent = commSetting,
                commissionAmount = commissionAmount,
                netAmount = netAmount,
                timestamp = completedAt
            )
        )

        // Insert Rating
        val rating = RatingEntity(
            id = "RATING_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            problemTitle = problem.title,
            userId = problem.userId,
            userName = problem.userName,
            solverId = solverId,
            solverName = problem.acceptedSolverName ?: "সমাধানকারী",
            stars = stars,
            comment = reviewComment.trim(),
            createdAt = completedAt
        )
        ratingDao.insertRating(rating)

        // Notify Solver of payment & completion
        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = solverId,
                title = "কাজ সম্পন্ন ও পেমেন্ট জমা! ৳${netAmount.toInt()}",
                message = "\"${problem.title}\" কাজটি সম্পন্ন হয়েছে। প্ল্যাটফর্ম কমিশন (${commSetting.toInt()}%) বাদে ৳${netAmount.toInt()} আপনার ব্যালেন্সে যোগ হয়েছে।",
                targetType = "balance",
                targetId = solverId,
                relatedProblemId = problem.id
            )
        )
    }

    // ---------------- MESSAGING ----------------

    fun getMessagesForProblem(problemId: String): Flow<List<MessageEntity>> = messageDao.getMessagesForProblem(problemId)

    fun getAllUserMessages(userId: String): Flow<List<MessageEntity>> = messageDao.getAllUserMessages(userId)

    suspend fun sendMessage(problemId: String, senderId: String, receiverId: String, senderName: String, content: String) {
        val msg = MessageEntity(
            id = "MSG_${UUID.randomUUID().toString().take(8)}",
            problemId = problemId,
            senderId = senderId,
            receiverId = receiverId,
            senderName = senderName,
            content = content.trim(),
            timestamp = System.currentTimeMillis()
        )
        messageDao.insertMessage(msg)
    }

    // ---------------- RATINGS ----------------

    fun getRatingsForSolver(solverId: String): Flow<List<RatingEntity>> = ratingDao.getRatingsForSolver(solverId)

    fun getRatingsByUserId(userId: String): Flow<List<RatingEntity>> = ratingDao.getRatingsByUserId(userId)

    // ---------------- NOTIFICATIONS ----------------

    fun getNotificationsForUser(userId: String): Flow<List<NotificationEntity>> = notificationDao.getNotificationsForUser(userId)

    fun getAllNotifications(): Flow<List<NotificationEntity>> = notificationDao.getAllNotificationsFlow()

    fun getUnreadNotificationCount(userId: String): Flow<Int> = notificationDao.getUnreadCount(userId)

    suspend fun markAllNotificationsAsRead(userId: String) = notificationDao.markAllAsRead(userId)

    suspend fun markNotificationAsRead(notificationId: String) = notificationDao.markAsRead(notificationId)

    suspend fun sendManualNotification(
        targetRole: String, // "ALL", "USER", "SOLVER"
        title: String,
        message: String,
        targetType: String = "general"
    ): Int {
        val users = when (targetRole.uppercase()) {
            "USER" -> userDao.getUsersByRole("USER")
            "SOLVER" -> userDao.getUsersByRole("SOLVER")
            else -> userDao.getAllUsersList()
        }
        if (users.isEmpty()) return 0

        val timestamp = System.currentTimeMillis()
        val notifs = users.map { u ->
            NotificationEntity(
                id = "NOTIF_ADMIN_${UUID.randomUUID().toString().take(8)}",
                userId = u.id,
                title = title.trim(),
                message = message.trim(),
                timestamp = timestamp,
                isRead = false,
                targetType = targetType,
                targetId = null,
                relatedProblemId = null
            )
        }
        notificationDao.insertNotifications(notifs)
        return notifs.size
    }

    // ---------------- KYC ----------------

    suspend fun submitKyc(
        user: UserEntity,
        firstName: String,
        lastName: String,
        address: String,
        documentType: String,
        documentNumber: String,
        docFrontUri: String,
        docBackUri: String,
        selfieUri: String
    ) {
        val updated = user.copy(
            kycFirstName = firstName.trim(),
            kycLastName = lastName.trim(),
            kycAddress = address.trim(),
            kycDocumentType = documentType.trim(),
            kycDocumentNumber = documentNumber.trim(),
            kycDocumentFrontImage = docFrontUri,
            kycDocumentBackImage = docBackUri,
            kycSelfieImage = selfieUri,
            kycStatus = "pending",
            isKycVerified = false, // Critical Rule 10.2: NEVER auto-verify!
            kycSubmissionDate = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)

        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = user.id,
                title = "KYC আবেদন গৃহীত হয়েছে",
                message = "আপনার KYC ভেরিফিকেশন আবেদন অ্যাডমিন পর্যালোচনার জন্য জমা হয়েছে। শীঘ্রই স্ট্যাটাস জানানো হবে।",
                targetType = "kyc",
                targetId = user.id
            )
        )
    }

    suspend fun adminApproveKyc(userId: String) {
        val user = userDao.getUserById(userId) ?: return
        val wasAlreadyVerified = user.isKycVerified
        val updated = user.copy(
            isKycVerified = true,
            kycStatus = "verified",
            updatedAt = System.currentTimeMillis()
        )
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)

        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                title = "KYC ভেরিফিকেশন সফল! ✅",
                message = "অভিনন্দন! আপনার KYC আবেদন অনুমোদিত হয়েছে এবং আপনার প্রোফাইল ভেরিফাইড হয়েছে। এখন সব পোস্টে বিড করতে পারবেন।",
                targetType = "kyc",
                targetId = userId
            )
        )

        if (!wasAlreadyVerified) {
            applyReputationChange(userId, "KYC_VERIFIED", 5.0, null, "KYC ভেরিফাই সম্পন্ন")
        }
    }

    suspend fun adminRejectKyc(userId: String, reason: String) {
        val user = userDao.getUserById(userId) ?: return
        val updated = user.copy(
            isKycVerified = false,
            kycStatus = "rejected",
            kycRejectReason = reason,
            updatedAt = System.currentTimeMillis()
        )
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)

        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                title = "KYC আবেদন বাতিল হয়েছে",
                message = "আপনার KYC আবেদন বাতিল হয়েছে। কারণ: $reason। অনুগ্রহ করে পুনরায় সঠিক তথ্য ও ছবি জমা দিন।",
                targetType = "kyc",
                targetId = userId
            )
        )
    }

    // ---------------- WITHDRAWALS ----------------

    fun getWithdrawalsForSolver(solverId: String): Flow<List<WithdrawalEntity>> = withdrawalDao.getWithdrawalsForSolver(solverId)

    fun getAllWithdrawals(): Flow<List<WithdrawalEntity>> = withdrawalDao.getAllWithdrawals()

    suspend fun requestWithdrawal(
        solver: UserEntity,
        amount: Double,
        method: String,
        accountNumber: String,
        bankName: String?,
        branchName: String?,
        accountHolderName: String?
    ): Result<WithdrawalEntity> {
        val minWithdrawal = platformSettingDao.getSetting("min_withdrawal")?.toDoubleOrNull() ?: 100.0
        if (amount < minWithdrawal) {
            return Result.failure(Exception("সর্বনিম্ন উত্তোলনের পরিমাণ ৳${minWithdrawal.toInt()}।"))
        }
        if (amount > solver.balance) {
            return Result.failure(Exception("আপনার অ্যাকাউন্টে পর্যাপ্ত ব্যালেন্স নেই। বর্তমান ব্যালেন্স: ৳${solver.balance.toInt()}"))
        }

        val withdrawal = WithdrawalEntity(
            id = "WITHDRAW_${UUID.randomUUID().toString().take(8)}",
            solverId = solver.id,
            solverName = solver.name,
            amount = amount,
            method = method,
            accountNumber = accountNumber,
            bankName = bankName,
            branchName = branchName,
            accountHolderName = accountHolderName,
            status = "PENDING",
            createdAt = System.currentTimeMillis()
        )
        withdrawalDao.insertWithdrawal(withdrawal)
        FirebaseSyncManager.syncWithdrawal(withdrawal)

        // Deduct balance
        userDao.deductBalance(solver.id, amount)

        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = solver.id,
                title = "উইথড্র রিকোয়েস্ট জমা হয়েছে",
                message = "৳${amount.toInt()} উত্তোলনের আবেদন জমা হয়েছে ($method: $accountNumber)। অ্যাডমিন অনুমোদন সাপেক্ষে টাকা পাঠানো হবে।",
                targetType = "balance",
                targetId = solver.id
            )
        )

        return Result.success(withdrawal)
    }

    suspend fun updateWithdrawalStatus(withdrawal: WithdrawalEntity, status: String, trxId: String? = null) {
        val updated = withdrawal.copy(status = status, trxId = trxId)
        withdrawalDao.updateWithdrawal(updated)

        if (status == "COMPLETED") {
            notificationDao.insertNotification(
                NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = withdrawal.solverId,
                    title = "টাকা পাঠানো সম্পন্ন! ৳${withdrawal.amount.toInt()} 💸",
                    message = "আপনার ৳${withdrawal.amount.toInt()} উত্তোলনের পেমেন্ট (${withdrawal.method}) সম্পন্ন হয়েছে। TrxID: ${trxId ?: "N/A"}",
                    targetType = "balance",
                    targetId = withdrawal.solverId
                )
            )
        } else if (status == "REJECTED") {
            // Refund balance
            userDao.addBalance(withdrawal.solverId, withdrawal.amount)
            notificationDao.insertNotification(
                NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = withdrawal.solverId,
                    title = "উইথড্র আবেদন বাতিল ও ব্যালেন্স রিফান্ড",
                    message = "আপনার ৳${withdrawal.amount.toInt()} উত্তোলনের আবেদন বাতিল করা হয়েছে এবং অর্থ আপনার ব্যালেন্সে ফিরিয়ে দেওয়া হয়েছে।",
                    targetType = "balance",
                    targetId = withdrawal.solverId
                )
            )
        }
    }

    // ---------------- TRANSACTIONS & SETTINGS ----------------

    fun getAllTransactions(): Flow<List<TransactionEntity>> = transactionDao.getAllTransactions()

    fun getAllSettings(): Flow<List<PlatformSettingEntity>> = platformSettingDao.getAllSettings()

    suspend fun updateSetting(key: String, value: String) {
        platformSettingDao.insertSetting(PlatformSettingEntity(key, value))
    }

    suspend fun deleteUser(userId: String) = userDao.deleteUser(userId)

    // ---------------- ESCROW ----------------

    suspend fun openEscrow(problem: ProblemEntity, bid: BidEntity): EscrowEntity {
        val escrow = EscrowEntity(
            id = "ESCROW_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            problemTitle = problem.title,
            userId = problem.userId,
            solverId = bid.solverId,
            baseAmount = bid.amount
        )
        escrowDao.insert(escrow)

        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.userId,
                title = "Escrow-এ টাকা সুরক্ষিত হয়েছে 🔒",
                message = "${problem.title}-এর জন্য ৳${bid.amount.toInt()} Escrow-তে হোল্ড করা হয়েছে। কাজ সম্পন্ন হলে Solver-কে পরিশোধ করা হবে।",
                targetType = "escrow",
                targetId = escrow.id,
                relatedProblemId = problem.id
            )
        )
        return escrow
    }

    suspend fun addToEscrow(problemId: String, amount: Double) {
        escrowDao.addExtraAmount(problemId, amount)
    }

    suspend fun releaseEscrow(problemId: String): EscrowEntity? {
        val escrow = escrowDao.getByProblemId(problemId) ?: return null
        escrowDao.updateStatus(problemId, "RELEASED", System.currentTimeMillis())
        return escrow.copy(status = "RELEASED", releasedAt = System.currentTimeMillis())
    }

    fun getEscrowForProblem(problemId: String) = escrowDao.getEscrowByProblemIdFlow(problemId)
    fun getAllHeldEscrows() = escrowDao.getAllHeldEscrows()
    fun getTotalHeldEscrowAmount() = escrowDao.getTotalHeldAmount()
    fun getAllAdditionalCharges() = additionalChargeDao.getAllCharges()
 
     // ---------------- ADDITIONAL CHARGES ----------------

    suspend fun requestAdditionalCharge(problem: ProblemEntity, solverId: String, reason: String, amount: Double) {
        val charge = AdditionalChargeEntity(
            id = "EXTRA_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            solverId = solverId,
            userId = problem.userId,
            reason = reason,
            amount = amount
        )
        additionalChargeDao.insert(charge)

        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.userId,
                title = "অতিরিক্ত বিল অনুরোধ",
                message = "${problem.title}-এর জন্য ৳${amount.toInt()} অতিরিক্ত বিল অনুরোধ করা হয়েছে। কারণ: $reason",
                targetType = "additional_charge",
                targetId = charge.id,
                relatedProblemId = problem.id
            )
        )
    }

    suspend fun respondToAdditionalCharge(charge: AdditionalChargeEntity, accept: Boolean) {
        val respondedAt = System.currentTimeMillis()
        val newStatus = if (accept) "ACCEPTED" else "REJECTED"
        additionalChargeDao.updateStatus(charge.id, newStatus, respondedAt)

        if (accept) {
            addToEscrow(charge.problemId, charge.amount)
            applyReputationChange(
                charge.solverId, "EXTRA_CHARGE_VIA_APP",
                (1.0 + (charge.amount / 500.0 * 0.5)).coerceAtMost(3.0),
                charge.problemId, "App-এর মাধ্যমে অতিরিক্ত বিল আদায় করেছেন"
            )
            applyReputationChange(charge.userId, "EXTRA_CHARGE_ACCEPTED", 0.5, charge.problemId, "অতিরিক্ত বিল ন্যায্যভাবে গ্রহণ করেছেন")
        }

        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = charge.solverId,
                title = if (accept) "অতিরিক্ত বিল অনুরোধ গৃহীত হয়েছে ✅" else "অতিরিক্ত বিল অনুরোধ প্রত্যাখ্যান হয়েছে ❌",
                message = "৳${charge.amount.toInt()} বিলের অনুরোধ ${if (accept) "গৃহীত" else "প্রত্যাখ্যান"} হয়েছে।",
                targetType = "additional_charge",
                targetId = charge.id,
                relatedProblemId = charge.problemId
            )
        )
    }

    fun getPendingAdditionalCharges(problemId: String) = additionalChargeDao.getPendingByProblemId(problemId)

    fun getAllAdditionalCharges(problemId: String) = additionalChargeDao.getAllByProblemId(problemId)

    fun getRecentReputationEvents(userId: String, limit: Int = 20) = reputationEventDao.getRecentByUserId(userId, limit)
    fun getReputationHistory(userId: String) = reputationEventDao.getRecentByUserId(userId, 20)

    suspend fun applyReputationChange(
        userId: String,
        eventType: String,
        scoreChange: Double,
        problemId: String? = null,
        note: String
    ) {
        val user = userDao.getUserById(userId) ?: return
        val newScore = (user.reputationScore + scoreChange).coerceIn(0.0, 100.0)
        val updated = user.copy(reputationScore = newScore, updatedAt = System.currentTimeMillis())
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)

        reputationEventDao.insert(
            ReputationEventEntity(
                id = "REP_${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                eventType = eventType,
                problemId = problemId,
                scoreChange = scoreChange,
                scoreAfter = newScore,
                note = note
            )
        )
    }
}

