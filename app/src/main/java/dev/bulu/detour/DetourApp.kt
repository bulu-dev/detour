package dev.bulu.detour

import android.app.Application
import dev.bulu.detour.data.Diag
import dev.bulu.detour.data.Store

class DetourApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Diag.init(this)
        Store.init(this)
    }
}
