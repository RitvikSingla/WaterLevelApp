
package eu.tutorials.waterlevelapp.data.firestore

import eu.tutorials.waterlevelapp.model.MonitoringSite

interface FirestoreRepository {
    suspend fun addSite(site: MonitoringSite)
}
