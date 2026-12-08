package com.example

import com.example.data.MealRequest
import com.example.data.MessMember
import com.example.ui.MealStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MealStatusTest {
    private fun member(mealActive: Boolean, uid: String = "m1") =
        MessMember(uid = uid, mealActive = mealActive)

    private fun request(
        action: String,
        status: String = "APPROVED",
        effective: String = "2026-12-15",
        requester: String = "m1"
    ) = MealRequest(
        requesterUid = requester,
        requestedAction = action,
        effectiveDateStr = effective,
        status = status
    )

    @Test
    fun noApprovedRequests_fallsBackToStoredFlag() {
        assertFalse(MealStatus.isMealActiveOn(member(mealActive = false), "2026-12-08", emptyList()))
        assertTrue(MealStatus.isMealActiveOn(member(mealActive = true), "2026-12-08", emptyList()))
    }

    @Test
    fun futureApprovedRequest_doesNotFlipTodaysStatus() {
        // Regression: an approved ON request effective next week used to return true
        // immediately instead of falling back to the stored flag.
        val futureOn = listOf(request(action = "ON", effective = "2026-12-20"))
        assertFalse(MealStatus.isMealActiveOn(member(mealActive = false), "2026-12-08", futureOn))

        // An approved future OFF request must not turn today's ON status off, either.
        val futureOff = listOf(request(action = "OFF", effective = "2026-12-20"))
        assertTrue(MealStatus.isMealActiveOn(member(mealActive = true), "2026-12-08", futureOff))
    }

    @Test
    fun effectiveRequestOnThatDate_flipsStatus() {
        assertTrue(
            MealStatus.isMealActiveOn(
                member(mealActive = false), "2026-12-20",
                listOf(request(action = "ON", effective = "2026-12-20"))
            )
        )
        assertFalse(
            MealStatus.isMealActiveOn(
                member(mealActive = true), "2026-12-20",
                listOf(request(action = "OFF", effective = "2026-12-20"))
            )
        )
    }

    @Test
    fun latestEffectiveRequestWins() {
        val requests = listOf(
            request(action = "ON", effective = "2026-12-01"),
            request(action = "OFF", effective = "2026-12-05")
        )
        assertFalse(MealStatus.isMealActiveOn(member(mealActive = true), "2026-12-08", requests))
        // Before the OFF takes effect, the earlier ON is the latest in effect.
        assertTrue(MealStatus.isMealActiveOn(member(mealActive = false), "2026-12-03", requests))
    }

    @Test
    fun pendingOrRejectedRequestsAreIgnored() {
        val pending = listOf(request(action = "ON", status = "PENDING", effective = "2026-12-01"))
        assertFalse(MealStatus.isMealActiveOn(member(mealActive = false), "2026-12-08", pending))
        val rejected = listOf(request(action = "ON", status = "REJECTED", effective = "2026-12-01"))
        assertFalse(MealStatus.isMealActiveOn(member(mealActive = false), "2026-12-08", rejected))
    }

    @Test
    fun otherMembersRequestsDoNotAffectThisMember() {
        val foreign = listOf(
            request(action = "ON", requester = "someone_else", effective = "2026-12-01")
        )
        assertFalse(MealStatus.isMealActiveOn(member(mealActive = false), "2026-12-08", foreign))
    }
}
