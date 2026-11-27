package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun normalizeEmail(email: String?): String = email?.trim()?.lowercase(Locale.US).orEmpty()

fun normalizeReferralCode(code: String?): String =
    code?.trim()?.uppercase(Locale.US)?.replace(Regex("[^A-Z0-9_\\-]"), "").orEmpty()

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun friendlyCloudErrorMessage(error: Throwable, isHindi: Boolean): String {
    if (error is DuplicateGymUserException) {
        return if (isHindi) {
            "मंज़ूरी नहीं दी जा सकती: ${error.conflictingEmail} पहले से एक जिम से जुड़ा है।"
        } else {
            "Cannot approve: ${error.conflictingEmail} is already assigned to a gym."
        }
    }
    if (error is RequestNotPendingException) {
        return if (isHindi) {
            "यह रिक्वेस्ट अब पेंडिंग नहीं है (मौजूदा स्टेटस: ${error.currentStatus})।"
        } else {
            "This request is no longer pending (current status: ${error.currentStatus})."
        }
    }
    val causes = generateSequence(error) { it.cause }.toList()
    val fsEx = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    return when (fsEx?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> if (isHindi) {
            "अनुमति नहीं है। कृपया अपने एडमिन या सपोर्ट से संपर्क करें।"
        } else {
            "Permission denied. Please contact support or verify your account."
        }
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> if (isHindi) {
            "इंटरनेट धीमा या बंद है। कृपया नेटवर्क जांचकर फिर कोशिश करें।"
        } else {
            "Network unavailable or timed out. Please check internet and try again."
        }
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> if (isHindi) {
            "दैनिक क्लाउड सीमा पूरी हो गई है। कृपया कल फिर कोशिश करें।"
        } else {
            "Cloud daily quota exceeded. Please try again tomorrow."
        }
        else -> {
            val raw = causes.lastOrNull()?.localizedMessage
            if (raw.isNullOrBlank()) {
                if (isHindi) "कुछ गड़बड़ हुई। कृपया फिर कोशिश करें।" else "Something went wrong. Please try again."
            } else {
                raw
            }
        }
    }
}
