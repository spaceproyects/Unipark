package co.edu.univalle.unipark.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import co.edu.univalle.unipark.domain.Parking

class ParkingRepository {
    private val firestore = FirebaseFirestore.getInstance()

    fun observeParkings(): Flow<List<Parking>> {
        return firestore.collection("parkings")
            .orderBy("nombre", Query.Direction.ASCENDING)
            .snapshotFlow()
            .map { snapshot ->
                snapshot?.documents?.mapNotNull { it.toParking() } ?: emptyList()
            }
    }
}
