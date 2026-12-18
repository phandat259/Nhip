package app.nhip.car.car

import android.os.Handler
import android.os.Looper
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.EnergyLevel
import androidx.car.app.hardware.info.Mileage
import androidx.car.app.hardware.info.Speed
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import app.nhip.car.media.MediaRepo
import java.time.LocalDateTime
import kotlin.math.roundToInt

/**
 * Trang chủ trên màn xe. Dùng mẫu dẫn đường của Android Auto để được một Surface
 * toàn màn hình, rồi tự vẽ giao diện Nhịp lên đó (SurfaceRenderer).
 */
class HomeScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

    private val handler = Handler(Looper.getMainLooper())
    private var themeOverride: Boolean? = null   // null = theo xe
    private var speedKmh: Int? = null
    private var batteryPct: Int? = null
    private var fuelPct: Int? = null
    private var rangeKm: Int? = null
    private var odoStartM: Float? = null
    private var tripKm: Float? = null

    private val renderer = SurfaceRenderer(
        state = { buildState() },
        onTap = { tap -> handleTap(tap) },
    )

    private val tick = object : Runnable {
        override fun run() {
            renderer.render()
            handler.postDelayed(this, 1000)
        }
    }

    private val speedListener = OnCarDataAvailableListener<Speed> { speed ->
        speedKmh = readKmh(speed.displaySpeedMetersPerSecond) ?: readKmh(speed.rawSpeedMetersPerSecond)
        renderer.render()
    }

    private val energyListener = OnCarDataAvailableListener<EnergyLevel> { e ->
        batteryPct = readInt(e.batteryPercent)
        fuelPct = readInt(e.fuelPercent)
        rangeKm = readFloat(e.rangeRemainingMeters)?.let { (it / 1000f).roundToInt() }
        renderer.render()
    }

    private val mileageListener = OnCarDataAvailableListener<Mileage> { m ->
        val odo = readFloat(m.odometerMeters)
        if (odo != null) {
            val start = odoStartM ?: odo.also { odoStartM = it }
            tripKm = ((odo - start) / 1000f).coerceAtLeast(0f)
        }
        renderer.render()
    }

    private val mediaListener: () -> Unit = { renderer.render() }

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(renderer)
        MediaRepo.attach(carContext, mediaListener)
        // Mỗi loại dữ liệu đăng ký riêng: xe không cung cấp loại nào thì chỉ loại đó hiện "--".
        val executor = ContextCompat.getMainExecutor(carContext)
        withCarInfo { it.addSpeedListener(executor, speedListener) }
        withCarInfo { it.addEnergyLevelListener(executor, energyListener) }
        withCarInfo { it.addMileageListener(executor, mileageListener) }
        handler.post(tick)
    }

    override fun onDestroy(owner: LifecycleOwner) {
        handler.removeCallbacks(tick)
        MediaRepo.detach(mediaListener)
        withCarInfo { it.removeSpeedListener(speedListener) }
        withCarInfo { it.removeEnergyLevelListener(energyListener) }
        withCarInfo { it.removeMileageListener(mileageListener) }
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(null)
    }

    fun redraw() = renderer.render()

    /** Gọi CarInfo an toàn: Android Auto cũ (Car API < 3) hoặc thiếu quyền sẽ bỏ qua. */
    private fun withCarInfo(block: (androidx.car.app.hardware.info.CarInfo) -> Unit) {
        try {
            block(carContext.getCarService(CarHardwareManager::class.java).carInfo)
        } catch (e: Throwable) {
            // Không hỗ trợ: giữ "--" trên màn xe.
        }
    }

    override fun onGetTemplate(): Template {
        val strip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Phát/Dừng")
                    .setOnClickListener { handleTap(Tap.PLAY_PAUSE) }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Bài sau")
                    .setOnClickListener { handleTap(Tap.NEXT) }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Ngày/Đêm")
                    .setOnClickListener {
                        themeOverride = !isDark()
                        renderer.render()
                    }
                    .build()
            )
            .build()
        return NavigationTemplate.Builder()
            .setActionStrip(strip)
            .build()
    }

    private fun handleTap(tap: Tap) {
        when (tap) {
            Tap.PREV -> MediaRepo.previous()
            Tap.PLAY_PAUSE -> MediaRepo.playPause()
            Tap.NEXT -> MediaRepo.next()
        }
        renderer.render()
    }

    private fun isDark(): Boolean = themeOverride ?: carContext.isDarkMode

    private fun buildState() = UiState(
        speedKmh = speedKmh,
        batteryPct = batteryPct ?: fuelPct,
        isEv = batteryPct != null,
        rangeKm = rangeKm,
        tripKm = tripKm,
        dark = isDark(),
        media = MediaRepo.current(),
        mediaAllowed = MediaRepo.hasPermission(carContext),
        now = LocalDateTime.now(),
    )

    private fun readFloat(value: CarValue<Float>): Float? {
        val v = value.value
        return if (value.status == CarValue.STATUS_SUCCESS && v != null) v else null
    }

    private fun readInt(value: CarValue<Float>): Int? = readFloat(value)?.roundToInt()

    private fun readKmh(value: CarValue<Float>): Int? {
        val v = value.value
        return if (value.status == CarValue.STATUS_SUCCESS && v != null) (v * 3.6f).roundToInt() else null
    }
}
