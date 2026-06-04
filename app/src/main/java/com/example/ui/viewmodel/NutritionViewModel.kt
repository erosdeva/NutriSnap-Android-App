package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.api.FoodAnalysisResult
import com.example.data.api.GeminiClient
import com.example.data.database.ActivityLog
import com.example.data.database.FoodLog
import com.example.data.database.MealRecommendation
import com.example.data.database.UserProfile
import com.example.data.database.WaterLog
import com.example.data.repository.NutritionRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class NutritionViewModel(private val repository: NutritionRepository) : ViewModel() {

    private val TAG = "NutritionViewModel"

    // --- Observable States ---
    
    val userProfile: StateFlow<UserProfile?> = repository.userProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val foodLogs: StateFlow<List<FoodLog>> = repository.allFoodLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val waterLogs: StateFlow<List<WaterLog>> = repository.allWaterLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activityLogs: StateFlow<List<ActivityLog>> = repository.allActivityLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mealRecommendations: StateFlow<List<MealRecommendation>> = repository.allRecommendations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _isRefreshingRecs = MutableStateFlow(false)
    val isRefreshingRecs: StateFlow<Boolean> = _isRefreshingRecs.asStateFlow()

    private val _personalizedInsight = MutableStateFlow("Tap 'Refresh Insights' to dynamically analyze today's profile using Gemini AI.")
    val personalizedInsight: StateFlow<String> = _personalizedInsight.asStateFlow()

    private val _isRefreshingInsight = MutableStateFlow(false)
    val isRefreshingInsight: StateFlow<Boolean> = _isRefreshingInsight.asStateFlow()

    init {
        viewModelScope.launch {
            repository.checkAndInitializeDefaultProfile()
            // Pull first recommendation plan automatically if empty
            if (repository.allRecommendations.first().isEmpty()) {
                refreshMealRecommendations()
            }
            refreshInsights()
        }
    }

    // --- Methods / Actions ---

    fun addManualFood(name: String, calories: Int, p: Double, c: Double, f: Double, portion: String) {
        viewModelScope.launch {
            repository.addFoodLog(
                FoodLog(
                    foodName = name,
                    calories = calories,
                    protein = p,
                    carbs = c,
                    fat = f,
                    portionSize = portion
                )
            )
            refreshInsights()
        }
    }

    fun deleteFood(log: FoodLog) {
        viewModelScope.launch {
            repository.removeFoodLog(log)
            refreshInsights()
        }
    }

    fun addWater(amountMl: Int) {
        viewModelScope.launch {
            repository.addWaterLog(amountMl)
            refreshInsights()
        }
    }

    fun deleteWater(log: WaterLog) {
        viewModelScope.launch {
            repository.removeWaterLog(log)
            refreshInsights()
        }
    }

    fun updateProfile(profile: UserProfile) {
        viewModelScope.launch {
            repository.saveUserProfile(profile)
            refreshInsights()
            refreshMealRecommendations()
        }
    }

    fun syncActivity(steps: Int, activeKcal: Int, device: String) {
        viewModelScope.launch {
            repository.addActivityLog(steps, activeKcal, device)
            refreshInsights()
        }
    }

    fun refreshMealRecommendations() {
        viewModelScope.launch {
            val profile = userProfile.value ?: return@launch
            _isRefreshingRecs.value = true
            try {
                repository.fetchAndSaveMealRecommendations(profile)
            } catch (e: Exception) {
                Log.e(TAG, "Failed recommending meals: ${e.message}")
            } finally {
                _isRefreshingRecs.value = false
            }
        }
    }

    fun refreshInsights() {
        viewModelScope.launch {
            val profile = userProfile.value ?: return@launch
            _isRefreshingInsight.value = true
            try {
                val latestActivity = repository.allActivityLogs.first().firstOrNull()
                val currentFoods = foodLogs.value
                val currentWater = waterLogs.value
                val insight = repository.getPersonalizedInsight(profile, currentFoods, currentWater, latestActivity)
                _personalizedInsight.value = insight
            } catch (e: Exception) {
                _personalizedInsight.value = "💡 Tip: Make sure to consume lean protein and hit your steps to keep your progress on track!"
            } finally {
                _isRefreshingInsight.value = false
            }
        }
    }

    /**
     * Integrates Gemini scanning of food base64 bitmap string.
     */
    fun analyzeScannedFoodImage(bitmapBase64: String, onCompleted: (FoodAnalysisResult?) -> Unit) {
        viewModelScope.launch {
            _isAnalyzing.value = true
            try {
                val result = GeminiClient.analyzeFoodImage(bitmapBase64)
                if (result != null) {
                    // Automatically add the food log upon successful analysis
                    repository.addFoodLog(
                        FoodLog(
                            foodName = result.foodName,
                            calories = result.calories,
                            protein = result.protein,
                            carbs = result.carbs,
                            fat = result.fat,
                            portionSize = result.portionSize
                        )
                    )
                    refreshInsights()
                }
                onCompleted(result)
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis crashed: ${e.message}")
                onCompleted(null)
            } finally {
                _isAnalyzing.value = false
            }
        }
    }
}

class NutritionViewModelFactory(private val repository: NutritionRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(NutritionViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return NutritionViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
