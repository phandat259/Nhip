package app.nhip.car.car

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/** Điểm vào mà Android Auto gọi khi người dùng mở Nhịp trên màn xe. */
class NhipCarAppService : CarAppService() {

    // Bản cài tay (không qua Play) cho phép mọi host. Trước khi phát hành,
    // thay bằng HostValidator.Builder(...).addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = NhipSession()
}

class NhipSession : Session() {
    private var home: HomeScreen? = null

    override fun onCreateScreen(intent: Intent): Screen {
        return HomeScreen(carContext).also { home = it }
    }

    /** Xe đổi ngày/đêm → vẽ lại theo chủ đề mới. */
    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        home?.redraw()
    }
}
