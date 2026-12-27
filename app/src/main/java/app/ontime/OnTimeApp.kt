package app.ontime

import android.app.Application
import app.ontime.data.LineFile

// Android refers to the classes in this package by name (placed widgets, alarms, scheduled work, shortcuts), so
// they must not be moved or renamed

class OnTimeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        LineFile.init(this) // Loaded on first use
    }
}
