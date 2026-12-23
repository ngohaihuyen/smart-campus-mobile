package com.example.smart_campus

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.notifications.BookingLink
import com.example.smart_campus.notifications.bookingLink
import com.example.smart_campus.ui.theme.SmartCampusTheme
import com.example.smart_campus.ui.theme.screen_user.AppNavGraph

class MainActivity : ComponentActivity() {

    // Android 17+: thiếu quyền này thì mọi request tới backend local bị chặn (treo tới khi timeout)
    private val requestLocalNetwork = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val pendingBooking = mutableStateOf<BookingLink?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingBooking.value = intent.bookingLink()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Khởi tạo Retrofit (Base URL mặc định http://10.0.2.2:3000/api/ cho Android Emulator)
        RetrofitClient.init(applicationContext)
        if (savedInstanceState == null) pendingBooking.value = intent.bookingLink()
        askLocalNetworkPermissionIfNeeded()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            SmartCampusTheme {
                AppNavGraph(pendingBooking.value) { pendingBooking.value = null }
            }
        }
    }

    private fun askLocalNetworkPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < ANDROID_17) return
        if (ContextCompat.checkSelfPermission(this, ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            requestLocalNetwork.launch(ACCESS_LOCAL_NETWORK)
        }
    }

    private companion object {
        const val ANDROID_17 = 37
        const val ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
    }
}
