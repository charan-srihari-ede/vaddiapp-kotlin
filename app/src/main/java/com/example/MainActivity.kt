package com.example

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.room.Room
import com.example.data.AppDatabase
import com.example.data.VaddiRepository
import com.example.ui.NavigationWrapper
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.MainViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class MainActivity : ComponentActivity() {

    private lateinit var database: AppDatabase
    private lateinit var repository: VaddiRepository
    private lateinit var authViewModel: AuthViewModel
    private lateinit var mainViewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
            androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
        )
        enableEdgeToEdge()

        // Safely initialize Firebase with programmatic fallback if default init fails
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                try {
                    FirebaseApp.initializeApp(this)
                } catch (e: Exception) {
                    Log.w("MainActivity", "Default Firebase initialization failed, applying programmatic fallback: ${e.message}")
                    val options = FirebaseOptions.Builder()
                        .setApiKey("AIzaSyDummyKeyForInitializationOnly")
                        .setApplicationId("1:1234567890:android:abcdef1234567890")
                        .setProjectId("vaddi-app-dummy")
                        .build()
                    FirebaseApp.initializeApp(this, options)
                }
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Critical error initializing Firebase: ${e.message}", e)
        }

        // Initialize Room Local SQLite Database
        database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java, "vaddi-app-sqlite-db"
        )
            .fallbackToDestructiveMigration()
            .build()

        // Initialize Repository (Handles Dual-Mode Local SQLite Room + Google Firebase)
        repository = VaddiRepository(applicationContext, database)

        // Initialize ViewModels using manual Constructor Injection (Fast, Clean, Robust)
        authViewModel = AuthViewModel(application, repository)
        mainViewModel = MainViewModel(application, repository)

        setContent {
            val context = LocalContext.current
            LaunchedEffect(mainViewModel.toastEvent) {
                mainViewModel.toastEvent.collect { message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
            NavigationWrapper(
                authViewModel = authViewModel,
                mainViewModel = mainViewModel
            )
        }
    }
}
