package com.koni.app

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import com.koni.app.di.AppContainer

class KoniApplication : Application() {
    internal val shellFactory: ViewModelProvider.Factory by lazy {
        AppContainer(this, BuildConfig.VERSION_NAME, if (BuildConfig.DEBUG) "debug" else "release").shellFactory
    }
}
