package dev.vitasync.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException

private val stepPermission = HealthPermission.getReadPermission(StepsRecord::class)
private val distancePermission = HealthPermission.getReadPermission(DistanceRecord::class)
private val exercisePermission = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
private val sleepPermission = HealthPermission.getReadPermission(SleepSessionRecord::class)
private val weightPermission = HealthPermission.getReadPermission(WeightRecord::class)
private val metricsByPermission: Map<String, AggregateMetric<*>> = mapOf(
    stepPermission to StepsRecord.COUNT_TOTAL,
    distancePermission to DistanceRecord.DISTANCE_TOTAL,
    exercisePermission to ExerciseSessionRecord.EXERCISE_DURATION_TOTAL,
    sleepPermission to SleepSessionRecord.SLEEP_DURATION_TOTAL,
    weightPermission to WeightRecord.WEIGHT_AVG,
)

internal fun healthDayBounds(date: LocalDate, zone: ZoneId) =
    date.atStartOfDay(zone).toInstant() to date.plusDays(1).atStartOfDay(zone).toInstant()

@Composable
internal fun HealthConnectCard(date: LocalDate) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var foreground by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var refresh by remember { mutableIntStateOf(0) }
    var grants by remember { mutableStateOf(emptySet<String>()) }
    var readings by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    val availability = remember(context, refresh) {
        runCatching { HealthConnectClient.getSdkStatus(context) }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)
    }
    val permissionRequest = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        refresh++
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { foreground = true; refresh++ }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { foreground = false; readings = emptyList() }
    LaunchedEffect(date, refresh, availability, foreground) {
        readings = emptyList()
        grants = emptySet()
        failure = null
        if (!foreground || availability != HealthConnectClient.SDK_AVAILABLE) return@LaunchedEffect
        loading = true
        try {
            val client = HealthConnectClient.getOrCreate(context)
            grants = client.permissionController.getGrantedPermissions().intersect(metricsByPermission.keys)
            if (grants.isNotEmpty()) {
                val (start, end) = healthDayBounds(date, ZoneId.systemDefault())
                val result = client.aggregate(AggregateRequest(grants.mapTo(mutableSetOf()) { metricsByPermission.getValue(it) },
                    TimeRangeFilter.between(start, end)))
                readings = buildList {
                    result[StepsRecord.COUNT_TOTAL]?.let { add(it.toString() + " steps") }
                    result[DistanceRecord.DISTANCE_TOTAL]?.let { add(it.inKilometers.pretty() + " km distance") }
                    result[ExerciseSessionRecord.EXERCISE_DURATION_TOTAL]?.let { add(it.toMinutes().toString() + " min exercise") }
                    result[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.let { add((it.toMinutes() / 60.0).pretty() + " h sleep") }
                    result[WeightRecord.WEIGHT_AVG]?.let { add(it.inKilograms.pretty() + " kg average weight") }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SecurityException) {
            grants = emptySet()
            failure = "Access changed. Choose which data you want to view."
        } catch (_: Exception) {
            failure = "Could not read Health Connect for this date."
        } finally {
            loading = false
        }
    }
    Panel(Modifier.fillMaxWidth()) {
        Section("Health Connect")
        Empty("Read a separate daily summary from Android. VitaSync keeps manual logs and widget totals separate.")
        when (availability) {
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                Empty("Install or update Health Connect in Google Play to use this feature.")
            HealthConnectClient.SDK_AVAILABLE -> {
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                else if (failure != null) Empty(checkNotNull(failure))
                else if (grants.isNotEmpty() && readings.isEmpty()) Empty("No shared records for this date.")
                readings.forEach { Text(it) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (grants.size < metricsByPermission.size) TextButton(enabled = !loading, onClick = {
                        try {
                            permissionRequest.launch(metricsByPermission.keys - grants)
                        } catch (_: ActivityNotFoundException) {
                            failure = "Health Connect permission settings are unavailable."
                        }
                    }) { Text("Choose data") }
                    if (grants.isNotEmpty() || failure != null) TextButton(enabled = !loading,
                        onClick = { refresh++ }) { Text("Refresh") }
                }
            }
            else -> Empty("Health Connect is unavailable on this device. Manual logging remains available.")
        }
    }
}
