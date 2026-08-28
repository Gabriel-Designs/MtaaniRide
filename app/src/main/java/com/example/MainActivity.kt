package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.model.UserRole
import com.example.data.repository.MtaaniRepository
import com.example.ui.components.GlobalLoadingOverlay
import com.example.ui.components.GlobalNetworkBanner
import com.example.ui.screens.admin.*
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.screens.common.*
import com.example.ui.screens.driver.*
import com.example.ui.screens.rider.*
import com.example.ui.theme.MtaaniRideTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val repository = MtaaniRepository(context = applicationContext)

    setContent {
      MtaaniRideTheme {
        val loadingState by repository.loadingState.collectAsState()

        Box(modifier = Modifier.fillMaxSize()) {
          androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxSize()) {
            // Global network state observer & offline notification banner
            GlobalNetworkBanner(repository = repository)

            Box(modifier = Modifier.weight(1f)) {
              MtaaniAppNavigation(repository = repository)
            }
          }

          // Global loading overlay component for asynchronous operations
          GlobalLoadingOverlay(
            loadingState = loadingState,
            onDismissRequest = { repository.hideLoading() }
          )
        }
      }
    }
  }
}

@Composable
fun MtaaniAppNavigation(
  repository: MtaaniRepository,
  modifier: Modifier = Modifier
) {
  val navController = rememberNavController()

  NavHost(
    navController = navController,
    startDestination = "rider_home",
    modifier = modifier.fillMaxSize()
  ) {
    // Firebase Authentication Screen
    composable("auth") {
      AuthScreen(
        repository = repository,
        onLoginSuccess = { role ->
          when (role) {
            UserRole.RIDER -> {
              navController.navigate("rider_home") {
                popUpTo("auth") { inclusive = true }
              }
            }
            UserRole.DRIVER -> {
              navController.navigate("driver_home") {
                popUpTo("auth") { inclusive = true }
              }
            }
            UserRole.ADMIN -> {
              navController.navigate("admin_dashboard") {
                popUpTo("auth") { inclusive = true }
              }
            }
          }
        }
      )
    }

    // Rider Flows
    composable("rider_home") {
      RiderHomeScreen(
        repository = repository,
        onNavigateToRideRequest = { navController.navigate("ride_request") },
        onNavigateToActiveRide = { navController.navigate("active_ride") },
        onNavigateToHistory = { navController.navigate("trip_history") },
        onNavigateToSavedPlaces = { navController.navigate("saved_places") },
        onNavigateToPromotions = { navController.navigate("promotions") },
        onNavigateToProfile = { navController.navigate("profile") },
        onNavigateToSos = { navController.navigate("sos_safety") },
        onNavigateToSupport = { navController.navigate("support") },
        onSwitchToDriverMode = { navController.navigate("driver_home") },
        onSwitchToAdminMode = { navController.navigate("admin_dashboard") },
        onNavigateToAuth = { navController.navigate("auth") }
      )
    }

    composable("ride_request") {
      RideRequestScreen(
        repository = repository,
        onNavigateToActiveRide = {
          navController.navigate("active_ride") {
            popUpTo("rider_home") { inclusive = false }
          }
        },
        onNavigateBack = { navController.popBackStack() }
      )
    }

    composable("active_ride") {
      ActiveRideScreen(
        repository = repository,
        onNavigateToPayment = { navController.navigate("payment") },
        onNavigateToRating = { navController.navigate("rating") },
        onNavigateBack = { navController.popBackStack() },
        onNavigateToSos = { navController.navigate("sos_safety") }
      )
    }

    composable("payment") {
      PaymentScreen(
        repository = repository,
        onPaymentSuccess = {
          navController.navigate("rating") {
            popUpTo("payment") { inclusive = true }
          }
        },
        onNavigateBack = { navController.popBackStack() }
      )
    }

    composable("rating") {
      RatingScreen(
        repository = repository,
        onFinish = {
          navController.navigate("rider_home") {
            popUpTo("rider_home") { inclusive = true }
          }
        }
      )
    }

    // Common & Rider Extras
    composable("trip_history") {
      TripHistoryScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }

    composable("saved_places") {
      SavedPlacesScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }

    composable("promotions") {
      PromotionsScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }

    composable("sos_safety") {
      SosSafetyScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }

    composable("profile") {
      ProfileScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() },
        onSignOut = {
          repository.signOut()
          navController.navigate("auth") {
            popUpTo(0) { inclusive = true }
          }
        }
      )
    }

    composable("support") {
      SupportScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }

    // Driver Flows
    composable("driver_home") {
      DriverHomeScreen(
        repository = repository,
        onNavigateToDocuments = { navController.navigate("driver_documents") },
        onNavigateToWallet = { navController.navigate("driver_wallet") },
        onNavigateToPerformance = { navController.navigate("driver_performance") },
        onNavigateToSupport = { navController.navigate("support") },
        onSwitchToRiderMode = { navController.navigate("rider_home") },
        onSwitchToAdminMode = { navController.navigate("admin_dashboard") },
        onNavigateToAuth = { navController.navigate("auth") }
      )
    }

    composable("driver_performance") {
      DriverEarningsPerformanceScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }

    composable("driver_documents") {
      DriverVerificationScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() },
        onNavigateToProfileSetup = { navController.navigate("driver_profile_setup") }
      )
    }

    composable("driver_profile_setup") {
      DriverProfileSetupScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }

    composable("driver_wallet") {
      DriverWalletScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }

    // Admin Flows
    composable("admin_dashboard") {
      AdminDashboardScreen(
        repository = repository,
        onNavigateToLiveMap = { navController.navigate("admin_live_map") },
        onNavigateToDrivers = { navController.navigate("admin_drivers") },
        onNavigateToPricing = { navController.navigate("admin_pricing") },
        onNavigateToAuditLogs = { navController.navigate("admin_audit_logs") },
        onNavigateToSupportQueue = { navController.navigate("support") },
        onSwitchToRiderMode = { navController.navigate("rider_home") },
        onSwitchToDriverMode = { navController.navigate("driver_home") }
      )
    }

    composable("admin_live_map") {
      AdminLiveMapScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }

    composable("admin_drivers") {
      AdminDriverMgmtScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }

    composable("admin_pricing") {
      AdminPricingScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }

    composable("admin_audit_logs") {
      AdminAuditLogsScreen(
        repository = repository,
        onNavigateBack = { navController.popBackStack() }
      )
    }
  }
}

