package com.example.weatherapplicationbuild.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.weatherapplicationbuild.data.WeatherData
import com.example.weatherapplicationbuild.data.WeatherRepository
import com.example.weatherapplicationbuild.data.WeatherResult
import com.example.weatherapplicationbuild.data.GeocodingResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface WeatherUiState {
    object Loading : WeatherUiState
    data class Success(val data: WeatherData) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

class WeatherViewModel(application: Application, private val repository: WeatherRepository) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    // Settings States
    private val _isOfflineMode = MutableStateFlow(false) 
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    private val _language = MutableStateFlow("English")
    val language: StateFlow<String> = _language.asStateFlow()

    private val _themeMode = MutableStateFlow("Auto")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _isCelsius = MutableStateFlow(true)
    val isCelsius: StateFlow<Boolean> = _isCelsius.asStateFlow()

    // UI Toggles
    private val _showTrends = MutableStateFlow(false)
    val showTrends: StateFlow<Boolean> = _showTrends.asStateFlow()

    // Offline Sandbox States
    private val _sandboxWeather = MutableStateFlow("Sunny")
    val sandboxWeather: StateFlow<String> = _sandboxWeather.asStateFlow()

    private val _sandboxIsDay = MutableStateFlow(true)
    val sandboxIsDay: StateFlow<Boolean> = _sandboxIsDay.asStateFlow()

    // Recent Searches (Last 3)
    private val _recentSearches = MutableStateFlow<List<WeatherData>>(emptyList())
    val recentSearches: StateFlow<List<WeatherData>> = _recentSearches.asStateFlow()

    private val _locationSuggestions = MutableStateFlow<List<GeocodingResponse>>(emptyList())
    val locationSuggestions: StateFlow<List<GeocodingResponse>> = _locationSuggestions.asStateFlow()

    private val apiKey = "0648ed9721a35904b1f01c2c96c9eea9"
    private var lastLocation = "Leipzig"

    init {
        fetchWeather(lastLocation)
    }

    fun fetchWeather(location: String) {
        lastLocation = location
        _locationSuggestions.value = emptyList() // Clear suggestions after selection
        if (_isOfflineMode.value) {
            updateOfflineState()
            return
        }

        viewModelScope.launch {
            _uiState.value = WeatherUiState.Loading
            when (val result = repository.getWeatherData(apiKey, location)) {
                is WeatherResult.Success -> {
                    val dataWithLabels = result.data.copy(
                        labels = repository.getLabelsForLanguage(_language.value)
                    )
                    _uiState.value = WeatherUiState.Success(dataWithLabels)
                    addToRecentSearches(dataWithLabels)
                    saveWeatherDataForWidget(dataWithLabels)
                }
                is WeatherResult.Error -> {
                    _uiState.value = WeatherUiState.Error(result.message)
                }
            }
        }
    }

    private fun addToRecentSearches(data: WeatherData) {
        val current = _recentSearches.value.toMutableList()
        current.removeAll { it.cityName.equals(data.cityName, ignoreCase = true) }
        current.add(0, data)
        _recentSearches.value = current.take(3)
    }

    private fun saveWeatherDataForWidget(data: WeatherData) {
        val prefs = getApplication<Application>().getSharedPreferences("weather_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("last_city", data.cityName)
            putInt("last_temp", data.currentTemp)
            putInt("last_high", data.highTemp)
            putInt("last_low", data.lowTemp)
            putString("last_condition", data.currentCondition)
            putString("last_pic", data.hourlyList.firstOrNull()?.picPath ?: "sunny")
            putBoolean("is_celsius", _isCelsius.value)
            apply()
        }
        // Force widget update
        val intent = android.content.Intent(getApplication(), com.example.weatherapplicationbuild.SkyCastWidgetReceiver::class.java).apply {
            action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
        }
        getApplication<Application>().sendBroadcast(intent)
    }

    fun toggleOfflineMode(enabled: Boolean) {
        _isOfflineMode.value = enabled
        if (enabled) {
            updateOfflineState()
        } else {
            fetchWeather(lastLocation)
        }
    }

    fun toggleTemperatureUnit() {
        _isCelsius.value = !_isCelsius.value
        // Update widget if we have data
        val current = _uiState.value
        if (current is WeatherUiState.Success) {
            saveWeatherDataForWidget(current.data)
        }
    }

    fun toggleTrends(show: Boolean) {
        _showTrends.value = show
    }

    fun updateSandboxWeather(weather: String) {
        _sandboxWeather.value = weather
        if (_isOfflineMode.value) updateOfflineState()
    }

    fun updateSandboxTime(isDay: Boolean) {
        _sandboxIsDay.value = isDay
        if (_isOfflineMode.value) updateOfflineState()
    }

    fun updateLanguage(lang: String) { 
        _language.value = lang 
        if (_isOfflineMode.value) {
            updateOfflineState()
        } else {
            fetchWeather(lastLocation)
        }
    }
    
    fun updateTheme(mode: String) { _themeMode.value = mode }

    fun updateLocationSearch(query: String) {
        if (query.length < 3) {
            _locationSuggestions.value = emptyList()
            return
        }
        viewModelScope.launch {
            _locationSuggestions.value = repository.searchLocations(apiKey, query)
        }
    }

    private fun updateOfflineState() {
        val code = when (_sandboxWeather.value) {
            "Sunny" -> 800
            "Cloudy" -> 801
            "Rainy" -> 500
            "Snowy" -> 600
            "Stormy" -> 200
            else -> 800
        }
        _uiState.value = WeatherUiState.Success(
            repository.getMockData(
                location = lastLocation,
                status = _sandboxWeather.value,
                isDay = _sandboxIsDay.value,
                conditionCode = code,
                language = _language.value
            )
        )
    }
}
