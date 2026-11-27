package com.example.domain.logic

import com.example.core.util.DateUtils
import com.example.core.util.DurationUnit
import com.example.data.datastore.AppSettings
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PlanEntity

enum class MemberStatus(val code: String) {
    ACTIVE("ACTIVE"),
    DUE_SOON("DUE_SOON"),
    OVERDUE("OVERDUE"),
    FROZEN("FROZEN"),
    INACTIVE("INACTIVE");

    companion object {
        fun fromCode(code: String?): MemberStatus =
            entries.firstOrNull { it.code == code } ?: ACTIVE
    }
}

data class MemberFinancialSummary(
    val member: MemberEntity,
    val plan: PlanEntity?,
    val status: MemberStatus,
    val daysSinceJoining: Int,
    val daysOverdue: Int,
    val daysUntilDue: Int,
    val baseCycleFee: Double,
    val admissionDue: Double,
    val extrasDue: Double,
    val lateFeeDue: Double,
    val referralDiscount: Double,
    val totalCycleDue: Double,
    val remainingBalanceForCycle: Double,
    val isDueOrOverdueNow: Boolean
)

object MemberStatusCalculator {

    fun calculate(
        member: MemberEntity,
        plan: PlanEntity?,
        settings: AppSettings,
        pendingExtrasAmount: Double = 0.0,
        nowMillis: Long = System.currentTimeMillis()
    ): MemberFinancialSummary {
        val todayStart = DateUtils.startOfDay(nowMillis)
        val dueStart = DateUtils.startOfDay(member.nextDueDate)
        val daysSinceJoining = DateUtils.daysSinceJoining(member.joinDate, nowMillis)
        val daysDiff = DateUtils.daysBetween(todayStart, dueStart) // positive = future, negative = overdue
        val daysOverdue = if (daysDiff < 0) -daysDiff else 0

        val isCurrentlyFrozen = member.frozenFrom != null && member.frozenTo != null &&
            todayStart in DateUtils.startOfDay(member.frozenFrom)..DateUtils.startOfDay(member.frozenTo)

        val status = when {
            member.manualInactive -> MemberStatus.INACTIVE
            isCurrentlyFrozen -> MemberStatus.FROZEN
            daysDiff < 0 -> MemberStatus.OVERDUE
            daysDiff <= settings.reminder.reminderDaysBeforeDue -> MemberStatus.DUE_SOON
            else -> MemberStatus.ACTIVE
        }

        val baseFee = (member.customFee ?: plan?.price ?: 0.0).coerceAtLeast(0.0)
        val admissionDue = member.admissionFeePending.coerceAtLeast(0.0)
        val extrasDue = if (settings.features.extras) pendingExtrasAmount.coerceAtLeast(0.0) else 0.0
        val lateFeeDue = if (settings.features.lateFee && daysOverdue > 0 && status != MemberStatus.FROZEN && status != MemberStatus.INACTIVE) {
            if (settings.moduleConfig.lateFeePerDay) {
                settings.moduleConfig.lateFeeAmount * daysOverdue
            } else {
                settings.moduleConfig.lateFeeAmount
            }
        } else {
            0.0
        }
        val referralDiscount = if (settings.features.referral) member.referralDiscountPending.coerceAtLeast(0.0) else 0.0

        val totalCycleDue = (baseFee + admissionDue + extrasDue + lateFeeDue - referralDiscount).coerceAtLeast(0.0)
        val remaining = (totalCycleDue - member.partialPaidForCurrentCycle).coerceAtLeast(0.0)

        // Due right now if nextDueDate <= todayStart and balance > 0 (and not frozen/inactive)
        val isDueNow = status != MemberStatus.FROZEN &&
            status != MemberStatus.INACTIVE &&
            dueStart <= todayStart &&
            remaining > 0.0

        return MemberFinancialSummary(
            member = member,
            plan = plan,
            status = status,
            daysSinceJoining = daysSinceJoining,
            daysOverdue = daysOverdue,
            daysUntilDue = daysDiff.coerceAtLeast(0),
            baseCycleFee = baseFee,
            admissionDue = admissionDue,
            extrasDue = extrasDue,
            lateFeeDue = lateFeeDue,
            referralDiscount = referralDiscount,
            totalCycleDue = totalCycleDue,
            remainingBalanceForCycle = remaining,
            isDueOrOverdueNow = isDueNow
        )
    }

    data class CyclePaymentResult(
        val newNextDueDate: Long,
        val newPartialPaid: Double,
        val newAdmissionPending: Double,
        val newReferralDiscountPending: Double,
        val remainingCycleBalanceAfter: Double,
        val cycleCompleted: Boolean
    )

    fun applyPaymentToCycle(
        member: MemberEntity,
        plan: PlanEntity?,
        summary: MemberFinancialSummary,
        cashReceived: Double,
        discountGiven: Double,
        admissionFeePaidNow: Double
    ): CyclePaymentResult {
        val effectiveCredit = (cashReceived + discountGiven).coerceAtLeast(0.0)
        val newAdmissionPending = (member.admissionFeePending - admissionFeePaidNow).coerceAtLeast(0.0)
        val totalRequiredForCycle = summary.totalCycleDue
        val totalCredited = member.partialPaidForCurrentCycle + effectiveCredit

        return if (totalCredited + 0.01 >= totalRequiredForCycle) {
            // Cycle completed: advance nextDueDate by plan duration (preserve billingAnchorDay)
            val durationVal = plan?.durationValue ?: 1
            val durationUnit = DurationUnit.fromKey(plan?.durationUnit)
            val nextDate = DateUtils.addPlanDuration(
                startMillis = member.nextDueDate,
                durationValue = durationVal,
                unit = durationUnit,
                anchorDayOfMonth = member.billingAnchorDay
            )
            val carryOver = (totalCredited - totalRequiredForCycle).coerceAtLeast(0.0)
            CyclePaymentResult(
                newNextDueDate = nextDate,
                newPartialPaid = carryOver,
                newAdmissionPending = newAdmissionPending,
                newReferralDiscountPending = 0.0,
                remainingCycleBalanceAfter = 0.0,
                cycleCompleted = true
            )
        } else {
            val remaining = (totalRequiredForCycle - totalCredited).coerceAtLeast(0.0)
            CyclePaymentResult(
                newNextDueDate = member.nextDueDate,
                newPartialPaid = totalCredited,
                newAdmissionPending = newAdmissionPending,
                newReferralDiscountPending = summary.referralDiscount,
                remainingCycleBalanceAfter = remaining,
                cycleCompleted = false
            )
        }
    }
}
