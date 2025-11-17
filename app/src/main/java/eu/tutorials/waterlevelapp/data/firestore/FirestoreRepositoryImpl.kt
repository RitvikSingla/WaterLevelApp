
package eu.tutorials.waterlevelapp.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import eu.tutorials.waterlevelapp.model.MonitoringSite
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class FirestoreRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : FirestoreRepository {
    override suspend fun addSite(site: MonitoringSite) {
        firestore.collection("monitoring_sites").add(site).await()
    }
}
