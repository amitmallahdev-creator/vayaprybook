package com.example.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class GymUserDoc(
    @DocumentId val email: String = "",
    val gymId: String = "",
    val role: String = "owner",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class GymDoc(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerEmail: String = "",
    val staffEmails: List<String> = emptyList(),
    val status: String = "active",
    val businessType: String = "",
    val address: String = "",
    val phone: String = "",
    val gstNumber: String = "",
    val drugLicenceNo: String = "",
    val gstEnabled: Boolean = false,
    val paidUntil: Timestamp? = null,
    val plan: String = "monthly",
    val brandColor: String = "blue",
    val referralCode: String = "",
    val referredBy: String = "",
    val logoBase64: String? = null,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AccessRequestDoc(
    @DocumentId val id: String = "",
    val uid: String = "",
    val name: String = "",
    val gymName: String = "",
    val phone: String = "",
    val city: String = "",
    val email: String = "",
    val businessType: String = "",
    val referralCode: String = "",
    val status: String = "pending",
    val rejectionReason: String = "",
    val approvedAt: Timestamp? = null,
    val rejectedAt: Timestamp? = null,
    val gymId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AppConfigDoc(
    @DocumentId val id: String = "",
    val downloadUrl: String = "",
    val supportWhatsApp: String = "",
    val autoApprove: Boolean = true,
    val trialDays: Long = 14L,
    val rewardMonths: Long = 1L,
    val latestVersionCode: Long = 4L,
    val minVersionCode: Long = 1L,
    val latestVersionName: String = "3.0",
    val changelog_en: String = "",
    val changelog_hi: String = "",
    val updateUrl: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ReferralCodeDoc(
    @DocumentId val code: String = "",
    val gymId: String = "",
    val gymName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
