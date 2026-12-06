package com.example.remindme

import android.Manifest
import android.app.*
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 2); set(Calendar.SECOND, 0) }
    private val fmt = SimpleDateFormat("EEE, MMM d yyyy  h:mm a", Locale.getDefault())
    private lateinit var list: LinearLayout
    private lateinit var whenBtn: Button

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        val d = resources.displayMetrics.density
        val pad = (16 * d).toInt()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad * 2, pad, pad) }
        root.addView(TextView(this).apply { text = "RemindMe"; textSize = 26f })
        val title = EditText(this).apply { hint = "What to remember?"; inputType = InputType.TYPE_CLASS_TEXT }
        root.addView(title)
        whenBtn = Button(this).apply { setOnClickListener { pick() } }
        root.addView(whenBtn)
        root.addView(Button(this).apply {
            text = "Add reminder"
            setOnClickListener {
                val t = title.text.toString().trim().replace("|", "/").replace("\n", " ")
                if (t.isEmpty()) { toast("Type a title first"); return@setOnClickListener }
                if (cal.timeInMillis <= System.currentTimeMillis()) { toast("Pick a future time"); return@setOnClickListener }
                val r = Rem((System.currentTimeMillis() / 1000 % 1000000000).toInt(), cal.timeInMillis, t)
                val all = Store.load(this@MainActivity); all.add(r); Store.save(this@MainActivity, all)
                Sched.set(this@MainActivity, r)
                title.setText(""); refresh()
                toast("Alarms set: the day before and on the day")
            }
        })
        root.addView(TextView(this).apply { text = "\nUpcoming"; textSize = 18f })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
        setContentView(ScrollView(this).apply { addView(root) })
        refresh()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun pick() {
        DatePickerDialog(this, { _, y, m, day ->
            cal.set(y, m, day)
            TimePickerDialog(this, { _, h, min ->
                cal.set(Calendar.HOUR_OF_DAY, h); cal.set(Calendar.MINUTE, min); refresh()
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun refresh() {
        whenBtn.text = "When: " + fmt.format(cal.time)
        list.removeAllViews()
        val now = System.currentTimeMillis()
        Store.load(this).filter { it.at > now - 86400000L }.sortedBy { it.at }.forEach { r ->
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            row.addView(TextView(this).apply {
                text = r.title + "\n" + fmt.format(Date(r.at))
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Button(this).apply {
                text = "Delete"
                setOnClickListener {
                    Sched.cancel(this@MainActivity, r)
                    Store.save(this@MainActivity, Store.load(this@MainActivity).filter { it.id != r.id })
                    refresh()
                }
            })
            list.addView(row)
        }
    }
}
