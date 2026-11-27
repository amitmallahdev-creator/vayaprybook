package com.example.data.datastore

import com.example.core.config.BusinessType
import com.example.core.util.AppLanguage
import kotlinx.serialization.Serializable

enum class TemplateType {
    POLITE_REMINDER,
    DUE_DATE_REMINDER,
    OVERDUE_NOTICE,
    RECEIPT_MESSAGE,
    WELCOME_MESSAGE,
    RENEWAL_THANKS,
    BIRTHDAY_WISH
}

@Serializable
data class BilingualTemplate(
    val en: String,
    val hi: String
) {
    fun get(language: AppLanguage): String = if (language == AppLanguage.HINDI) hi else en
}

@Serializable
data class MessageTemplates(
    val politeReminder: BilingualTemplate,
    val dueDateReminder: BilingualTemplate,
    val overdueNotice: BilingualTemplate,
    val receiptMessage: BilingualTemplate,
    val welcomeMessage: BilingualTemplate,
    val renewalThanks: BilingualTemplate,
    val birthdayWish: BilingualTemplate
) {
    fun getTemplate(type: TemplateType): BilingualTemplate = when (type) {
        TemplateType.POLITE_REMINDER -> politeReminder
        TemplateType.DUE_DATE_REMINDER -> dueDateReminder
        TemplateType.OVERDUE_NOTICE -> overdueNotice
        TemplateType.RECEIPT_MESSAGE -> receiptMessage
        TemplateType.WELCOME_MESSAGE -> welcomeMessage
        TemplateType.RENEWAL_THANKS -> renewalThanks
        TemplateType.BIRTHDAY_WISH -> birthdayWish
    }

    fun updateTemplate(type: TemplateType, updated: BilingualTemplate): MessageTemplates = when (type) {
        TemplateType.POLITE_REMINDER -> copy(politeReminder = updated)
        TemplateType.DUE_DATE_REMINDER -> copy(dueDateReminder = updated)
        TemplateType.OVERDUE_NOTICE -> copy(overdueNotice = updated)
        TemplateType.RECEIPT_MESSAGE -> copy(receiptMessage = updated)
        TemplateType.WELCOME_MESSAGE -> copy(welcomeMessage = updated)
        TemplateType.RENEWAL_THANKS -> copy(renewalThanks = updated)
        TemplateType.BIRTHDAY_WISH -> copy(birthdayWish = updated)
    }

    companion object {
        fun default(): MessageTemplates = MessageTemplates(
            politeReminder = BilingualTemplate(
                en = "Hello {member_name}, friendly reminder from {gym_name}. Your pending fee is Rs {due_amount}. Please pay by {due_date}. You have been with us for {days_joined} days. UPI: {upi_id}. Thank you!",
                hi = "नमस्ते {member_name}, {gym_name} की तरफ से रिमाइंडर। आपकी बकाया फीस Rs {due_amount} है। कृपया {due_date} तक जमा करें। आप {days_joined} दिन से हमारे साथ हैं। UPI: {upi_id}। धन्यवाद!"
            ),
            dueDateReminder = BilingualTemplate(
                en = "Hi {member_name}, your {plan_name} fee of Rs {due_amount} at {gym_name} is due today ({due_date}). Kindly clear it at your convenience. UPI: {upi_id}. Thank you!",
                hi = "नमस्ते {member_name}, {gym_name} में आपके {plan_name} की Rs {due_amount} फीस आज ({due_date}) ड्यू है। कृपया समय पर जमा करें। UPI: {upi_id}। धन्यवाद!"
            ),
            overdueNotice = BilingualTemplate(
                en = "Hello {member_name}, your {gym_name} fee of Rs {due_amount} (due {due_date}) is overdue by {days_overdue} days. Please pay soon to continue uninterrupted service. UPI: {upi_id}.",
                hi = "नमस्ते {member_name}, {gym_name} की आपकी Rs {due_amount} फीस ({due_date}) {days_overdue} दिन से बकाया है। कृपया जल्द जमा करें ताकि सेवा निर्बाध जारी रहे। UPI: {upi_id}।"
            ),
            receiptMessage = BilingualTemplate(
                en = "Thank you {member_name}! Payment received at {gym_name}. Receipt: {receipt_no} for {plan_name}. Next due date: {due_date}.",
                hi = "धन्यवाद {member_name}! {gym_name} में आपकी फीस प्राप्त हुई। रसीद: {receipt_no} ({plan_name})। अगली तारीख: {due_date}।"
            ),
            welcomeMessage = BilingualTemplate(
                en = "Welcome to {gym_name}, {member_name}! Your {plan_name} enrollment starts today. Next fee due: {due_date}.",
                hi = "{gym_name} में आपका स्वागत है, {member_name}! आपका {plan_name} प्लान आज से शुरू हो गया है। अगली फीस तारीख: {due_date}।"
            ),
            renewalThanks = BilingualTemplate(
                en = "Thank you for renewing your {plan_name} at {gym_name}, {member_name}! You've been with us for {days_joined} days. Next due: {due_date}.",
                hi = "{gym_name} में अपना {plan_name} रिन्यू करने के लिए धन्यवाद, {member_name}! आप {days_joined} दिन से हमारे साथ हैं। अगली तारीख: {due_date}।"
            ),
            birthdayWish = BilingualTemplate(
                en = "Happy Birthday {member_name}! Wishing you health, success, and happiness from the entire {gym_name} team!",
                hi = "जन्मदिन की हार्दिक शुभकामनाएँ {member_name}! {gym_name} टीम की तरफ से आपको अच्छी सेहत, सफलता और खुशियों की शुभकामनाएं!"
            )
        )

        fun defaultFor(type: BusinessType): MessageTemplates = when (type) {
            BusinessType.GYM -> MessageTemplates(
                politeReminder = default().politeReminder,
                dueDateReminder = default().dueDateReminder,
                overdueNotice = BilingualTemplate(
                    en = "Hello {member_name}, your {gym_name} membership fee of Rs {due_amount} (due {due_date}) is overdue by {days_overdue} days. Please pay soon to keep training. UPI: {upi_id}.",
                    hi = "नमस्ते {member_name}, {gym_name} की आपकी Rs {due_amount} फीस ({due_date}) {days_overdue} दिन से बकाया है। कृपया जल्द जमा करें ताकि वर्कआउट जारी रहे। UPI: {upi_id}।"
                ),
                receiptMessage = BilingualTemplate(
                    en = "Thank you {member_name}! Membership payment received at {gym_name}. Receipt: {receipt_no} for {plan_name}. Next due date: {due_date}. Keep training strong!",
                    hi = "धन्यवाद {member_name}! {gym_name} में आपकी जिम फीस प्राप्त हुई। रसीद: {receipt_no} ({plan_name})। अगली तारीख: {due_date}।"
                ),
                welcomeMessage = BilingualTemplate(
                    en = "Welcome to {gym_name}, {member_name}! Your {plan_name} membership starts today. Next fee due: {due_date}.",
                    hi = "{gym_name} में आपका स्वागत है, {member_name}! आपकी {plan_name} मेंबरशिप आज से शुरू हो गई है। अगली फीस तारीख: {due_date}।"
                ),
                renewalThanks = default().renewalThanks,
                birthdayWish = BilingualTemplate(
                    en = "Happy Birthday {member_name}! Wishing you strength, health, and happiness from the entire {gym_name} team!",
                    hi = "जन्मदिन की हार्दिक शुभकामनाएँ {member_name}! {gym_name} टीम की तरफ से आपको अच्छी सेहत और खुशियों की शुभकामनाएं!"
                )
            )
            BusinessType.TUITION -> MessageTemplates(
                politeReminder = default().politeReminder,
                dueDateReminder = default().dueDateReminder,
                overdueNotice = BilingualTemplate(
                    en = "Hello {member_name}, your {gym_name} tuition fee of Rs {due_amount} (due {due_date}) is overdue by {days_overdue} days. Kindly pay soon so classes continue smoothly. UPI: {upi_id}.",
                    hi = "नमस्ते {member_name}, {gym_name} की आपकी Rs {due_amount} ट्यूशन फीस ({due_date}) {days_overdue} दिन से बकाया है। कृपया जल्द जमा करें ताकि कक्षाएं सुचारू रूप से जारी रहें। UPI: {upi_id}।"
                ),
                receiptMessage = BilingualTemplate(
                    en = "Thank you {member_name}! Tuition fee received at {gym_name}. Receipt: {receipt_no} for {plan_name}. Next due date: {due_date}. Keep learning and growing!",
                    hi = "धन्यवाद {member_name}! {gym_name} में आपकी ट्यूशन फीस प्राप्त हुई। रसीद: {receipt_no} ({plan_name})। अगली तारीख: {due_date}।"
                ),
                welcomeMessage = BilingualTemplate(
                    en = "Welcome to {gym_name}, {member_name}! Your {plan_name} admission starts today. Next fee due: {due_date}.",
                    hi = "{gym_name} में आपका स्वागत है, {member_name}! आपका {plan_name} बैच आज से शुरू हो गया है। अगली फीस तारीख: {due_date}।"
                ),
                renewalThanks = default().renewalThanks,
                birthdayWish = BilingualTemplate(
                    en = "Happy Birthday {member_name}! Wishing you knowledge, success, and happiness from {gym_name}!",
                    hi = "जन्मदिन की हार्दिक शुभकामनाएँ {member_name}! {gym_name} परिवार की तरफ से आपको उज्जवल भविष्य और खुशियों की शुभकामनाएं!"
                )
            )
            BusinessType.PHARMACY, BusinessType.GROCERY, BusinessType.ELECTRONICS -> default()
        }

        fun render(
            template: String,
            memberName: String,
            gymName: String,
            dueAmount: String,
            dueDate: String,
            daysJoined: Int,
            daysOverdue: Int,
            upiId: String,
            planName: String,
            receiptNo: String = ""
        ): String {
            var result = template
                .replace("{member_name}", memberName)
                .replace("{gym_name}", gymName)
                .replace("{due_amount}", dueAmount)
                .replace("{due_date}", dueDate)
                .replace("{days_joined}", daysJoined.toString())
                .replace("{days_overdue}", daysOverdue.coerceAtLeast(0).toString())
                .replace("{plan_name}", planName)
                .replace("{receipt_no}", receiptNo)

            result = if (upiId.isBlank()) {
                // Drop UPI segment cleanly when UPI ID is not configured
                result
                    .replace(Regex("""\s*UPI:\s*\{upi_id\}[।.]?"""), "")
                    .replace("{upi_id}", "")
                    .replace(Regex("""\s{2,}"""), " ")
                    .trim()
            } else {
                result.replace("{upi_id}", upiId.trim())
            }
            return result
        }
    }
}
