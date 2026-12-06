package com.mert.paticat.data.local

import com.mert.paticat.data.local.entity.CatEntity
import com.mert.paticat.data.local.entity.DailyStatsEntity
import com.mert.paticat.data.local.entity.UserProfileEntity
import com.mert.paticat.data.local.entity.WalkSessionEntity
import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.model.DailyStats
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.model.WalkSession
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

// Date helpers
fun LocalDate.toDbString(): String = this.format(dateFormatter)
fun String.toLocalDate(): LocalDate = LocalDate.parse(this, dateFormatter)

// Cat Mappers
fun CatEntity.toDomain(): Cat = Cat(
    id = id,
    name = name,
    hunger = hunger,
    mood = mood,
    coins = coins,
    lastUpdated = lastUpdated,
    lastInteractionTime = lastInteractionTime,
    playTokens = playTokens,
    equippedHatId = equippedHatId,
    equippedCollarId = equippedCollarId,
    equippedSceneId = equippedSceneId
)

fun Cat.toEntity(): CatEntity = CatEntity(
    id = id,
    name = name,
    hunger = hunger,
    mood = mood,
    coins = coins,
    lastUpdated = lastUpdated,
    lastInteractionTime = lastInteractionTime,
    playTokens = playTokens,
    equippedHatId = equippedHatId,
    equippedCollarId = equippedCollarId,
    equippedSceneId = equippedSceneId
)

// WalkSession Mappers
fun WalkSessionEntity.toDomain(): WalkSession = WalkSession(
    id = id,
    date = date.toLocalDate(),
    startTime = startTime,
    endTime = endTime,
    durationSec = durationSec,
    targetDurationMin = targetDurationMin,
    steps = steps,
    distanceKm = distanceKm,
    calories = calories,
    avgCadence = avgCadence,
    briskSeconds = briskSeconds,
    coinsEarned = coinsEarned,
    tokensEarned = tokensEarned
)

fun WalkSession.toEntity(): WalkSessionEntity = WalkSessionEntity(
    id = id,
    date = date.toDbString(),
    startTime = startTime,
    endTime = endTime,
    durationSec = durationSec,
    targetDurationMin = targetDurationMin,
    steps = steps,
    distanceKm = distanceKm,
    calories = calories,
    avgCadence = avgCadence,
    briskSeconds = briskSeconds,
    coinsEarned = coinsEarned,
    tokensEarned = tokensEarned
)

// DailyStats Mappers
fun DailyStatsEntity.toDomain(): DailyStats = DailyStats(
    date = date.toLocalDate(),
    steps = steps,
    caloriesBurned = caloriesBurned,
    distanceKm = if (distanceKm > 0.0) distanceKm else (steps * 0.75) / 1000.0,
    activeMinutes = activeMinutes
)

fun DailyStats.toEntity(): DailyStatsEntity = DailyStatsEntity(
    date = date.toDbString(),
    steps = steps,
    caloriesBurned = caloriesBurned,
    distanceKm = distanceKm,
    activeMinutes = activeMinutes,
    lastSyncTime = System.currentTimeMillis()
)

// UserProfile Mappers
fun UserProfileEntity.toDomain(): UserProfile = UserProfile(
    id = id,
    name = name,
    gender = gender,
    weight = weight,
    dailyStepGoal = dailyStepGoal,
    currentStreak = currentStreak,
    longestStreak = longestStreak
)

fun UserProfile.toEntity(): UserProfileEntity = UserProfileEntity(
    id = id,
    name = name,
    gender = gender,
    weight = weight,
    dailyStepGoal = dailyStepGoal,
    currentStreak = currentStreak,
    longestStreak = longestStreak
)
