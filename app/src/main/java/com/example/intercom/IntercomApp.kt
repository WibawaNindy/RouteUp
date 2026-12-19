package com.example.intercom

import android.app.Application
import com.example.intercom.call.CallController

class IntercomApp : Application() {
    val controller: CallController by lazy { CallController(this) }
}
