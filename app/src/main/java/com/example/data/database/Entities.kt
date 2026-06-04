package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Int = 1,
    val name: String = "Alex",
    val activeGoal: String = "Weight Loss", // "Weight Loss", "Muscle Gain", "Maintain Health"
    val targetCalories: Int = 1800,
    val targetProtein: Int = 135, // in grams
    val targetCarbs: Int = 180,   // in grams
    val targetFat: Int = 60,      // in grams
    val targetWaterMl: Int = 2500 // preferred water intake (e.g., 2500 ml)
)

@Entity(tableName = "food_logs")
data class FoodLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val foodName: String,
    val calories: Int,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val imageUri: String? = null, // URI or base64 data
    val portionSize: String = "1 portion"
)

@Entity(tableName = "water_logs")
data class WaterLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val amountMl: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "activity_logs")
data class ActivityLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val steps: Int,
    val activeCalories: Int,
    val deviceName: String, // "Fitbit Charge 6", "Garmin Instinct", "Apple Watch"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "meal_recommendations")
data class MealRecommendation(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val mealName: String,
    val mealType: String, // "Breakfast", "Lunch", "Dinner", "Snack"
    val calories: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int,
    val instructions: String,
    val timestamp: Long = System.currentTimeMillis()
)
