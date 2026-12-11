package com.lettertown.pico.platform

import android.app.Application
import com.lettertown.pico.GameStore
import com.lettertown.pico.mainApp
import com.pico.spatial.ui.foundation.dsl.launch

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        GameStore.init(this)
        launch(::mainApp)
    }
}
