package com.example.data.sync

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONObject

enum class FirestoreOperationType {
    GET,
    LIST,
    CREATE,
    UPDATE,
    DELETE,
    WRITE,
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"

    fun handleFirestoreError(
        exception: Throwable,
        operationType: FirestoreOperationType,
        path: String,
    ): String {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val payload = JSONObject().apply {
            put("error", exception.message ?: exception.javaClass.simpleName)
            put("operationType", operationType.name.lowercase())
            put("path", path)
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", currentUser?.uid ?: JSONObject.NULL)
                    put("email", currentUser?.email ?: JSONObject.NULL)
                    put("emailVerified", currentUser?.isEmailVerified ?: false)
                }
            )
        }
        Log.e(TAG, payload.toString(), exception)

        val firestoreEx = findFirestoreException(exception)
        return when (firestoreEx?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Sync access denied for $path. Verify you are signed in with the same Google account and rules are deployed."
            FirebaseFirestoreException.Code.NOT_FOUND ->
                "Target Firestore database or document was not found. You can switch the Sync Target Database below if needed."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Firestore cloud is currently unreachable — your records remain safely saved offline."
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Cloud sync timed out. Tap Sync Now when connectivity improves."
            else -> exception.message?.take(180) ?: "Cloud sync encountered an error."
        }
    }

    fun findFirestoreException(t: Throwable?): FirebaseFirestoreException? {
        var cur = t
        var depth = 0
        while (cur != null && depth < 8) {
            if (cur is FirebaseFirestoreException) return cur
            cur = cur.cause
            depth++
        }
        return null
    }
}
