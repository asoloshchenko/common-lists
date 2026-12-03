package com.example.commonlistsclient

import android.app.Application

/**
 * Живёт столько же, сколько процесс приложения, и создаётся раньше любой Activity.
 *
 * Контейнер создаётся сразу в onCreate, а не лениво: база открывается один раз
 * при старте, а не в момент первого кадра экрана.
 */
class CommonListsApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
