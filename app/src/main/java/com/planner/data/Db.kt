package com.planner.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "events")
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** once | annual | birthday */
    val kind: String,
    /** once: event year; annual: start year; birthday: birth year (Jalali) */
    val jy: Int,
    val jm: Int,
    val jd: Int,
    val note: String = ""
)

@Entity(tableName = "slots")
data class Slot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val job: String,
    /** 0 = Saturday ... 6 = Friday */
    val day: Int,
    val start: Int,
    val end: Int
)

data class Job(val id: String, val name: String, val color: Color)

object Jobs {
    val all = listOf(
        Job("teacher", "معلمی", Color(0xFF041A10)),
        Job("observ", "رصدخانه", Color(0xFF0A0F24)),
        Job("escape", "اتاق فرار", Color(0xFF2E0813))
    )
    fun of(id: String): Job = all.firstOrNull { it.id == id } ?: all[0]
}

@Dao
interface PlannerDao {
    @Query("SELECT * FROM events ORDER BY jm, jd") fun eventsFlow(): Flow<List<Event>>
    @Query("SELECT * FROM events") fun events(): List<Event>
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun saveEvent(e: Event)
    @Delete fun deleteEvent(e: Event)

    @Query("SELECT * FROM slots ORDER BY day, start") fun slotsFlow(): Flow<List<Slot>>
    @Query("SELECT * FROM slots") fun slots(): List<Slot>
    @Query("SELECT COUNT(*) FROM slots") fun slotCount(): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun saveSlot(s: Slot)
    @Delete fun deleteSlot(s: Slot)
}

@Database(entities = [Event::class, Slot::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() { abstract fun dao(): PlannerDao }

object Repo {
    @Volatile private var inst: AppDb? = null

    fun dao(c: Context): PlannerDao {
        val d = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "planner.db")
                .allowMainThreadQueries().build().also { inst = it }
        }
        val dao = d.dao()
        seed(c, dao)
        return dao
    }

    private fun seed(c: Context, dao: PlannerDao) {
        val p = c.applicationContext.getSharedPreferences("planner", Context.MODE_PRIVATE)
        if (p.getBoolean("seeded", false)) return
        if (dao.slotCount() == 0) {
            listOf(
                Slot(job = "teacher", day = 0, start = 8, end = 14),
                Slot(job = "teacher", day = 1, start = 8, end = 14),
                Slot(job = "teacher", day = 2, start = 8, end = 12),
                Slot(job = "observ", day = 2, start = 20, end = 23),
                Slot(job = "escape", day = 3, start = 16, end = 22),
                Slot(job = "observ", day = 4, start = 19, end = 22),
                Slot(job = "escape", day = 4, start = 10, end = 14),
                Slot(job = "escape", day = 0, start = 18, end = 22)
            ).forEach { dao.saveSlot(it) }
        }
        p.edit().putBoolean("seeded", true).apply()
    }
}

object Settings {
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("planner", Context.MODE_PRIVATE)
    fun bool(c: Context, k: String, d: Boolean) = p(c).getBoolean(k, d)
    fun int(c: Context, k: String, d: Int) = p(c).getInt(k, d)
    fun put(c: Context, k: String, v: Boolean) = p(c).edit().putBoolean(k, v).apply()
    fun put(c: Context, k: String, v: Int) = p(c).edit().putInt(k, v).apply()
    const val ANN_ON = "annOn"; const val ANN_DAYS = "annDays"; const val ANN_HOUR = "annHour"
    const val WK_ON = "wkOn"; const val WK_HOURS = "wkHours"
    const val DIG_ON = "digOn"; const val DIG_HOUR = "digHour"
}
