---
name: room-database
description: Local persistence with Room and DataStore covering entities, DAOs with Flow, relations, transactions, migrations and migration tests. Use when adding or changing local storage.
---

# Room and DataStore

## Entity and DAO
```kotlin
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Upsert suspend fun upsertAll(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}
```
- Queries returning `Flow` re-emit on table changes; one-shot reads/writes are `suspend`.
- Use `@Transaction` for multi-step writes and for `@Relation` queries.
- Keep entities in the data layer; map to domain models at the repository boundary.
- Use KSP for the Room compiler.

## Migrations
- Set `exportSchema = true` and commit the schema JSON (`room { schemaDirectory("$projectDir/schemas") }` with the Room Gradle plugin).
- Every version bump gets either `@AutoMigration` or a manual `Migration`, plus a test with `MigrationTestHelper`.
- Never ship `fallbackToDestructiveMigration()` in a release build unless data loss is acceptable and agreed.

## DataStore
- Preferences DataStore for small key-value settings; Proto DataStore for typed settings. Do not use SharedPreferences for new code.
- One DataStore instance per file (create it as a singleton via Hilt).

## Anti-patterns
- `allowMainThreadQueries()`.
- Storing large blobs or images in Room; store a file path instead.
