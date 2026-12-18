package app.nhip.car

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.nhip.car.media.MediaRepo

/** Màn hình trên điện thoại: hướng dẫn bật Android Auto và cấp quyền đọc nhạc. */
class MainActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            setBackgroundColor(Color.parseColor("#EEF0EC"))
        }

        column.addView(TextView(this).apply {
            text = "nhịp"
            textSize = 34f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0B6B57"))
        })

        column.addView(paragraph("Giao diện riêng cho màn xe, chạy qua Android Auto."))

        status = paragraph("")
        status.typeface = Typeface.DEFAULT_BOLD
        column.addView(status)

        column.addView(Button(this).apply {
            text = "Cho phép đọc bài đang phát"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        })

        column.addView(paragraph(
            "Nếu Android báo \"Cài đặt bị hạn chế\" khi bật quyền: bấm nút dưới › dấu ba chấm ở góc trên › " +
            "Cho phép cài đặt bị hạn chế, rồi bấm lại nút \"Cho phép đọc bài đang phát\"."
        ))
        column.addView(Button(this).apply {
            text = "Mở thông tin ứng dụng Nhịp"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        })

        column.addView(heading("Lần đầu dùng với xe"))
        column.addView(paragraph(
            "1. Cài Nhịp bằng KingInstaller (Install as king) để Android Auto chấp nhận ứng dụng.\n" +
            "2. Kiểm tra trong KingInstaller › Check and Reinstall App › Nhịp: dòng Installed by phải là Cửa hàng Google Play.\n" +
            "3. Buộc dừng Android Auto (Cài đặt › Ứng dụng › Android Auto › Buộc dừng).\n" +
            "4. Cắm điện thoại vào xe hoặc nối không dây. Nhịp hiện trong danh sách ứng dụng trên màn xe.\n" +
            "5. Không thấy Nhịp: vào Android Auto › Tuỳ chỉnh trình chạy và bật Nhịp."
        ))

        column.addView(heading("Trên màn xe"))
        column.addView(paragraph(
            "Tốc độ, mức pin/xăng, quãng đường còn lại và số km chuyến này lấy từ xe (nếu xe cung cấp), giờ và ngày, bài đang phát.\n" +
            "Chạm nút trên màn xe để điều khiển nhạc, hoặc dùng các nút Phát/Dừng, Bài sau, Ngày/Đêm ở góc màn."
        ))

        setContentView(ScrollView(this).apply { addView(column) })
    }

    override fun onResume() {
        super.onResume()
        status.text = if (MediaRepo.hasPermission(this)) {
            "✓ Đã cho phép đọc bài đang phát"
        } else {
            "Chưa cho phép đọc bài đang phát. Bấm nút dưới, tìm Nhịp và bật lên."
        }
    }

    private fun paragraph(value: String) = TextView(this).apply {
        text = value
        textSize = 16f
        setTextColor(Color.parseColor("#12161A"))
        setLineSpacing(0f, 1.25f)
        setPadding(0, 16, 0, 16)
        gravity = Gravity.START
    }

    private fun heading(value: String) = TextView(this).apply {
        text = value
        textSize = 20f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.parseColor("#12161A"))
        setPadding(0, 40, 0, 8)
    }
}
