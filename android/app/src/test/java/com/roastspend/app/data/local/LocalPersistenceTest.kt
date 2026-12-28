package com.roastspend.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.roastspend.app.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalPersistenceTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `room database initializes and stores transactions`() = runBlocking {
        val dao = db.transactionDao()
        val now = 1_734_528_000_000L

        dao.upsert(
            TransactionEntity(
                clientTxId = "tx-1",
                userId = "install-1",
                amountPaise = 2000L,
                merchantRaw = "Tea Point",
                label = "Tea",
                category = "TEA_SNACKS",
                source = "NOTIFICATION",
                transactionStatus = "NORMAL",
                timeBucket = "EVENING",
                utr = "435218901122",
                spentAtMs = now,
                updatedAtMs = now
            )
        )

        val spent = dao.observeTodaySpentPaise(now - 60_000L).first()
        val byUtr = dao.findByUtr("435218901122")
        val pending = dao.getPendingSyncBatch()

        assertEquals(2000L, spent)
        assertNotNull(byUtr)
        assertEquals(1, pending.size)
    }

    @Test
    fun `general recent history includes credits and debits while spend totals include only debits`() = runBlocking {
        val dao = db.transactionDao()
        val base = 1_734_528_000_000L
        dao.upsert(TransactionEntity("debit-old", "u", 2000, "Cafe", "Cafe", "FOOD", "SMS", "NORMAL", "MORNING", null, base, base))
        dao.upsert(TransactionEntity("credit-new", "u", 5000, "Ramesh", "Money received", "OTHER", "SMS", "NORMAL", "AFTERNOON", null, base + 2000, base + 2000, transactionType = "CREDIT"))
        dao.upsert(TransactionEntity("debit-new", "u", 3000, "Shop", "Shop", "OTHER", "NOTIFICATION", "NORMAL", "EVENING", null, base + 1000, base + 1000))
        dao.upsert(TransactionEntity("deleted-credit", "u", 8000, "Deleted", "Deleted", "OTHER", "SMS", "NORMAL", "NIGHT", null, base + 3000, base + 3000, deleted = true, transactionType = "CREDIT"))
        dao.upsert(TransactionEntity("refund", "u", 9000, "Refund", "Refund", "OTHER", "SMS", "REFUND", "NIGHT", null, base + 4000, base + 4000, transactionType = "CREDIT"))
        dao.upsert(TransactionEntity("invalid-debit", "u", -1000, "Invalid", "Invalid", "OTHER", "SMS", "NORMAL", "NIGHT", null, base + 5000, base + 5000))

        val history = dao.observeNormalTransactionsSince(base - 1).first()
        val spend = dao.getDebitTransactionsBetween(base - 1, base + 5000)

        assertEquals(listOf("credit-new", "debit-new", "debit-old"), history.map { it.clientTxId })
        assertEquals(listOf("debit-new", "debit-old"), spend.map { it.clientTxId })
        assertEquals(5000L, dao.getTodaySpentPaiseOnce(base - 1))
    }

    @Test
    fun `datastore initializes installation uuid and consent defaults`() = runBlocking {
        val prefsStore = UserPreferencesDataStore(context)

        val uuid1 = prefsStore.getOrCreateInstallationUuid()
        val uuid2 = prefsStore.getOrCreateInstallationUuid()
        assertTrue(uuid1.isNotBlank())
        assertEquals(uuid1, uuid2)

        val initial = prefsStore.prefsFlow.first()
        assertFalse(initial.insightsConsent)
        assertEquals(50_000L, initial.dailyLimitPaise)

        prefsStore.updateInsightsConsent(granted = true, timestampMs = 1_734_528_999_000L)
        val updated = prefsStore.prefsFlow.first()
        assertTrue(updated.insightsConsent)
        assertEquals(1_734_528_999_000L, updated.insightsConsentAtMs)
    }
}
