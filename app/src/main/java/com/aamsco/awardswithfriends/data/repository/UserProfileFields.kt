package com.aamsco.awardswithfriends.data.repository

/**
 * Decides which profile fields the app writes to `users/{uid}` when a user signs up or signs in
 * with Google (CODE_REVIEW.md M12, M23).
 *
 * The result is written with `SetOptions.merge()`, so every field left out keeps its stored value.
 * - Each field is filled in only when the stored value is missing or blank. A display name or
 *   photo the user changed elsewhere (iOS, web) is never replaced by the sign-in provider's.
 * - `fcmTokens` is never included. Only the `updateFcmToken` and `removeFcmToken` callables write
 *   tokens, and under a merge even an empty list would wipe the tokens already saved.
 * - No value is null or blank: under a merge a null would overwrite the stored value.
 * - The photo goes in `photoUrl`, the key the backend (`types.ts`, `competitions.ts`), iOS and the
 *   admin site use. Earlier Android builds wrote `photoURL`, which nothing reads.
 *
 * Timestamps are added by the caller.
 */
object UserProfileFields {

    /**
     * @param stored the stored document's data, or null if the document does not exist.
     * @param uid the Firebase Auth uid.
     * @param email the Auth email, if any.
     * @param authDisplayName the sign-in provider's display name, if any.
     * @param photoUrl the sign-in provider's photo URL, if any.
     * @return the fields to merge, keyed by Firestore field name (`uid`, `email`, `displayName`,
     *   `photoUrl`). Empty when nothing needs filling in.
     */
    fun fieldsToWrite(
        stored: Map<String, Any?>?,
        uid: String,
        email: String?,
        authDisplayName: String?,
        photoUrl: String?
    ): Map<String, String> {
        val fields = LinkedHashMap<String, String>()

        fun fillIfMissing(key: String, value: String?) {
            if (value.isNullOrBlank()) return
            val current = stored?.get(key) as? String
            if (current.isNullOrBlank()) fields[key] = value
        }

        fillIfMissing("uid", uid)
        fillIfMissing("email", email)
        fillIfMissing("displayName", defaultDisplayName(authDisplayName, email))
        fillIfMissing("photoUrl", photoUrl)
        return fields
    }

    /** The provider's name, else the part of the email before "@", else "User". */
    fun defaultDisplayName(authDisplayName: String?, email: String?): String {
        authDisplayName?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        email?.substringBefore("@")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        return "User"
    }
}
