package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.FavoriteLocationsRow
import com.example.ui.components.FavoritesManagerDialog
import com.example.ui.components.FiveDayForecastSection
import com.example.ui.components.GoogleAiInsightCard
import com.example.ui.components.HeroWeatherCard
import com.example.ui.components.HourlyForecastSection
import com.example.ui.components.PrecipitationAnalyticsCard
import com.example.ui.components.SearchResultsOverlay
import com.example.ui.components.WeatherAppTabBar
import com.example.ui.components.WeatherDetailsGrid
import com.example.ui.components.WeatherHeaderBar

@Composable
fun WeatherScreen(
    viewModel: WeatherViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteLocations.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Column {
                WeatherHeaderBar(
                    searchQuery = uiState.searchQuery,
                    onQueryChange = viewModel::onSearchQueryChanged,
                    onClearSearch = viewModel::clearSearch,
                    unit = uiState.unit,
                    onToggleUnit = viewModel::toggleTemperatureUnit,
                    onRefresh = viewModel::refreshWeather,
                    isRefreshing = uiState.isRefreshing,
                    onOpenFavorites = { viewModel.toggleFavoritesDialog(true) }
                )

                if (uiState.currentWeather != null && !uiState.isLoading && uiState.errorMessage == null) {
                    WeatherAppTabBar(
                        selectedTab = uiState.selectedTab,
                        onTabSelected = viewModel::selectTab
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("loading_indicator"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(48.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 4.dp
                            )
                            Text(
                                text = "Fetching Mosmiyat weather data...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                uiState.errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                            .testTag("error_state"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(
                                text = uiState.errorMessage ?: "An error occurred",
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                onClick = {
                                    viewModel.loadWeather("London", "United Kingdom", 51.5074, -0.1278)
                                },
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Try Again")
                            }
                        }
                    }
                }

                uiState.currentWeather != null -> {
                    val weather = uiState.currentWeather!!

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("weather_scroll_list"),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Quick Saved Location Chips
                        item {
                            FavoriteLocationsRow(
                                favorites = favorites,
                                currentCityName = weather.cityName,
                                unit = uiState.unit,
                                onSelectFavorite = { fav ->
                                    viewModel.loadWeather(fav.cityName, fav.country, fav.latitude, fav.longitude)
                                },
                                onOpenFavoritesManager = { viewModel.toggleFavoritesDialog(true) }
                            )
                        }

                        if (uiState.selectedTab == WeatherAppTab.PRECIPITATION) {
                            // Dedicated Rain & Precipitation Analytics Focus
                            item {
                                PrecipitationAnalyticsCard(
                                    analytics = weather.precipitationAnalytics,
                                    cityName = weather.cityName,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }

                            // 5-Day Forecast with focus on rain
                            item {
                                FiveDayForecastSection(
                                    dailyForecasts = weather.dailyForecasts,
                                    selectedDayIndex = uiState.selectedDayIndex,
                                    onSelectDay = viewModel::selectForecastDay,
                                    unit = uiState.unit,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            // Main Weather Overview Focus

                            // Hero Main Weather Card
                            item {
                                HeroWeatherCard(
                                    weather = weather,
                                    unit = uiState.unit,
                                    isFavorite = uiState.isFavorite,
                                    onToggleFavorite = viewModel::toggleFavoriteCurrentLocation,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }

                            // Rain & Precipitation Analytics Card inline
                            item {
                                PrecipitationAnalyticsCard(
                                    analytics = weather.precipitationAnalytics,
                                    cityName = weather.cityName,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }

                            // Google AI Weather Brief
                            item {
                                GoogleAiInsightCard(
                                    aiInsight = weather.aiInsight,
                                    cityName = weather.cityName,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }

                            // Hourly 24h Forecast
                            item {
                                val activeDay = weather.dailyForecasts.getOrNull(uiState.selectedDayIndex)
                                val hourlyData = if (uiState.selectedDayIndex == 0) {
                                    weather.hourlyForecasts
                                } else {
                                    activeDay?.hourlyDetails ?: weather.hourlyForecasts
                                }

                                HourlyForecastSection(
                                    hourlyForecasts = hourlyData,
                                    unit = uiState.unit,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }

                            // 5-Day Forecast
                            item {
                                FiveDayForecastSection(
                                    dailyForecasts = weather.dailyForecasts,
                                    selectedDayIndex = uiState.selectedDayIndex,
                                    onSelectDay = viewModel::selectForecastDay,
                                    unit = uiState.unit,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }

                            // Weather Metric Cards
                            item {
                                WeatherDetailsGrid(
                                    weather = weather,
                                    unit = uiState.unit,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Live Search Autocomplete Dropdown Overlay
            AnimatedVisibility(
                visible = uiState.isSearching && uiState.searchResults.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SearchResultsOverlay(
                    results = uiState.searchResults,
                    onSelect = viewModel::selectSearchResult
                )
            }

            // Favorites Manager Dialog
            if (uiState.showFavoritesDialog) {
                FavoritesManagerDialog(
                    favorites = favorites,
                    unit = uiState.unit,
                    onSelectLocation = { fav ->
                        viewModel.loadWeather(fav.cityName, fav.country, fav.latitude, fav.longitude)
                    },
                    onRemoveFavorite = viewModel::removeFavorite,
                    onDismiss = { viewModel.toggleFavoritesDialog(false) }
                )
            }
        }
    }
}
