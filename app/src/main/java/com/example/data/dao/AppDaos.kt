package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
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
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE phone = :phone LIMIT 1")
    suspend fun getUserByPhone(phone: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE phone = :phone OR email = :email LIMIT 1")
    suspend fun getUserByPhoneOrEmail(phone: String, email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun getUserByIdFlow(id: String): Flow<UserEntity?>

    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun getAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE (linkedAccountId = :linkedId OR id = :linkedId) AND role = :role LIMIT 1")
    suspend fun getLinkedUserByRole(linkedId: String, role: String): UserEntity?

    @Query("SELECT * FROM users WHERE (phone = :phone OR email = :email) AND role = :role LIMIT 1")
    suspend fun getUserByContactAndRole(phone: String, email: String, role: String): UserEntity?

    @Query("SELECT * FROM users WHERE linkedAccountId = :linkedId OR id = :linkedId")
    suspend fun getLinkedAccounts(linkedId: String): List<UserEntity>

    @Query("SELECT * FROM users WHERE role = :role")
    suspend fun getUsersByRole(role: String): List<UserEntity>

    @Query("SELECT * FROM users")
    suspend fun getAllUsersList(): List<UserEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Update
    suspend fun updateUser(user: UserEntity)

    // Used by FirebaseSyncManager to pull down role changes made remotely
    // (e.g. from Firestore Console) into the local Room database, so that
    // in-app admin access (which is gated on the local `role` field) stays
    // in sync with the cloud.
    @Query("UPDATE users SET role = :role WHERE id = :id")
    suspend fun updateUserRole(id: String, role: String)

    @Query("UPDATE users SET balance = balance + :amount, updatedAt = :timestamp WHERE id = :userId")
    suspend fun addBalance(userId: String, amount: Double, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE users SET balance = balance - :amount, updatedAt = :timestamp WHERE id = :userId")
    suspend fun deductBalance(userId: String, amount: Double, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM users WHERE id = :userId")
    suspend fun deleteUser(userId: String)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: String)
}

@Dao
interface ProblemDao {
    @Query("SELECT * FROM problems ORDER BY createdAt DESC")
    fun getAllProblems(): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE status = 'OPEN' ORDER BY createdAt DESC")
    fun getOpenProblems(): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE status = 'COMPLETED' ORDER BY completedAt DESC")
    fun getCompletedProblems(): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE userId = :userId AND status = 'OPEN' ORDER BY createdAt DESC")
    fun getActiveProblemsByUserId(userId: String): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE userId = :userId AND status = 'COMPLETED' ORDER BY completedAt DESC")
    fun getCompletedProblemsByUserId(userId: String): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE userId = :userId ORDER BY createdAt DESC")
    fun getProblemsByUserId(userId: String): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE acceptedSolverId = :solverId AND status = 'COMPLETED' ORDER BY completedAt DESC")
    fun getCompletedProblemsBySolver(solverId: String): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE acceptedSolverId = :solverId ORDER BY createdAt DESC")
    fun getProblemsBySolver(solverId: String): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE id = :id LIMIT 1")
    suspend fun getProblemById(id: String): ProblemEntity?

    @Query("SELECT * FROM problems WHERE id = :id LIMIT 1")
    fun getProblemByIdFlow(id: String): Flow<ProblemEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProblem(problem: ProblemEntity)

    @Update
    suspend fun updateProblem(problem: ProblemEntity)

    @Query("DELETE FROM problems WHERE id = :id")
    suspend fun deleteProblem(id: String)
}

@Dao
interface BidDao {
    @Query("SELECT * FROM bids WHERE problemId = :problemId ORDER BY createdAt DESC")
    fun getBidsForProblem(problemId: String): Flow<List<BidEntity>>

    @Query("SELECT * FROM bids WHERE solverId = :solverId ORDER BY createdAt DESC")
    fun getBidsBySolver(solverId: String): Flow<List<BidEntity>>

    @Query("SELECT * FROM bids ORDER BY createdAt DESC")
    fun getAllBids(): Flow<List<BidEntity>>

    @Query("SELECT * FROM bids WHERE id = :id LIMIT 1")
    suspend fun getBidById(id: String): BidEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBid(bid: BidEntity)

    @Update
    suspend fun updateBid(bid: BidEntity)

    @Query("UPDATE bids SET status = 'REJECTED' WHERE problemId = :problemId AND id != :acceptedBidId")
    suspend fun rejectOtherBids(problemId: String, acceptedBidId: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE problemId = :problemId ORDER BY timestamp ASC")
    fun getMessagesForProblem(problemId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE senderId = :userId OR receiverId = :userId ORDER BY timestamp DESC")
    fun getAllUserMessages(userId: String): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)
}

@Dao
interface RatingDao {
    @Query("SELECT * FROM ratings WHERE solverId = :solverId ORDER BY createdAt DESC")
    fun getRatingsForSolver(solverId: String): Flow<List<RatingEntity>>

    @Query("SELECT * FROM ratings WHERE userId = :userId ORDER BY createdAt DESC")
    fun getRatingsByUserId(userId: String): Flow<List<RatingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRating(rating: RatingEntity)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE userId = :userId ORDER BY timestamp DESC")
    fun getNotificationsForUser(userId: String): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE userId = :userId AND isRead = 0")
    fun getUnreadCount(userId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(notifications: List<NotificationEntity>)

    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun getAllNotificationsFlow(): Flow<List<NotificationEntity>>

    @Query("UPDATE notifications SET isRead = 1 WHERE userId = :userId")
    suspend fun markAllAsRead(userId: String)

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markAsRead(id: String)
}

@Dao
interface WithdrawalDao {
    @Query("SELECT * FROM withdrawals WHERE solverId = :solverId ORDER BY createdAt DESC")
    fun getWithdrawalsForSolver(solverId: String): Flow<List<WithdrawalEntity>>

    @Query("SELECT * FROM withdrawals ORDER BY createdAt DESC")
    fun getAllWithdrawals(): Flow<List<WithdrawalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWithdrawal(withdrawal: WithdrawalEntity)

    @Update
    suspend fun updateWithdrawal(withdrawal: WithdrawalEntity)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)
}

@Dao
interface PlatformSettingDao {
    @Query("SELECT * FROM platform_settings")
    fun getAllSettings(): Flow<List<PlatformSettingEntity>>

    @Query("SELECT value FROM platform_settings WHERE key = :key LIMIT 1")
    suspend fun getSetting(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetting(setting: PlatformSettingEntity)
}

@Dao
interface EscrowDao {
    @Query("SELECT * FROM escrows WHERE problemId = :problemId LIMIT 1")
    suspend fun getByProblemId(problemId: String): EscrowEntity?

    @Query("SELECT * FROM escrows WHERE problemId = :problemId LIMIT 1")
    suspend fun getEscrowByProblemId(problemId: String): EscrowEntity?

    @Query("SELECT * FROM escrows WHERE problemId = :problemId LIMIT 1")
    fun getEscrowByProblemIdFlow(problemId: String): Flow<EscrowEntity?>

    @Query("SELECT * FROM escrows WHERE userId = :userId ORDER BY createdAt DESC")
    fun getEscrowsForUser(userId: String): Flow<List<EscrowEntity>>

    @Query("SELECT * FROM escrows WHERE solverId = :solverId ORDER BY createdAt DESC")
    fun getEscrowsForSolver(solverId: String): Flow<List<EscrowEntity>>

    @Query("SELECT * FROM escrows ORDER BY createdAt DESC")
    fun getAllEscrows(): Flow<List<EscrowEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(escrow: EscrowEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEscrow(escrow: EscrowEntity)

    @Update
    suspend fun updateEscrow(escrow: EscrowEntity)

    @Query("UPDATE escrows SET extraAmount = extraAmount + :amount WHERE problemId = :problemId")
    suspend fun addExtraAmount(problemId: String, amount: Double)

    @Query("UPDATE escrows SET status = :status, releasedAt = :releasedAt WHERE problemId = :problemId")
    suspend fun updateStatus(problemId: String, status: String, releasedAt: Long)

    @Query("SELECT * FROM escrows WHERE status = 'HELD' ORDER BY createdAt ASC")
    fun getAllHeldEscrows(): Flow<List<EscrowEntity>>

    @Query("SELECT COALESCE(SUM(baseAmount + extraAmount), 0.0) FROM escrows WHERE status = 'HELD'")
    fun getTotalHeldAmount(): Flow<Double>
}

@Dao
interface AdditionalChargeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(charge: AdditionalChargeEntity)

    @Query("UPDATE additional_charges SET status = :status, respondedAt = :respondedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, respondedAt: Long)

    @Query("SELECT * FROM additional_charges WHERE problemId = :problemId AND status = 'PENDING' ORDER BY createdAt DESC")
    fun getPendingByProblemId(problemId: String): Flow<List<AdditionalChargeEntity>>

    @Query("SELECT * FROM additional_charges WHERE problemId = :problemId ORDER BY createdAt DESC")
    fun getAllByProblemId(problemId: String): Flow<List<AdditionalChargeEntity>>

    @Query("SELECT * FROM additional_charges ORDER BY createdAt DESC")
    fun getAllCharges(): Flow<List<AdditionalChargeEntity>>

    @Query("SELECT * FROM additional_charges WHERE id = :id LIMIT 1")
    suspend fun getChargeById(id: String): AdditionalChargeEntity?
}

@Dao
interface ReputationEventDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: ReputationEventEntity)

    @Query("SELECT * FROM reputation_events WHERE userId = :userId ORDER BY createdAt DESC LIMIT :limit")
    fun getRecentByUserId(userId: String, limit: Int = 20): Flow<List<ReputationEventEntity>>
}

