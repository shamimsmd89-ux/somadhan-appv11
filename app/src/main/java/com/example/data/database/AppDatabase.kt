package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.AdditionalChargeDao
import com.example.data.dao.BidDao
import com.example.data.dao.CategoryDao
import com.example.data.dao.EscrowDao
import com.example.data.dao.MessageDao
import com.example.data.dao.NotificationDao
import com.example.data.dao.PlatformSettingDao
import com.example.data.dao.ProblemDao
import com.example.data.dao.RatingDao
import com.example.data.dao.ReputationEventDao
import com.example.data.dao.TransactionDao
import com.example.data.dao.UserDao
import com.example.data.dao.WithdrawalDao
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        UserEntity::class,
        CategoryEntity::class,
        ProblemEntity::class,
        BidEntity::class,
        MessageEntity::class,
        RatingEntity::class,
        NotificationEntity::class,
        WithdrawalEntity::class,
        TransactionEntity::class,
        PlatformSettingEntity::class,
        EscrowEntity::class,
        AdditionalChargeEntity::class,
        ReputationEventEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun categoryDao(): CategoryDao
    abstract fun problemDao(): ProblemDao
    abstract fun bidDao(): BidDao
    abstract fun messageDao(): MessageDao
    abstract fun ratingDao(): RatingDao
    abstract fun notificationDao(): NotificationDao
    abstract fun withdrawalDao(): WithdrawalDao
    abstract fun transactionDao(): TransactionDao
    abstract fun platformSettingDao(): PlatformSettingDao
    abstract fun escrowDao(): EscrowDao
    abstract fun additionalChargeDao(): AdditionalChargeDao
    abstract fun reputationEventDao(): ReputationEventDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "somadhan_database"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                getDatabase(context).seedInitialData()
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    suspend fun seedInitialData() {
        val categories = listOf(
            CategoryEntity(
                id = "CAT_ELEC",
                nameBangla = "ইলেকট্রিশিয়ান ও ওয়্যারিং",
                nameEnglish = "Electrician & Wiring",
                isPhysical = true,
                iconName = "Bolt",
                keywords = "কারেন্ট,ফ্যান,সুইচ,ওয়্যারিং,শর্ট সার্কিট,বাল্ব,বিদ্যুৎ,wiring,switch,fan,circuit,ac,light,fuse,meter,voltage",
                minBudget = 200.0,
                maxBudget = 2000.0
            ),
            CategoryEntity(
                id = "CAT_PLUMB",
                nameBangla = "প্লাম্বিং ও পাইপফিটিং",
                nameEnglish = "Plumbing & Pipefitting",
                isPhysical = true,
                iconName = "Plumbing",
                keywords = "পানি,ট্যাপ,পাইপ,বেসিন,প্লাম্বার,লিক,লাইল,pipe,leak,tap,basin,commode,faucet,drainage,water",
                minBudget = 250.0,
                maxBudget = 2500.0
            ),
            CategoryEntity(
                id = "CAT_TECH",
                nameBangla = "কম্পিউটার ও আইটি সাপোর্ট",
                nameEnglish = "Computer & IT Support",
                isPhysical = false,
                iconName = "Computer",
                keywords = "উইন্ডোজ,ল্যাপটপ,কম্পিউটার,পিসি,সফটওয়্যার,ইন্সটল,প্রিন্টার,windows,laptop,computer,pc,software,install,slow,ram,ssd,display,printer",
                minBudget = 300.0,
                maxBudget = 3000.0
            ),
            CategoryEntity(
                id = "CAT_AC",
                nameBangla = "এসি ও রেফ্রিজারেটর সার্ভিসিং",
                nameEnglish = "AC & Refrigerator Servicing",
                isPhysical = true,
                iconName = "AcUnit",
                keywords = "এসি,ফ্রিজ,গ্যাস,ঠান্ডা,কুলিং,সার্ভিসিং,ac,fridge,cooling,gas,repair,inverter",
                minBudget = 500.0,
                maxBudget = 5000.0
            ),
            CategoryEntity(
                id = "CAT_HOME",
                nameBangla = "গৃহস্থালি মেরামত ও শিফটিং",
                nameEnglish = "Home Repair & Shifting",
                isPhysical = true,
                iconName = "HomeRepairService",
                keywords = "শিফটিং,রং,ফার্নিচার,কাঠমিস্ত্রি,মেরামত,carpenter,paint,furniture,drill,shifting,door,lock",
                minBudget = 400.0,
                maxBudget = 4000.0
            ),
            CategoryEntity(
                id = "CAT_GRAPHIC",
                nameBangla = "গ্রাফিক ডিজাইন ও ফটো এডিট",
                nameEnglish = "Graphic Design & Photo Edit",
                isPhysical = false,
                iconName = "DesignServices",
                keywords = "লোগো,ব্যানার,পোস্টার,ছবি,এডিটিং,ডিজাইন,logo,banner,poster,photo,photoshop,illustrator,canva,thumbnail",
                minBudget = 200.0,
                maxBudget = 2500.0
            ),
            CategoryEntity(
                id = "CAT_WEB",
                nameBangla = "ওয়েব ডেভেলপমেন্ট ও কোডিং",
                nameEnglish = "Web Development & Coding",
                isPhysical = false,
                iconName = "Code",
                keywords = "ওয়েবসাইট,কোডিং,প্রোগ্রামিং,ওয়েব,এইচটিএমএল,website,web,html,css,javascript,react,wordpress,backend,database,app",
                minBudget = 500.0,
                maxBudget = 10000.0
            ),
            CategoryEntity(
                id = "CAT_TUTOR",
                nameBangla = "হোম ও অনলাইন টিউশন",
                nameEnglish = "Home & Online Tuition",
                isPhysical = true,
                iconName = "School",
                keywords = "টিউশন,পড়ানো,টিচার,ইংরেজি,গণিত,টিউটর,tuition,teacher,math,english,science,physics,study",
                minBudget = 500.0,
                maxBudget = 6000.0
            )
        )
        categoryDao().insertCategories(categories)

        // Seed default platform commission: 10%
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "commission_percent", value = "10.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "min_withdrawal", value = "100.0"))

        // Seed default demo user & solver for instant out-of-the-box readiness
        val demoUser = UserEntity(
            id = "USER_DEMO_01",
            displayUid = "847291053",
            name = "শামীম হোসেন",
            phone = "01700000001",
            email = "shamim@gmail.com",
            password = PasswordHasher.hash("123"),
            role = "USER",
            latitude = 23.8103,
            longitude = 90.4125,
            address = "মিরপুর-১০, ঢাকা",
            isKycVerified = true,
            kycStatus = "verified",
            hasUserRole = true,
            hasSolverRole = false,
            balance = 0.0
        )
        val demoSolver = UserEntity(
            id = "SOLVER_DEMO_01",
            displayUid = "928374165",
            name = "রাকিবুল ইসলাম (সলভার)",
            phone = "01700000002",
            email = "rakib.solver@gmail.com",
            password = PasswordHasher.hash("123"),
            role = "SOLVER",
            latitude = 23.7465,
            longitude = 90.3855,
            address = "ধানমন্ডি, ঢাকা",
            isKycVerified = true,
            kycStatus = "verified",
            hasCompletedSolverSetup = true,
            solverCategories = "CAT_ELEC,CAT_AC,CAT_TECH",
            hasUserRole = true,
            hasSolverRole = true,
            balance = 3450.0
        )
        userDao().insertUser(demoUser)
        userDao().insertUser(demoSolver)

        // Seed sample problem
        val sampleProblem = ProblemEntity(
            id = "PROB_DEMO_01",
            userId = "USER_DEMO_01",
            userName = "শামীম হোসেন",
            userPhone = "01700000001",
            categoryId = "CAT_ELEC",
            categoryName = "ইলেকট্রিশিয়ান ও ওয়্যারিং",
            isPhysical = true,
            title = "ড্রয়িং রুমের ফ্যান ও লাইটের মেইন সুইচ পুড়ে গেছে",
            description = "গত রাতে হঠাৎ স্পার্ক করে সুইচবোর্ড কালো হয়ে গেছে। জরুরি ভিত্তিতে নতুন সুইচ পরিবর্তন ও ওয়্যারিং চেক করা দরকার।",
            latitude = 23.8103,
            longitude = 90.4125,
            userAddress = "মিরপুর-১০, ঢাকা",
            minBudget = 300.0,
            maxBudget = 500.0,
            urgency = "জরুরি",
            bidsCount = 1,
            status = "OPEN"
        )
        problemDao().insertProblem(sampleProblem)

        // Seed sample bid
        val sampleBid = BidEntity(
            id = "BID_DEMO_01",
            problemId = "PROB_DEMO_01",
            solverId = "SOLVER_DEMO_01",
            solverName = "রাকিবুল ইসলাম (সলভার)",
            solverPhone = "01700000002",
            solverRating = 4.9,
            amount = 400.0,
            message = "আমি মিরপুরেই আছি, প্রয়োজনীয় টুলস ও মাল্টিমিটার নিয়ে ৩০ মিনিটের মধ্যে এসে কাজ ঠিক করে দিতে পারব।",
            estimatedTime = "১ ঘণ্টা",
            status = "PENDING"
        )
        bidDao().insertBid(sampleBid)
    }
}
