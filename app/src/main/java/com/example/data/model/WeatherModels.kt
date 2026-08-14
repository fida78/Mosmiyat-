package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector

enum class TemperatureUnit {
    CELSIUS, FAHRENHEIT
}

fun Double.toFahrenheit(): Int = (this * 9 / 5 + 32).toInt()
fun Double.toCelsius(): Int = this.toInt()

fun Int.formatTemp(unit: TemperatureUnit): String {
    return if (unit == TemperatureUnit.CELSIUS) {
        "$this°"
    } else {
        "${(this * 9 / 5 + 32)}°"
    }
}

data class LocationSearchResult(
    val id: Long,
    val name: String,
    val country: String,
    val state: String?,
    val latitude: Double,
    val longitude: Double,
    val timezone: String?
)

data class HourlyForecast(
    val timeFormatted: String, // e.g. "2 PM" or "Now"
    val tempC: Int,
    val tempF: Int,
    val weatherCode: Int,
    val condition: String,
    val pop: Int, // Precipitation probability %
    val precipitationMm: Double,
    val humidity: Int,
    val windSpeedKm: Int,
    val isDay: Boolean
)

data class DailyForecast(
    val dateIso: String,
    val dayOfWeek: String, // e.g. "Today", "Fri", "Sat"
    val formattedDate: String, // e.g. "Aug 13"
    val minTempC: Int,
    val maxTempC: Int,
    val weatherCode: Int,
    val condition: String,
    val popMax: Int,
    val precipitationSumMm: Double,
    val precipitationHours: Double,
    val uvIndexMax: Double,
    val windSpeedMax: Int,
    val hourlyDetails: List<HourlyForecast> = emptyList()
)

enum class RainIntensity(val label: String, val description: String) {
    NONE("Dry", "No significant rain expected"),
    LIGHT("Light Rain", "< 2.5 mm/h • Light drizzle or scattered drops"),
    MODERATE("Moderate Rain", "2.5 - 7.5 mm/h • Steady rainfall, umbrella required"),
    HEAVY("Heavy Rain", "> 7.5 mm/h • Intense downpour, caution advised")
}

data class HourlyPrecipPoint(
    val hourLabel: String,
    val probabilityPercent: Int,
    val amountMm: Double,
    val intensity: RainIntensity
)

data class DailyPrecipPoint(
    val dayLabel: String,
    val probabilityPercent: Int,
    val amountMm: Double
)

data class PrecipitationAnalytics(
    val totalExpected24hMm: Double,
    val maxHourlyProbability: Int,
    val peakPrecipitationTime: String?,
    val peakPrecipitationMm: Double,
    val rainWindowSummary: String,
    val currentIntensity: RainIntensity,
    val hourlyPoints: List<HourlyPrecipPoint>,
    val dailyPoints: List<DailyPrecipPoint>
)

data class CurrentWeather(
    val cityName: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val tempC: Int,
    val feelsLikeC: Int,
    val condition: String,
    val weatherCode: Int,
    val isDay: Boolean,
    val humidity: Int,
    val windSpeedKm: Int,
    val windDirectionDeg: Int,
    val uvIndex: Double,
    val pressureHpa: Int,
    val precipitationMm: Double,
    val rainMm: Double,
    val popChanceToday: Int,
    val maxTempTodayC: Int,
    val minTempTodayC: Int,
    val hourlyForecasts: List<HourlyForecast>,
    val dailyForecasts: List<DailyForecast>,
    val precipitationAnalytics: PrecipitationAnalytics,
    val aiInsight: String? = null
)

object WeatherUtils {
    fun getWeatherInfo(code: Int, isDay: Boolean = true): WeatherConditionInfo {
        return when (code) {
            0 -> if (isDay) WeatherConditionInfo("Sunny", Icons.Filled.WbSunny, WeatherThemeType.SUNNY)
                 else WeatherConditionInfo("Clear Night", Icons.Filled.NightlightRound, WeatherThemeType.NIGHT)
            1 -> if (isDay) WeatherConditionInfo("Mostly Clear", Icons.Filled.LightMode, WeatherThemeType.SUNNY)
                 else WeatherConditionInfo("Clear Night", Icons.Filled.NightlightRound, WeatherThemeType.NIGHT)
            2 -> WeatherConditionInfo("Partly Cloudy", Icons.Filled.WbCloudy, WeatherThemeType.CLOUDY)
            3 -> WeatherConditionInfo("Overcast", Icons.Filled.Cloud, WeatherThemeType.CLOUDY)
            45, 48 -> WeatherConditionInfo("Foggy", Icons.Filled.Air, WeatherThemeType.FOGGY)
            51, 53, 55 -> WeatherConditionInfo("Drizzle", Icons.Filled.Grain, WeatherThemeType.RAINY)
            61, 63 -> WeatherConditionInfo("Rain", Icons.Filled.WaterDrop, WeatherThemeType.RAINY)
            65 -> WeatherConditionInfo("Heavy Rain", Icons.Filled.WaterDrop, WeatherThemeType.RAINY)
            66, 67 -> WeatherConditionInfo("Freezing Rain", Icons.Filled.AcUnit, WeatherThemeType.RAINY)
            71, 73, 75, 77 -> WeatherConditionInfo("Snow", Icons.Filled.AcUnit, WeatherThemeType.SNOWY)
            80, 81, 82 -> WeatherConditionInfo("Rain Showers", Icons.Filled.WaterDrop, WeatherThemeType.RAINY)
            85, 86 -> WeatherConditionInfo("Snow Showers", Icons.Filled.AcUnit, WeatherThemeType.SNOWY)
            95, 96, 99 -> WeatherConditionInfo("Thunderstorm", Icons.Filled.Thunderstorm, WeatherThemeType.STORMY)
            else -> WeatherConditionInfo("Partly Cloudy", Icons.Filled.WbCloudy, WeatherThemeType.CLOUDY)
        }
    }

    fun getRainIntensity(mmPerHour: Double): RainIntensity {
        return when {
            mmPerHour <= 0.1 -> RainIntensity.NONE
            mmPerHour < 2.5 -> RainIntensity.LIGHT
            mmPerHour < 7.5 -> RainIntensity.MODERATE
            else -> RainIntensity.HEAVY
        }
    }
}

data class WeatherConditionInfo(
    val description: String,
    val icon: ImageVector,
    val themeType: WeatherThemeType
)

enum class WeatherThemeType {
    SUNNY, NIGHT, CLOUDY, RAINY, STORMY, SNOWY, FOGGY
}
