package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.UserRole
import com.example.core.model.PaymentMethod
import com.example.data.repository.FareEngine
import com.example.data.repository.MtaaniRepository
import com.example.data.repository.NairobiGeospatialEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  private lateinit var context: Context
  private lateinit var repository: MtaaniRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    repository = MtaaniRepository(context)
  }

  @Test
  fun `read string from context`() {
    val appName = context.getString(R.string.app_name)
    assertEquals("MtaaniRide", appName)
  }

  @Test
  fun `test firebase auth demo login for rider and driver`() {
    // Rider login
    repository.signInDemo(UserRole.RIDER)
    assertEquals(UserRole.RIDER, repository.currentUser.value.role)
    assertEquals("Gabriel Kanjiri", repository.currentUser.value.name)

    // Driver login
    repository.signInDemo(UserRole.DRIVER)
    assertEquals(UserRole.DRIVER, repository.currentUser.value.role)
  }

  @Test
  fun `test global loading overlay state control`() = runBlocking {
    assertEquals(false, repository.loadingState.value.isVisible)

    repository.showLoading(title = "Fetching Fares", message = "Calculating rates...")
    assertEquals(true, repository.loadingState.value.isVisible)
    assertEquals("Fetching Fares", repository.loadingState.value.title)
    assertEquals("Calculating rates...", repository.loadingState.value.message)

    repository.hideLoading()
    assertEquals(false, repository.loadingState.value.isVisible)

    val result = repository.withLoading(title = "Loading Test", message = "Testing helper") {
      42
    }
    assertEquals(42, result)
    assertEquals(false, repository.loadingState.value.isVisible)
  }

  @Test
  fun `test ride request initiation and fare calculation`() {
    val pickup = NairobiGeospatialEngine.POPULAR_PLACES[0]
    val destination = NairobiGeospatialEngine.POPULAR_PLACES[1]
    val category = repository.vehicleCategories.value.first()

    val distance = NairobiGeospatialEngine.calculateRoadDistanceKm(pickup, destination)
    assertTrue(distance > 0.0)

    val fare = FareEngine.calculateFare(category, distance, 15)
    assertTrue(fare.totalFare >= category.minimumFare)

    val trip = repository.requestRide(
      pickup = pickup,
      destination = destination,
      category = category,
      paymentMethod = PaymentMethod.MPESA
    )

    assertNotNull(trip)
    assertNotNull(repository.activeTrip.value)
    assertEquals(pickup.name, repository.activeTrip.value?.pickup?.name)
    assertEquals(destination.name, repository.activeTrip.value?.destination?.name)
  }
}
