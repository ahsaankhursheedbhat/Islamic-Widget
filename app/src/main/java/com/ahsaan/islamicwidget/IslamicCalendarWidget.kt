package com.ahsaan.islamicwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoField
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.min
import kotlin.math.sqrt

class IslamicCalendarWidget : AppWidgetProvider() {

    companion object {
        /** Moon sighting can differ by a day from the Umm al-Qura calendar. Set to -1, 0 or +1. */
        const val HIJRI_ADJUST_DAYS = 0L

        const val ACTION_REFRESH = "com.ahsaan.islamicwidget.REFRESH"

        private val MONTHS_EN = arrayOf(
            "Muharram", "Safar", "Rabi' al-awwal", "Rabi' al-thani",
            "Jumada al-awwal", "Jumada al-thani", "Rajab", "Sha'ban",
            "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
        )
        private val MONTHS_AR = arrayOf(
            "محرّم", "صفر", "ربيع الأول", "ربيع الآخر",
            "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
            "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
        )
        private val CELLS = intArrayOf(R.id.cell_0, R.id.cell_1, R.id.cell_2, R.id.cell_3, R.id.cell_4, R.id.cell_5, R.id.cell_6)
        private val LBLS = intArrayOf(R.id.lbl_0, R.id.lbl_1, R.id.lbl_2, R.id.lbl_3, R.id.lbl_4, R.id.lbl_5, R.id.lbl_6)
        private val NUMS = intArrayOf(R.id.num_0, R.id.num_1, R.id.num_2, R.id.num_3, R.id.num_4, R.id.num_5, R.id.num_6)
    }

    // ---------- lifecycle ----------

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(ctx, mgr, it) }
        scheduleMidnight(ctx)
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, newOptions: Bundle) {
        render(ctx, mgr, id)
    }

    override fun onEnabled(ctx: Context) = scheduleMidnight(ctx)

    override fun onDisabled(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java).cancel(refreshIntent(ctx, 1))
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        when (intent.action) {
            ACTION_REFRESH,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.intent.action.WALLPAPER_CHANGED" -> refreshAll(ctx)
        }
    }

    private fun refreshAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, IslamicCalendarWidget::class.java))
        ids.forEach { render(ctx, mgr, it) }
        scheduleMidnight(ctx)
    }

    private fun refreshIntent(ctx: Context, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, code,
            Intent(ctx, IslamicCalendarWidget::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun scheduleMidnight(ctx: Context) {
        val at = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault())
            .toInstant().toEpochMilli() + 5_000
        ctx.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC, at, refreshIntent(ctx, 1))
    }

    // ---------- rendering ----------

    private fun render(ctx: Context, mgr: AppWidgetManager, id: Int) {
        val density = ctx.resources.displayMetrics.density
        val opts = mgr.getAppWidgetOptions(id)
        val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250).coerceAtLeast(120)
        val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120).coerceAtLeast(80)
        var w = wDp * density
        var h = hDp * density
        val k = min(1f, sqrt(1_200_000f / (w * h)))   // keep bitmap small for RemoteViews
        w *= k; h *= k

        val night = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val (primary, secondary) = wallpaperColors(ctx)

        val textMain = if (night) Color.WHITE else darken(primary)
        val textSub = withAlpha(textMain, 0xCC)

        val rv = RemoteViews(ctx.packageName, R.layout.widget_islamic)
        rv.setImageViewBitmap(R.id.bg, glassBitmap(w.toInt(), h.toInt(), density * k, primary, secondary, night))

        // dates
        val today = LocalDate.now()
        val hijri = HijrahDate.from(today.plusDays(HIJRI_ADJUST_DAYS))
        val month = hijri.get(ChronoField.MONTH_OF_YEAR) - 1
        val locale = Locale.getDefault()

        rv.setTextViewText(R.id.tvDay, hijri.get(ChronoField.DAY_OF_MONTH).toString())
        rv.setTextViewText(R.id.tvWeekday, today.dayOfWeek.getDisplayName(TextStyle.FULL, locale))
        rv.setTextViewText(R.id.tvMonthAr, MONTHS_AR[month])
        rv.setTextViewText(R.id.tvMonthEn, "${MONTHS_EN[month]} ${hijri.get(ChronoField.YEAR)} AH")
        rv.setTextViewText(R.id.tvGregorian, today.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale)))
        rv.setTextColor(R.id.tvDay, textMain)
        rv.setTextColor(R.id.tvMonthAr, textMain)
        rv.setTextColor(R.id.tvMonthEn, textMain)
        rv.setTextColor(R.id.tvWeekday, textSub)
        rv.setTextColor(R.id.tvGregorian, textSub)

        // week strip (Hijri day numbers)
        val first = WeekFields.of(locale).firstDayOfWeek
        val start = today.with(TemporalAdjusters.previousOrSame(first))
        for (i in 0..6) {
            val d = start.plusDays(i.toLong())
            val hd = HijrahDate.from(d.plusDays(HIJRI_ADJUST_DAYS))
            rv.setTextViewText(LBLS[i], d.dayOfWeek.getDisplayName(TextStyle.NARROW, locale))
            rv.setTextViewText(NUMS[i], hd.get(ChronoField.DAY_OF_MONTH).toString())
            rv.setTextColor(LBLS[i], textSub)
            rv.setTextColor(NUMS[i], textMain)
            rv.setInt(CELLS[i], "setBackgroundResource", if (d == today) R.drawable.today_pill else 0)
        }

        rv.setOnClickPendingIntent(R.id.root, refreshIntent(ctx, 0))
        mgr.updateAppWidget(id, rv)
    }

    // ---------- wallpaper colours ----------

    private fun wallpaperColors(ctx: Context): Pair<Int, Int> {
        var p = Color.parseColor("#2E8B73")
        var s = Color.parseColor("#1F5F8B")
        if (Build.VERSION.SDK_INT >= 31) {            // Material You accents as a fallback
            p = ctx.getColor(android.R.color.system_accent1_500)
            s = ctx.getColor(android.R.color.system_accent2_500)
        }
        if (Build.VERSION.SDK_INT >= 27) {            // real wallpaper colours
            try {
                val wc = WallpaperManager.getInstance(ctx).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                if (wc != null) {
                    p = wc.primaryColor.toArgb()
                    s = (wc.secondaryColor ?: wc.primaryColor).toArgb()
                }
            } catch (_: Exception) { }
        }
        return p to s
    }

    // ---------- liquid glass ----------

    private fun glassBitmap(w: Int, h: Int, dens: Float, primary: Int, secondary: Int, night: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val radius = 28f * dens
        val inset = 1.5f * dens
        val rect = RectF(inset, inset, w - inset, h - inset)
        val wf = w.toFloat(); val hf = h.toFloat()

        val tint = if (night) mix(primary, Color.BLACK, 0.40f) else mix(primary, Color.WHITE, 0.50f)
        val tint2 = if (night) mix(secondary, Color.BLACK, 0.40f) else mix(secondary, Color.WHITE, 0.50f)
        val aTop = if (night) 0x78 else 0x8C
        val aBot = if (night) 0x5A else 0x66

        // 1. tinted body
        paint.shader = LinearGradient(0f, 0f, wf, hf,
            intArrayOf(withAlpha(tint, aTop), withAlpha(mix(tint, tint2, 0.6f), aBot)), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, radius, radius, paint)

        val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        c.save(); c.clipPath(clip)

        // 2. light refracting in from the top-left
        paint.shader = RadialGradient(wf * 0.12f, -hf * 0.15f, wf * 0.8f,
            intArrayOf(withAlpha(Color.WHITE, 0x70), withAlpha(Color.WHITE, 0)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, wf, hf, paint)

        // 3. coloured bloom bottom-right (secondary wallpaper colour)
        paint.shader = RadialGradient(wf * 0.95f, hf * 1.1f, wf * 0.6f,
            intArrayOf(withAlpha(mix(secondary, Color.WHITE, 0.25f), 0x70), withAlpha(secondary, 0)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, wf, hf, paint)

        // 4. glossy specular band across the top
        paint.shader = LinearGradient(0f, 0f, 0f, hf * 0.5f,
            intArrayOf(withAlpha(Color.WHITE, 0x44), withAlpha(Color.WHITE, 0)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, wf, hf * 0.5f, paint)

        // 5. soft inner shade at the bottom edge for thickness
        paint.shader = LinearGradient(0f, hf * 0.7f, 0f, hf,
            intArrayOf(withAlpha(Color.BLACK, 0), withAlpha(Color.BLACK, 0x26)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, hf * 0.7f, wf, hf, paint)
        c.restore()

        // 6. glass rim: bright on the lit corners, faint in the middle
        paint.shader = LinearGradient(0f, 0f, wf, hf,
            intArrayOf(withAlpha(Color.WHITE, 0xE0), withAlpha(Color.WHITE, 0x22),
                withAlpha(Color.WHITE, 0x14), withAlpha(Color.WHITE, 0x99)),
            floatArrayOf(0f, 0.4f, 0.6f, 1f), Shader.TileMode.CLAMP)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.6f * dens
        c.drawRoundRect(rect, radius, radius, paint)

        // 7. second hairline just inside the rim
        val inner = RectF(rect).apply { inset(2.6f * dens, 2.6f * dens) }
        paint.shader = null
        paint.color = withAlpha(Color.WHITE, 0x1C)
        paint.strokeWidth = 1f * dens
        c.drawRoundRect(inner, radius - 2.6f * dens, radius - 2.6f * dens, paint)
        return bmp
    }

    // ---------- colour helpers ----------

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)

    private fun mix(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
    )

    private fun darken(color: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[1] = min(1f, hsv[1] + 0.1f)
        hsv[2] = 0.16f
        return Color.HSVToColor(hsv)
    }
}
