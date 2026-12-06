package fr.pepsfood.app

import android.content.Context
import androidx.room.*
import androidx.work.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

fun obj(vararg pairs: Pair<String, Any?>) =
    JSONObject().apply { pairs.forEach { put(it.first, it.second ?: JSONObject.NULL) } }

fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }

@Entity data class Snapshot(@PrimaryKey val account: String, val body: String)

@Entity
data class Pending(
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    val account: String,
    val household: String,
    val request: String,
    val error: String = "",
    @ColumnInfo(defaultValue = "''") val preview: String = "",
)

@Dao
interface FoodDao {
    @Query("select * from Snapshot where account=:id") fun watch(id: String): Flow<Snapshot?>

    @Query("select * from Snapshot where account=:id") suspend fun snapshot(id: String): Snapshot?

    @Upsert suspend fun save(snapshot: Snapshot)

    @Query("select * from Pending where account=:id order by seq")
    suspend fun queue(id: String): List<Pending>

    @Query("select * from Pending where account=:id order by seq")
    fun changes(id: String): Flow<List<Pending>>

    @Insert suspend fun add(p: Pending)

    @Update suspend fun update(p: Pending)

    @Delete suspend fun remove(p: Pending)
}

@Database(entities = [Snapshot::class, Pending::class], version = 2, exportSchema = false)
abstract class FoodDb : RoomDatabase() {
    abstract fun food(): FoodDao
}

class ApiError(val status: Int, message: String) : Exception(message)

internal fun foodFailure(e: Exception): String =
    when {
        e is ApiError &&
            (e.message?.startsWith("Route ") == true || e.message == "food_unavailable") ->
            "Le service PepsFood est indisponible sur ce serveur. Vous pouvez continuer dans votre cuisine locale."
        e is java.io.IOException ->
            "Connexion au serveur impossible. Vérifiez le réseau ou utilisez votre cuisine locale."
        else -> e.localizedMessage ?: "Le foyer est indisponible."
    }

class FoodStore private constructor(val context: Context) {
    companion object {
        @Volatile private var instance: FoodStore? = null

        fun get(c: Context) =
            instance
                ?: synchronized(this) {
                    instance ?: FoodStore(c.applicationContext).also { instance = it }
                }
    }

    private val lock = Mutex()
    private val db =
        Room.databaseBuilder(context, FoodDb::class.java, "food.db")
            .addMigrations(
                object : androidx.room.migration.Migration(1, 2) {
                    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL(
                            "ALTER TABLE Pending ADD COLUMN preview TEXT NOT NULL DEFAULT ''"
                        )
                    }
                }
            )
            .build()
    val dao = db.food()
    private val vault = SessionVault(context)
    private val local = context.getSharedPreferences("guest", Context.MODE_PRIVATE)
    private val domain = LocalDomain(context)

    fun hasSavedAccount() = vault.read() != null

    fun returnToAccount(): String {
        val id = requireNotNull(vault.read()).getString("id")
        local.edit().remove("preferLocal").apply()
        return id
    }

    fun account() =
        if (local.getBoolean("preferLocal", false)) "local"
        else
            vault.read()?.getString("id")
                ?: if (local.getBoolean("active", false)) "local" else null

    suspend fun guest() =
        lock.withLock {
            if (dao.snapshot("local") == null) {
                val state =
                    obj(
                        "id" to UUID.randomUUID().toString(),
                        "version" to 0,
                        "book" to domain.apply(null, null),
                    )
                dao.save(Snapshot("local", state.toString()))
            }
            local.edit().putBoolean("active", true).putBoolean("preferLocal", true).apply()
            "local"
        }

    private fun http(path: String, data: JSONObject?, token: String? = null): JSONObject {
        val conn = URL(BuildConfig.FOOD_API + path).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 10000
        conn.readTimeout = 16000
        try {
            conn.setRequestProperty("User-Agent", "PepsFood Android")
            token?.let { conn.setRequestProperty("Authorization", "Bearer " + it) }
            if (data != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(data.toString().toByteArray()) }
            }
            if (conn.responseCode !in 200..299)
                throw ApiError(
                    conn.responseCode,
                    runCatching {
                            JSONObject(conn.errorStream.bufferedReader().use { it.readText() })
                                .getString("message")
                        }
                        .getOrDefault("Service indisponible."),
                )
            return JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    private fun call(id: String, path: String, data: JSONObject? = null): JSONObject {
        val session = vault.read() ?: error("Connexion requise.")
        check(session.getString("id") == id)
        return try {
            http(path, data, session.getString("access"))
        } catch (e: ApiError) {
            if (e.status != 401) throw e
            val next = http("/v1/auth/refresh", obj("refreshToken" to session.getString("refresh")))
            vault.write(id, next.getString("accessToken"), next.getString("refreshToken"))
            http(path, data, next.getString("accessToken"))
        }
    }

    suspend fun supportsOidc() =
        withContext(Dispatchers.IO) {
            http("/v1/food/status", null).getJSONObject("sso").getBoolean("android")
        }

    suspend fun startOidc() =
        withContext(Dispatchers.IO) { http("/v1/pepsid/mobile/start", obj("app" to "food")) }

    suspend fun finishOidc(flow: String, token: String) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val s = http("/v1/pepsid/mobile/exchange", obj("flow" to flow, "idToken" to token))
                val id = s.getJSONObject("user").getString("id")
                vault.write(id, s.getString("accessToken"), s.getString("refreshToken"))
                id
            }
        }

    suspend fun lookup(code: String) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                require(code.matches(Regex("[0-9]{8}|[0-9]{12,14}"))) { "Code-barres invalide." }
                call(requireNotNull(account()), "/v1/food/lookup/" + code)
            }
        }

    suspend fun login(user: String, password: String) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val s = http("/v1/auth/login", obj("username" to user, "password" to password))
                val id = s.getJSONObject("user").getString("id")
                vault.write(id, s.getString("accessToken"), s.getString("refreshToken"))
                id
            }
        }

    suspend fun logout() =
        withContext(Dispatchers.IO) {
            lock.withLock {
                local.edit().putBoolean("active", false).remove("preferLocal").apply()
                val s = vault.read()
                try {
                    if (s != null)
                        http("/v1/auth/logout", obj("refreshToken" to s.getString("refresh")))
                } finally {
                    vault.clear()
                }
            }
        }

    suspend fun catalog(id: String, suffix: String) =
        withContext(Dispatchers.IO) { lock.withLock { call(id, "/v1/food/recipes" + suffix) } }

    suspend fun households(id: String) =
        withContext(Dispatchers.IO) {
            lock.withLock { call(id, "/v1/food/households").getJSONArray("items").objects() }
        }

    suspend fun selectHousehold(id: String, household: String, accept: Boolean) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                check(dao.queue(id).isEmpty()) { "Synchronisez la file avant de changer de foyer." }
                if (accept) call(id, "/v1/food/households/" + household + "/accept", obj())
                val snapshot = call(id, "/v1/food/households/" + household)
                dao.save(Snapshot(id, snapshot.toString()))
            }
        }

    suspend fun stage(id: String, action: JSONObject) =
        lock.withLock {
            stageLocked(id, action)
            if (id != "local") schedule(id)
        }

    suspend fun stageShopping(id: String, household: String, items: List<JSONObject>) =
        lock.withLock {
            db.withTransaction {
                val current = dao.snapshot(id)?.let { JSONObject(it.body).getString("id") }
                check(current == household) { "Le foyer a changé. Rouvrez le catalogue." }
                for (item in items) stageLocked(id, obj("type" to "item", "item" to item))
            }
            schedule(id)
        }

    private suspend fun stageLocked(id: String, action: JSONObject) {
        check(account() == id)
        val snapshot =
            JSONObject(dao.snapshot(id)?.body ?: error("Synchronisez d’abord votre foyer."))
        if (id == "local") {
            val book = domain.apply(snapshot.getJSONObject("book"), action)
            snapshot
                .put("book", book.getJSONObject("book"))
                .put("version", snapshot.getInt("version") + 1)
            dao.save(Snapshot(id, snapshot.toString()))
            return
        }
        val queue = dao.queue(id)
        check(queue.none { it.error.isNotEmpty() }) {
            "Une modification requiert une vérification."
        }
        val prior =
            queue.lastOrNull()?.preview?.takeIf { it.isNotBlank() }?.let { JSONObject(it) }
                ?: snapshot.getJSONObject("book")
        val projected = domain.apply(prior, action)
        val request =
            obj(
                "allocated" to projected.getJSONArray("allocated"),
                "opId" to UUID.randomUUID().toString(),
                "version" to snapshot.getInt("version") + queue.size,
                "action" to action,
            )
        dao.add(
            Pending(
                account = id,
                household = snapshot.getString("id"),
                request = request.toString(),
                preview = projected.getJSONObject("book").toString(),
            )
        )
    }

    suspend fun sync(id: String) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (id == "local" || account() != id) return@withLock
                val base = "/v1/food/households"
                val homes = call(id, base).getJSONArray("items").objects()
                val previous = dao.snapshot(id)?.let { JSONObject(it.body).getString("id") }
                val home =
                    (homes.find { it.getString("id") == previous && it.getBoolean("accepted") }
                            ?: homes.first { it.getBoolean("personal") })
                        .getString("id")
                for (p in dao.queue(id)) {
                    if (p.error.isNotEmpty()) break
                    try {
                        if (p.household != home) {
                            dao.update(
                                p.copy(error = "Accès au foyer retiré. Écartez la file locale.")
                            )
                            break
                        }
                        val response = call(id, "$base/$home/mutations", JSONObject(p.request))
                        db.withTransaction {
                            dao.save(Snapshot(id, response.toString()))
                            dao.remove(p)
                        }
                    } catch (e: ApiError) {
                        if (e.status >= 500 || e.status == 429) throw e
                        dao.update(p.copy(error = e.message ?: "Vérifiez la modification."))
                        break
                    }
                }
                val cached = dao.snapshot(id)?.let { JSONObject(it.body) }
                val path =
                    if (cached?.optString("id") == home)
                        "$base/$home/sync?version=" + cached.getInt("version")
                    else "$base/$home"
                val response = call(id, path)
                if (!response.isNull("book")) dao.save(Snapshot(id, response.toString()))
            }
        }

    suspend fun discard(id: String) =
        lock.withLock {
            check(account() == id)
            val rows = dao.queue(id)
            check(rows.firstOrNull()?.error?.isNotEmpty() == true)
            db.withTransaction { rows.forEach { dao.remove(it) } }
        }

    fun schedule(id: String) {
        val work =
            OneTimeWorkRequestBuilder<FoodSync>()
                .setInputData(workDataOf("account" to id))
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("food-" + id, ExistingWorkPolicy.APPEND_OR_REPLACE, work)
    }
}

class FoodSync(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result =
        try {
            FoodStore.get(applicationContext).sync(inputData.getString("account")!!)
            Result.success()
        } catch (e: java.io.IOException) {
            Result.retry()
        } catch (e: ApiError) {
            if (e.status >= 500 || e.status == 429) Result.retry() else Result.failure()
        }
}
