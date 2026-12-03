package com.nabtakir.smarthome

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import java.io.IOException
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private var socket: BluetoothSocket? = null
    private var readerThread: Thread? = null
    private var connected = false
    private lateinit var status: TextView
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var matrixCells: Array<Array<ToggleButton>>
    private val latest = linkedMapOf(
        "TEMP" to "--", "HUM" to "--", "AIR" to "--",
        "LIGHT" to "--", "RAIN" to "--", "DOOR" to "--",
        "SECURITY" to "--", "MOTION" to "--"
    )
    private val green = Color.rgb(22, 134, 91)
    private val dark = Color.rgb(16, 42, 36)
    private val pale = Color.rgb(239, 247, 243)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildShell()
        showDashboard()
        ensureBluetoothPermission()
    }

    private fun ensureBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 100)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            refreshStatus()
        }
    }

    private fun buildShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pale)
            setPadding(16, 12, 16, 12)
        }
        val header = TextView(this).apply {
            text = "ERINOV SMART HOME"
            textSize = 21f
            setTextColor(white)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setBackgroundColor(dark)
            setPadding(8, 18, 8, 18)
        }
        root.addView(header, LinearLayout.LayoutParams(-1, -2))
        status = TextView(this).apply {
            text = "● غير متصل بـ HC-05"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(8, 12, 8, 12)
        }
        root.addView(status)
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("الرئيسية", "LCD", "الرسم 8×8", "التحكم").forEachIndexed { index, label ->
            nav.addView(makeButton(label) {
                when (index) {
                    0 -> showDashboard()
                    1 -> showLcd()
                    2 -> showMatrixEditor()
                    3 -> showControls()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(2, 2, 2, 2) })
        }
        root.addView(nav)
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(4, 8, 4, 24)
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun refreshStatus() {
        status.text = if (connected) "● متصل بـ HC-05" else "● غير متصل بـ HC-05"
        status.setTextColor(if (connected) green else Color.DKGRAY)
    }

    private fun clearContent(title: String) {
        content.removeAllViews()
        val t = TextView(this).apply {
            text = title
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(dark)
            setPadding(4, 8, 4, 14)
        }
        content.addView(t)
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
        }

    private fun addLabel(text: String) {
        content.addView(TextView(this).apply {
            this.text = text
            textSize = 16f
            setTextColor(dark)
            setPadding(8, 8, 8, 8)
        })
    }

    private fun addCard(label: String, value: String) {
        val card = TextView(this).apply {
            text = "$label\n$value"
            textSize = 17f
            setTextColor(dark)
            setBackgroundColor(white)
            setPadding(18, 18, 18, 18)
        }
        content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { setMargins(3, 4, 3, 4) })
    }

    private fun showDashboard() {
        clearContent("مراقبة المنزل")
        content.addView(makeButton(if (connected) "قطع الاتصال" else "الاتصال بوحدة HC-05") {
            if (connected) disconnect() else chooseDevice()
        })
        addLabel("بيانات الحساسات تصل تلقائيًا عند إرسالها من Arduino:")
        latest.forEach { (key, value) ->
            val label = when (key) {
                "TEMP" -> "درجة الحرارة"
                "HUM" -> "الرطوبة"
                "AIR" -> "جودة الهواء"
                "LIGHT" -> "الإضاءة"
                "RAIN" -> "المطر"
                "DOOR" -> "الباب"
                "SECURITY" -> "الحماية"
                else -> "الحركة"
            }
            addCard(label, value)
        }
        content.addView(makeButton("تحديث الحالة") { sendCommand("STATUS") })
    }

    private fun showLcd() {
        clearContent("إرسال رسالة إلى LCD")
        val input = EditText(this).apply {
            hint = "اكتب رسالة قصيرة (حتى 32 حرفًا)"
            setSingleLine(false)
            maxLines = 2
        }
        content.addView(input)
        content.addView(makeButton("إرسال إلى الشاشة") {
            val message = input.text.toString().replace("\n", " ").trim()
            if (message.isNotEmpty() && message.length <= 32) {
                sendCommand("LCD:$message")
                Toast.makeText(this, "تم إرسال الأمر", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "اكتب رسالة من 1 إلى 32 حرفًا", Toast.LENGTH_SHORT).show()
            }
        })
        addLabel("سيعرض Arduino الرسالة مؤقتًا ثم يعود إلى صفحات معلومات المنزل.")
    }

    private fun showMatrixEditor() {
        clearContent("محرر Dot Matrix — 8×8")
        addLabel("المس الخلايا لتشغيل النقاط أو إطفائها. يمكن الرسم بالإصبع.")
        val grid = GridLayout(this).apply {
            rowCount = 8
            columnCount = 8
            setBackgroundColor(Color.rgb(26, 36, 34))
            setPadding(6, 6, 6, 6)
        }
        matrixCells = Array(8) { r ->
            Array(8) { c ->
                ToggleButton(this).apply {
                    textOn = "●"
                    textOff = ""
                    text = ""
                    isChecked = false
                    setTextColor(Color.BLACK)
                    setBackgroundTintList(android.content.res.ColorStateList(
                        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                        intArrayOf(Color.rgb(44, 220, 130), Color.rgb(63, 76, 72))
                    ))
                    setOnTouchListener { _, event ->
                        if (event.action == android.view.MotionEvent.ACTION_MOVE &&
                            event.x >= 0 && event.y >= 0) {
                            isChecked = true
                        }
                        false
                    }
                }.also { cell ->
                    grid.addView(cell, GridLayout.LayoutParams().apply {
                        width = 0
                        height = 0
                        rowSpec = GridLayout.spec(r, 1f)
                        columnSpec = GridLayout.spec(c, 1f)
                        setMargins(3, 3, 3, 3)
                    })
                }
            }
        }
        content.addView(grid, LinearLayout.LayoutParams(-1, 340).apply { setMargins(0, 8, 0, 8) })
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(makeButton("مسح") {
            for (r in 0..7) for (c in 0..7) matrixCells[r][c].isChecked = false
        }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(makeButton("قلب أفقي") {
            for (r in 0..7) {
                val old = (0..7).map { matrixCells[r][it].isChecked }
                for (c in 0..7) matrixCells[r][c].isChecked = old[7-c]
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(actions)
        content.addView(makeButton("إرسال الرسم إلى Dot Matrix") {
            val values = (0..7).map { r ->
                var value = 0
                for (c in 0..7) if (matrixCells[r][c].isChecked) value = value or (1 shl (7-c))
                value
            }
            sendCommand("MATRIX:" + values.joinToString(","))
        })
        content.addView(makeButton("عرض وجه مبتسم") { sendCommand("ICON:SMILE") })
        content.addView(makeButton("عرض قلب") { sendCommand("ICON:HEART") })
        content.addView(makeButton("مسح المصفوفة") { sendCommand("MATRIX:CLEAR") })
    }

    private fun showControls() {
        clearContent("التحكم بالمنزل")
        content.addView(makeButton("تفعيل الحماية") { sendCommand("SEC:ON") })
        content.addView(makeButton("تعطيل الحماية") { sendCommand("SEC:OFF") })
        content.addView(makeButton("فتح الباب") { sendCommand("DOOR:OPEN") })
        content.addView(makeButton("إغلاق الباب") { sendCommand("DOOR:CLOSE") })
        content.addView(makeButton("طلب حالة النظام") { sendCommand("STATUS") })
        addLabel("ملاحظة: يجب أن يتحقق Arduino من أوامر التحكم قبل تنفيذها.")
    }

    private fun chooseDevice() {
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            ensureBluetoothPermission()
            return
        }
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null) {
            Toast.makeText(this, "Bluetooth غير متوفر في هذا الهاتف", Toast.LENGTH_LONG).show()
            return
        }
        if (!adapter.isEnabled) {
            Toast.makeText(this, "فعّل Bluetooth من إعدادات الهاتف أولًا", Toast.LENGTH_LONG).show()
            return
        }
        val devices = try { adapter.bondedDevices.toList() } catch (_: SecurityException) { emptyList() }
        if (devices.isEmpty()) {
            Toast.makeText(this, "اقرن الهاتف مع HC-05 من إعدادات Bluetooth أولًا", Toast.LENGTH_LONG).show()
            return
        }
        val names = devices.map { "${it.name ?: "Bluetooth device"}  (${it.address})" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("اختر وحدة HC-05 المقترنة")
            .setItems(names) { _, which -> connect(devices[which]) }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun connect(device: BluetoothDevice) {
        status.text = "جارٍ الاتصال..."
        thread {
            try {
                val s = device.createRfcommSocketToServiceRecord(sppUuid)
                BluetoothAdapter.getDefaultAdapter()?.cancelDiscovery()
                s.connect()
                socket = s
                connected = true
                runOnUiThread {
                    refreshStatus()
                    Toast.makeText(this, "تم الاتصال بنجاح", Toast.LENGTH_SHORT).show()
                    showDashboard()
                }
                startReader(s)
            } catch (e: Exception) {
                connected = false
                runOnUiThread {
                    refreshStatus()
                    Toast.makeText(this, "فشل الاتصال: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun startReader(s: BluetoothSocket) {
        readerThread = thread {
            val buffer = StringBuilder()
            try {
                val input = s.inputStream
                while (connected) {
                    val b = input.read()
                    if (b == -1) break
                    val ch = b.toChar()
                    if (ch == '\n') {
                        val line = buffer.toString().trim()
                        buffer.clear()
                        if (line.isNotEmpty()) handleIncoming(line)
                    } else if (ch != '\r' && buffer.length < 160) {
                        buffer.append(ch)
                    } else if (buffer.length >= 160) {
                        buffer.clear()
                    }
                }
            } catch (_: IOException) {
                // Connection closed.
            } finally {
                connected = false
                runOnUiThread { refreshStatus() }
            }
        }
    }

    private fun handleIncoming(line: String) {
        val parts = line.split(":", limit = 2)
        if (parts.size == 2 && latest.containsKey(parts[0].uppercase())) {
            latest[parts[0].uppercase()] = parts[1]
            runOnUiThread {
                if (content.childCount > 0) {
                    // Refresh dashboard only when currently showing dashboard.
                    val heading = (content.getChildAt(0) as? TextView)?.text?.toString()
                    if (heading == "مراقبة المنزل") showDashboard()
                }
            }
        } else {
            runOnUiThread {
                Toast.makeText(this, line, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun sendCommand(command: String) {
        val s = socket
        if (!connected || s == null) {
            Toast.makeText(this, "اتصل بوحدة HC-05 أولًا", Toast.LENGTH_SHORT).show()
            return
        }
        thread {
            try {
                s.outputStream.write((command + "\n").toByteArray(Charsets.UTF_8))
                s.outputStream.flush()
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "تعذر إرسال الأمر: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun disconnect() {
        connected = false
        try { socket?.close() } catch (_: Exception) {}
        socket = null
        refreshStatus()
        showDashboard()
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }
}
