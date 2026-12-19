package com.phoneconnect.batterymonitor.ui.main

import com.phoneconnect.batterymonitor.data.AppSettings
import com.phoneconnect.batterymonitor.data.NothingColorProfile
import com.phoneconnect.batterymonitor.data.TemperatureUnit
import com.phoneconnect.batterymonitor.data.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainScreenViewModelTest {
  @Test
  fun batteryUiState_defaultsAreConsistent() {
    val state = BatteryUiState()
    assertEquals(AppSettings(), state.settings)
    assertTrue(state.samples.isEmpty())
    assertFalse(state.hasUsageAccess)
    assertFalse(state.isLoadingUsage)
  }

  @Test
  fun appSettings_defaultsMatchExpectedConfiguration() {
    val settings = AppSettings()
    assertEquals(ThemeMode.DARK, settings.themeMode)
    assertEquals(NothingColorProfile.NOTHING_RED, settings.colorProfile)
    assertEquals(TemperatureUnit.CELSIUS, settings.temperatureUnit)
    assertEquals(60, settings.samplingIntervalSec)
    assertTrue(settings.startOnBoot)
  }

  @Test
  fun colorProfiles_haveTwelveUniqueAliases() {
    val profiles = NothingColorProfile.entries
    assertEquals(12, profiles.size)
    assertEquals(12, profiles.map { it.aliasName }.distinct().size)
  }
}
