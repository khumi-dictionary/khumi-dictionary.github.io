package org.khumi.dictionary.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Community dictionary stored in Cloud Firestore (collection "entries").
 * Firestore keeps an offline cache, so words already downloaded stay
 * searchable without internet, and words added offline are uploaded later.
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
                    Entry(
                        id = d.id,
                        khumi = d.getString("khumi").orEmpty(),
                        burmese = d.getString("burmese").orEmpty(),
                        english = d.getString("english").orEmpty(),
                        note = d.getString("note").orEmpty(),
                        updatedAt = d.getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
                    )
                })
            }
        }
        awaitClose { registration.remove() }
    }

    /** Contributors sign in anonymously, so each edit is linked to a device id without accounts. */
    private suspend fun userId(): String {
        auth.currentUser?.let { return it.uid }
        return auth.signInAnonymously().await().user?.uid
            ?: error("Anonymous sign-in failed")
    }

    override suspend fun save(entry: Entry, onError: (Throwable) -> Unit) {
        val uid = userId()
        val data = hashMapOf<String, Any>(
            "khumi" to entry.khumi,
            "burmese" to entry.burmese,
            "english" to entry.english,
            "note" to entry.note,
            "updatedAt" to FieldValue.serverTimestamp(),
            "updatedBy" to uid,
        )
        // Writes are not awaited: Firestore applies them locally at once and
        // uploads them when the phone is online. Rejections arrive in onError.
        if (entry.id.isEmpty()) {
            data["createdAt"] = FieldValue.serverTimestamp()
            data["createdBy"] = uid
            collection.add(data).addOnFailureListener { e -> onError(e) }
        } else {
            collection.document(entry.id).set(data, SetOptions.merge()).addOnFailureListener { e -> onError(e) }
        }
    }
}
