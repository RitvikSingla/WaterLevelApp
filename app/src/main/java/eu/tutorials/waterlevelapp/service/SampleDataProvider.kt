package eu.tutorials.waterlevelapp.service

import eu.tutorials.waterlevelapp.model.MonitoringSite
import eu.tutorials.waterlevelapp.model.SiteLocation
import eu.tutorials.waterlevelapp.model.WaterReading


object SampleDataProvider {

    // Toggle this to use sample data (useful during development)
    const val USE_SAMPLE_DATA = true

    fun getSampleSites(): List<MonitoringSite> {
        return listOf(
            MonitoringSite(
                id = "site_001",
                name = "Sutlej River - Patiala Bridge",
                location = SiteLocation(
                    latitude = 30.3710,
                    longitude = 75.8691,
                    address = "Patiala Bridge, Patiala, Punjab"
                ),
                description = "Main monitoring point on Sutlej River with critical water level tracking",
                riverName = "Sutlej River",
                geofenceRadius = 100.0,
                siteImageUrl = "",
                supervisorName = "Rajesh Kumar",
                supervisorPhone = "+91-9876543210",
                qrCode = "SITE001_QR",
                isActive = true,
                lastReadingTime = System.currentTimeMillis() - 3600000
            ),
            MonitoringSite(
                id = "site_002",
                name = "Ghaggar River - Chandigarh",
                location = SiteLocation(
                    latitude = 30.7333,
                    longitude = 76.7794,
                    address = "Sukhna Lake Road, Chandigarh"
                ),
                description = "Upstream monitoring station near Sukhna Lake",
                riverName = "Ghaggar River",
                geofenceRadius = 150.0,
                siteImageUrl = "",
                supervisorName = "Priya Sharma",
                supervisorPhone = "+91-9876543211",
                qrCode = "SITE002_QR",
                isActive = true,
                lastReadingTime = null
            ),
            MonitoringSite(
                id = "site_003",
                name = "Beas River - Harike Barrage",
                location = SiteLocation(
                    latitude = 31.1656,
                    longitude = 74.9695,
                    address = "Harike Wetland, Punjab"
                ),
                description = "Critical water level monitoring at Harike confluence",
                riverName = "Beas River",
                geofenceRadius = 200.0,
                siteImageUrl = "",
                supervisorName = "Amarjit Singh",
                supervisorPhone = "+91-9876543212",
                qrCode = "SITE003_QR",
                isActive = true,
                lastReadingTime = System.currentTimeMillis() - 7200000
            ),
            MonitoringSite(
                id = "site_004",
                name = "Ravi River - Pathankot",
                location = SiteLocation(
                    latitude = 32.2733,
                    longitude = 75.6467,
                    address = "Madhopur Head Works, Pathankot"
                ),
                description = "Border monitoring station for Ravi River",
                riverName = "Ravi River",
                geofenceRadius = 100.0,
                siteImageUrl = "",
                supervisorName = "Gurdeep Kaur",
                supervisorPhone = "+91-9876543213",
                qrCode = "SITE004_QR",
                isActive = true,
                lastReadingTime = System.currentTimeMillis() - 1800000
            ),
            MonitoringSite(
                id = "site_005",
                name = "Yamuna River - Tajewala",
                location = SiteLocation(
                    latitude = 30.0668,
                    longitude = 77.2912,
                    address = "Tajewala Barrage, Yamunanagar"
                ),
                description = "Primary intake point for Yamuna water distribution",
                riverName = "Yamuna River",
                geofenceRadius = 120.0,
                siteImageUrl = "",
                supervisorName = "Vikas Mehta",
                supervisorPhone = "+91-9876543214",
                qrCode = "SITE005_QR",
                isActive = false,
                lastReadingTime = System.currentTimeMillis() - 86400000
            )
        )
    }

    fun getSampleReadings(siteId: String = "site_001"): List<WaterReading> {
        val baseTime = System.currentTimeMillis()
        return listOf(
            WaterReading(
                id = "r1",
                siteId = siteId,
                siteName = "Sutlej River - Patiala Bridge",
                waterLevel = 12.5,
                userId = "user1",
                userName = "John Doe",
                timestamp = baseTime - 3600000,
                photoUrl = "",
                latitude = 30.3398,
                longitude = 76.3869,
                isSynced = true,
                isVerified = true
            ),
            WaterReading(
                id = "r2",
                siteId = siteId,
                siteName = "Sutlej River - Patiala Bridge",
                waterLevel = 12.8,
                userId = "user2",
                userName = "Jane Smith",
                timestamp = baseTime - 86400000,
                photoUrl = "",
                latitude = 30.3398,
                longitude = 76.3869,
                isSynced = true,
                isVerified = true
            ),
            WaterReading(
                id = "r3",
                siteId = siteId,
                siteName = "Sutlej River - Patiala Bridge",
                waterLevel = 13.2,
                userId = "user1",
                userName = "John Doe",
                timestamp = baseTime - 172800000,
                photoUrl = "",
                latitude = 30.3398,
                longitude = 76.3869,
                isSynced = true,
                isVerified = true
            ),
            WaterReading(
                id = "r4",
                siteId = siteId,
                siteName = "Sutlej River - Patiala Bridge",
                waterLevel = 11.9,
                userId = "user3",
                userName = "Rajesh Kumar",
                timestamp = baseTime - 259200000,
                photoUrl = "",
                latitude = 30.3398,
                longitude = 76.3869,
                isSynced = true,
                isVerified = false
            ),
            WaterReading(
                id = "r5",
                siteId = siteId,
                siteName = "Sutlej River - Patiala Bridge",
                waterLevel = 11.5,
                userId = "user2",
                userName = "Jane Smith",
                timestamp = baseTime - 345600000,
                photoUrl = "",
                latitude = 30.3398,
                longitude = 76.3869,
                isSynced = false,
                isVerified = false
            ),
            WaterReading(
                id = "r6",
                siteId = siteId,
                siteName = "Sutlej River - Patiala Bridge",
                waterLevel = 11.2,
                userId = "user1",
                userName = "John Doe",
                timestamp = baseTime - 432000000,
                photoUrl = "",
                latitude = 30.3398,
                longitude = 76.3869,
                isSynced = true,
                isVerified = true
            ),
            WaterReading(
                id = "r7",
                siteId = siteId,
                siteName = "Sutlej River - Patiala Bridge",
                waterLevel = 10.8,
                userId = "user3",
                userName = "Rajesh Kumar",
                timestamp = baseTime - 518400000,
                photoUrl = "",
                latitude = 30.3398,
                longitude = 76.3869,
                isSynced = true,
                isVerified = true
            )
        )
    }
}