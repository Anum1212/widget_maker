package dev.widgetmaker.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * The index of saved designs. The design itself is a JSON file at `projects/<id>/project.json`, so
 * the schema can change without database migrations. Room only holds what lists and widgets need.
 */
@Entity(tableName = "projects")
data class ProjectRow(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Which design each placed home-screen widget shows. */
@Entity(tableName = "widget_bindings")
data class WidgetBinding(
    @PrimaryKey val widgetId: Int,
    val projectId: String,
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectRow>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun allProjects(): List<ProjectRow>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun project(id: String): ProjectRow?

    @Upsert
    suspend fun upsert(row: ProjectRow)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM widget_bindings")
    fun observeBindings(): Flow<List<WidgetBinding>>

    @Query("SELECT * FROM widget_bindings WHERE widgetId = :widgetId")
    suspend fun binding(widgetId: Int): WidgetBinding?

    @Query("SELECT * FROM widget_bindings")
    suspend fun allBindings(): List<WidgetBinding>

    @Upsert
    suspend fun bind(binding: WidgetBinding)

    @Query("DELETE FROM widget_bindings WHERE widgetId = :widgetId")
    suspend fun unbind(widgetId: Int)
}

@Database(entities = [ProjectRow::class, WidgetBinding::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projects(): ProjectDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "studio.db").build().also { instance = it }
        }
    }
}
