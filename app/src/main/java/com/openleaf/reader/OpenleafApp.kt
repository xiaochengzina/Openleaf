package com.openleaf.reader

import android.app.Application
import com.openleaf.reader.data.OpenleafDb

class OpenleafApp : Application() {

    val db: OpenleafDb by lazy { OpenleafDb.get(this) }

    companion object {
        private lateinit var inst: OpenleafApp
        fun of(): OpenleafApp = inst
    }

    override fun onCreate() {
        super.onCreate()
        inst = this
    }
}
