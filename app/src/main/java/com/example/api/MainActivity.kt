package com.example.api

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                ApiDemoApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiDemoApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        Triple("1. GET", Icons.Default.Search, "Alpha Vantage (GET + Query Key)"),
        Triple("2. POST", Icons.Default.Create, "Gemini AI (POST + Header Auth)"),
        Triple("3. OSM", Icons.Default.Place, "OpenStreetMap (Keyless Tiles)")
    )

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(tabs[selectedTab].third) })
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, (label, icon, _) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> StockGetScreen()
                1 -> ChatbotPostScreen()
                2 -> OpenStreetMapScreen()
            }
        }
    }
}

@Composable
fun StockGetScreen() {
    var symbol by remember { mutableStateOf("IBM") }
    var quote by remember { mutableStateOf<StockQuote?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "GET /query?function=GLOBAL_QUOTE&symbol=${symbol.uppercase()}&apikey=***",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace
        )

        OutlinedTextField(
            value = symbol,
            onValueChange = { symbol = it },
            label = { Text("Stock Symbol (e.g., IBM, AAPL)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                scope.launch {
                    loading = true
                    error = null
                    ApiClient.fetchStockQuote(symbol)
                        .onSuccess { quote = it }
                        .onFailure {
                            quote = null
                            error = it.message
                        }
                    loading = false
                }
            },
            enabled = !loading && symbol.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (loading) "Fetching..." else "Send GET Request")
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        quote?.let { q ->
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = q.symbol,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Price: $${q.price}", style = MaterialTheme.typography.titleMedium)
                    Text("Change: ${q.changePercent}", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
fun ChatbotPostScreen() {
    var prompt by remember { mutableStateOf("Explain how a ball bearing works") }
    var reply by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "POST /models/gemini-3.5-flash-lite:generateContent\nHeader: x-goog-api-key: ***",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace
        )

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Ask the AI Chatbot") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                scope.launch {
                    loading = true
                    error = null
                    ApiClient.askChatbot(prompt)
                        .onSuccess { reply = it }
                        .onFailure {
                            reply = null
                            error = it.message
                        }
                    loading = false
                }
            },
            enabled = !loading && prompt.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (loading) "Sending POST..." else "Send POST Request")
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        reply?.let { text ->
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(text, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

private data class MapCity(val name: String, val lat: Double, val lon: Double)

@Composable
fun OpenStreetMapScreen() {
    val context = LocalContext.current
    val customUserAgent = "MobileApiPresentationDemo/1.0 (student-demo)"
    val cities = remember {
        listOf(
            MapCity("London", 51.5074, -0.1278),
            MapCity("New York", 40.7128, -74.0060),
            MapCity("Tokyo", 35.6762, 139.6503)
        )
    }
    var selectedCity by remember { mutableStateOf(cities.first()) }

    remember {
        Configuration.getInstance().apply {
            userAgentValue = customUserAgent
            osmdroidBasePath = context.cacheDir
            osmdroidTileCache = File(context.cacheDir, "osmdroid_tiles")
        }
    }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(13.0)
        }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose { mapView.onPause() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "Keyless Tile API | User-Agent: $customUserAgent",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                cities.forEach { city ->
                    FilterChip(
                        selected = selectedCity == city,
                        onClick = { selectedCity = city },
                        label = { Text(city.name) }
                    )
                }
            }
            Text(
                text = "Hardcoded Coordinates: ${selectedCity.lat}, ${selectedCity.lon}",
                style = MaterialTheme.typography.labelMedium
            )
        }

        AndroidView(
            factory = { mapView },
            update = { view ->
                val point = GeoPoint(selectedCity.lat, selectedCity.lon)
                view.controller.animateTo(point)
                view.overlays.clear()
                val marker = Marker(view).apply {
                    position = point
                    title = selectedCity.name
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                }
                view.overlays.add(marker)
                view.invalidate()
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
        )
    }
}