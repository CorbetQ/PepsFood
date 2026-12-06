package fr.pepsfood.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import org.json.JSONObject

class FoodReminder(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val store = FoodStore.get(applicationContext)
        val account = inputData.getString("account") ?: return Result.success()
        if (store.account() != account) return Result.success()
        val preferences = applicationContext.getSharedPreferences("alerts", Context.MODE_PRIVATE)
        if (!preferences.getBoolean(account, false)) return Result.success()
        val book =
            store.dao.snapshot(account)?.let { JSONObject(it.body).getJSONObject("book") }
                ?: return Result.success()
        val now = ZonedDateTime.now(ZoneId.of(book.getString("zone")))
        val day = now.toLocalDate()
        if (now.hour !in 9..19 || preferences.getString(account + ".sent", "") == day.toString())
            return Result.success()
        val count =
            book.getJSONArray("lots").objects().count {
                it.getInt("remaining") > 0 &&
                    !it.isNull("date") &&
                    it.getString("date") <= day.plusDays(3).toString()
            }
        if (count == 0) return Result.success()
        if (
            Build.VERSION.SDK_INT >= 33 &&
                applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
        )
            return Result.success()
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("dates", "Dates des lots", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val intent =
            PendingIntent.getActivity(
                applicationContext,
                0,
                Intent(applicationContext, FoodActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        if (store.account() != account) return Result.success()
        manager.notify(
            412,
            NotificationCompat.Builder(applicationContext, "dates")
                .setSmallIcon(R.drawable.food_mono)
                .setContentTitle("Dates à surveiller")
                .setContentText("$count lot(s) à vérifier dans PepsFood.")
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(intent)
                .setAutoCancel(true)
                .build(),
        )
        preferences.edit().putString(account + ".sent", day.toString()).apply()
        return Result.success()
    }

    companion object {
        fun set(context: Context, id: String, enabled: Boolean) {
            context
                .getSharedPreferences("alerts", Context.MODE_PRIVATE)
                .edit()
                .putBoolean(id, enabled)
                .apply()
            val manager = WorkManager.getInstance(context)
            if (enabled) {
                val task =
                    PeriodicWorkRequestBuilder<FoodReminder>(1, TimeUnit.HOURS)
                        .setInputData(workDataOf("account" to id))
                        .build()
                manager.enqueueUniquePeriodicWork(
                    "food-dates-" + id,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    task,
                )
            } else {
                manager.cancelUniqueWork("food-dates-" + id)
                context.getSystemService(NotificationManager::class.java).cancel(412)
            }
        }
    }
}
