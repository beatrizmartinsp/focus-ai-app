package com.novaera.focusia

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.novaera.focusia.ui.components.LocalNetworkPermissionGate
import com.novaera.focusia.ui.home.TodayTasks
import com.novaera.focusia.ui.home.WeatherCard
import com.novaera.focusia.ui.home.WeatherState
import com.novaera.focusia.ui.home.LocationPermissionEffect
import com.novaera.focusia.ui.home.WeatherViewModel
import com.novaera.focusia.ui.home.sampleWeather
import com.novaera.focusia.ui.home.sampleTasks
import com.novaera.focusia.ui.theme.FocusIATheme

class IndexActivity : ComponentActivity() {
    private val weatherViewModel: WeatherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )
        setContent {
            FocusIATheme {
                // Debug builds: the dev API is on the local network (10.0.2.2); ask before any request.
                LocalNetworkPermissionGate {
                    LocationPermissionEffect(onResult = weatherViewModel::start)
                    val weatherState by weatherViewModel.state.collectAsState()
                    IndexScreen(
                        weatherState = weatherState,
                        onRetryWeather = weatherViewModel::retry,
                        onOpenAssistant = { startActivity(Intent(this, ChatListActivity::class.java)) },
                    )
                }
            }
        }
    }
}

@Composable
fun IndexScreen(weatherState: WeatherState, onRetryWeather: () -> Unit, onOpenAssistant: () -> Unit = {}) {
    val tasks = remember { mutableStateListOf(*sampleTasks.toTypedArray()) }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            FloatingActionButton(onClick = onOpenAssistant) {
                Icon(painterResource(R.drawable.ic_chat), stringResource(R.string.chat_open_assistant))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Logo()
            Greeting(name = "Android")
            WeatherCard(state = weatherState, onRetry = onRetryWeather)
            TodayTasks(
                tasks = tasks,
                onToggle = { t ->
                    val i = tasks.indexOfFirst { it.id == t.id }
                    tasks[i] = t.copy(done = !t.done)
                },
                onSeeAll = { /* TODO: navigate to all tasks */ }
            )
        }
    }
}

@Composable
fun Logo(modifier: Modifier = Modifier) {
    val iaGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF7B6CF6), Color(0xFFA99CFF))
    )
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = Color.White)) { append("Focus") }
            withStyle(SpanStyle(brush = iaGradient)) { append("IA") }
        },
        fontSize = 40.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        modifier = modifier
    )
}
@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        fontSize = 30.sp,
        text = "Bom dia, $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun IndexScreenPreview() {
    FocusIATheme {
        IndexScreen(weatherState = WeatherState.Loaded(sampleWeather), onRetryWeather = {})
    }
}
