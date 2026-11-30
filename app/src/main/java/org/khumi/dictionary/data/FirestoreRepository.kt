package org.khumi.dictionary.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Community dictionary stored in Cloud Firestore (collection "entries").
 * Firestore keeps an offline cache, so downloaded words stay searchable
 * without internet, and words added offline are uploaded later.
 */
class FirestoreRepository : DictionaryRepository {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val collection = db.collection("entries")

    override val isShared = true

    override val entries: Flow<List<Entry>> = callbackFlow {
        val registration = collection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                trySend(snapshot.documents.map { d ->
                    Entry.fromMap(d.id, d.data ?: emptyMap(), d.getTimestamp("updatedAt")?.toDate()?.time ?: 0L)
                }.filter { it.headword.isNotBlank() })
            }
        }
        awaitClose { registration.remove() }
    }

    /** Contributors sign in anonymously, so each edit is linked to a device id without accounts. */
    private suspend fun userId(): String {
        auth.currentUser?.let { return it.uid }
        return auth.signInAnonymously().await().user?.uid ?: error("Anonymous sign-in failed")
    }

    private fun stamped(entry: Entry, uid: String, isNew: Boolean): Map<String, Any> {
        val data = HashMap<String, Any>(entry.toMap())
        data["updatedAt"] = FieldValue.serverTimestamp()
        data["updatedBy"] = uid
        if (isNew) {
            data["createdAt"] = FieldValue.serverTimestamp()
            data["createdBy"] = uid
        }
        return data
    }

    override suspend fun save(entry: Entry, isNew: Boolean, onError: (Throwable) -> Unit) {
        val uid = userId()
        // Not awaited: Firestore applies the write locally at once and uploads it
        // when the phone is online. Rejections arrive in onError.
        val ref = collection.document(entry.id)
        val task = if (isNew) ref.set(stamped(entry, uid, true)) else ref.set(stamped(entry, uid, false), SetOptions.merge())
        task.addOnFailureListener { e -> onError(e) }
    }

    /** The first phone that opens an empty shared dictionary uploads the starter words. */
    override suspend fun ensureSeeded(seed: List<Entry>) {
        try {
            val snap = collection.limit(1).get(Source.SERVER).await()
            if (!snap.isEmpty) return
            val uid = userId()
            seed.forEach { e -> collection.document(e.id).set(stamped(e, uid, true)) }
        } catch (e: Exception) {
            // Offline or not allowed: try again next time the app opens.
        }
    }
}
