package com.novita.android

import android.app.Application
import com.novita.android.core.NovitaAppContainer

class NovitaAndroidApplication : Application() {
    val container: NovitaAppContainer by lazy { NovitaAppContainer(this) }
}
