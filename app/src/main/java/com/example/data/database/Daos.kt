package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    fun getUserProfile(): Flow<UserProfile?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateUserProfile(profile: UserProfile)
}

@Dao
interface FoodLogDao {
    @Query("SELECT * FROM food_logs ORDER BY timestamp DESC")
    fun getAllFoodLogs(): Flow<List<FoodLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodLog(log: FoodLog)

    @Delete
    suspend fun deleteFoodLog(log: FoodLog)

    @Query("SELECT * FROM food_logs WHERE timestamp BETWEEN :startMs AND :endMs ORDER BY timestamp DESC")
    fun getFoodLogsBetween(startMs: Long, endMs: Long): Flow<List<FoodLog>>
}

@Dao
interface WaterLogDao {
    @Query("SELECT * FROM water_logs ORDER BY timestamp DESC")
    fun getAllWaterLogs(): Flow<List<WaterLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaterLog(log: WaterLog)

    @Delete
    suspend fun deleteWaterLog(log: WaterLog)

    @Query("SELECT * FROM water_logs WHERE timestamp BETWEEN :startMs AND :endMs ORDER BY timestamp DESC")
    fun getWaterLogsBetween(startMs: Long, endMs: Long): Flow<List<WaterLog>>
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC")
    fun getAllActivityLogs(): Flow<List<ActivityLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityLog(log: ActivityLog)

    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC LIMIT 1")
    fun getLatestActivityLog(): Flow<ActivityLog?>
}

@Dao
interface MealRecommendationDao {
    @Query("SELECT * FROM meal_recommendations ORDER BY timestamp DESC")
    fun getAllRecommendations(): Flow<List<MealRecommendation>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecommendations(recs: List<MealRecommendation>)

    @Query("DELETE FROM meal_recommendations")
    suspend fun clearRecommendations()
}
