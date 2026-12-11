package com.postpole.template.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ItemDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: ItemDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.itemDao()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun insert_and_observe_returnsNewestFirst() = runBlocking {
        dao.insert(Item(title = "old", createdAt = 1))
        dao.insert(Item(title = "new", createdAt = 2))
        assertEquals(listOf("new", "old"), dao.observeAll().first().map { it.title })
    }

    @Test
    fun delete_removesItem() = runBlocking {
        val id = dao.insert(Item(title = "a", createdAt = 1))
        dao.delete(Item(id = id, title = "a", createdAt = 1))
        assertEquals(emptyList<Item>(), dao.observeAll().first())
    }

    @Test
    fun insertIfAbsent_keepsOrderingAndIgnoresExistingId() = runBlocking {
        val a = Item(id = 1, title = "a", createdAt = 10)
        val b = Item(id = 2, title = "b", createdAt = 20)
        val c = Item(id = 3, title = "c", createdAt = 20)
        dao.insertIfAbsent(a)
        dao.insertIfAbsent(c)
        dao.insertIfAbsent(b)
        assertEquals(listOf(c, b, a), dao.observeAll().first())
        dao.delete(b)
        assertEquals(b.id, dao.insertIfAbsent(b))
        assertEquals(listOf(c, b, a), dao.observeAll().first())
        assertEquals(-1L, dao.insertIfAbsent(b.copy(title = "dup")))
        assertEquals(listOf(c, b, a), dao.observeAll().first())
    }
}
