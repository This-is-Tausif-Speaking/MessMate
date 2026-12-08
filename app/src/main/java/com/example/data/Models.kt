package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LoginRole {
    MANAGER,
    USER;

    companion object {
        fun fromRaw(raw: String?): LoginRole =
            entries.firstOrNull { it.name == raw } ?: USER
    }
}

enum class MealRequestAction {
    OFF,
    ON;

    companion object {
        fun fromRaw(raw: String?): MealRequestAction =
            entries.firstOrNull { it.name == raw } ?: OFF
    }
}

enum class MealRequestStatus {
    PENDING,
    APPROVED,
    REJECTED;

    companion object {
        fun fromRaw(raw: String?): MealRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoData: String = "",
    val profileCompleted: Boolean = false,
    val messId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InviteCodeInfo(
    @DocumentId val id: String = "",
    val code: String = "",
    val messId: String = "",
    val messName: String = "",
    val creatorUid: String = "",
    val activeManagerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessWorkspace(
    @DocumentId val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val activeManagerUid: String = "",
    val activeManagerName: String = "",
    val activeMonthKey: String = "",
    val memberUids: List<String> = emptyList(),
    val monthlyManagers: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val messId: String = "",
    val name: String = "",
    val photoData: String = "",
    val mealActive: Boolean = true,
    val joinedDateStr: String = "",
    val inviteCodeUsed: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DepositEntry(
    @DocumentId val id: String = "",
    val messId: String = "",
    val monthKey: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val amount: Double = 0.0,
    val dateStr: String = "",
    val note: String? = null,
    val recordedByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShoppingEntry(
    @DocumentId val id: String = "",
    val messId: String = "",
    val monthKey: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val buyerUid: String = "",
    val buyerName: String = "",
    val dateStr: String = "",
    val recordedByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyMealEntry(
    @DocumentId val id: String = "",
    val messId: String = "",
    val monthKey: String = "",
    val dateStr: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val regularMeals: Double = 0.0,
    val guestMeals: Double = 0.0,
    val halfMeals: Double = 0.0,
    val updatedByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalDayMeals: Double get() = regularMeals + guestMeals + halfMeals * 0.5
}

@Keep
@IgnoreExtraProperties
data class MealRequest(
    @DocumentId val id: String = "",
    val messId: String = "",
    val monthKey: String = "",
    val requesterUid: String = "",
    val memberName: String = "",
    val requestedAction: String = "OFF",
    val effectiveDateStr: String = "",
    val reason: String? = null,
    val status: String = "PENDING",
    val reviewedByUid: String? = null,
    val reviewNote: String? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val actionEnum: MealRequestAction get() = MealRequestAction.fromRaw(requestedAction)
    val statusEnum: MealRequestStatus get() = MealRequestStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class BalanceAlert(
    @DocumentId val id: String = "",
    val messId: String = "",
    val monthKey: String = "",
    val title: String = "",
    val message: String = "",
    val remainingBalance: Double = 0.0,
    val sentByUid: String = "",
    val sentByName: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublishedMemberSummary(
    val uid: String = "",
    val name: String = "",
    val paid: Double = 0.0,
    val regularMeals: Double = 0.0,
    val guestMeals: Double = 0.0,
    val halfMeals: Double = 0.0,
    val meals: Double = 0.0,
    val cost: Double = 0.0,
    val net: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class PublishedMonthReport(
    @DocumentId val id: String = "",
    val messId: String = "",
    val monthKey: String = "",
    val managerUid: String = "",
    val managerName: String = "",
    val totalDeposits: Double = 0.0,
    val totalShoppingCost: Double = 0.0,
    val totalMeals: Double = 0.0,
    val mealRate: Double = 0.0,
    val memberSummaries: List<PublishedMemberSummary> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val publishedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthReview(
    @DocumentId val id: String = "",
    val messId: String = "",
    val monthKey: String = "",
    val reviewerUid: String = "",
    val memberName: String = "",
    val rating: Int = 5,
    val comment: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- DERIVED UI / LEDGER MODELS ---

/** All live records for a single month of one mess. */
data class MonthRecords(
    val monthKey: String,
    val deposits: List<DepositEntry>,
    val shopping: List<ShoppingEntry>,
    val meals: List<DailyMealEntry>
) {
    val hasData: Boolean get() = deposits.isNotEmpty() || shopping.isNotEmpty() || meals.isNotEmpty()
}

data class MemberMonthlyLedger(
    val member: MessMember,
    val totalPaid: Double,
    val regularMeals: Double,
    val guestMeals: Double,
    val halfMeals: Double,
    val totalMeals: Double,
    val mealCost: Double,
    val netBalance: Double, // positive = Pabe (Receivable), negative = Dibe (Payable)
    val deposits: List<DepositEntry>,
    val dailyMeals: List<DailyMealEntry>
)

data class MonthlySummary(
    val monthKey: String,
    val managerName: String,
    val totalDeposits: Double,
    val totalShoppingCost: Double,
    val remainingMessBalance: Double,
    val totalMeals: Double,
    val mealRate: Double,
    val memberLedgers: List<MemberMonthlyLedger>,
    val publishedReport: PublishedMonthReport? = null,
    val isFromLocalCache: Boolean = false
)

sealed interface TransactionItem {
    val id: String
    val dateStr: String
    val sortMillis: Long

    data class DepositTx(val entry: DepositEntry) : TransactionItem {
        override val id: String = "dep_${entry.id}"
        override val dateStr: String = entry.dateStr
        override val sortMillis: Long = entry.createdAt?.toDate()?.time ?: 0L
    }

    data class ShoppingTx(val entry: ShoppingEntry) : TransactionItem {
        override val id: String = "shop_${entry.id}"
        override val dateStr: String = entry.dateStr
        override val sortMillis: Long = entry.createdAt?.toDate()?.time ?: 0L
    }
}

@Keep
@IgnoreExtraProperties
data class AppUpdateInfo(
    @DocumentId val id: String = "",
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "",
    val updateUrl: String = "",
    val releaseNotes: String = ""
)

