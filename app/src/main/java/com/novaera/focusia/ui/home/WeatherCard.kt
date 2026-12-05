package com.novaera.focusia.ui.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaera.focusia.data.DeviceLocation
import com.novaera.focusia.ui.components.focusCard
import com.novaera.focusia.ui.theme.ChipTealText
import com.novaera.focusia.ui.theme.FocusIATheme
import com.novaera.focusia.ui.theme.TextMuted

data class Weather(
    val city: String,
    val temperatureC: Int,
    val condition: WeatherCondition,
    val isNight: Boolean = false,
    /** Text from the forecast service; falls back to the condition's own label. */
    val description: String? = null,
)

val sampleWeather = Weather("São Paulo", 28, WeatherCondition.PartlyCloudy)

sealed interface WeatherState {
    data object Loading : WeatherState
    data class Loaded(val weather: Weather) : WeatherState
    data class Failed(val message: String) : WeatherState
}

/**
 * Asks for the approximate location permission once (if not granted yet) and reports the
 * result. Remembers the answer across rotation so the dialog isn't shown again.
 */
@Composable
fun LocationPermissionEffect(onResult: (granted: Boolean) -> Unit) {
    val context = LocalContext.current
    var granted by rememberSaveable { mutableStateOf(if (DeviceLocation.hasPermission(context)) true else null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
    }
    LaunchedEffect(granted) {
        when (val answer = granted) {
            null -> launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            else -> onResult(answer)
        }
    }
}

@Composable
fun WeatherCard(state: WeatherState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    when (state) {
        is WeatherState.Loaded -> WeatherCard(state.weather, modifier)
        WeatherState.Loading -> WeatherMessage("Carregando clima…", modifier)
        is WeatherState.Failed -> WeatherMessage(
            text = "Clima indisponível · Toque para tentar de novo",
            modifier = modifier.clickable(onClick = onRetry)
        )
    }
}

@Composable
private fun WeatherMessage(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = Modifier
            .focusCard()
            .then(modifier)
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = text, color = TextMuted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun WeatherCard(weather: Weather, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .focusCard()
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WeatherIcon(condition = weather.condition, isNight = weather.isNight)
        Spacer(Modifier.width(16.dp))
        Text(
            text = buildAnnotatedString {
                append(weather.city)
                append("  •  ")
                withStyle(SpanStyle(color = ChipTealText)) { append("${weather.temperatureC}°C") }
                append("  •  ")
                append(weather.description ?: weather.condition.label)
            },
            color = Color.White,
            fontSize = 17.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0E15, widthDp = 400)
@Composable
private fun WeatherCardPreview() {
    FocusIATheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            WeatherCard(sampleWeather)
            WeatherCard(WeatherState.Loading, onRetry = {})
            WeatherCard(WeatherState.Failed("offline"), onRetry = {})
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0E15, widthDp = 400)
@Composable
private fun WeatherIconsPreview() {
    FocusIATheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val variants = WeatherCondition.entries.map { it to false } +
                listOf(WeatherCondition.Clear to true, WeatherCondition.PartlyCloudy to true)
            variants.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { (condition, night) ->
                        Column(
                            modifier = Modifier.width(80.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            WeatherIcon(condition, isNight = night)
                            Text(
                                text = condition.label + if (night) " (noite)" else "",
                                color = TextMuted,
                                fontSize = 11.sp,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }
    }
}
