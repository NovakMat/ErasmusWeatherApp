package com.example.weatherapplicationbuild

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.weatherapplicationbuild.data.WeatherApiService
import com.example.weatherapplicationbuild.data.WeatherData
import androidx.compose.ui.zIndex
import com.example.weatherapplicationbuild.data.WeatherRepository
import com.example.weatherapplicationbuild.data.GeocodingResponse
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.MapsInitializer
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.TileProvider
import com.google.android.gms.maps.model.UrlTileProvider
import com.google.maps.android.compose.*
import java.net.URL
import java.util.Locale
import com.example.weatherapplicationbuild.ui.WeatherUiState
import com.example.weatherapplicationbuild.ui.WeatherViewModel
import com.example.weatherapplicationbuild.ui.theme.WeatherApplicationBuildTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Ensure Maps SDK is initialized before using CameraUpdateFactory
        MapsInitializer.initialize(this)
        
        enableEdgeToEdge()
        window.setFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        setContent {
            val apiService = remember { WeatherApiService.create() }
            val repository = remember { WeatherRepository(apiService) }
            val viewModel: WeatherViewModel = viewModel(
                factory = WeatherViewModelFactory(application, repository)
            )
            
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            
            WeatherAppThemeWrapper(viewModel) {
                WeatherAppScreen(
                    uiState = uiState, 
                    viewModel = viewModel,
                    onRetry = { viewModel.fetchWeather("Leipzig") }
                )
            }
        }
    }
}

class WeatherViewModelFactory(private val application: android.app.Application, private val repository: WeatherRepository) : androidx.lifecycle.ViewModelProvider.Factory {
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        return WeatherViewModel(application, repository) as T
    }
}

val LocalWeatherViewModel = staticCompositionLocalOf<WeatherViewModel?> { null }

@Composable
fun WeatherAppThemeWrapper(viewModel: WeatherViewModel, content: @Composable () -> Unit) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val isDark = when (themeMode) {
        "Dark" -> true
        "Light" -> false
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    
    CompositionLocalProvider(LocalWeatherViewModel provides viewModel) {
        WeatherApplicationBuildTheme(darkTheme = isDark) {
            content()
        }
    }
}

data class HourlyModel(val hour: String, val temp: Int, val picPath: String)
data class FutureModel(val day: String, val picPath: String, val status: String, val highTemp: Int, val lowTemp: Int, val precipProb: Int = 0)

@Composable
fun getDrawableResourceId(picPath: String): Int {
    return when (picPath) {
        "storm" -> R.drawable.storm
        "cloudy" -> R.drawable.cloudy
        "sunny" -> R.drawable.sunny
        "rainy" -> R.drawable.rainy
        "windy" -> R.drawable.windy
        "cloudy_sunny" -> R.drawable.cloudy_sunny
        "rain" -> R.drawable.rain
        "wind" -> R.drawable.wind
        "humidity" -> R.drawable.humidity
        else -> R.drawable.sunny
    }
}

@Composable
fun WeatherAppScreen(
    uiState: WeatherUiState, 
    viewModel: WeatherViewModel?,
    onRetry: () -> Unit
) {
    var showSettings by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Atmospheric Sky Layers
        SkyBackground(uiState)

        when (uiState) {
            is WeatherUiState.Loading -> {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
            is WeatherUiState.Success -> {
                WeatherContent(
                    data = uiState.data, 
                    onSettingsClick = { showSettings = true },
                    isSearchActive = isSearchActive,
                    onSearchToggle = { isSearchActive = it },
                    onSearch = { query ->
                        viewModel?.fetchWeather(query)
                        isSearchActive = false
                    }
                )
            }
            is WeatherUiState.Error -> {
                Column(
                    modifier = Modifier.padding(32.dp).align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "⚠️ Live Data Unavailable",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = uiState.message,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(onClick = onRetry) {
                        Text(text = "Try Again")
                    }
                }
            }
        }

        if (showSettings && viewModel != null) {
            SettingsDialog(
                viewModel = viewModel,
                onDismiss = { showSettings = false }
            )
        }
    }
}

@Composable
fun SkyBackground(uiState: WeatherUiState) {
    val isDay: Boolean
    val conditionCode: Int

    when (uiState) {
        is WeatherUiState.Success -> {
            isDay = uiState.data.isDay
            conditionCode = uiState.data.conditionCode
        }
        else -> {
            isDay = true
            conditionCode = 800
        }
    }

    val backgroundBrush = getDynamicBackground(isDay, conditionCode)

    Box(modifier = Modifier.fillMaxSize().background(brush = backgroundBrush)) {
        if (!isDay) {
            StarLayer()
            MeteorLayer()
        } else {
            CloudLayer(conditionCode)
        }

        // Precipitation Layers
        when {
            conditionCode in 200..531 -> RainLayer()
            conditionCode in 600..622 -> SnowLayer()
        }
    }
}

@Composable
fun StarLayer() {
    val infiniteTransition = rememberInfiniteTransition(label = "stars")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "starAlpha"
    )

    val starPositions = remember {
        List(100) { Offset(Random.nextFloat(), Random.nextFloat()) }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        starPositions.forEach { pos ->
            drawCircle(
                color = Color.White,
                radius = 1.dp.toPx(),
                center = Offset(pos.x * size.width, pos.y * size.height),
                alpha = alpha * Random.nextFloat()
            )
        }
    }
}

@Composable
fun MeteorLayer() {
    val infiniteTransition = rememberInfiniteTransition(label = "meteors")
    val meteorProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "meteorProgress"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        if (meteorProgress > 0.8f) {
            val p = (meteorProgress - 0.8f) / 0.2f
            val startX = size.width * 0.8f
            val startY = size.height * 0.2f
            val endX = startX - 200.dp.toPx() * p
            val endY = startY + 100.dp.toPx() * p

            drawLine(
                color = Color.White,
                start = Offset(startX - 150.dp.toPx() * p, startY + 75.dp.toPx() * p),
                end = Offset(endX, endY),
                strokeWidth = 2.dp.toPx(),
                alpha = 1f - p
            )
        }
    }
}

@Composable
fun CloudLayer(conditionCode: Int) {
    if (conditionCode == 800) return // Clear sky

    val infiniteTransition = rememberInfiniteTransition(label = "clouds")
    val translationX by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cloudTranslation"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cloudCount = if (conditionCode in 801..802) 3 else 6
        for (i in 0 until cloudCount) {
            val x = ((translationX + (i * 0.3f)) % 1f) * size.width
            val y = (0.1f + (i * 0.05f)) * size.height
            drawOval(
                color = Color.White.copy(alpha = 0.2f),
                topLeft = Offset(x, y),
                size = Size(200.dp.toPx(), 100.dp.toPx())
            )
        }
    }
}

@Composable
fun RainLayer() {
    val infiniteTransition = rememberInfiniteTransition(label = "rain")
    val rainY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rainy"
    )

    val rainPositions = remember {
        List(50) { Offset(Random.nextFloat(), Random.nextFloat()) }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        rainPositions.forEach { pos ->
            val x = pos.x * size.width
            val y = ((pos.y + rainY) % 1f) * size.height
            drawLine(
                color = Color.White.copy(alpha = 0.5f),
                start = Offset(x, y),
                end = Offset(x, y + 20.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }
    }
}

@Composable
fun SnowLayer() {
    val infiniteTransition = rememberInfiniteTransition(label = "snow")
    val snowY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "snowy"
    )

    val snowPositions = remember {
        List(50) { Offset(Random.nextFloat(), Random.nextFloat()) }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        snowPositions.forEach { pos ->
            val x = (pos.x * size.width) + sin(snowY * PI.toFloat() * 4) * 20.dp.toPx()
            val y = ((pos.y + snowY) % 1f) * size.height
            drawCircle(
                color = Color.White.copy(alpha = 0.7f),
                radius = 3.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}

@Composable
fun getDynamicBackground(isDay: Boolean, conditionCode: Int): Brush {
    return if (isDay) {
        when {
            conditionCode == 800 -> Brush.verticalGradient(listOf(Color(0xFF4A90E2), Color(0xFF87CEEB))) // Clear Day
            conditionCode in 801..804 -> Brush.verticalGradient(listOf(Color(0xFF5D6D7E), Color(0xFFABB2B9))) // Cloudy Day
            conditionCode in 500..531 -> Brush.verticalGradient(listOf(Color(0xFF2E4053), Color(0xFF5D6D7E))) // Rainy Day
            else -> Brush.verticalGradient(listOf(Color(0xFF4A90E2), Color(0xFF5D6D7E)))
        }
    } else {
        when {
            conditionCode == 800 -> Brush.verticalGradient(listOf(Color(0xFF1B2631), Color(0xFF2E4053))) // Clear Night
            else -> Brush.verticalGradient(listOf(Color(0xFF0D1B2A), Color(0xFF1B2631))) // Cloudy/Other Night
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(
    viewModel: WeatherViewModel,
    onDismiss: () -> Unit
) {
    val isOffline by viewModel.isOfflineMode.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val isCelsius by viewModel.isCelsius.collectAsStateWithLifecycle()
    
    val sandboxWeather by viewModel.sandboxWeather.collectAsStateWithLifecycle()
    val sandboxIsDay by viewModel.sandboxIsDay.collectAsStateWithLifecycle()

    var langMenuExpanded by remember { mutableStateOf(false) }
    val languages = listOf("English", "Spanish", "French", "German", "Italian", "Portuguese", "Dutch", "Russian", "Chinese", "Japanese")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SkyCast Pro Settings") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Language Dropdown
                Text("Language: $language", modifier = Modifier.padding(vertical = 4.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { langMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Change Language")
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = langMenuExpanded,
                        onDismissRequest = { langMenuExpanded = false }
                    ) {
                        languages.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text(lang) },
                                onClick = { 
                                    viewModel.updateLanguage(lang)
                                    langMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                Text("Temperature Unit: ${if (isCelsius) "Celsius (°C)" else "Fahrenheit (°F)"}", modifier = Modifier.padding(vertical = 4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { if (!isCelsius) viewModel.toggleTemperatureUnit() }, modifier = Modifier.weight(1f)) { Text("Celsius") }
                    Button(onClick = { if (isCelsius) viewModel.toggleTemperatureUnit() }, modifier = Modifier.weight(1f)) { Text("Fahrenheit") }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text("Theme: $themeMode", modifier = Modifier.padding(vertical = 4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.updateTheme("Auto") }, modifier = Modifier.weight(1f)) { Text("Auto") }
                    Button(onClick = { viewModel.updateTheme("Light") }, modifier = Modifier.weight(1f)) { Text("Light") }
                    Button(onClick = { viewModel.updateTheme("Dark") }, modifier = Modifier.weight(1f)) { Text("Dark") }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Sandbox (Offline Mode)", modifier = Modifier.weight(1f))
                    Switch(checked = isOffline, onCheckedChange = { viewModel.toggleOfflineMode(it) })
                }
                
                if (isOffline) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text("Test Weather:", fontWeight = FontWeight.Bold)
                    val weatherTypes = listOf("Sunny", "Cloudy", "Rainy", "Snowy", "Stormy")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(weatherTypes) { type ->
                            FilterChip(
                                selected = sandboxWeather == type,
                                onClick = { viewModel.updateSandboxWeather(type) },
                                label = { Text(type) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Daytime", modifier = Modifier.weight(1f))
                        Switch(checked = sandboxIsDay, onCheckedChange = { viewModel.updateSandboxTime(it) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
fun WeatherContent(
    data: WeatherData, 
    onSettingsClick: () -> Unit,
    isSearchActive: Boolean,
    onSearchToggle: (Boolean) -> Unit,
    onSearch: (String) -> Unit
) {
    val labels = data.labels
    var searchQuery by remember { mutableStateOf("") }
    var isMapInteracting by remember { mutableStateOf(false) }
    var showTrends by remember { mutableStateOf(false) }
    
    // Hoisted Map State
    val cameraPositionState = rememberCameraPositionState(key = data.cityName) {
        position = CameraPosition.fromLatLngZoom(LatLng(data.lat, data.lon), 10f)
    }
    
    val viewModel: WeatherViewModel? = LocalWeatherViewModel.current

    val listState = rememberLazyListState()

    // Auto-close search bar on scroll
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && isSearchActive) {
            onSearchToggle(false)
        }
    }

    LaunchedEffect(isSearchActive) {
        if (!isSearchActive) {
            searchQuery = ""
            viewModel?.updateLocationSearch("")
        }
    }

    // Smoothly pan to new location if it changes
    LaunchedEffect(data.lat, data.lon) {
        try {
            cameraPositionState.animate(
                update = CameraUpdateFactory.newLatLngZoom(LatLng(data.lat, data.lon), 10f),
                durationMs = 1000
            )
        } catch (e: Exception) {
            // Fallback for cases where Maps might not be ready
            cameraPositionState.position = CameraPosition.fromLatLngZoom(LatLng(data.lat, data.lon), 10f)
        }
    }

    val isCelsius by viewModel?.isCelsius?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(true) }
    
    Column(modifier = Modifier.fillMaxSize()) {
        // Persistent Header with Gradient and Half-opacity fade
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.4f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (isSearchActive) {
                val suggestions by viewModel?.locationSuggestions?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(emptyList()) }
                
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { 
                                searchQuery = it 
                                viewModel?.updateLocationSearch(it)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 48.dp),
                            placeholder = { Text("Search location...", color = Color.White.copy(alpha = 0.6f)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                                cursorColor = Color.White
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { 
                                if (searchQuery.isNotBlank()) {
                                    onSearch(searchQuery)
                                    searchQuery = ""
                                }
                            }),
                            trailingIcon = {
                                IconButton(onClick = { onSearchToggle(false) }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Close", tint = Color.White)
                                }
                            }
                        )

                        // Autocomplete Suggestions for Header
                        if (suggestions.isNotEmpty()) {
                            Card(
                                modifier = Modifier
                                    .padding(top = 64.dp)
                                    .fillMaxWidth()
                                    .zIndex(2f),
                                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.2f)),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                            ) {
                                Column(modifier = Modifier.background(Color.Black.copy(alpha = 0.4f))) {
                                    suggestions.forEach { suggestion ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onSearch(suggestion.name)
                                                    onSearchToggle(false)
                                                    searchQuery = ""
                                                }
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .background(Color.White.copy(alpha = 0.1f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(text = "📍", fontSize = 14.sp)
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = "${suggestion.name}${if (suggestion.state != null) ", ${suggestion.state}" else ""}",
                                                    color = Color.White,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "%.2f, %.2f".format(suggestion.lat, suggestion.lon),
                                                    color = Color.White.copy(alpha = 0.6f),
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    
                    // Recent Searches below the text field
                    val recentSearches = viewModel?.recentSearches?.collectAsStateWithLifecycle()?.value ?: emptyList()
                    if (recentSearches.isNotEmpty() && suggestions.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recentSearches.forEach { data ->
                                Card(
                                    onClick = { onSearch(data.cityName) },
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.15f))
                                ) {
                                    Text(
                                        text = data.cityName,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = data.cityName,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
                
                Row(modifier = Modifier.align(Alignment.CenterEnd)) {
                    IconButton(onClick = { onSearchToggle(true) }) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            userScrollEnabled = !isMapInteracting
        ) {
            item {
                Text(
                    text = data.currentCondition,
                    fontSize = 20.sp,
                    color = Color.White,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            item {
                Image(
                    painter = painterResource(id = getDrawableResourceId(mapConditionToPicPath(data.currentCondition))),
                    contentDescription = null,
                    modifier = Modifier
                        .size(150.dp)
                        .padding(vertical = 16.dp)
                )
            }
            item {
                Text(
                    text = formatTemperature(data.currentTemp, isCelsius),
                    fontSize = 63.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            item {
                Text(
                    text = "H:${formatTemperature(data.highTemp, isCelsius)} L:${formatTemperature(data.lowTemp, isCelsius)}",
                    fontSize = 16.sp,
                    color = Color.White
                )
            }
            item {
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = Color.White.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(28.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(28.dp)
                        )
                        .padding(vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        WeatherDetailItem(R.drawable.rain, data.rain, labels["rain"] ?: "Rain")
                        WeatherDetailItem(R.drawable.wind, data.wind, labels["wind"] ?: "Wind Speed")
                        WeatherDetailItem(R.drawable.humidity, data.humidity, labels["humidity"] ?: "Humidity")
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val todayLabel = labels["today"] ?: "Today"
                    Text(
                        text = todayLabel,
                        fontSize = 20.sp,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(data.hourlyList) { item ->
                        FutureModelViewHolder(item, isCelsius)
                    }
                }
            }
            
            item {
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = labels["forecast"] ?: "7-Day Forecast",
                        fontSize = 20.sp,
                        color = Color.White
                    )
                    
                    TextButton(onClick = { showTrends = !showTrends }) {
                        Text(
                            text = if (showTrends) "Show List" else (labels["trends"] ?: "Weather Trends"),
                            color = Color.Cyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (showTrends) {
                    val isCelsiusDiag by viewModel?.isCelsius?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(true) }
                    WeatherTrendsDiagram(data.futureList, isCelsiusDiag)
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = Color.White.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(28.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(28.dp)
                            )
                            .padding(16.dp)
                    ) {
                        Column {
                            data.futureList.forEachIndexed { index, model ->
                                FutureDayRow(model, isCelsius)
                                if (index < data.futureList.size - 1) {
                                    HorizontalDivider(
                                        color = Color.White.copy(alpha = 0.1f),
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
                RunningConditionCard(
                    labels["running"] ?: "Running Suitability",
                    data.runningCondition, 
                    data.runningRecommendation
                )
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
                RadarMapCard(
                    lat = data.lat, 
                    lon = data.lon, 
                    cameraPositionState = cameraPositionState,
                    onInteractingChange = { isMapInteracting = it },
                    isMainListScrolling = listState.isScrollInProgress
                )
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
                MetricsGrid(data)
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
                SunMoonSection(data)
            }

            item {
                Spacer(modifier = Modifier.height(48.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Data provided by ${data.weatherSource}",
                        fontStyle = FontStyle.Italic,
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = labels["report"] ?: "Report an Issue",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "${labels["updated"] ?: "Last updated: Today at"} ${data.lastUpdate}",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(48.dp))
                }
            }
        }
    }
}

@Composable
fun WeatherTrendsDiagram(forecast: List<FutureModel>, isCelsius: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .background(
                color = Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(28.dp)
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(28.dp)
            )
            .padding(16.dp)
    ) {
        Column {
            Canvas(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val width = size.width
                val height = size.height
                val padding = 40f
                val chartWidth = width - padding * 2
                val chartHeight = height - padding * 2
                val spacing = chartWidth / (forecast.size - 1)
                
                // Convert values if needed for calculation
                fun convert(temp: Int) = if (isCelsius) temp else (temp * 9/5) + 32

                val maxTemp = forecast.maxOf { convert(it.highTemp) }.coerceAtLeast(convert(30))
                val minTemp = forecast.minOf { convert(it.lowTemp) }.coerceAtMost(convert(0))
                val tempRange = (maxTemp - minTemp).coerceAtLeast(1)
                
                val maxPrecip = 100f
                
                // 1. Draw Grid Lines and Y-Axis Labels
                val gridCount = 5
                val textPaint = Paint().apply {
                    color = android.graphics.Color.WHITE
                    alpha = 150
                    textSize = 24f
                    textAlign = Paint.Align.RIGHT
                    typeface = Typeface.DEFAULT_BOLD
                }

                for (i in 0..gridCount) {
                    val y = padding + chartHeight - (i.toFloat() / gridCount * chartHeight)
                    drawLine(
                        color = Color.White.copy(alpha = 0.1f),
                        start = Offset(padding, y),
                        end = Offset(width - padding, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    
                    // Temp Labels
                    val tempLabel = minTemp + (i.toFloat() / gridCount * tempRange).toInt()
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawText(
                            "${tempLabel}°",
                            padding - 10f,
                            y + 8f,
                            textPaint
                        )
                    }
                }

                // 2. Draw Precipitation Bars (matching sample style)
                val barWidth = (spacing * 0.6f).coerceAtMost(40f)
                val precipPaint = Paint().apply {
                    color = android.graphics.Color.parseColor("#90CAF9")
                    alpha = 255
                    textSize = 20f
                    textAlign = Paint.Align.CENTER
                }

                forecast.forEachIndexed { index, model ->
                    val x = padding + index * spacing
                    val barHeight = (model.precipProb.toFloat() / maxPrecip) * chartHeight
                    drawRect(
                        color = Color(0xFF90CAF9).copy(alpha = 0.4f),
                        topLeft = Offset(x - barWidth / 2, padding + chartHeight - barHeight),
                        size = Size(barWidth, barHeight)
                    )
                    
                    // Precip Percentage Label
                    if (model.precipProb > 0) {
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawText(
                                "${model.precipProb}%",
                                x,
                                padding + chartHeight - barHeight - 5f,
                                precipPaint
                            )
                        }
                    }
                }

                // 3. Draw Temperature Lines (Smooth Curves)
                val highPoints = forecast.mapIndexed { index, model ->
                    Offset(
                        padding + index * spacing,
                        padding + chartHeight - ((convert(model.highTemp) - minTemp).toFloat() / tempRange * chartHeight)
                    )
                }
                
                val lowPoints = forecast.mapIndexed { index, model ->
                    Offset(
                        padding + index * spacing,
                        padding + chartHeight - ((convert(model.lowTemp) - minTemp).toFloat() / tempRange * chartHeight)
                    )
                }

                drawSmoothPath(highPoints, Color(0xFFFF5252))
                drawSmoothPath(lowPoints, Color(0xFF448AFF))
                
                // 3.5 Draw Individual Temp Labels on Points
                val pointPaint = Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 22f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.DEFAULT_BOLD
                }

                forecast.forEachIndexed { index, model ->
                    val x = padding + index * spacing
                    val highY = padding + chartHeight - ((convert(model.highTemp) - minTemp).toFloat() / tempRange * chartHeight)
                    val lowY = padding + chartHeight - ((convert(model.lowTemp) - minTemp).toFloat() / tempRange * chartHeight)
                    
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawText("${convert(model.highTemp)}°", x, highY - 15f, pointPaint)
                        canvas.nativeCanvas.drawText("${convert(model.lowTemp)}°", x, lowY + 30f, pointPaint)
                    }
                }
                // 4. Draw X-Axis Labels (Days)
                // Handled by the Row below the Canvas
            }
            
            // Legend & X-Axis labels
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                forecast.forEach { model ->
                    Text(text = model.day, color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Professional Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendItem(Color(0xFF90CAF9), "Precipitation")
                Spacer(modifier = Modifier.width(16.dp))
                LegendItem(Color(0xFFFF5252), "Max Temp")
                Spacer(modifier = Modifier.width(16.dp))
                LegendItem(Color(0xFF448AFF), "Min Temp")
            }
        }
    }
}

fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSmoothPath(points: List<Offset>, color: Color) {
    if (points.size < 2) return
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 0 until points.size - 1) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val controlPoint1 = Offset(p0.x + (p1.x - p0.x) / 2, p0.y)
            val controlPoint2 = Offset(p0.x + (p1.x - p0.x) / 2, p1.y)
            cubicTo(controlPoint1.x, controlPoint1.y, controlPoint2.x, controlPoint2.y, p1.x, p1.y)
        }
    }
    drawPath(path = path, color = color, style = Stroke(width = 3.dp.toPx()))
    
    // Draw dots
    points.forEach { point ->
        drawCircle(color = color, radius = 4f, center = point)
        drawCircle(color = Color.White, radius = 2f, center = point)
    }
}

@Composable
fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(color, CircleShape))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, color = Color.White, fontSize = 10.sp)
    }
}
fun formatTemperature(temp: Int, isCelsius: Boolean): String {
    return if (isCelsius) "$temp°C" else "${(temp * 9/5) + 32}°F"
}

@Composable
fun FutureDayRow(model: FutureModel, isCelsius: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = model.day,
            color = Color.White,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f)
        )
        Image(
            painter = painterResource(id = getDrawableResourceId(model.picPath)),
            contentDescription = null,
            modifier = Modifier.size(30.dp).weight(1f)
        )
        Text(
            text = model.status,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 14.sp,
            modifier = Modifier.weight(1.5f),
            textAlign = TextAlign.Center
        )
        Text(
            text = "${formatTemperature(model.highTemp, isCelsius)} / ${formatTemperature(model.lowTemp, isCelsius)}",
            color = Color.White,
            fontSize = 16.sp,
            modifier = Modifier.weight(1.5f),
            textAlign = TextAlign.End
        )
    }
}

@Composable
fun RunningConditionCard(title: String, condition: String, recommendation: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(28.dp)
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(28.dp)
            )
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.wind), // Placeholder icon
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = condition,
                color = when (condition) {
                    "Excellent" -> Color.Green
                    "Good" -> Color.Cyan
                    else -> Color.Yellow
                },
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = recommendation,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 14.sp
            )
        }
    }
}

@Composable
fun RadarMapCard(
    lat: Double, 
    lon: Double, 
    cameraPositionState: CameraPositionState,
    onInteractingChange: (Boolean) -> Unit,
    isMainListScrolling: Boolean
) {
    var selectedLayer by remember { mutableStateOf("temp_new") }
    var mapType by remember { mutableStateOf(MapType.SATELLITE) }
    var searchQuery by remember { mutableStateOf("") }
    val viewModel = LocalWeatherViewModel.current
    val suggestions by viewModel?.locationSuggestions?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(emptyList()) }
    
    // Auto-clear search on scroll
    LaunchedEffect(isMainListScrolling) {
        if (isMainListScrolling) {
            searchQuery = ""
            viewModel?.updateLocationSearch("")
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(500.dp) // Slightly taller to accommodate search UI
            .background(
                color = Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(28.dp)
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(28.dp)
            )
            .padding(16.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Press -> onInteractingChange(true)
                            PointerEventType.Release -> onInteractingChange(false)
                        }
                    }
                }
            }
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Weather Radar", color = Color.White, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MapLayerButton("Temp", selectedLayer == "temp_new") { selectedLayer = "temp_new" }
                    MapLayerButton("Wind", selectedLayer == "wind_new") { selectedLayer = "wind_new" }
                    MapLayerButton("Rain", selectedLayer == "precipitation_new") { selectedLayer = "precipitation_new" }
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(), 
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Map-specific Search Bar
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { 
                            searchQuery = it
                            viewModel?.updateLocationSearch(it)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search city...", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 12.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                            cursorColor = Color.White
                        ),
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                    )

                    // Autocomplete Suggestions Dropdown
                    if (suggestions.isNotEmpty()) {
                        Card(
                            modifier = Modifier
                                .padding(top = 56.dp)
                                .fillMaxWidth()
                                .zIndex(1f),
                            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                        ) {
                            Column(modifier = Modifier.background(Color.Black.copy(alpha = 0.4f))) {
                                suggestions.forEach { suggestion ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                searchQuery = ""
                                                viewModel?.fetchWeather(suggestion.name) // This triggers the map update too
                                            }
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Simple placeholder for flag/icon
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .background(Color.White.copy(alpha = 0.1f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = "📍", fontSize = 14.sp)
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = "${suggestion.name}${if (suggestion.state != null) ", ${suggestion.state}" else ""}",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "%.2f, %.2f".format(suggestion.lat, suggestion.lon),
                                                color = Color.White.copy(alpha = 0.6f),
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                MapLayerButton("Satellite", mapType == MapType.SATELLITE) {
                    mapType = if (mapType == MapType.SATELLITE) MapType.NORMAL else MapType.SATELLITE
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(15.dp))
                    .graphicsLayer { clip = true; shape = RoundedCornerShape(15.dp) }
            ) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    properties = MapProperties(mapType = mapType),
                    uiSettings = MapUiSettings(
                        zoomControlsEnabled = false,
                        zoomGesturesEnabled = true,
                        scrollGesturesEnabled = true,
                        tiltGesturesEnabled = true,
                        rotationGesturesEnabled = true
                    )
                ) {
                    Marker(
                        state = rememberMarkerState(position = LatLng(lat, lon)),
                        title = "Current Location"
                    )
                    TileOverlay(
                        tileProvider = remember(selectedLayer) {
                            OpenWeatherMapTileProvider(selectedLayer)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun MapLayerButton(text: String, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(
                color = if (isSelected) Color.White.copy(alpha = 0.3f) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(text = text, color = Color.White, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
    }
}

class OpenWeatherMapTileProvider(private val layer: String) : UrlTileProvider(256, 256) {
    override fun getTileUrl(x: Int, y: Int, zoom: Int): URL? {
        val apiKey = "0648ed9721a35904b1f01c2c96c9eea9"
        val s = String.format(Locale.US, "https://tile.openweathermap.org/map/%s/%d/%d/%d.png?appid=%s", layer, zoom, x, y, apiKey)
        return try {
            URL(s)
        } catch (e: Exception) {
            null
        }
    }
}

@Composable
fun MetricsGrid(data: WeatherData) {
    val labels = data.labels
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            MetricCard(modifier = Modifier.weight(1f), labels["aqi"] ?: "AQI", "${data.aqi}", labels["good"] ?: "Good", R.drawable.wind)
            MetricCard(modifier = Modifier.weight(1f), labels["uv"] ?: "UV Index", "${data.uvIndex}", labels["moderate"] ?: "Moderate", R.drawable.sunny)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            MetricCard(modifier = Modifier.weight(1f), labels["pollen"] ?: "Pollen", data.pollen, labels["low_risk"] ?: "Low Risk", R.drawable.cloudy)
            MetricCard(modifier = Modifier.weight(1f), labels["dew"] ?: "Dew Point", "${data.dewPoint}°C", labels["very_dry"] ?: "Very Dry", R.drawable.humidity)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            MetricCard(modifier = Modifier.weight(1f), labels["pressure"] ?: "Pressure", "${data.pressure} hPa", labels["stable"] ?: "Stable", R.drawable.wind)
            MetricCard(modifier = Modifier.weight(1f), labels["visibility"] ?: "Visibility", "${data.visibility} km", labels["clear"] ?: "Clear", R.drawable.sunny)
        }
    }
}

@Composable
fun MetricCard(modifier: Modifier, title: String, value: String, description: String, icon: Int) {
    Box(
        modifier = modifier
            .background(
                color = Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(28.dp)
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(28.dp)
            )
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painter = painterResource(id = icon), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = title, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(text = description, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
        }
    }
}

@Composable
fun SunMoonSection(data: WeatherData) {
    val labels = data.labels
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(28.dp)
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(28.dp)
            )
            .padding(16.dp)
    ) {
        Column {
            Text(text = labels["astronomy"] ?: "Astronomy", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(16.dp))
            
            SunriseSunsetArc(data.sunrise, data.sunset, data.isDay)
            
            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(text = "Moonrise", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    Text(text = data.moonrise, color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Moonset", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    Text(text = data.moonset, color = Color.White, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "Moon Phase", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    Text(text = data.moonPhase, color = Color.White, fontWeight = FontWeight.Bold)
                    RealisticMoonIcon(phase = data.moonPhase, modifier = Modifier.size(80.dp).padding(top = 8.dp))
                }
            }
        }
    }
}

@Composable
fun SunriseSunsetArc(sunrise: String, sunset: String, isDay: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
            // Draw the background arc
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                
                drawArc(
                    color = Color.White.copy(alpha = 0.2f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(0f, height / 2),
                    size = Size(width, height),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            
            // Earth Horizon at the bottom
            EarthHorizon(isDay = isDay, modifier = Modifier.align(Alignment.BottomCenter))

            // Position Sun/Moon mathematically on the arc
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val width = maxWidth
                val height = maxHeight
                
                // We use a fixed point on the arc for now (45 degrees from left)
                // In a future update, this could be bound to current time vs sunrise/sunset
                val angleRad = (180f + 45f) * (PI / 180f)
                val radiusX = width / 2
                val radiusY = height / 2
                val centerX = width / 2
                val centerY = height // The center of the ellipse for the arc
                
                val iconX = centerX + radiusX * cos(angleRad).toFloat()
                val iconY = centerY + radiusY * sin(angleRad).toFloat()

                Box(
                    modifier = Modifier
                        .offset(x = iconX - 20.dp, y = iconY - 20.dp) // Subtract half icon size (40dp/2)
                        .size(40.dp)
                ) {
                    if (isDay) {
                        RealisticSunIcon(modifier = Modifier.fillMaxSize())
                    } else {
                        RealisticMoonIcon(phase = "Full", modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
        
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(horizontalAlignment = Alignment.Start) {
                Text(text = "Sunrise", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                Text(text = sunrise, color = Color.White, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = "Sunset", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                Text(text = sunset, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun EarthHorizon(isDay: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(60.dp)) {
        val width = size.width
        val height = size.height
        
        val path = Path().apply {
            moveTo(0f, height)
            quadraticTo(width / 2, -height / 2, width, height)
            close()
        }
        
        val brush = if (isDay) {
            Brush.verticalGradient(
                colors = listOf(Color(0xFF2E86C1), Color(0xFF21618C)),
                startY = 0f, endY = height
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(Color(0xFF1B2631), Color(0xFF0D1B2A)),
                startY = 0f, endY = height
            )
        }

        drawPath(path = path, brush = brush)
        
        // Subtle highlight on the horizon line
        drawPath(
            path = path,
            color = if (isDay) Color.White.copy(alpha = 0.3f) else Color(0xFF5DADE2).copy(alpha = 0.2f),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

@Composable
fun RealisticSunIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2.5f
        val center = Offset(size.width / 2, size.height / 2)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Yellow.copy(alpha = 0.4f), Color.Transparent),
                center = center, radius = radius * 2.5f
            ),
            radius = radius * 2.5f, center = center
        )
        drawCircle(color = Color(0xFFFFD700), radius = radius, center = center)
        for (i in 0 until 12) {
            val angle = i * 30 * (PI / 180f)
            val start = Offset(
                center.x + (radius * 1.2f) * cos(angle).toFloat(),
                center.y + (radius * 1.2f) * sin(angle).toFloat()
            )
            val end = Offset(
                center.x + (radius * 1.8f) * cos(angle).toFloat(),
                center.y + (radius * 1.8f) * sin(angle).toFloat()
            )
            drawLine(color = Color.Yellow.copy(alpha = 0.6f), start = start, end = end, strokeWidth = 2.dp.toPx())
        }
    }
}

@Composable
fun RealisticMoonIcon(phase: String, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2.2f
        val center = Offset(size.width / 2, size.height / 2)

        // 1. Lunar Glow (Atmospheric aura)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.15f), Color.Transparent),
                center = center,
                radius = radius * 1.8f
            ),
            radius = radius * 1.8f,
            center = center
        )

        // Use a path to clip everything to the moon's circle
        val moonClipPath = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(center, radius))
        }

        drawContext.canvas.save()
        drawContext.canvas.clipPath(moonClipPath)

        // 2. Moon Base Layer (Soft lunar gray with texture base)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFEFEFEF), Color(0xFFB0B0B0)),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )

        // 3. Procedural Crater Clusters (High detail)
        val craterRandom = Random(1234) // Fixed seed for stable surface
        repeat(12) {
            val cx = center.x + (craterRandom.nextFloat() - 0.5f) * radius * 1.5f
            val cy = center.y + (craterRandom.nextFloat() - 0.5f) * radius * 1.5f
            val cr = (3 + craterRandom.nextFloat() * 8).dp.toPx()
            
            // Crater Shading (Depth effect)
            drawCircle(
                color = Color.Black.copy(alpha = 0.15f),
                radius = cr,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.1f),
                radius = cr * 0.8f,
                center = Offset(cx - cr * 0.1f, cy - cr * 0.1f)
            )
        }

        // 4. Final Surface Grain (Noise texture)
        repeat(100) {
            val px = center.x + (craterRandom.nextFloat() - 0.5f) * radius * 2
            val py = center.y + (craterRandom.nextFloat() - 0.5f) * radius * 2
            drawCircle(
                color = Color.Black.copy(alpha = 0.05f),
                radius = 0.5.dp.toPx(),
                center = Offset(px, py)
            )
        }

        // 5. Phase Shadow Masking (Refined 3D overlap)
        val shadowColor = Color.Black
        
        when {
            phase.contains("New", ignoreCase = true) -> {
                drawCircle(color = shadowColor, radius = radius, center = center)
            }
            phase.contains("Crescent", ignoreCase = true) -> {
                val isWaxing = phase.contains("Waxing", ignoreCase = true)
                // Draw half shadow on one side
                val rectLeft = if (isWaxing) 0f else center.x
                val rectRight = if (isWaxing) center.x else size.width
                drawRect(
                    color = shadowColor,
                    topLeft = Offset(rectLeft, 0f),
                    size = Size(rectRight - rectLeft, size.height)
                )
                // Draw oval to "hollow out" the crescent
                val ovalX = if (isWaxing) center.x - radius * 0.6f else center.x - radius * 0.4f
                drawOval(
                    color = shadowColor,
                    topLeft = Offset(ovalX, center.y - radius),
                    size = Size(radius, radius * 2)
                )
            }
            phase.contains("Quarter", ignoreCase = true) -> {
                val rectLeft = if (phase.contains("First", ignoreCase = true)) 0f else center.x
                val rectRight = if (phase.contains("First", ignoreCase = true)) center.x else size.width
                drawRect(
                    color = shadowColor,
                    topLeft = Offset(rectLeft, 0f),
                    size = Size(rectRight - rectLeft, size.height)
                )
            }
            phase.contains("Gibbous", ignoreCase = true) -> {
                val isWaxing = phase.contains("Waxing", ignoreCase = true)
                // Half shadow on the dark side
                val rectLeft = if (isWaxing) 0f else center.x
                val rectRight = if (isWaxing) center.x else size.width
                drawRect(
                    color = shadowColor,
                    topLeft = Offset(rectLeft, 0f),
                    size = Size(rectRight - rectLeft, size.height)
                )
                // Draw oval to "remove" shadow and make it gibbous
                val ovalX = if (isWaxing) center.x - radius * 0.4f else center.x - radius * 0.6f
                drawOval(
                    color = Color.White, // Using white to "fill in" the moon base on the shadow side
                    topLeft = Offset(ovalX, center.y - radius),
                    size = Size(radius, radius * 2),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstOut
                )
            }
        }
        
        drawContext.canvas.restore()
    }
}

fun mapConditionToPicPath(condition: String): String {
    return when {
        condition.contains("Sunny", ignoreCase = true) -> "sunny"
        condition.contains("Cloudy", ignoreCase = true) -> "cloudy_sunny"
        condition.contains("Overcast", ignoreCase = true) -> "cloudy"
        condition.contains("Rain", ignoreCase = true) -> "rainy"
        condition.contains("Storm", ignoreCase = true) -> "storm"
        else -> "sunny"
    }
}

@Composable
fun WeatherDetailItem(icon: Int, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painter = painterResource(id = icon), contentDescription = null, modifier = Modifier.size(34.dp))
        Text(text = value, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(top = 8.dp))
        Text(text = label, color = Color.White, fontSize = 12.sp)
    }
}

@Composable
fun FutureModelViewHolder(model: HourlyModel, isCelsius: Boolean) {
    Column(
        modifier = Modifier
            .width(90.dp)
            .background(
                color = Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(16.dp)
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = model.hour, color = Color.White, fontSize = 14.sp)
        Image(painter = painterResource(id = getDrawableResourceId(model.picPath)), contentDescription = null, 
              modifier = Modifier.size(45.dp).padding(vertical = 8.dp))
        Text(text = formatTemperature(model.temp, isCelsius), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Preview(showBackground = true)
@Composable
fun WeatherAppPreview() {
    WeatherAppScreen(WeatherUiState.Loading, null, {})
}
