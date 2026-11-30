package edu.utcj.acceso.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Noticias del sitio UTCJ guardadas para verlas sin internet. Solo se guarda la portada
 * (primeras páginas sin filtro); `categoryIds` va como ",11,74," para filtrar con LIKE.
 */
@Entity(tableName = "news")
data class NewsEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val excerpt: String,
    val link: String,
    val imageUrl: String?,
    val publishedAtMs: Long,
    val categoryIds: String,
    val cachedAtMs: Long
)

/**
 * Avisos del panel del alumno.
 * - `source` = ACCOUNT: los genera la app al cambiar el estatus o al haber un rechazo en caseta.
 * - `source` = INSTITUTIONAL: copia local de la colección `avisos` de Firestore.
 */
@Entity(tableName = "notices")
data class NoticeEntity(
    @PrimaryKey val id: String,
    val source: String,
    val kind: String,
    val title: String,
    val body: String,
    val link: String?,
    val createdAtMs: Long,
    val read: Boolean
)

@Dao
interface NewsDao {
    @Query("SELECT * FROM news ORDER BY publishedAtMs DESC")
    suspend fun all(): List<NewsEntity>

    @Query("SELECT * FROM news WHERE categoryIds LIKE '%,' || :categoryId || ',%' ORDER BY publishedAtMs DESC")
    suspend fun byCategory(categoryId: Long): List<NewsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(items: List<NewsEntity>)

    @Query("DELETE FROM news")
    suspend fun clear()

    /** La portada nueva reemplaza la guardada (así no crece sin límite). */
    @Transaction
    suspend fun replaceAll(items: List<NewsEntity>) {
        clear()
        upsert(items)
    }
}

@Dao
interface NoticeDao {
    @Query("SELECT * FROM notices ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<NoticeEntity>>

    @Query("SELECT COUNT(*) FROM notices WHERE read = 0")
    fun observeUnread(): Flow<Int>

    @Query("SELECT * FROM notices WHERE source = :source")
    suspend fun bySource(source: String): List<NoticeEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM notices WHERE id = :id)")
    suspend fun exists(id: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(items: List<NoticeEntity>)

    @Query("DELETE FROM notices WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("UPDATE notices SET read = 1 WHERE read = 0")
    suspend fun markAllRead()
}
