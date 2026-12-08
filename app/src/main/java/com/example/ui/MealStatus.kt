package com.example.ui

import com.example.data.MealRequest
import com.example.data.MealRequestAction
import com.example.data.MealRequestStatus
import com.example.data.MessMember

/**
 * Pure derivation of a member's meal status on a date, from their approved ON/OFF
 * requests. Kept free of Android dependencies so unit tests can cover it directly.
 */
object MealStatus {
    /**
     * A member's meal status on [dateStr], derived from their approved ON/OFF requests.
     * Falls back to the stored flag when no approved request is effective yet (or the
     * member has never had a request approved) — an approved request for a *future*
     * date must not flip today's status.
     */
    fun isMealActiveOn(member: MessMember, dateStr: String, requests: List<MealRequest>): Boolean {
        val approved = requests.filter {
            it.requesterUid == member.uid && it.statusEnum == MealRequestStatus.APPROVED
        }
        if (approved.isEmpty()) return member.mealActive
        val inEffect = approved.filter { it.effectiveDateStr.isNotBlank() && it.effectiveDateStr <= dateStr }
        val latest = inEffect.maxWithOrNull(
            compareBy<MealRequest> { it.effectiveDateStr }.thenBy { it.createdAt?.toDate()?.time ?: 0L }
        ) ?: return member.mealActive
        return latest.actionEnum == MealRequestAction.ON
    }
}
