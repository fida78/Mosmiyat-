package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.FavoriteLocation
import com.example.data.model.CurrentWeather
import com.example.data.model.LocationSearchResult
import com.example.data.model.TemperatureUnit
import com.example.data.repository.WeatherRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WeatherAppTab {
    OVERVIEW, PRECIPITATION
}

data class WeatherUiState(
    val isLoading: Boolean = true,
    val currentWeather: CurrentWeather? = null,
    val searchQuery: String = "",
    val searchResults: List<LocationSearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val unit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val selectedDayIndex: Int = 0,
    val isFavorite: Boolean = false,
    val errorMessage: String? = null,
    val isRefreshing: Boolean = false,
    val showFavoritesDialog: Boolean = false,
    val selectedTab: WeatherAppTab = WeatherAppTab.OVERVIEW
)

class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = WeatherRepository(db.favoriteLocationDao())

    private val _uiState = MutableStateFlow(WeatherUiState())
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    val favoriteLocations: StateFlow<List<FavoriteLocation>> = repository.favorites
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private var searchJob: Job? = null

    init {
        // Pre-seed default favorites if empty
        viewModelScope.launch {
            favoriteLocations.collectLatest { list ->
                if (list.isEmpty()) {
                    seedDefaultFavorites()
                }
            }
        }
        // Load initial weather (London by default)
        loadWeather(
            cityName = "London",
            country = "United Kingdom",
            lat = 51.5074,
            lng = -0.1278
        )
    }

    private suspend fun seedDefaultFavorites() {
        repository.addFavorite("London", "United Kingdom", 51.5074, -0.1278, 19, "Partly Cloudy", 35)
        repository.addFavorite("New York", "United States", 40.7128, -74.0060, 24, "Sunny", 10)
        repository.addFavorite("Tokyo", "Japan", 35.6762, 139.6503, 28, "Clear", 5)
        repository.addFavorite("Seattle", "United States", 47.6062, -122.3321, 16, "Rain Showers", 75)
    }

    fun loadWeather(cityName: String, country: String, lat: Double, lng: Double) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, isSearching = false, searchQuery = "") }
            try {
                val weather = repository.fetchWeather(cityName, country, lat, lng)
                checkIsFavorite(cityName, country)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentWeather = weather,
                        selectedDayIndex = 0
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Unable to fetch weather data for $cityName. Please check your network connection."
                    )
                }
            }
        }
    }

    fun refreshWeather() {
        val current = _uiState.value.currentWeather ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                val updated = repository.fetchWeather(
                    current.cityName,
                    current.country,
                    current.latitude,
                    current.longitude
                )
                _uiState.update { it.copy(isRefreshing = false, currentWeather = updated) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query, isSearching = query.isNotBlank()) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(searchResults = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350) // Debounce search
            val results = repository.searchLocations(query)
            _uiState.update { it.copy(searchResults = results) }
        }
    }

    fun selectSearchResult(result: LocationSearchResult) {
        _uiState.update {
            it.copy(
                searchQuery = "",
                searchResults = emptyList(),
                isSearching = false
            )
        }
        loadWeather(result.name, result.country, result.latitude, result.longitude)
    }

    fun toggleFavoriteCurrentLocation() {
        val weather = _uiState.value.currentWeather ?: return
        viewModelScope.launch {
            if (_uiState.value.isFavorite) {
                repository.removeFavorite(weather.cityName, weather.country)
                _uiState.update { it.copy(isFavorite = false) }
            } else {
                repository.addFavorite(
                    cityName = weather.cityName,
                    country = weather.country,
                    lat = weather.latitude,
                    lng = weather.longitude,
                    tempC = weather.tempC,
                    condition = weather.condition,
                    popChance = weather.popChanceToday
                )
                _uiState.update { it.copy(isFavorite = true) }
            }
        }
    }

    private fun checkIsFavorite(cityName: String, country: String) {
        viewModelScope.launch {
            repository.isFavorite(cityName, country).collect { fav ->
                _uiState.update { it.copy(isFavorite = fav) }
            }
        }
    }

    fun removeFavorite(fav: FavoriteLocation) {
        viewModelScope.launch {
            repository.removeFavorite(fav.cityName, fav.country)
            val current = _uiState.value.currentWeather
            if (current != null && current.cityName == fav.cityName && current.country == fav.country) {
                _uiState.update { it.copy(isFavorite = false) }
            }
        }
    }

    fun toggleTemperatureUnit() {
        val nextUnit = if (_uiState.value.unit == TemperatureUnit.CELSIUS) TemperatureUnit.FAHRENHEIT else TemperatureUnit.CELSIUS
        _uiState.update { it.copy(unit = nextUnit) }
    }

    fun selectForecastDay(dayIndex: Int) {
        _uiState.update { it.copy(selectedDayIndex = dayIndex) }
    }

    fun selectTab(tab: WeatherAppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun toggleFavoritesDialog(show: Boolean) {
        _uiState.update { it.copy(showFavoritesDialog = show) }
    }

    fun clearSearch() {
        _uiState.update { it.copy(searchQuery = "", searchResults = emptyList(), isSearching = false) }
    }
}
