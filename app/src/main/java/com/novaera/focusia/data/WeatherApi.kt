package com.novaera.focusia.data

import com.novaera.focusia.BuildConfig
import com.novaera.focusia.ui.home.Weather
import com.novaera.focusia.ui.home.WeatherCondition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** Client for the Focus AI API weather endpoints (`GET /weather?city=` and `GET /weather/coords`). */
object WeatherApi {

    suspend fun byCity(city: String): Weather =
        get("/weather?city=" + URLEncoder.encode(city, "UTF-8"))

    suspend fun byCoords(lat: Double, lon: Double): Weather =
        get("/weather/coords?lat=$lat&lon=$lon")

    private suspend fun get(path: String): Weather = withContext(Dispatchers.IO) {
        val connection = URL(BuildConfig.API_BASE_URL + path).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Accept", "application/json")

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                val detail = runCatching { JSONObject(body).getString("detail") }.getOrNull()
                throw IOException(detail ?: "HTTP $code")
            }
            parse(JSONObject(body))
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(json: JSONObject): Weather {
        val icon = json.getString("icon")                 // OpenWeather icon code, e.g. "02d", "10n"
        val windSpeed = json.getDouble("wind_speed")       // m/s (API uses units=metric)
        val description = json.getString("description")    // pt_br, lowercase, e.g. "nuvens dispersas"

        return Weather(
            city = json.getString("city"),
            temperatureC = Math.round(json.getDouble("temperature")).toInt(),
            condition = conditionFor(icon, windSpeed),
            isNight = icon.endsWith("n"),
            description = description.replaceFirstChar { it.titlecase(Locale.forLanguageTag("pt-BR")) },
        )
    }

    /** Maps an OpenWeather icon code (https://openweathermap.org/weather-conditions) to our icons. */
    internal fun conditionFor(icon: String, windSpeed: Double): WeatherCondition {
        val condition = when (icon.take(2)) {
            "01" -> WeatherCondition.Clear
            "02" -> WeatherCondition.PartlyCloudy
            "03", "04" -> WeatherCondition.Cloudy
            "09" -> WeatherCondition.Drizzle
            "10" -> WeatherCondition.Rain
            "11" -> WeatherCondition.Thunderstorm
            "13" -> WeatherCondition.Snow
            "50" -> WeatherCondition.Fog
            else -> WeatherCondition.Cloudy
        }
        // OpenWeather has no "windy" icon: show it on dry days from Beaufort 7 (near gale) upwards.
        val dry = condition in setOf(WeatherCondition.Clear, WeatherCondition.PartlyCloudy, WeatherCondition.Cloudy)
        return if (dry && windSpeed >= STRONG_WIND_MS) WeatherCondition.Windy else condition
    }

    private const val STRONG_WIND_MS = 13.9
}
