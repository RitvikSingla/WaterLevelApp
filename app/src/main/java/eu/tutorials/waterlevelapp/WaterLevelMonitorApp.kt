package eu.tutorials.waterlevelapp

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class WaterLevelMonitorApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override fun onCreate() {
        super.onCreate()

        // Set up uncaught exception handler for debugging
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            android.util.Log.e("AppCrash", "Uncaught exception in thread ${thread.name}", throwable)

            // Print full stack trace
            throwable.printStackTrace()

            // Kill the app
            android.os.Process.killProcess(android.os.Process.myPid())
            System.exit(10)
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}