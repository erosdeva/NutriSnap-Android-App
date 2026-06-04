package com.example.data.repository

import com.example.data.api.GeminiClient
import com.example.data.api.MealRecommendationItem
import com.example.data.database.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class NutritionRepository(private val database: AppDatabase) {

    private val userProfileDao = database.userProfileDao()
    private val foodLogDao = database.foodLogDao()
    private val waterLogDao = database.waterLogDao()
    private val activityLogDao = database.activityLogDao()
    private val mealRecommendationDao = database.mealRecommendationDao()

    val userProfile: Flow<UserProfile?> = userProfileDao.getUserProfile()
    val allFoodLogs: Flow<List<FoodLog>> = foodLogDao.getAllFoodLogs()
    val allWaterLogs: Flow<List<WaterLog>> = waterLogDao.getAllWaterLogs()
    val allActivityLogs: Flow<List<ActivityLog>> = activityLogDao.getAllActivityLogs()
    val allRecommendations: Flow<List<MealRecommendation>> = mealRecommendationDao.getAllRecommendations()

    /**
     * Initializes a default user profile if one does not exist.
     */
    suspend fun checkAndInitializeDefaultProfile() = withContext(Dispatchers.IO) {
        val current = userProfile.first()
        if (current == null) {
            val defaultProfile = UserProfile(
                id = 1,
                name = "Alex",
                activeGoal = "Weight Loss",
                targetCalories = 1800,
                targetProtein = 135,
                targetCarbs = 180,
                targetFat = 60,
                targetWaterMl = 2500
            )
            userProfileDao.insertOrUpdateUserProfile(defaultProfile)
            
            // Insert some default historical data to make the initial experience rich!
            initializeMockHistory()
        }
    }

    private suspend fun initializeMockHistory() {
        val now = System.currentTimeMillis()
        val oneHour = 3600000L
        val oneDay = 86400000L

        // Past logs
        foodLogDao.insertFoodLog(
            FoodLog(
                foodName = "Grilled Chicken Salad",
                calories = 380,
                protein = 32.0,
                carbs = 12.0,
                fat = 14.5,
                timestamp = now - 4 * oneHour,
                portionSize = "1 large bowl"
            )
        )
        foodLogDao.insertFoodLog(
            FoodLog(
                foodName = "Oatmeal with Honey & Banana",
                calories = 290,
                protein = 8.0,
                carbs = 58.0,
                fat = 4.5,
                timestamp = now - 10 * oneHour,
                portionSize = "1 bowl (150g)"
            )
        )

        // Mock water intake
        waterLogDao.insertWaterLog(WaterLog(amountMl = 250, timestamp = now - 9 * oneHour))
        waterLogDao.insertWaterLog(WaterLog(amountMl = 500, timestamp = now - 6 * oneHour))
        waterLogDao.insertWaterLog(WaterLog(amountMl = 500, timestamp = now - 3 * oneHour))
        waterLogDao.insertWaterLog(WaterLog(amountMl = 250, timestamp = now - oneHour))

        // Mock synchronized wear activity
        activityLogDao.insertActivityLog(
            ActivityLog(
                steps = 6420,
                activeCalories = 245,
                deviceName = "Fitbit Charge 6",
                timestamp = now - 30 * 60000 // 30 mins ago
            )
        )
    }

    suspend fun saveUserProfile(profile: UserProfile) = withContext(Dispatchers.IO) {
        userProfileDao.insertOrUpdateUserProfile(profile)
    }

    suspend fun addFoodLog(log: FoodLog) = withContext(Dispatchers.IO) {
        foodLogDao.insertFoodLog(log)
    }

    suspend fun removeFoodLog(log: FoodLog) = withContext(Dispatchers.IO) {
        foodLogDao.deleteFoodLog(log)
    }

    suspend fun addWaterLog(amountMl: Int) = withContext(Dispatchers.IO) {
        waterLogDao.insertWaterLog(WaterLog(amountMl = amountMl))
    }

    suspend fun removeWaterLog(log: WaterLog) = withContext(Dispatchers.IO) {
        waterLogDao.deleteWaterLog(log)
    }

    suspend fun addActivityLog(steps: Int, activeCalories: Int, device: String) = withContext(Dispatchers.IO) {
        activityLogDao.insertActivityLog(
            ActivityLog(steps = steps, activeCalories = activeCalories, deviceName = device)
        )
    }

    /**
     * Generates meal plan recommendations from Gemini AI, and saves them to local db.
     */
    suspend fun fetchAndSaveMealRecommendations(profile: UserProfile): Boolean = withContext(Dispatchers.IO) {
        val todayLogs = foodLogDao.getAllFoodLogs().first() // or filter today if needed, simple first works as context
        val logsSummary = todayLogs.joinToString { "${it.foodName} (${it.calories} kcal)" }
        
        val items: List<MealRecommendationItem>? = GeminiClient.getMealRecommendations(
            userGoal = profile.activeGoal,
            logsSummary = if (logsSummary.isEmpty()) "None logged yet." else logsSummary
        )

        if (items != null) {
            mealRecommendationDao.clearRecommendations()
            val entities = items.map {
                MealRecommendation(
                    mealName = it.mealName,
                    mealType = it.mealType,
                    calories = it.calories,
                    protein = it.protein,
                    carbs = it.carbs,
                    fat = it.fat,
                    instructions = it.instructions
                )
            }
            mealRecommendationDao.insertRecommendations(entities)
            true
        } else {
            // If failed to fetch (e.g. no internet/no API key), create fallback recommendations
            createFallbackRecommendations(profile)
            false
        }
    }

    private suspend fun createFallbackRecommendations(profile: UserProfile) {
        mealRecommendationDao.clearRecommendations()
        val suffix = if (profile.activeGoal == "Weight Loss") "deficit" else "surplus"
        val breakfast = MealRecommendation(
            mealName = "High-Protein Scrambled Eggs",
            mealType = "Breakfast",
            calories = 320,
            protein = 24,
            carbs = 4,
            fat = 22,
            instructions = "Whisk 3 eggs with a splash of almond milk. Scramble with 50g spinach and 1 tsp olive oil. Serve with cherry tomatoes."
        )
        val lunch = MealRecommendation(
            mealName = "Quinoa Tender Chicken Bowl",
            mealType = "Lunch",
            calories = 540,
            protein = 42,
            carbs = 55,
            fat = 12,
            instructions = "Combine 150g cooked quinoa, 120g grilled chicken breast, 1/2 sliced cucumber, 100g broccoli, and 1 tbsp light sesame vinaigrette."
        )
        val dinner = MealRecommendation(
            mealName = "Salmon & Asparagus Roast",
            mealType = "Dinner",
            calories = 490,
            protein = 38,
            carbs = 10,
            fat = 32,
            instructions = "Bake 150g salmon fillet at 200C for 15 mins with salt, pepper, and lemon juice. Roast with 10 asparagus spears alongside."
        )
        mealRecommendationDao.insertRecommendations(listOf(breakfast, lunch, dinner))
    }

    /**
     * Request a personalized health insight based on active goals, daily progress metrics, and synced devices.
     */
    suspend fun getPersonalizedInsight(
        profile: UserProfile, 
        foods: List<FoodLog>, 
        waterLogs: List<WaterLog>, 
        activity: ActivityLog?
    ): String = withContext(Dispatchers.IO) {
        val totalCalories = foods.sumOf { it.calories }
        val totalProtein = foods.sumOf { it.protein }
        val totalCarbs = foods.sumOf { it.carbs }
        val totalFat = foods.sumOf { it.fat }
        val totalWater = waterLogs.sumOf { it.amountMl }
        val todaySteps = activity?.steps ?: 0
        val activeKcal = activity?.activeCalories ?: 0

        val nutritionStr = "Total Cal: $totalCalories kcal/${profile.targetCalories} target (P: ${totalProtein}g, C: ${totalCarbs}g, F: ${totalFat}g)"
        val waterStr = "$totalWater ml / ${profile.targetWaterMl} ml preferred target"
        val wearStr = "Activity: $todaySteps steps, $activeKcal active kcal burned via ${activity?.deviceName ?: "No device"}."

        GeminiClient.generateHealthInsights(
            userGoal = profile.activeGoal,
            nutritionTodayStr = nutritionStr,
            waterLogStr = waterStr,
            activityStr = wearStr
        )
    }
}
