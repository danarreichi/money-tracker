package id.danar.saku

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.*
import android.widget.*
import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal object HttpTrace {
    private const val channel = "saku_http"
    private val logs = ArrayDeque<String>()
    private val handler = Handler(Looper.getMainLooper())
    var listener: (() -> Unit)? = null

    fun setup(activity: Activity) {
        val prefs = activity.getSharedPreferences("debug",0)
        if (Build.VERSION.SDK_INT >= 33 && !prefs.contains("asked") &&
            activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            prefs.edit().putBoolean("asked",true).apply()
            activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),701)
        }
    }

    fun history() = logs.joinToString("\n\n")
    fun clear(context: Context) {
        logs.clear()
        context.getSystemService(NotificationManager::class.java).cancel(701)
        listener?.invoke()
    }

    fun show(context: Context, line: String) {
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        handler.post {
            logs.addFirst("$time  $line")
            if (logs.size > 50) logs.removeLast()
            listener?.invoke()
            runCatching {
                val manager = context.getSystemService(NotificationManager::class.java)
                if(!manager.areNotificationsEnabled()) return@runCatching
                manager.createNotificationChannel(NotificationChannel(channel,"HTTP debug",NotificationManager.IMPORTANCE_DEFAULT).apply {
                    setSound(null,null)
                    enableVibration(false)
                    setShowBadge(false)
                })
                val tap = PendingIntent.getActivity(context,701,Intent(context,TraceActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
                val style = Notification.InboxStyle()
                logs.take(5).forEach { style.addLine(it) }
                style.setSummaryText("Ketuk untuk riwayat HTTP")
                manager.notify(701,Notification.Builder(context,channel)
                    .setSmallIcon(android.R.drawable.stat_notify_sync)
                    .setContentTitle("Saku HTTP · "+line.substringBefore(" · "))
                    .setContentText(line.substringAfter(" · "))
                    .setContentIntent(tap).setStyle(style).setOnlyAlertOnce(true)
                    .setVisibility(Notification.VISIBILITY_SECRET).build())
            }
        }
    }
}

class TraceActivity : Activity() {
    private lateinit var output: TextView
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        output=TextView(this).apply { typeface=Typeface.MONOSPACE; textSize=14f; setTextIsSelectable(true) }
        val box=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(36,64,36,48)
            setOnApplyWindowInsetsListener { v,i ->
                v.setPadding(36,i.systemWindowInsetTop+32,36,i.systemWindowInsetBottom+32)
                i
            }
        }
        box.addView(TextView(this).apply {text="Saku  /  HTTP debug"; textSize=24f})
        box.addView(Button(this).apply {text="Bersihkan riwayat"; setOnClickListener {HttpTrace.clear(this@TraceActivity)} })
        box.addView(ScrollView(this).apply {addView(output)},LinearLayout.LayoutParams(-1,0,1f))
        setContentView(box)
    }
    override fun onStart() {
        super.onStart()
        HttpTrace.listener={output.text=HttpTrace.history().ifEmpty {"Belum ada request di sesi ini."}}
        HttpTrace.listener?.invoke()
    }
    override fun onStop() {
        HttpTrace.listener=null
        super.onStop()
    }
}
