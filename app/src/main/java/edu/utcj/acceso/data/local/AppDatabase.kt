package edu.utcj.acceso.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StudentEntity::class,
        UsedNonceEntity::class,
        AccessEventEntity::class,
        VisitorEntity::class,
        IncidentEntity::class,
        SyncQueueEntity::class,
        EvalResultEntity::class,
        NewsEntity::class,
        NoticeEntity::class
    ],
    version = AppDatabase.VERSION,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun studentDao(): StudentDao
    abstract fun usedNonceDao(): UsedNonceDao
    abstract fun accessEventDao(): AccessEventDao
    abstract fun visitorDao(): VisitorDao
    abstract fun incidentDao(): IncidentDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun evalResultDao(): EvalResultDao
    abstract fun newsDao(): NewsDao
    abstract fun noticeDao(): NoticeDao

    companion object {
        const val VERSION = 5
        const val NAME = "acceso_utcj.db"

        /**
         * v1 → v2 (app 1.2.0): el acceso pasa de reconocimiento facial a QR firmado.
         * - students: + correo, + publicKey (los alumnos, la bitácora y todo lo demás se conservan).
         * - used_nonces: nueva tabla anti-repetición.
         * - face_embeddings: se elimina (ya no se usa ningún dato biométrico).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `students` ADD COLUMN `correo` TEXT")
                db.execSQL("ALTER TABLE `students` ADD COLUMN `publicKey` TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `used_nonces` (`nonce` TEXT NOT NULL, `matricula` TEXT NOT NULL, " +
                        "`expiresAtMs` INTEGER NOT NULL, PRIMARY KEY(`nonce`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_used_nonces_expiresAtMs` ON `used_nonces` (`expiresAtMs`)")
                db.execSQL("DROP INDEX IF EXISTS `index_face_embeddings_matricula`")
                db.execSQL("DROP TABLE IF EXISTS `face_embeddings`")
            }
        }

        /**
         * v2 → v3: students + updatedAtMs para sincronizar casetas por Firestore.
         * Las filas existentes quedan en 0: la versión de la nube (si la hay) gana.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `students` ADD COLUMN `updatedAtMs` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v3 → v4: cada evento de bitácora guarda el UID del guardia en turno (además de su nombre). */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `access_events` ADD COLUMN `guardUid` TEXT")
            }
        }

        /** v4 → v5: panel del alumno — noticias guardadas sin internet y avisos. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `news` (`id` INTEGER NOT NULL, `title` TEXT NOT NULL, `excerpt` TEXT NOT NULL, " +
                        "`link` TEXT NOT NULL, `imageUrl` TEXT, `publishedAtMs` INTEGER NOT NULL, `categoryIds` TEXT NOT NULL, " +
                        "`cachedAtMs` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `notices` (`id` TEXT NOT NULL, `source` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, `body` TEXT NOT NULL, `link` TEXT, `createdAtMs` INTEGER NOT NULL, " +
                        "`read` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
    }
}
