package com.novaera.focusia.ui.home

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.novaera.focusia.data.DeviceLocation
import com.novaera.focusia.data.WeatherApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where to get the forecast for. */
sealed interface WeatherQuery {
    data class City(val name: String) : WeatherQuery
    data class Coords(val lat: Double, val lon: Double) : WeatherQuery
}

/**
 * Loads the home screen weather. Survives configuration changes, so rotating the
 * screen keeps the current forecast instead of requesting it again.
 */
class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow<WeatherState>(WeatherState.Loading)
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    private var locationGranted: Boolean? = null
    private var job: Job? = null

    /** Call once the location permission is known. Later calls are ignored (e.g. after rotation). */
    fun start(locationGranted: Boolean) {
        if (this.locationGranted != null) return
        this.locationGranted = locationGranted
        load()
    }

    /** Tries again, including the device location, unless a request is already running. */
    fun retry() {
        if (locationGranted == null || job?.isActive == true) return
        load()
    }

    private fun load() {
        job = viewModelScope.launch {
            _state.value = WeatherState.Loading
            _state.value = try {
                WeatherState.Loaded(fetch(resolveQuery()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Weather request failed", e)
                WeatherState.Failed(e.message ?: "Erro desconhecido")
            }
        }
    }

    private suspend fun resolveQuery(): WeatherQuery {
        if (locationGranted != true) return WeatherQuery.City(FALLBACK_CITY)
        return DeviceLocation.current(getApplication())
            ?.let { WeatherQuery.Coords(it.latitude, it.longitude) }
            ?: WeatherQuery.City(FALLBACK_CITY)
    }

    private suspend fun fetch(query: WeatherQuery) = when (query) {
        is WeatherQuery.City -> WeatherApi.byCity(query.name)
        is WeatherQuery.Coords -> WeatherApi.byCoords(query.lat, query.lon)
    }

    private companion object {
        const val TAG = "WeatherViewModel"
        const val FALLBACK_CITY = "São Paulo"
    }
}
