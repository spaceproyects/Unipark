package co.edu.univalle.unipark.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import co.edu.univalle.unipark.domain.AccessEvent

class HistoryRepository {
    private val firestore = FirebaseFirestore.getInstance()

    fun observeEvents(uid: String? = null, limit: Int = 200): Flow<List<AccessEvent>> {
        var query: Query = firestore.collection("events")
        if (uid != null) {
            query = query.whereEqualTo("uid", uid)
        }
        query = query.orderBy("createdAt", Query.Direction.DESCENDING).limit(limit.toLong())

        return query.snapshotFlow().map { snapshot ->
            snapshot?.documents?.mapNotNull { it.toAccessEvent() } ?: emptyList()
        }
    }
}
