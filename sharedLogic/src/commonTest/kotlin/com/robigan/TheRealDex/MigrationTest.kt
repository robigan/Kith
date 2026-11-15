package com.robigan.TheRealDex

import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import com.robigan.TheRealDex.data.DexRepository
import com.robigan.TheRealDex.db.DexDatabase
import com.robigan.TheRealDex.model.EmailAddress
import com.robigan.TheRealDex.model.PhoneNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Runs the real migrations over data written with an earlier schema. The schema itself is checked by Gradle. */
class MigrationTest {
    /** The version 1 contact table, which held one phone number and one email address per contact. */
    private object Version1 : SqlSchema<QueryResult.Value<Unit>> {
        override val version = 1L

        override fun create(driver: SqlDriver): QueryResult.Value<Unit> {
            driver.execute(
                null,
                """
                CREATE TABLE ContactRecord (
                    id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, role TEXT, company TEXT, location TEXT,
                    relationship TEXT, howWeMet TEXT, metOn INTEGER, family TEXT, birthdayMonth INTEGER,
                    birthdayDay INTEGER, birthdayYear INTEGER, workHistory TEXT, email TEXT, phone TEXT,
                    tint TEXT NOT NULL, starred INTEGER NOT NULL DEFAULT 0, cadence TEXT, dueOverride INTEGER,
                    createdOn INTEGER NOT NULL
                )
                """.trimIndent(),
                0,
            )
            return QueryResult.Unit
        }

        override fun migrate(driver: SqlDriver, oldVersion: Long, newVersion: Long, vararg callbacks: AfterVersion) =
            QueryResult.Unit
    }

    private fun SqlDriver.insertVersion1Contact(id: String, name: String, email: String?, phone: String?) {
        execute(null, "INSERT INTO ContactRecord(id, name, email, phone, tint, createdOn) VALUES (?, ?, ?, ?, 'SKY', 0)", 4) {
            bindString(0, id)
            bindString(1, name)
            bindString(2, email)
            bindString(3, phone)
        }
    }

    @Test
    fun version2MovesPhoneAndEmailIntoTheirOwnTables() = runTest {
        val driver = testDriver(Version1)
        driver.insertVersion1Contact("priya", "Priya Nair", " priya@fernwood.example ", "+44 (7700) 900-123")
        driver.insertVersion1Contact("sam", "Sam Whitfield", null, "")

        DexDatabase.Schema.migrate(driver, 1, 2)

        val repo = DexRepository(DexDatabase(driver), FixedDates(DESIGN_TODAY), Dispatchers.Unconfined)
        val people = repo.allContacts().associateBy { it.id }
        assertEquals(listOf(PhoneNumber("other", "+44 (7700) 900-123")), people.getValue("priya").phoneNumbers)
        assertEquals(listOf(EmailAddress("other", "priya@fernwood.example")), people.getValue("priya").emailAddresses)
        assertTrue(people.getValue("sam").phoneNumbers.isEmpty())
        assertTrue(people.getValue("sam").emailAddresses.isEmpty())
        // The migrated number's digits match it to an imported copy written differently.
        val digits = DexDatabase(driver).contactQueries.selectByPhoneDigits("447700900123").executeAsOneOrNull()
        assertEquals("priya", digits?.id)
    }
}
