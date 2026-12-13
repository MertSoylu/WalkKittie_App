package com.mert.paticat.data.repository

import android.content.Context
import com.mert.paticat.data.local.dao.CatDao
import com.mert.paticat.data.local.dao.EconomyEventDao
import com.mert.paticat.data.local.entity.EconomyEventEntity
import com.mert.paticat.data.local.toDbString
import com.mert.paticat.data.local.toDomain
import com.mert.paticat.data.local.toEntity
import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.model.CosmeticCategory
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.widget.WidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cat state, gold and care actions.
 * Decay is pure domain logic ([Cat.decayedAt]); this class only persists it.
 */
@Singleton
class CatRepositoryImpl @Inject constructor(
    private val catDao: CatDao,
    private val economyEventDao: EconomyEventDao,
    @ApplicationContext private val context: Context
) : CatRepository {

    /** Serializes gold changes so balance read-modify-write cannot interleave. */
    private val coinsMutex = Mutex()

    /** Serializes hunger/mood/decay updates so decay is applied before feeding or petting. */
    private val statsMutex = Mutex()

    /** Serializes pet bookkeeping so the rolling limit cannot be exceeded by parallel taps. */
    private val petMutex = Mutex()

    private val petPrefs by lazy {
        context.getSharedPreferences(PET_PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun getCat(): Flow<Cat> = catDao.getCat().map { entity ->
        entity?.toDomain()?.decayedAt(System.currentTimeMillis()) ?: Cat()
    }

    override suspend fun getCatOnce(): Cat =
        catDao.getCatOnce()?.toDomain()?.decayedAt(System.currentTimeMillis()) ?: Cat()

    override suspend fun initializeCat() {
        if (catDao.getCatOnce() == null) {
            catDao.insertCat(Cat().toEntity())
        }
    }

    override suspend fun updateCat(cat: Cat) {
        catDao.updateCat(cat.toEntity())
        syncWidget()
    }

    override suspend fun updateCatName(name: String) {
        catDao.updateName(name)
        syncWidget()
    }

    override suspend fun addCoins(amount: Int, source: EconomySource, note: String?) {
        coinsMutex.withLock {
            val cat = catDao.getCatOnce() ?: return
            val newCoins = (cat.coins + amount).coerceIn(0, EconomyConfig.MAX_GOLD)
            if (newCoins == cat.coins) return
            catDao.updateCoins(newCoins)
            economyEventDao.insertEvent(
                EconomyEventEntity(
                    date = LocalDate.now().toDbString(),
                    timestamp = System.currentTimeMillis(),
                    source = source.name,
                    delta = newCoins - cat.coins,
                    balanceBefore = cat.coins,
                    balanceAfter = newCoins,
                    note = note
                )
            )
        }
    }

    override suspend fun spendCoins(amount: Int, source: EconomySource, note: String?): Boolean {
        if (amount < 0) return false
        if (amount == 0) return true
        return coinsMutex.withLock {
            val cat = catDao.getCatOnce() ?: return@withLock false
            if (cat.coins < amount) return@withLock false
            val newCoins = cat.coins - amount
            catDao.updateCoins(newCoins)
            economyEventDao.insertEvent(
                EconomyEventEntity(
                    date = LocalDate.now().toDbString(),
                    timestamp = System.currentTimeMillis(),
                    source = source.name,
                    delta = -amount,
                    balanceBefore = cat.coins,
                    balanceAfter = newCoins,
                    note = note
                )
            )
            true
        }
    }

    override suspend fun updateMood(delta: Int) {
        statsMutex.withLock {
            applyPendingDecayLocked()
            catDao.addMood(delta)
        }
        syncWidget()
    }

    override suspend fun addHungerAndMood(hungerDelta: Int, moodDelta: Int) {
        statsMutex.withLock {
            applyPendingDecayLocked()
            catDao.addHungerAndMood(hungerDelta, moodDelta)
        }
        syncWidget()
    }

    /**
     * Persists the decay that has accumulated since the last update. The write only
     * applies if lastUpdated is unchanged, so the same hours are never counted twice.
     */
    override suspend fun decreaseHungerOverTime() {
        val changed = statsMutex.withLock { applyPendingDecayLocked() }
        if (changed) syncWidget()
    }

    /** Caller must hold [statsMutex]. Returns true if decay changed hunger or mood. */
    private suspend fun applyPendingDecayLocked(): Boolean {
        val entity = catDao.getCatOnce() ?: return false
        val now = System.currentTimeMillis()
        if (now < entity.lastUpdated) {
            // Device clock moved backwards; anchor lastUpdated to now so decay isn't frozen.
            catDao.applyDecay(
                hungerLoss = 0,
                moodLoss = 0,
                expectedLastUpdated = entity.lastUpdated,
                newLastUpdated = now
            )
            return false
        }
        val decayed = entity.toDomain().decayedAt(now)
        if (decayed.lastUpdated == entity.lastUpdated) return false

        val applied = catDao.applyDecay(
            hungerLoss = entity.hunger - decayed.hunger,
            moodLoss = entity.mood - decayed.mood,
            expectedLastUpdated = entity.lastUpdated,
            newLastUpdated = decayed.lastUpdated
        )
        return applied > 0
    }

    override suspend fun markUserInteraction() {
        decreaseHungerOverTime()
        catDao.updateLastInteractionTime(System.currentTimeMillis())
    }

    override suspend fun petCat(): Boolean = petMutex.withLock {
        val now = System.currentTimeMillis()
        val recent = loadPetTimestamps().filter { now - it in 0L until PET_WINDOW_MS }
        if (recent.size >= PET_LIMIT_PER_WINDOW) {
            savePetTimestamps(recent)
            return@withLock false
        }
        savePetTimestamps(recent + now)
        updateMood(PET_MOOD_GAIN)
        true
    }

    override suspend fun addPlayTokens(delta: Int) {
        catDao.addPlayTokens(delta)
    }

    override suspend fun spendPlayToken(): Boolean = catDao.spendPlayToken() > 0

    override suspend fun setEquipped(category: CosmeticCategory, cosmeticId: String?) {
        when (category) {
            CosmeticCategory.HAT -> catDao.setEquippedHat(cosmeticId)
            CosmeticCategory.SCENE -> cosmeticId?.let { catDao.setEquippedScene(it) }
        }
        syncWidget()
    }

    private fun loadPetTimestamps(): List<Long> =
        petPrefs.getString(KEY_PET_TIMESTAMPS, "").orEmpty()
            .split(',')
            .mapNotNull { it.toLongOrNull() }

    private fun savePetTimestamps(timestamps: List<Long>) {
        petPrefs.edit().putString(KEY_PET_TIMESTAMPS, timestamps.joinToString(",")).apply()
    }

    private suspend fun syncWidget() {
        catDao.getCatOnce()?.toDomain()?.decayedAt(System.currentTimeMillis())?.let {
            WidgetUpdater.updateWidget(context, it)
        }
    }

    companion object {
        /** SharedPreferences file holding pet timestamps. Cleared on full reset. */
        const val PET_PREFS_NAME = "paticat_pet_state"

        private const val KEY_PET_TIMESTAMPS = "pet_timestamps"
        private const val PET_WINDOW_MS = 3L * 60 * 60 * 1000
        private const val PET_LIMIT_PER_WINDOW = 6
        private const val PET_MOOD_GAIN = 3
    }
}
