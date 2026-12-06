package fr.pepsfood.app

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OfflineStoreTest {
    @Test
    fun roomPersistsPendingChecksAndIsolatesAccounts() = runBlocking {
        val c: Context = RuntimeEnvironment.getApplication()
        val name = "offline-test.db"
        fun open() =
            Room.databaseBuilder(c, FoodDb::class.java, name).allowMainThreadQueries().build()
        var db = open()
        try {
            db.food().save(Snapshot("a", "stock-a"))
            db.food()
                .add(
                    Pending(
                        account = "a",
                        household = "h",
                        request = obj("type" to "check", "checked" to true).toString(),
                    )
                )
            assertNull(db.food().snapshot("b"))
            assertTrue(db.food().queue("b").isEmpty())
        } finally {
            db.close()
        }
        db = open()
        try {
            assertEquals("stock-a", db.food().snapshot("a")?.body)
            val change = db.food().queue("a").single()
            db.food().update(change.copy(error = "Version différente"))
            assertEquals("Version différente", db.food().queue("a").single().error)
        } finally {
            db.close()
        }
    }

    @Test
    fun launcherProvidesAdaptiveMonochromeLayer() {
        val app = RuntimeEnvironment.getApplication()
        val icon =
            app.getDrawable(R.mipmap.ic_launcher) as android.graphics.drawable.AdaptiveIconDrawable
        assertNotNull(icon.foreground)
        assertNotNull(icon.background)
        assertNotNull(icon.monochrome)
    }
}
