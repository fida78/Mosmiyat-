package com.example.data.repository

import com.example.data.api.GeminiApiClient
import com.example.data.api.HourlyValues
import com.example.data.api.OpenMeteoGeocodingService
import com.example.data.api.OpenMeteoWeatherService
import com.example.data.local.FavoriteLocation
import com.example.data.local.FavoriteLocationDao
import com.example.data.model.CurrentWeather
import com.example.data.model.DailyForecast
import com.example.data.model.DailyPrecipPoint
import com.example.data.model.HourlyForecast
import com.example.data.model.HourlyPrecipPoint
import com.example.data.model.LocationSearchResult
import com.example.data.model.PrecipitationAnalytics
import com.example.data.model.RainIntensity
import com.example.data.model.WeatherUtils
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class WeatherRepository(
    private val favoriteDao: FavoriteLocationDao
) {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val geocodingService: OpenMeteoGeocodingService by lazy {
        Retrofit.Builder()
            .baseUrl("https://geocoding-api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoGeocodingService::class.java)
    }

    private val weatherService: OpenMeteoWeatherService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoWeatherService::class.java)
    }

    val favorites: Flow<List<FavoriteLocation>> = favoriteDao.getAllFavorites()

    fun isFavorite(cityName: String, country: String): Flow<Boolean> {
        return favoriteDao.isFavorite(cityName, country)
    }

    suspend fun addFavorite(
        cityName: String,
        country: String,
        lat: Double,
        lng: Double,
        tempC: Int?,
        condition: String?,
        popChance: Int?
    ) {
        favoriteDao.insertFavorite(
            FavoriteLocation(
                cityName = cityName,
                country = country,
                latitude = lat,
                longitude = lng,
                lastTempC = tempC,
                lastCondition = condition,
                lastPrecipitationChance = popChance
            )
        )
    }

    suspend fun removeFavorite(cityName: String, country: String) {
        favoriteDao.deleteByCityAndCountry(cityName, country)
    }

    suspend fun searchLocations(query: String): List<LocationSearchResult> = withContext(Dispatchers.IO) {
        if (query.trim().length < 2) return@withContext emptyList()
        try {
            val response = geocodingService.searchLocation(query.trim())
            response.results?.map { item ->
                LocationSearchResult(
                    id = item.id,
                    name = item.name,
                    country = item.country ?: "",
                    state = item.admin1,
                    latitude = item.latitude,
                    longitude = item.longitude,
                    timezone = item.timezone
                )
            } ?: emptyList()
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun fetchWeather(
        cityName: String,
        country: String,
        latitude: Double,
        longitude: Double
    ): CurrentWeather = withContext(Dispatchers.IO) {
        val response = weatherService.getWeather(latitude, longitude)
        val current = response.current
        val hourly = response.hourly
        val daily = response.daily

        val tempC = (current?.temperature2m ?: 20.0).toInt()
        val feelsLikeC = (current?.apparentTemperature ?: current?.temperature2m ?: 20.0).toInt()
        val weatherCode = current?.weatherCode ?: 0
        val isDay = (current?.isDay ?: 1) == 1
        val conditionInfo = WeatherUtils.getWeatherInfo(weatherCode, isDay)
        val humidity = (current?.relativeHumidity2m ?: 50.0).toInt()
        val windKm = (current?.windSpeed10m ?: 10.0).toInt()
        val windDir = (current?.windDirection10m ?: 0.0).toInt()
        val pressure = (current?.surfacePressure ?: 1013.0).toInt()
        val precipMm = current?.precipitation ?: 0.0
        val rainMm = current?.rain ?: current?.showers ?: precipMm

        // Process Daily (5-Day Forecast)
        val dailyList = mutableListOf<DailyForecast>()
        val dailyTimes = daily?.time ?: emptyList()
        val dailyMaxTemps = daily?.temperature2mMax ?: emptyList()
        val dailyMinTemps = daily?.temperature2mMin ?: emptyList()
        val dailyCodes = daily?.weatherCode ?: emptyList()
        val dailyPops = daily?.precipitationProbabilityMax ?: emptyList()
        val dailyPrecipSums = daily?.precipitationSum ?: emptyList()
        val dailyPrecipHours = daily?.precipitationHours ?: emptyList()
        val dailyUvs = daily?.uvIndexMax ?: emptyList()
        val dailyWinds = daily?.windSpeed10mMax ?: emptyList()

        val inputDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val outputDayFormat = SimpleDateFormat("EEE", Locale.getDefault())
        val outputDateFormat = SimpleDateFormat("MMM d", Locale.getDefault())

        for (i in 0 until minOf(5, dailyTimes.size)) {
            val isoDate = dailyTimes[i]
            val dateObj = try { inputDateFormat.parse(isoDate) } catch (e: Exception) { Date() }
            val dayOfWeek = if (i == 0) "Today" else outputDayFormat.format(dateObj ?: Date())
            val formattedDate = outputDateFormat.format(dateObj ?: Date())

            val minT = dailyMinTemps.getOrNull(i)?.toInt() ?: (tempC - 4)
            val maxT = dailyMaxTemps.getOrNull(i)?.toInt() ?: (tempC + 4)
            val code = dailyCodes.getOrNull(i) ?: weatherCode
            val pop = dailyPops.getOrNull(i) ?: 0
            val pSum = dailyPrecipSums.getOrNull(i) ?: 0.0
            val pHours = dailyPrecipHours.getOrNull(i) ?: 0.0
            val uv = dailyUvs.getOrNull(i) ?: 3.0
            val windMax = dailyWinds.getOrNull(i)?.toInt() ?: windKm

            // Filter hourly forecast for this day
            val dayHourly = filterHourlyForDay(hourly, i)

            dailyList.add(
                DailyForecast(
                    dateIso = isoDate,
                    dayOfWeek = dayOfWeek,
                    formattedDate = formattedDate,
                    minTempC = minT,
                    maxTempC = maxT,
                    weatherCode = code,
                    condition = WeatherUtils.getWeatherInfo(code, true).description,
                    popMax = pop,
                    precipitationSumMm = pSum,
                    precipitationHours = pHours,
                    uvIndexMax = uv,
                    windSpeedMax = windMax,
                    hourlyDetails = dayHourly
                )
            )
        }

        // Current day 24h hourly forecast (Next 24 hours starting from current hour)
        val hourly24h = filterNext24Hours(hourly)

        // Calculate Precipitation Analytics for next 24 hours
        val precipAnalytics = calculatePrecipitationAnalytics(hourly24h, dailyList, precipMm)

        val maxTempToday = dailyList.firstOrNull()?.maxTempC ?: (tempC + 3)
        val minTempToday = dailyList.firstOrNull()?.minTempC ?: (tempC - 3)
        val popToday = dailyList.firstOrNull()?.popMax ?: hourly24h.firstOrNull()?.pop ?: 0
        val uvToday = dailyList.firstOrNull()?.uvIndexMax ?: 4.0

        val forecastSummaryText = dailyList.joinToString(", ") {
            "${it.dayOfWeek}: ${it.maxTempC}°C (${it.popMax}% rain, ${"%.1f".format(it.precipitationSumMm)}mm)"
        }

        val aiInsight = GeminiApiClient.fetchWeatherInsight(
            city = cityName,
            condition = conditionInfo.description,
            tempC = tempC,
            humidity = humidity,
            windKm = windKm,
            uvIndex = uvToday.toInt(),
            precipChance = popToday,
            precipAmountMm = precipAnalytics.totalExpected24hMm,
            forecastSummary = forecastSummaryText
        )

        CurrentWeather(
            cityName = cityName,
            country = country,
            latitude = latitude,
            longitude = longitude,
            tempC = tempC,
            feelsLikeC = feelsLikeC,
            condition = conditionInfo.description,
            weatherCode = weatherCode,
            isDay = isDay,
            humidity = humidity,
            windSpeedKm = windKm,
            windDirectionDeg = windDir,
            uvIndex = uvToday,
            pressureHpa = pressure,
            precipitationMm = precipMm,
            rainMm = rainMm,
            popChanceToday = popToday,
            maxTempTodayC = maxTempToday,
            minTempTodayC = minTempToday,
            hourlyForecasts = hourly24h,
            dailyForecasts = dailyList,
            precipitationAnalytics = precipAnalytics,
            aiInsight = aiInsight
        )
    }

    private fun calculatePrecipitationAnalytics(
        hourly24h: List<HourlyForecast>,
        dailyList: List<DailyForecast>,
        currentPrecipMm: Double
    ): PrecipitationAnalytics {
        val total24hMm = hourly24h.sumOf { it.precipitationMm }
        val maxProb = hourly24h.maxOfOrNull { it.pop } ?: 0

        // Find peak rain hour
        val peakHour = hourly24h.maxByOrNull { it.precipitationMm }
        val peakTime = if (peakHour != null && peakHour.precipitationMm > 0.05) {
            "${peakHour.timeFormatted} (${peakHour.pop}% chance, ${"%.1f".format(peakHour.precipitationMm)} mm)"
        } else null
        val peakMm = peakHour?.precipitationMm ?: 0.0

        // Determine rain window summary
        val rainyHours = hourly24h.filter { it.pop >= 40 || it.precipitationMm >= 0.2 }
        val rainWindowSummary = when {
            rainyHours.isEmpty() -> "No significant precipitation expected in the next 24 hours. Enjoy clear skies!"
            rainyHours.first().timeFormatted.equals("Now", ignoreCase = true) -> {
                val endHour = rainyHours.lastOrNull()?.timeFormatted ?: "later today"
                "Rain currently falling. Showers continuing until around $endHour."
            }
            else -> {
                val startHour = rainyHours.first().timeFormatted
                val maxChance = rainyHours.maxOf { it.pop }
                "Rain expected starting around $startHour (up to $maxChance% chance). Total accumulation ~${"%.1f".format(total24hMm)} mm."
            }
        }

        val currentIntensity = WeatherUtils.getRainIntensity(currentPrecipMm)

        val hourlyPoints = hourly24h.map { h ->
            HourlyPrecipPoint(
                hourLabel = h.timeFormatted,
                probabilityPercent = h.pop,
                amountMm = h.precipitationMm,
                intensity = WeatherUtils.getRainIntensity(h.precipitationMm)
            )
        }

        val dailyPoints = dailyList.map { d ->
            DailyPrecipPoint(
                dayLabel = d.dayOfWeek,
                probabilityPercent = d.popMax,
                amountMm = d.precipitationSumMm
            )
        }

        return PrecipitationAnalytics(
            totalExpected24hMm = total24hMm,
            maxHourlyProbability = maxProb,
            peakPrecipitationTime = peakTime,
            peakPrecipitationMm = peakMm,
            rainWindowSummary = rainWindowSummary,
            currentIntensity = currentIntensity,
            hourlyPoints = hourlyPoints,
            dailyPoints = dailyPoints
        )
    }

    private fun filterHourlyForDay(hourly: HourlyValues?, dayIndex: Int): List<HourlyForecast> {
        if (hourly?.time == null) return emptyList()
        val result = mutableListOf<HourlyForecast>()
        val startIndex = dayIndex * 24
        val endIndex = minOf(startIndex + 24, hourly.time.size)

        val isoTimeFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.getDefault())
        val outputHourFormat = SimpleDateFormat("ha", Locale.getDefault())

        for (i in startIndex until endIndex) {
            val rawTime = hourly.time[i]
            val tC = (hourly.temperature2m?.getOrNull(i) ?: 20.0).toInt()
            val tF = (tC * 9 / 5 + 32)
            val code = hourly.weatherCode?.getOrNull(i) ?: 0
            val pop = hourly.precipitationProbability?.getOrNull(i) ?: 0
            val precipMm = hourly.precipitation?.getOrNull(i) ?: (hourly.rain?.getOrNull(i) ?: 0.0)
            val hum = (hourly.relativeHumidity2m?.getOrNull(i) ?: 50.0).toInt()
            val wind = (hourly.windSpeed10m?.getOrNull(i) ?: 10.0).toInt()

            val dateObj = try { isoTimeFormat.parse(rawTime) } catch (e: Exception) { null }
            val hourFormatted = dateObj?.let { outputHourFormat.format(it).lowercase() } ?: "$i:00"

            val hourOfDay = dateObj?.let { Calendar.getInstance().apply { time = it }.get(Calendar.HOUR_OF_DAY) } ?: 12
            val isDaytime = hourOfDay in 6..19

            result.add(
                HourlyForecast(
                    timeFormatted = hourFormatted,
                    tempC = tC,
                    tempF = tF,
                    weatherCode = code,
                    condition = WeatherUtils.getWeatherInfo(code, isDaytime).description,
                    pop = pop,
                    precipitationMm = precipMm,
                    humidity = hum,
                    windSpeedKm = wind,
                    isDay = isDaytime
                )
            )
        }
        return result
    }

    private fun filterNext24Hours(hourly: HourlyValues?): List<HourlyForecast> {
        if (hourly?.time == null) return emptyList()
        val allHourlyForToday = filterHourlyForDay(hourly, 0) + filterHourlyForDay(hourly, 1)
        val calendar = Calendar.getInstance()
        val currentHour = calendar.get(Calendar.HOUR_OF_DAY)

        val next24 = allHourlyForToday.drop(currentHour).take(24)
        if (next24.isNotEmpty()) {
            return next24.mapIndexed { idx, item ->
                if (idx == 0) item.copy(timeFormatted = "Now") else item
            }
        }
        return allHourlyForToday.take(24)
    }
}
