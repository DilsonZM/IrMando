package com.dilson.remoteir.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.dilson.remoteir.data.entities.CustomIconEntity
import com.dilson.remoteir.data.entities.ElementEntity
import com.dilson.remoteir.data.entities.MacroEntity
import com.dilson.remoteir.data.entities.PageEntity
import com.dilson.remoteir.data.entities.ProfileEntity
import com.dilson.remoteir.data.entities.TestResultEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY isDefault DESC, updatedAt DESC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id")
    fun observeById(id: String): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun getById(id: String): ProfileEntity?

    @Query("SELECT * FROM profiles ORDER BY isDefault DESC, updatedAt DESC")
    suspend fun getAll(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefault(): ProfileEntity?

    @Upsert
    suspend fun upsert(profile: ProfileEntity)

    @Upsert
    suspend fun upsertAll(profiles: List<ProfileEntity>)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE profiles SET isDefault = 0")
    suspend fun clearDefaults()

    @Query("UPDATE profiles SET isDefault = 1 WHERE id = :id")
    suspend fun markDefault(id: String)

    @Transaction
    suspend fun replaceAll(profiles: List<ProfileEntity>) {
        clearAll()
        upsertAll(profiles)
    }

    @Query("DELETE FROM profiles")
    suspend fun clearAll()
}

@Dao
interface PageDao {
    @Query("SELECT * FROM pages ORDER BY `order` ASC")
    fun observeAll(): Flow<List<PageEntity>>

    @Query("SELECT * FROM pages WHERE profileId = :profileId ORDER BY `order` ASC")
    suspend fun getByProfile(profileId: String): List<PageEntity>

    @Upsert
    suspend fun upsert(page: PageEntity)

    @Upsert
    suspend fun upsertAll(pages: List<PageEntity>)

    @Query("DELETE FROM pages WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: String)
}

@Dao
interface ElementDao {
    @Query("SELECT * FROM elements ORDER BY zIndex ASC")
    fun observeAll(): Flow<List<ElementEntity>>

    @Query("SELECT * FROM elements WHERE pageId IN (:pageIds)")
    suspend fun getByPages(pageIds: List<String>): List<ElementEntity>

    @Upsert
    suspend fun upsertAll(elements: List<ElementEntity>)

    @Query("DELETE FROM elements WHERE pageId IN (:pageIds)")
    suspend fun deleteByPages(pageIds: List<String>)
}

@Dao
interface TestResultDao {
    @Query("SELECT * FROM ir_test_results ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TestResultEntity>>

    @Query("SELECT * FROM ir_test_results WHERE profileId = :profileId")
    fun observeByProfile(profileId: String): Flow<List<TestResultEntity>>

    @Upsert
    suspend fun upsert(result: TestResultEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(results: List<TestResultEntity>)

    @Query("DELETE FROM ir_test_results WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM ir_test_results")
    suspend fun getAll(): List<TestResultEntity>
}

@Dao
interface CustomIconDao {
    @Query("SELECT * FROM custom_icons ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomIconEntity>>

    @Query("SELECT * FROM custom_icons")
    suspend fun getAll(): List<CustomIconEntity>

    @Upsert
    suspend fun upsert(icon: CustomIconEntity)

    @Query("DELETE FROM custom_icons WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface MacroDao {
    @Query("SELECT * FROM macros ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MacroEntity>>

    @Upsert
    suspend fun upsert(macro: MacroEntity)

    @Query("DELETE FROM macros WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM macros")
    suspend fun getAll(): List<MacroEntity>
}
