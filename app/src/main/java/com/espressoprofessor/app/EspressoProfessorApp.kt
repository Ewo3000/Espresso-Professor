package com.espressoprofessor.app

import android.app.Application
import com.espressoprofessor.app.di.AppContainer

class EspressoProfessorApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
