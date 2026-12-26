package com.shadow.quill.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "notes", indices = [Index("uid", unique = true)])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uid: String,
    val title: String,
    val body: String,
    val isChecklist: Boolean,
    val color: String,
    val pinned: Boolean,
    val archived: Boolean,
    val trashedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val reminderAt: Long?,
    val reminderFired: Boolean,
)

@Entity(
    tableName = "items",
    foreignKeys = [ForeignKey(NoteEntity::class, ["id"], ["noteId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("noteId")],
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val text: String,
    val checked: Boolean,
    val position: Int,
)

@Entity(tableName = "labels", indices = [Index("name", unique = true)])
data class LabelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
)

@Entity(
    tableName = "note_labels",
    primaryKeys = ["noteId", "labelId"],
    foreignKeys = [
        ForeignKey(NoteEntity::class, ["id"], ["noteId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(LabelEntity::class, ["id"], ["labelId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("labelId")],
)
data class NoteLabelEntity(val noteId: Long, val labelId: Long)

@Dao
interface QuillDao {
    @Query("SELECT * FROM notes") fun observeNotes(): Flow<List<NoteEntity>>
    @Query("SELECT * FROM items ORDER BY noteId, position") fun observeItems(): Flow<List<ItemEntity>>
    @Query("SELECT * FROM labels ORDER BY name COLLATE NOCASE") fun observeLabels(): Flow<List<LabelEntity>>
    @Query("SELECT * FROM note_labels") fun observeNoteLabels(): Flow<List<NoteLabelEntity>>

    @Query("SELECT * FROM notes") suspend fun allNotes(): List<NoteEntity>
    @Query("SELECT * FROM items ORDER BY noteId, position") suspend fun allItems(): List<ItemEntity>
    @Query("SELECT * FROM labels") suspend fun allLabels(): List<LabelEntity>
    @Query("SELECT * FROM note_labels") suspend fun allNoteLabels(): List<NoteLabelEntity>
    @Query("SELECT * FROM notes WHERE id = :id") suspend fun note(id: Long): NoteEntity?
    @Query("SELECT * FROM items WHERE noteId = :id ORDER BY position") suspend fun itemsOf(id: Long): List<ItemEntity>
    @Query("SELECT labelId FROM note_labels WHERE noteId = :id") suspend fun labelIdsOf(id: Long): List<Long>
    @Query("SELECT * FROM notes WHERE uid = :uid") suspend fun noteByUid(uid: String): NoteEntity?
    @Query("SELECT * FROM labels WHERE name = :name COLLATE NOCASE") suspend fun labelByName(name: String): LabelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertNote(n: NoteEntity): Long
    @Insert suspend fun insertItems(items: List<ItemEntity>)
    @Insert suspend fun insertLabel(l: LabelEntity): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertNoteLabels(l: List<NoteLabelEntity>)

    @Query("DELETE FROM items WHERE noteId = :id") suspend fun deleteItemsOf(id: Long)
    @Query("DELETE FROM note_labels WHERE noteId = :id") suspend fun deleteNoteLabelsOf(id: Long)
    @Query("DELETE FROM notes WHERE id = :id") suspend fun deleteNote(id: Long)
    @Query("DELETE FROM labels WHERE id = :id") suspend fun deleteLabel(id: Long)
    @Query("UPDATE labels SET name = :name WHERE id = :id") suspend fun renameLabel(id: Long, name: String)

    @Query("UPDATE notes SET pinned = :v, updatedAt = :now WHERE id = :id") suspend fun setPinned(id: Long, v: Boolean, now: Long)
    @Query("UPDATE notes SET archived = :v, pinned = 0, updatedAt = :now WHERE id = :id") suspend fun setArchived(id: Long, v: Boolean, now: Long)
    @Query("UPDATE notes SET trashedAt = :at WHERE id = :id") suspend fun setTrashed(id: Long, at: Long?)
    @Query("UPDATE notes SET reminderAt = :at, reminderFired = :fired WHERE id = :id") suspend fun setReminder(id: Long, at: Long?, fired: Boolean)
    @Query("UPDATE notes SET color = :c WHERE id = :id") suspend fun setColor(id: Long, c: String)
    @Query("UPDATE items SET checked = :v WHERE id = :id") suspend fun setItemChecked(id: Long, v: Boolean)

    @Query("SELECT id FROM notes WHERE trashedAt IS NOT NULL AND trashedAt <= :cutoff") suspend fun expiredTrashIds(cutoff: Long): List<Long>
    @Query("SELECT id FROM notes WHERE trashedAt IS NOT NULL") suspend fun trashedIds(): List<Long>
    @Query("SELECT * FROM notes WHERE reminderAt IS NOT NULL AND trashedAt IS NULL") suspend fun withReminders(): List<NoteEntity>
}

@Database(
    entities = [NoteEntity::class, ItemEntity::class, LabelEntity::class, NoteLabelEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class QuillDatabase : RoomDatabase() {
    abstract fun dao(): QuillDao
}
