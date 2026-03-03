package com.lifecalendar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Display
import android.view.SurfaceHolder
import android.view.WindowManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

class LifeCalendarWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine {
        return LifeCalendarEngine()
    }

    inner class LifeCalendarEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val drawRunnable = Runnable { drawFrame() }
        private var visible = false
        private var wakeTime = 0L

        private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private lateinit var settingsManager: SettingsManager

        private var goalName = "My Goal"
        private var startDateMillis = System.currentTimeMillis()
        private var endDateMillis = System.currentTimeMillis() + 86400000L * 30
        private var vacationStartMillis = 0L
        private var vacationEndMillis = 0L
        private var isLifeCalendar = false
        private var useCustomBg = false
        private var cachedBackground: android.graphics.Bitmap? = null

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            settingsManager = SettingsManager(this@LifeCalendarWallpaperService)
            
            // Load initial data
            coroutineScope.launch {
                goalName = settingsManager.goalNameFlow.first()
                startDateMillis = settingsManager.startDateFlow.first()
                endDateMillis = settingsManager.endDateFlow.first()
                vacationStartMillis = settingsManager.vacationStartFlow.first()
                vacationEndMillis = settingsManager.vacationEndFlow.first()
                isLifeCalendar = settingsManager.isLifeCalendarFlow.first()
                useCustomBg = settingsManager.useCustomBgFlow.first()
            }
        }

        override fun onDestroy() {
            super.onDestroy()
            handler.removeCallbacks(drawRunnable)
            coroutineScope.cancel()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                wakeTime = SystemClock.uptimeMillis()
                // Refresh data when becoming visible
                coroutineScope.launch {
                    goalName = settingsManager.goalNameFlow.first()
                    startDateMillis = settingsManager.startDateFlow.first()
                    endDateMillis = settingsManager.endDateFlow.first()
                    vacationStartMillis = settingsManager.vacationStartFlow.first()
                    vacationEndMillis = settingsManager.vacationEndFlow.first()
                    isLifeCalendar = settingsManager.isLifeCalendarFlow.first()
                    useCustomBg = settingsManager.useCustomBgFlow.first()
                }
                
                // Clear cached background to reload it if it changed
                cachedBackground?.recycle()
                cachedBackground = null
                
                drawFrame()
            } else {
                handler.removeCallbacks(drawRunnable)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            visible = false
            handler.removeCallbacks(drawRunnable)
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    drawWallpaper(canvas)
                }
            } finally {
                if (canvas != null) {
                    holder.unlockCanvasAndPost(canvas)
                }
            }

            // Schedule the next frame at ~60fps if visible
            handler.removeCallbacks(drawRunnable)
            if (visible) {
                handler.postDelayed(drawRunnable, 1000 / 60L)
            }
        }

        private fun drawWallpaper(canvas: Canvas) {
            val width = canvas.width.toFloat()
            val height = canvas.height.toFloat()

            // Calculate progress first so we can use percentage for the animation speeds
            val nowCal = java.util.Calendar.getInstance()
            nowCal.set(java.util.Calendar.HOUR_OF_DAY, 0)
            nowCal.set(java.util.Calendar.MINUTE, 0)
            nowCal.set(java.util.Calendar.SECOND, 0)
            nowCal.set(java.util.Calendar.MILLISECOND, 0)
            val nowMidnight = nowCal.timeInMillis

            val startCal = java.util.Calendar.getInstance().apply { timeInMillis = startDateMillis }
            startCal.set(java.util.Calendar.HOUR_OF_DAY, 0)
            startCal.set(java.util.Calendar.MINUTE, 0)
            startCal.set(java.util.Calendar.SECOND, 0)
            startCal.set(java.util.Calendar.MILLISECOND, 0)
            val startMidnight = startCal.timeInMillis

            val endCal = java.util.Calendar.getInstance().apply { timeInMillis = endDateMillis }
            endCal.set(java.util.Calendar.HOUR_OF_DAY, 0)
            endCal.set(java.util.Calendar.MINUTE, 0)
            endCal.set(java.util.Calendar.SECOND, 0)
            endCal.set(java.util.Calendar.MILLISECOND, 0)
            val endMidnight = endCal.timeInMillis

            val vacStartCal = java.util.Calendar.getInstance().apply { timeInMillis = vacationStartMillis }
            vacStartCal.set(java.util.Calendar.HOUR_OF_DAY, 0)
            vacStartCal.set(java.util.Calendar.MINUTE, 0)
            vacStartCal.set(java.util.Calendar.SECOND, 0)
            vacStartCal.set(java.util.Calendar.MILLISECOND, 0)
            val vacStartMidnight = vacStartCal.timeInMillis

            val vacEndCal = java.util.Calendar.getInstance().apply { timeInMillis = vacationEndMillis }
            vacEndCal.set(java.util.Calendar.HOUR_OF_DAY, 0)
            vacEndCal.set(java.util.Calendar.MINUTE, 0)
            vacEndCal.set(java.util.Calendar.SECOND, 0)
            vacEndCal.set(java.util.Calendar.MILLISECOND, 0)
            val vacEndMidnight = vacEndCal.timeInMillis

            val unitMs = if (isLifeCalendar) 1000f * 60 * 60 * 24 * 7 else 1000f * 60 * 60 * 24
            val rawTotalUnits = Math.round((endMidnight - startMidnight) / unitMs).coerceAtLeast(1).toInt()
            val rawElapsedUnits = Math.round((nowMidnight - startMidnight) / unitMs).toInt()

            var vacationUnitsTotal = 0
            var vacationUnitsElapsed = 0

            if (!isLifeCalendar && vacationStartMillis > 0L && vacationEndMillis > 0L) {
                val vacStart = vacStartMidnight.coerceAtLeast(startMidnight)
                val vacEnd = (vacEndMidnight + 24L * 60 * 60 * 1000L).coerceAtMost(endMidnight)
                if (vacStart < vacEnd) {
                    vacationUnitsTotal = Math.round((vacEnd - vacStart) / unitMs).toInt()
                }

                val nowCapped = nowMidnight.coerceAtMost(endMidnight)
                val vacEndElapsed = (vacEndMidnight + 24L * 60 * 60 * 1000L).coerceAtMost(nowCapped)
                if (vacStart < vacEndElapsed) {
                    vacationUnitsElapsed = Math.round((vacEndElapsed - vacStart) / unitMs).toInt()
                }
            }

            val totalUnits = (rawTotalUnits - vacationUnitsTotal).coerceAtLeast(1)
            val elapsedUnits = (rawElapsedUnits - vacationUnitsElapsed).coerceAtLeast(0)
            
            val unitsLeft = (totalUnits - elapsedUnits).coerceAtLeast(0)
            var percentage = (elapsedUnits.toFloat() / totalUnits.toFloat() * 100).toInt()
            if (percentage < 0) percentage = 0
            if (percentage > 100) percentage = 100

            // Draw Background
            if (useCustomBg) {
                if (cachedBackground == null) {
                    val bgFile = java.io.File(this@LifeCalendarWallpaperService.filesDir, "custom_bg.jpg")
                    if (bgFile.exists()) {
                        try {
                            cachedBackground = android.graphics.BitmapFactory.decodeFile(bgFile.absolutePath)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
                if (cachedBackground != null) {
                    val bitmap = cachedBackground!!
                    val scaleX = width / bitmap.width.toFloat()
                    val scaleY = height / bitmap.height.toFloat()
                    val scale = Math.max(scaleX, scaleY)
                    
                    val paintBg = Paint(Paint.FILTER_BITMAP_FLAG)
                    val matrix = android.graphics.Matrix()
                    // center pivot
                    matrix.postTranslate(-bitmap.width / 2f, -bitmap.height / 2f)
                    matrix.postScale(scale, scale)
                    matrix.postTranslate(width / 2f, height / 2f)
                    
                    canvas.drawBitmap(bitmap, matrix, paintBg)
                    // Dim the image with ~75% opacity black overlay for visibility of dots
                    canvas.drawColor(Color.parseColor("#BF000000")) 
                } else {
                    canvas.drawColor(Color.parseColor("#000000"))
                }
            } else {
                canvas.drawColor(Color.parseColor("#000000"))
            }

            // Time for animations
            val time = SystemClock.uptimeMillis()
            val timeSinceWake = time - wakeTime
            
            // "Urgency Pulse" Logic
            // Scales dynamically: 0% = 400ms, 10% = 370ms ... 100% = 100ms
            val pulseSpeed = (400.0 - (percentage / 10) * 30.0).coerceAtLeast(100.0)

            // Breathing animation from 0.4 to 1.0 alpha using dynamic urgency speed
            val pulseAlpha = (155 + 100 * sin(time / pulseSpeed)).toInt().coerceIn(0, 255)

            // Calculate Grid Size
            val maxGridWidth = if (isLifeCalendar) width * 0.90f else width * 0.75f
            val maxGridHeight = if (isLifeCalendar) height * 0.70f else height * 0.45f

            var cols = if (isLifeCalendar) 52 else 18
            
            val calSim = java.util.Calendar.getInstance()
            val computeLayout = { targetCols: Int ->
                var currentRow = 0
                var currentCol = 0
                var prevMonth = -1
                var prevYear = -1
                val pos = Array(rawTotalUnits) { IntArray(2) { -1 } }
                var validDotCount = 0
                for (i in 0 until rawTotalUnits) {
                    val dotMillis = if (isLifeCalendar) {
                        startMidnight + 12L * 60 * 60 * 1000L + i * 7L * 24L * 60 * 60 * 1000L
                    } else {
                        startMidnight + 12L * 60 * 60 * 1000L + i * 24L * 60 * 60 * 1000L
                    }
                    val isVacation = !isLifeCalendar && vacationStartMillis > 0L && vacationEndMillis > 0L &&
                            dotMillis >= vacStartMidnight && dotMillis <= vacEndMidnight + 24L * 60 * 60 * 1000L

                    if (isVacation) {
                        continue // Skip adding this day to our grid position
                    }

                    calSim.timeInMillis = dotMillis
                    val currentMonth = calSim.get(java.util.Calendar.MONTH)
                    val currentYear = calSim.get(java.util.Calendar.YEAR)
                    
                    if (!isLifeCalendar && validDotCount > 0 && (currentMonth != prevMonth || currentYear != prevYear)) {
                        if (currentCol > 0) {
                            currentRow++
                            currentCol = 0
                        }
                    } else if (currentCol >= targetCols) {
                        currentRow++
                        currentCol = 0
                    }
                    
                    pos[i][0] = currentRow
                    pos[i][1] = currentCol
                    prevMonth = currentMonth
                    prevYear = currentYear
                    currentCol++
                    validDotCount++
                }
                Pair(currentRow + 1, pos)
            }

            var layoutResult = computeLayout(cols)
            var rows = layoutResult.first
            var dotPositions = layoutResult.second
            
            var spacingX = maxGridWidth / cols
            var spacingY = maxGridHeight / rows

            var baseSpacing = spacingX
            if (!isLifeCalendar && rows * baseSpacing > maxGridHeight) {
                val ratio = maxGridWidth / maxGridHeight
                cols = Math.ceil(Math.sqrt(totalUnits * ratio.toDouble())).toInt()
                layoutResult = computeLayout(cols)
                rows = layoutResult.first
                dotPositions = layoutResult.second
                baseSpacing = Math.min(maxGridWidth / cols, maxGridHeight / rows)
            } else if (isLifeCalendar) {
                baseSpacing = Math.min(maxGridWidth / cols, maxGridHeight / rows)
            }
            
            val maxSpacing = width * 0.08f
            baseSpacing = baseSpacing.coerceAtMost(maxSpacing)
            val dotRadius = if (isLifeCalendar) baseSpacing * 0.40f else baseSpacing * 0.35f
            
            if (!isLifeCalendar) {
                spacingX = baseSpacing
                spacingY = (baseSpacing * 1.5f).coerceAtMost(maxGridHeight / rows)
            } else {
                spacingX = baseSpacing
                spacingY = baseSpacing
            }
            
            val actualGridWidth = cols * spacingX
            val actualGridHeight = rows * spacingY
            
            val paintMonthText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8E8E93")
                textSize = width * 0.035f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val monthTextSpace = if (isLifeCalendar) 0f else width * 0.1f // fixed space for month labels
            val groupWidth = actualGridWidth + monthTextSpace
            val groupLeft = (width - groupWidth) / 2f
            
            val centerY = height * 0.50f 
            val startX = groupLeft + monthTextSpace + spacingX / 2f
            val startY = centerY - actualGridHeight / 2f + spacingY / 2f

            val paintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8E8E93")
                textSize = width * 0.045f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }

            // Draw Goal Name above the dots
            val nameY = startY - spacingY - (width * 0.02f)
            canvas.drawText(goalName, width / 2f, nameY, paintText)

            val paintCircleComplete = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FFFFFF")
                style = Paint.Style.FILL
            }
            val paintCircleCurrent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FF453A")
                style = Paint.Style.FILL
                alpha = pulseAlpha
            }
            // Base style for future dots
            val paintCircleFuture = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#343434")
                style = Paint.Style.FILL
            }

            var lastPrintedMonthYear = ""
            val cal = java.util.Calendar.getInstance()
            val monthFormat = java.text.SimpleDateFormat("MMM", java.util.Locale.getDefault())
            val monthYearFormat = java.text.SimpleDateFormat("MMM yyyy", java.util.Locale.getDefault())

            var validDotCounter = 0
            for (i in 0 until rawTotalUnits) {
                val r = dotPositions[i][0]
                val c = dotPositions[i][1]
                
                if (r == -1) continue // Skip vacation dots that weren't assigned a position

                val x = startX + c * spacingX
                val y = startY + r * spacingY

                if (c == 0) {
                    val dotMillis = if (isLifeCalendar) {
                        startMidnight + 12L * 60 * 60 * 1000L + i * 7L * 24L * 60 * 60 * 1000L
                    } else {
                        startMidnight + 12L * 60 * 60 * 1000L + i * 24L * 60 * 60 * 1000L
                    }
                    cal.timeInMillis = dotMillis
                    
                    if (isLifeCalendar) {
                        // No side label for life calendar per user request
                    } else {
                        val currentMonthYear = monthYearFormat.format(cal.time)
                        if (currentMonthYear != lastPrintedMonthYear) {
                            val monthName = monthFormat.format(cal.time)
                            val textX = startX - spacingX * 0.7f
                            val textY = y + (paintMonthText.textSize / 3f)
                            canvas.drawText(monthName, textX, textY, paintMonthText)
                            lastPrintedMonthYear = currentMonthYear
                        }
                    }
                }

                val loadDuration = 1000L
                val loadProgress = (timeSinceWake.toFloat() / loadDuration).coerceIn(0f, 1f)
                val loadedDots = (elapsedUnits * loadProgress).toInt()

                if (validDotCounter < elapsedUnits) {
                    if (validDotCounter <= loadedDots) {
                        val waveSpeed = pulseSpeed * 0.8
                        val waveAlpha = (230 + 25 * sin((time / waveSpeed) - (validDotCounter * 0.15))).toInt().coerceIn(0, 255)
                        paintCircleComplete.alpha = waveAlpha
                        canvas.drawCircle(x, y, dotRadius, paintCircleComplete)
                    } else {
                        canvas.drawCircle(x, y, dotRadius, paintCircleFuture)
                    }
                } else if (validDotCounter == elapsedUnits) {
                    if (loadProgress >= 1f) {
                        canvas.drawCircle(x, y, dotRadius, paintCircleCurrent)
                    } else {
                        canvas.drawCircle(x, y, dotRadius, paintCircleFuture)
                    }
                } else {
                    canvas.drawCircle(x, y, dotRadius, paintCircleFuture)
                }

                validDotCounter++
            }
            
            // Draw bottom text
            val paintSubTextOrange = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FF453A")
                textSize = width * 0.035f
            }
            val paintSubTextWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8E8E93")
                textSize = width * 0.035f
            }

            var monthsLeft = 0
            if (nowMidnight < endMidnight) {
                val yDiff = endCal.get(java.util.Calendar.YEAR) - nowCal.get(java.util.Calendar.YEAR)
                val mDiff = endCal.get(java.util.Calendar.MONTH) - nowCal.get(java.util.Calendar.MONTH)
                monthsLeft = yDiff * 12 + mDiff
                val dDiff = endCal.get(java.util.Calendar.DAY_OF_MONTH) - nowCal.get(java.util.Calendar.DAY_OF_MONTH)
                if (dDiff < 0) {
                    monthsLeft -= 1
                }
            }
            if (!isLifeCalendar && vacationStartMillis > 0L && vacationEndMillis > 0L) {
                val vacStart = vacStartMidnight.coerceAtLeast(nowMidnight)
                val vacEnd = (vacEndMidnight + 24L * 60 * 60 * 1000L).coerceAtMost(endMidnight)
                if (vacStart < vacEnd) {
                    val vsCal = java.util.Calendar.getInstance().apply { timeInMillis = vacStart }
                    val veCal = java.util.Calendar.getInstance().apply { timeInMillis = vacEnd }
                    val vYDiff = veCal.get(java.util.Calendar.YEAR) - vsCal.get(java.util.Calendar.YEAR)
                    val vMDiff = veCal.get(java.util.Calendar.MONTH) - vsCal.get(java.util.Calendar.MONTH)
                    var vacMonths = vYDiff * 12 + vMDiff
                    val vDDiff = veCal.get(java.util.Calendar.DAY_OF_MONTH) - vsCal.get(java.util.Calendar.DAY_OF_MONTH)
                    if (vDDiff < 0) {
                        vacMonths -= 1
                    }
                    if (vacMonths > 0) {
                        monthsLeft -= vacMonths
                    }
                }
            }
            if (monthsLeft < 0) monthsLeft = 0

            val dLeftText = if (isLifeCalendar) {
                val yLeft = monthsLeft / 12
                if (yLeft > 0) {
                    val yStr = if (yLeft == 1) "1 year" else "$yLeft years"
                    "$yStr, ${unitsLeft}w left"
                } else {
                    "${unitsLeft}w left"
                }
            } else {
                if (monthsLeft > 0) {
                    val mStr = if (monthsLeft == 1) "1 month" else "$monthsLeft months"
                    "$mStr, ${unitsLeft}d left"
                } else {
                    "${unitsLeft}d left"
                }
            }
            val percText = " · $percentage%"
            
            val dLeftWidth = paintSubTextOrange.measureText(dLeftText)
            val percWidth = paintSubTextWhite.measureText(percText)
            val totalTextWidth = dLeftWidth + percWidth
            
            val startTextX = (width - totalTextWidth) / 2f
            val textY = startY + (rows - 1) * spacingY + spacingY + (width * 0.04f)

            canvas.drawText(dLeftText, startTextX, textY, paintSubTextOrange)
            canvas.drawText(percText, startTextX + dLeftWidth, textY, paintSubTextWhite)
        }
    }
}
