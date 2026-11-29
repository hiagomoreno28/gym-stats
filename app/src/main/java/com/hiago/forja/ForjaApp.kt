package com.hiago.forja

import android.app.Application
import com.hiago.forja.data.ForjaDatabase
import com.hiago.forja.data.Seed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ForjaApp : Application() {
    val db: ForjaDatabase by lazy { ForjaDatabase.create(this) }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            val dao = db.dao()
            if (dao.exerciseCount() == 0) dao.insertExercises(Seed.exercises)
        }
    }
}
