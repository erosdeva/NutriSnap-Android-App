package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.api.FoodAnalysisResult
import com.example.data.database.ActivityLog
import com.example.data.database.FoodLog
import com.example.data.database.MealRecommendation
import com.example.data.database.UserProfile
import com.example.data.database.WaterLog
import com.example.ui.viewmodel.NutritionViewModel
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.*

enum class AppTab(val title: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Default.Home),
    SCANNER("AI Scanner", Icons.Default.Search),
    MEALS("Meal Planner", Icons.Default.Menu),
    WEARABLES("Sync Wear", Icons.Default.Favorite),
    PROFILE("Goals & Coach", Icons.Default.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: NutritionViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(AppTab.DASHBOARD) }

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val foodLogs by viewModel.foodLogs.collectAsStateWithLifecycle()
    val waterLogs by viewModel.waterLogs.collectAsStateWithLifecycle()
    val activityLogs by viewModel.activityLogs.collectAsStateWithLifecycle()
    val mealRecommendations by viewModel.mealRecommendations.collectAsStateWithLifecycle()

    val isAnalyzing by viewModel.isAnalyzing.collectAsStateWithLifecycle()
    val isRefreshingRecs by viewModel.isRefreshingRecs.collectAsStateWithLifecycle()
    val personalizedInsight by viewModel.personalizedInsight.collectAsStateWithLifecycle()
    val isRefreshingInsight by viewModel.isRefreshingInsight.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "NutriSnap",
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            letterSpacing = 1.2.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
                modifier = Modifier.navigationBarsPadding()
            ) {
                AppTab.values().forEach { tab ->
                    val selected = selectedTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.title, fontSize = 10.sp) },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title
                            )
                        },
                        modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                    )
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                },
                label = "ScreenTransition"
            ) { targetTab ->
                when (targetTab) {
                    AppTab.DASHBOARD -> DashboardTabContent(
                        profile = profile,
                        foodLogs = foodLogs,
                        waterLogs = waterLogs,
                        activityLogs = activityLogs,
                        onDeleteFood = { viewModel.deleteFood(it) },
                        onDeleteWater = { viewModel.deleteWater(it) },
                        onAddWater = { viewModel.addWater(it) }
                    )
                    AppTab.SCANNER -> ScannerTabContent(
                        isAnalyzing = isAnalyzing,
                        onAnalyzeImage = { base64 ->
                            viewModel.analyzeScannedFoodImage(base64) { result ->
                                if (result != null) {
                                    Toast.makeText(context, "Analyzed: ${result.foodName} (${result.calories} kcal) logged!", Toast.LENGTH_LONG).show()
                                    // Switch back to dashboard after successful logging so user sees updates immediately!
                                    selectedTab = AppTab.DASHBOARD
                                } else {
                                    Toast.makeText(context, "Scanning failed or Mock data applied.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onAddManualFood = { name, cal, p, c, f, portion ->
                            viewModel.addManualFood(name, cal, p, c, f, portion)
                            Toast.makeText(context, "Manually added $name!", Toast.LENGTH_SHORT).show()
                            selectedTab = AppTab.DASHBOARD
                        }
                    )
                    AppTab.MEALS -> MealPlannerTabContent(
                        profile = profile,
                        mealRecommendations = mealRecommendations,
                        isRefreshing = isRefreshingRecs,
                        onRefresh = { viewModel.refreshMealRecommendations() }
                    )
                    AppTab.WEARABLES -> WearablesTabContent(
                        activityLogs = activityLogs,
                        onSyncActivity = { steps, kcal, device ->
                            viewModel.syncActivity(steps, kcal, device)
                            Toast.makeText(context, "Synced successfully with $device!", Toast.LENGTH_SHORT).show()
                        }
                    )
                    AppTab.PROFILE -> ProfileTabContent(
                        profile = profile,
                        personalizedInsight = personalizedInsight,
                        isRefreshingInsight = isRefreshingInsight,
                        onSaveProfile = { viewModel.updateProfile(it) },
                        onRefreshInsights = { viewModel.refreshInsights() }
                    )
                }
            }
        }
    }
}

// ==========================================
// 1. DASHBOARD TAB
// ==========================================

@Composable
fun DashboardTabContent(
    profile: UserProfile?,
    foodLogs: List<FoodLog>,
    waterLogs: List<WaterLog>,
    activityLogs: List<ActivityLog>,
    onDeleteFood: (FoodLog) -> Unit,
    onDeleteWater: (WaterLog) -> Unit,
    onAddWater: (Int) -> Unit
) {
    val totalCalories = foodLogs.sumOf { it.calories }
    val totalProtein = foodLogs.sumOf { it.protein }
    val totalCarbs = foodLogs.sumOf { it.carbs }
    val totalFat = foodLogs.sumOf { it.fat }
    
    val targetCalories = profile?.targetCalories ?: 2000
    val targetProtein = profile?.targetProtein ?: 150
    val targetCarbs = profile?.targetCarbs ?: 200
    val targetFat = profile?.targetFat ?: 65
    val targetWaterMl = profile?.targetWaterMl ?: 2500

    val latestActivity = activityLogs.firstOrNull()
    val stepsWalked = latestActivity?.steps ?: 0
    val activeBurned = latestActivity?.activeCalories ?: 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // --- 1. Dynamic Calorie Progress Gauge ---
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Today's Energy Balance",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Consumed Cal Box
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "Intake",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                            Text(
                                "$totalCalories",
                                fontWeight = FontWeight.Black,
                                fontSize = 24.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("kcal", fontSize = 12.sp)
                        }

                        // Central Circular Progress Gauge
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(130.dp)
                        ) {
                            val fraction = if (targetCalories > 0) totalCalories.toFloat() / targetCalories else 0f
                            val animFraction by animateFloatAsState(targetValue = fraction.coerceIn(0f, 1f), animationSpec = tween(1000))
                            
                            val primaryColor = MaterialTheme.colorScheme.primary
                            val secondaryColor = MaterialTheme.colorScheme.outlineVariant

                            Canvas(modifier = Modifier.size(110.dp)) {
                                drawCircle(
                                    color = secondaryColor,
                                    style = Stroke(width = 12.dp.toPx())
                                )
                                drawArc(
                                    color = primaryColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * animFraction,
                                    useCenter = false,
                                    style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val remaining = targetCalories - totalCalories + activeBurned
                                Text(
                                    text = if (remaining >= 0) "$remaining" else "${-remaining}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (remaining >= 0) "left" else "over",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                        }

                        // Burned Cal Box
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "Burned",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                            Text(
                                "$activeBurned",
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = Color(0xFFFF9800) // orange activity color
                            )
                            Text("kcal", fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Goal limit: $targetCalories kcal | Step Sync: $stepsWalked",
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }

        // --- 2. Macro Targets Bar ---
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Macronutrient Distribution",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    MacroTrackRow("Protein", totalProtein, targetProtein.toDouble(), "g", Color(0xFF4CAF50))
                    Spacer(modifier = Modifier.height(10.dp))
                    MacroTrackRow("Carbs", totalCarbs, targetCarbs.toDouble(), "g", Color(0xFF2196F3))
                    Spacer(modifier = Modifier.height(10.dp))
                    MacroTrackRow("Fats", totalFat, targetFat.toDouble(), "g", Color(0xFFE91E63))
                }
            }
        }

        // --- 3. Water Intake Log (Preferred water is highlighted!) ---
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                val totalWaterMl = waterLogs.sumOf { it.amountMl }
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "Water Intake",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            // Preferred target highlight notice
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Target icon",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Preferred Target: $targetWaterMl ml",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "$totalWaterMl / $targetWaterMl ml",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = if (totalWaterMl >= targetWaterMl) "🎉 Target Target Met!" else "${targetWaterMl - totalWaterMl} ml left",
                                fontSize = 11.sp,
                                color = if (totalWaterMl >= targetWaterMl) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Custom Interactive Water Cup Visualization
                        WaterGlassVisualizer(
                            currentMl = totalWaterMl,
                            targetMl = targetWaterMl,
                            modifier = Modifier.size(height = 90.dp, width = 75.dp)
                        )

                        // Inline Water addition buttons
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onAddWater(250) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.testTag("add_water_250")
                                ) {
                                    Text("+250 ml")
                                }
                                Button(
                                    onClick = { onAddWater(500) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.testTag("add_water_500")
                                ) {
                                    Text("+500 ml")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onAddWater(750) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.testTag("add_water_750")
                                ) {
                                    Text("+750 ml")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val latestWater = waterLogs.firstOrNull()
                                        if (latestWater != null) onDeleteWater(latestWater)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    enabled = waterLogs.isNotEmpty()
                                ) {
                                    Text("Undo Log")
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 4. Today's Logging Feed ---
        item {
            Text(
                text = "Today's Logged Meals",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (foodLogs.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "No food logged",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "No meals logged today yet",
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Go to the AI Scanner tab to snap a quick photo!",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(foodLogs) { log ->
                FoodLogItem(log = log, onDelete = onDeleteFood)
            }
        }
    }
}

@Composable
fun MacroTrackRow(
    label: String,
    current: Double,
    target: Double,
    unit: String,
    color: Color
) {
    val progress = if (target > 0) (current / target).toFloat().coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(targetValue = progress, animationSpec = tween(800))
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "${String.format("%.1f", current)} / ${target.toInt()} $unit",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = animatedProgress,
            color = color,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
        )
    }
}

@Composable
fun FoodLogItem(log: FoodLog, onDelete: (FoodLog) -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("food_log_${log.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Drawn avatar/mock picture
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Food icon",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = log.foodName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = "${log.portionSize} | P: ${log.protein.toInt()}g, C: ${log.carbs.toInt()}g, F: ${log.fat.toInt()}g",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    "${log.calories} kcal",
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 15.sp
                )
                IconButton(
                    onClick = { onDelete(log) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun WaterGlassVisualizer(
    currentMl: Int,
    targetMl: Int,
    modifier: Modifier = Modifier
) {
    val fraction = if (targetMl > 0) currentMl.toFloat() / targetMl else 0f
    val fillPercentage = fraction.coerceIn(0f, 1f)
    val animFill by animateFloatAsState(targetValue = fillPercentage, animationSpec = tween(1200))

    val waterColor = Color(0xFF2196F3)
    val glassBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 1. Draw water inside
        val waterHeight = h * animFill
        if (waterHeight > 0) {
            val fillBrush = Brush.verticalGradient(
                colors = listOf(Color(0xFF90CAF9), waterColor)
            )
            // Left angled back: x from (0.1w) to (0.9w) at bottom (0.2 to 0.8)
            val path = androidx.compose.ui.graphics.Path().apply {
                val ptStartX = w * 0.15f + (w * 0.05f * (1f - animFill))
                val ptEndX = w * 0.85f - (w * 0.05f * (1f - animFill))
                moveTo(ptStartX, h - waterHeight)
                lineTo(ptEndX, h - waterHeight)
                lineTo(w * 0.8f, h - 4.dp.toPx())
                lineTo(w * 0.2f, h - 4.dp.toPx())
                close()
            }
            drawPath(path = path, brush = fillBrush)
        }

        // 2. Draw glass outline (trapezoid-like, wider at top)
        val glassPath = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.15f, 4.dp.toPx())
            lineTo(w * 0.18f, h - 4.dp.toPx())
            lineTo(w * 0.82f, h - 4.dp.toPx())
            lineTo(w * 0.85f, 4.dp.toPx())
        }
        drawPath(
            path = glassPath,
            color = glassBorderColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        
        // Minor glass markings
        drawLine(
            color = glassBorderColor.copy(alpha = 0.3f),
            start = Offset(w * 0.17f, h * 0.33f),
            end = Offset(w * 0.3f, h * 0.33f),
            strokeWidth = 2.dp.toPx()
        )
        drawLine(
            color = glassBorderColor.copy(alpha = 0.3f),
            start = Offset(w * 0.18f, h * 0.66f),
            end = Offset(w * 0.3f, h * 0.66f),
            strokeWidth = 2.dp.toPx()
        )
    }
}


// ==========================================
// 2. AI SCANNER / TRACKER TAB
// ==========================================

data class FoodPreset(val name: String, val calories: Int, val protein: Double, val carbs: Double, val fat: Double, val portion: String)

@Composable
fun ScannerTabContent(
    isAnalyzing: Boolean,
    onAnalyzeImage: (String) -> Unit,
    onAddManualFood: (String, Int, Double, Double, Double, String) -> Unit
) {
    var isManualEntry by remember { mutableStateOf(false) }

    // Preset dishes for instant testing on container-based emulator environment!
    val presets = remember {
        listOf(
            FoodPreset("Grilled Salmon Poke Bowl", 520, 38.0, 48.0, 18.0, "1 bowl (350g)"),
            FoodPreset("Avocado & Egg Sourdough Toast", 310, 14.5, 28.0, 15.5, "2 slices"),
            FoodPreset("Classic Beef Cheeseburger", 680, 35.0, 52.0, 31.0, "1 burger")
        )
    }

    // Manual Food Form variables
    var manualName by remember { mutableStateOf("") }
    var manualCalories by remember { mutableStateOf("") }
    var manualProtein by remember { mutableStateOf("") }
    var manualCarbs by remember { mutableStateOf("") }
    var manualFat by remember { mutableStateOf("") }
    var manualPortion by remember { mutableStateOf("1 portion") }

    val context = LocalContext.current

    // Media Picker launcher to allow actual gallery uploads!
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                if (bitmap != null) {
                    val convertedBase64 = compressAndConvertBitmapToBase64(bitmap)
                    onAnalyzeImage(convertedBase64)
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to load image files.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Mode Selector Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (!isManualEntry) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { isManualEntry = false }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "AI Lens Scanner",
                    fontWeight = FontWeight.Bold,
                    color = if (!isManualEntry) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isManualEntry) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { isManualEntry = true }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Manual Entry",
                    fontWeight = FontWeight.Bold,
                    color = if (isManualEntry) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isAnalyzing) {
            Card(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(60.dp))
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        "Scanning Food Image...",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "Gemini is analyzing macronutrients and portion sizing instantly.",
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        } else if (!isManualEntry) {
            // --- PHOTO SCANNING EXPERIENCE ---
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    // Simulated camera lens preview screen
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search view finder",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "AI Scanner Viewfinder",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Simulate capture by selecting a preset dish below, or upload a real photo.",
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }

                    // Framing reticle overlays
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .drawBehind {
                                val size = 30.dp.toPx()
                                val stroke = 4.dp.toPx()
                                val color = Color.White.copy(alpha = 0.8f)
                                // Top-Left corner
                                drawLine(color, Offset(0f, 0f), Offset(size, 0f), stroke)
                                drawLine(color, Offset(0f, 0f), Offset(0f, size), stroke)
                                // Top-Right corner
                                drawLine(color, Offset(this.size.width, 0f), Offset(this.size.width - size, 0f), stroke)
                                drawLine(color, Offset(this.size.width, 0f), Offset(this.size.width, size), stroke)
                                // Bottom-Left corner
                                drawLine(color, Offset(0f, this.size.height), Offset(size, this.size.height), stroke)
                                drawLine(color, Offset(0f, this.size.height), Offset(0f, this.size.height - size), stroke)
                                // Bottom-Right corner
                                drawLine(color, Offset(this.size.width, this.size.height), Offset(this.size.width - size, this.size.height), stroke)
                                drawLine(color, Offset(this.size.width, this.size.height), Offset(this.size.width, this.size.height - size), stroke)
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Trigger actual Local Image Upload
            Button(
                onClick = { imagePickerLauncher.launch("image/*") },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("upload_real_photo_btn")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Upload Photo from Gallery for Real AI Scan")
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Interactive Presets for Simulator
            Text(
                "Simulated Snapshot Presets",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.Start)
            )
            Text(
                "Draws a real canvas bitmap and sends base64 to Gemini instantly!",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(12.dp))

            presets.forEach { preset ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable {
                            val simulatedBase64 = generateFoodBitmapBase64(preset.name)
                            onAnalyzeImage(simulatedBase64)
                        },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                "Macro estimate: P: ${preset.protein}g, C: ${preset.carbs}g, F: ${preset.fat}g",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Trigger simulation",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        } else {
            // --- MANUAL MEAL ENTRY FORM ---
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Log Meal Manually",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = manualName,
                        onValueChange = { manualName = it },
                        label = { Text("Food Name (e.g., Avocado Roast)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_food_name"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = manualCalories,
                        onValueChange = { manualCalories = it },
                        label = { Text("Calories (kcal)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_food_calories"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = manualProtein,
                            onValueChange = { manualProtein = it },
                            label = { Text("Protein (g)") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_food_protein"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = manualCarbs,
                            onValueChange = { manualCarbs = it },
                            label = { Text("Carbs (g)") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_food_carbs"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = manualFat,
                            onValueChange = { manualFat = it },
                            label = { Text("Fats (g)") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_food_fat"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = manualPortion,
                        onValueChange = { manualPortion = it },
                        label = { Text("Portion Size (e.g., 2 slices)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            if (manualName.isBlank() || manualCalories.isBlank()) {
                                Toast.makeText(context, "Please fill in Name and Calories at least.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val kcal = manualCalories.toIntOrNull() ?: 0
                            val p = manualProtein.toDoubleOrNull() ?: 0.0
                            val c = manualCarbs.toDoubleOrNull() ?: 0.0
                            val f = manualFat.toDoubleOrNull() ?: 0.0

                            onAddManualFood(manualName, kcal, p, c, f, manualPortion)
                            // reset
                            manualName = ""
                            manualCalories = ""
                            manualProtein = ""
                            manualCarbs = ""
                            manualFat = ""
                            manualPortion = "1 portion"
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_manual_food_btn")
                    ) {
                        Text("Log Food Instantly")
                    }
                }
            }
        }
    }
}

/**
 * Programmatic base64 food canvas drawer to support flawless direct live Gemini Vision REST testing!
 */
fun generateFoodBitmapBase64(foodPresetName: String): String {
    val bitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = android.graphics.Paint()

    paint.color = android.graphics.Color.WHITE
    canvas.drawRect(0f, 0f, 120f, 120f, paint)

    when (foodPresetName) {
        "Grilled Salmon Poke Bowl" -> {
            // Salmon meat color
            paint.color = android.graphics.Color.rgb(250, 128, 114)
            canvas.drawRect(15f, 15f, 55f, 55f, paint)
            // Avocado color
            paint.color = android.graphics.Color.rgb(107, 142, 35)
            canvas.drawCircle(85f, 40f, 25f, paint)
            // Sesame base rice
            paint.color = android.graphics.Color.rgb(220, 220, 220)
            canvas.drawRoundRect(20f, 75f, 100f, 105f, 8f, 8f, paint)
        }
        "Classic Beef Cheeseburger" -> {
            // Brown buns and meat burger layers
            paint.color = android.graphics.Color.rgb(139, 69, 19)
            canvas.drawRoundRect(15f, 48f, 105f, 72f, 8f, 8f, paint) // patty
            paint.color = android.graphics.Color.rgb(255, 215, 0)
            canvas.drawRect(20f, 42f, 100f, 48f, paint) // cheese
            paint.color = android.graphics.Color.rgb(222, 184, 135)
            canvas.drawRoundRect(10f, 10f, 110f, 38f, 12f, 12f, paint) // top bun
            canvas.drawRoundRect(10f, 72f, 110f, 95f, 8f, 8f, paint) // bottom bun
        }
        else -> {
            // Avocado scrambled egg Toast
            paint.color = android.graphics.Color.rgb(160, 82, 45) // toast
            canvas.drawRoundRect(20f, 25f, 100f, 100f, 10f, 10f, paint)
            paint.color = android.graphics.Color.rgb(124, 252, 0) // avo
            canvas.drawCircle(60f, 62f, 28f, paint)
            paint.color = android.graphics.Color.rgb(255, 215, 0) // yolk
            canvas.drawCircle(60f, 62f, 12f, paint)
        }
    }

    val outputStream = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
    return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
}

/**
 * Compressor method to handle custom uploaded photos securely.
 */
fun compressAndConvertBitmapToBase64(bitmap: Bitmap): String {
    // scale to a max resolution suitable for API without exceeding context limits (e.g. 512 max width)
    val width = bitmap.width
    val height = bitmap.height
    val minDimension = 512
    val scaledBitmap = if (width > minDimension || height > minDimension) {
        val scale = minDimension.toFloat() / Math.max(width, height)
        Bitmap.createScaledBitmap(bitmap, (width * scale).toInt(), (height * scale).toInt(), true)
    } else {
        bitmap
    }
    val outputStream = ByteArrayOutputStream()
    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 75, outputStream)
    return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
}


// ==========================================
// 3. MEAL RECOMMENDATIONS TAB
// ==========================================

@Composable
fun MealPlannerTabContent(
    profile: UserProfile?,
    mealRecommendations: List<MealRecommendation>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    var expandedMealId by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Dynamic Meal Planning",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Goal-optimized diets for ${profile?.activeGoal ?: "Weight Loss"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                modifier = Modifier.testTag("refresh_meal_plan_btn")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh plan",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (mealRecommendations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No recommended schedules found.")
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = onRefresh) {
                        Text("Rebuild meal schedule plan")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(mealRecommendations) { meal ->
                    MealPlanCard(
                        meal = meal,
                        isExpanded = expandedMealId == meal.id,
                        onToggleExpand = {
                            expandedMealId = if (expandedMealId == meal.id) null else meal.id
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun MealPlanCard(
    meal: MealRecommendation,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleExpand() }
            .testTag("meal_rec_item_${meal.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = meal.mealType,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = meal.mealName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.widthIn(max = 160.dp)
                    )
                }

                Text(
                    "${meal.calories} kcal",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick display of macros
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MacroLabelValue(label = "Protein", value = "${meal.protein}g")
                MacroLabelValue(label = "Carbs", value = "${meal.carbs}g")
                MacroLabelValue(label = "Fat", value = "${meal.fat}g")
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        "Recipe Sizing & Directions:",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = meal.instructions,
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
fun MacroLabelValue(label: String, value: String) {
    Row {
        Text("$label: ", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
        Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}


// ==========================================
// 4. WEARABLE DEVICES TAB
// ==========================================

data class ActivitySimulatorPreset(val deviceName: String, val stepsToAdd: Int, val activeKcal: Int)

@Composable
fun WearablesTabContent(
    activityLogs: List<ActivityLog>,
    onSyncActivity: (Int, Int, String) -> Unit
) {
    var primaryDeviceSelected by remember { mutableStateOf("Fitbit Charge 6") }

    val mockDevices = listOf("Fitbit Charge 6", "Apple Watch Series 9", "Garmin Instinct 2", "Samsung Galaxy Watch Ultra")

    val latestLog = activityLogs.firstOrNull()

    var manualSteps by remember { mutableStateOf("8000") }
    var manualKcal by remember { mutableStateOf("320") }

    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            "Wearable Device Hub",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            "Synchronize steps, pulse, and burned calories dynamically from health devices",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // --- Current Sync Dashboard Card ---
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Sync",
                            tint = Color(0xFFE91E63),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Device Sync Status",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = if (latestLog != null) "Connected" else "No Connection",
                        color = if (latestLog != null) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(text = "Synced Steps", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${latestLog?.steps ?: 0}",
                            fontWeight = FontWeight.Black,
                            fontSize = 24.sp
                        )
                    }
                    Column {
                        Text(text = "Active Burned", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${latestLog?.activeCalories ?: 0} kcal",
                            fontWeight = FontWeight.Black,
                            fontSize = 24.sp,
                            color = Color(0xFFFF5722)
                        )
                    }
                    Column {
                        Text(text = "Source Device", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = latestLog?.deviceName ?: "None synced",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // --- Simulated Devices Selection List ---
        Text(
            "Select Connected Device",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))

        mockDevices.forEach { dev ->
            val isSelected = primaryDeviceSelected == dev
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { primaryDeviceSelected = dev }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        dev,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            tint = MaterialTheme.colorScheme.primary,
                            contentDescription = "selected"
                        )
                    } else {
                        Text("Connect", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // --- Wearable Activity Simulator Fields ---
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Simulate Wearable Activity Update",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "Emulator doesn't support physical Bluetooth sync. Test the core metrics sync loop instantly below:",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = manualSteps,
                    onValueChange = { manualSteps = it },
                    label = { Text("Steps Walked Today") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_steps_input"),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = manualKcal,
                    onValueChange = { manualKcal = it },
                    label = { Text("Active Calorie Burn (kcal)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_kcal_input"),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        val st = manualSteps.toIntOrNull() ?: 0
                        val kc = manualKcal.toIntOrNull() ?: 0
                        onSyncActivity(st, kc, primaryDeviceSelected)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sync_submit_btn")
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Synchronize Dynamic Wearable Info")
                }
            }
        }
    }
}


// ==========================================
// 5. PROFILE & COACH INSIGHTS TAB
// ==========================================

@Composable
fun ProfileTabContent(
    profile: UserProfile?,
    personalizedInsight: String,
    isRefreshingInsight: Boolean,
    onSaveProfile: (UserProfile) -> Unit,
    onRefreshInsights: () -> Unit
) {
    val goals = listOf("Weight Loss", "Muscle Gain", "Maintain Health")
    var nameInput by remember { mutableStateOf(profile?.name ?: "Alex") }
    var caloriesInput by remember { mutableStateOf(profile?.targetCalories?.toString() ?: "1800") }
    var proteinInput by remember { mutableStateOf(profile?.targetProtein?.toString() ?: "135") }
    var carbsInput by remember { mutableStateOf(profile?.targetCarbs?.toString() ?: "180") }
    var fatInput by remember { mutableStateOf(profile?.targetFat?.toString() ?: "60") }
    var waterInput by remember { mutableStateOf(profile?.targetWaterMl?.toString() ?: "2500") }
    var selectedGoal by remember { mutableStateOf(profile?.activeGoal ?: "Weight Loss") }

    LaunchedEffect(profile) {
        profile?.let {
            nameInput = it.name
            caloriesInput = it.targetCalories.toString()
            proteinInput = it.targetProtein.toString()
            carbsInput = it.targetCarbs.toString()
            fatInput = it.targetFat.toString()
            waterInput = it.targetWaterMl.toString()
            selectedGoal = it.activeGoal
        }
    }

    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // --- Gemini AI Coach Insights Card ---
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Coach insights symbol",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "AI Personal Coach",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    IconButton(
                        onClick = onRefreshInsights,
                        enabled = !isRefreshingInsight,
                        modifier = Modifier.testTag("refresh_ai_insights_btn")
                    ) {
                        if (isRefreshingInsight) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh reports",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = personalizedInsight,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    lineHeight = 20.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- Settings / Goals configuration Header ---
        Text(
            "Profile Targets",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            "Customize the body metrics and dynamic macronutrient limits",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("User Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "Dynamic Goal Category",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    goals.forEach { goal ->
                        val isSelected = selectedGoal == goal
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable { selectedGoal = goal }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = goal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = caloriesInput,
                        onValueChange = { caloriesInput = it },
                        label = { Text("Calories (kcal)") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("target_calories_input"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = waterInput,
                        onValueChange = { waterInput = it },
                        label = { Text("Water (ml)") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("target_water_input"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proteinInput,
                        onValueChange = { proteinInput = it },
                        label = { Text("Protein (g)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = carbsInput,
                        onValueChange = { carbsInput = it },
                        label = { Text("Carbs (g)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = fatInput,
                        onValueChange = { fatInput = it },
                        label = { Text("Fat (g)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        val calories = caloriesInput.toIntOrNull() ?: 1800
                        val protein = proteinInput.toIntOrNull() ?: 135
                        val carbs = carbsInput.toIntOrNull() ?: 180
                        val fat = fatInput.toIntOrNull() ?: 60
                        val water = waterInput.toIntOrNull() ?: 2500

                        onSaveProfile(
                            UserProfile(
                                id = 1,
                                name = nameInput,
                                activeGoal = selectedGoal,
                                targetCalories = calories,
                                targetProtein = protein,
                                targetCarbs = carbs,
                                targetFat = fat,
                                targetWaterMl = water
                            )
                        )
                        Toast.makeText(context, "Saved profile parameters successfully!", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_profile_settings_btn")
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Active Profile Parameters")
                }
            }
        }
    }
}
