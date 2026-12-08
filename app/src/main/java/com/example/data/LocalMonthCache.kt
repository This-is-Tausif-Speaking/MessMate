package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.roleDataStore: DataStore<Preferences> by preferencesDataStore(name = "messmate_prefs")

class RolePreferences(private val context: Context) {
    private val keySelectedRole = stringPreferencesKey("selected_login_role")

    val selectedRoleFlow: Flow<LoginRole> = context.roleDataStore.data.map { prefs ->
        LoginRole.fromRaw(prefs[keySelectedRole])
    }

    suspend fun setSelectedRole(role: LoginRole) {
        context.roleDataStore.edit { it[keySelectedRole] = role.name }
    }

    // Notification bookkeeping is scoped per user + mess so switching accounts on one device
    // never hides an alert that the other account has not seen yet.
    private fun lastAlertKey(userId: String, messId: String) =
        stringPreferencesKey("last_notified_alert_${userId}_$messId")

    private fun lastPublishedKey(userId: String, messId: String) =
        stringPreferencesKey("last_notified_published_${userId}_$messId")

    suspend fun getLastNotifiedAlertId(userId: String, messId: String): String =
        context.roleDataStore.data.first()[lastAlertKey(userId, messId)] ?: ""

    suspend fun setLastNotifiedAlertId(userId: String, messId: String, id: String) {
        context.roleDataStore.edit { it[lastAlertKey(userId, messId)] = id }
    }

    suspend fun getNotifiedPublishedMonths(userId: String, messId: String): Set<String> =
        context.roleDataStore.data.first()[lastPublishedKey(userId, messId)]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()

    /** Remembers [monthKey] as already announced, keeping the newest 24 months only. */
    suspend fun addNotifiedPublishedMonth(userId: String, messId: String, monthKey: String) {
        context.roleDataStore.edit { prefs ->
            val current = (prefs[lastPublishedKey(userId, messId)] ?: "")
                .split(",")
                .filter { it.isNotBlank() }
                .toMutableList()
            if (monthKey !in current) current.add(monthKey)
            while (current.size > 24) current.removeAt(0)
            prefs[lastPublishedKey(userId, messId)] = current.joinToString(",")
        }
    }
}

@Entity(tableName = "cached_month_summaries")
data class CachedMonthSummaryEntity(
    @PrimaryKey val cacheId: String, // "{messId}_{monthKey}"
    val messId: String,
    val monthKey: String,
    val managerUid: String,
    val managerName: String,
    val totalDeposits: Double,
    val totalShoppingCost: Double,
    val totalMeals: Double,
    val mealRate: Double,
    val memberSummariesJson: String,
    val isPublished: Boolean,
    val updatedAtMillis: Long
)

@Dao
interface CachedMonthSummaryDao {
    @Query("SELECT * FROM cached_month_summaries WHERE messId = :messId ORDER BY monthKey DESC")
    fun observeByMess(messId: String): Flow<List<CachedMonthSummaryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedMonthSummaryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CachedMonthSummaryEntity)
}

@Database(entities = [CachedMonthSummaryEntity::class], version = 1, exportSchema = false)
abstract class MessCacheDatabase : RoomDatabase() {
    abstract fun cachedMonthSummaryDao(): CachedMonthSummaryDao

    companion object {
        @Volatile
        private var INSTANCE: MessCacheDatabase? = null

        fun getInstance(context: Context): MessCacheDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MessCacheDatabase::class.java,
                    "messmate_cache.db"
                )
                    // The database only holds a rebuildable cache of month summaries.
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class LocalMonthCache(context: Context) {
    private val dao = MessCacheDatabase.getInstance(context).cachedMonthSummaryDao()

    fun observeCachedMonths(messId: String): Flow<List<PublishedMonthReport>> =
        dao.observeByMess(messId).map { rows ->
            rows.map { row ->
                val summaries = parseMemberSummaries(row.memberSummariesJson)
                PublishedMonthReport(
                    id = row.monthKey,
                    messId = row.messId,
                    monthKey = row.monthKey,
                    managerUid = row.managerUid,
                    managerName = row.managerName,
                    totalDeposits = row.totalDeposits,
                    totalShoppingCost = row.totalShoppingCost,
                    totalMeals = row.totalMeals,
                    mealRate = row.mealRate,
                    memberSummaries = summaries
                )
            }
        }

    suspend fun cacheMonthSummary(
        messId: String,
        monthKey: String,
        managerUid: String,
        managerName: String,
        totalDeposits: Double,
        totalShoppingCost: Double,
        totalMeals: Double,
        mealRate: Double,
        memberSummaries: List<PublishedMemberSummary>,
        isPublished: Boolean
    ) {
        val json = encodeMemberSummaries(memberSummaries)
        dao.upsert(
            CachedMonthSummaryEntity(
                cacheId = "${messId}_${monthKey}",
                messId = messId,
                monthKey = monthKey,
                managerUid = managerUid,
                managerName = managerName,
                totalDeposits = totalDeposits,
                totalShoppingCost = totalShoppingCost,
                totalMeals = totalMeals,
                mealRate = mealRate,
                memberSummariesJson = json,
                isPublished = isPublished,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    private fun encodeMemberSummaries(list: List<PublishedMemberSummary>): String {
        val array = JSONArray()
        list.forEach { item ->
            array.put(JSONObject().apply {
                put("uid", item.uid)
                put("name", item.name)
                put("paid", item.paid)
                put("regularMeals", item.regularMeals)
                put("guestMeals", item.guestMeals)
                put("halfMeals", item.halfMeals)
                put("meals", item.meals)
                put("cost", item.cost)
                put("net", item.net)
            })
        }
        return array.toString()
    }

    private fun parseMemberSummaries(json: String): List<PublishedMemberSummary> {
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { idx ->
                val obj = array.getJSONObject(idx)
                val totalMeals = obj.optDouble("meals", 0.0)
                val reg = obj.optDouble("regularMeals", -1.0)
                val guest = obj.optDouble("guestMeals", 0.0)
                val half = obj.optDouble("halfMeals", 0.0)
                PublishedMemberSummary(
                    uid = obj.optString("uid", ""),
                    name = obj.optString("name", ""),
                    paid = obj.optDouble("paid", 0.0),
                    regularMeals = if (reg >= 0.0) reg else totalMeals,
                    guestMeals = guest,
                    halfMeals = half,
                    meals = totalMeals,
                    cost = obj.optDouble("cost", 0.0),
                    net = obj.optDouble("net", 0.0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
