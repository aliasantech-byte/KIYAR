package ir.aliasan.kiyar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

private val PersianMonthNames = listOf(
    "فروردین", "اردیبهشت", "خرداد",
    "تیر", "مرداد", "شهریور",
    "مهر", "آبان", "آذر",
    "دی", "بهمن", "اسفند"
)

private val PersianWeekDays = listOf(
    "ش", "ی", "د", "س", "چ", "پ", "ج"
)

private val JalaliBreaks = intArrayOf(
    -61, 9, 38, 199, 426, 686, 756, 818,
    1111, 1181, 1210, 1635, 2060, 2097,
    2192, 2262, 2324, 2394, 2456, 3178
)

private data class JalaliInfo(
    val leap: Int,
    val gy: Int,
    val march: Int
)

private data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int
)

private fun jalCal(jy: Int): JalaliInfo {
    val gy = jy + 621
    var leapJ = -14
    var jp = JalaliBreaks[0]
    var jump = 0

    for (i in 1 until JalaliBreaks.size) {
        val jm = JalaliBreaks[i]
        jump = jm - jp

        if (jy < jm) break

        leapJ += (jump / 33) * 8 + ((jump % 33) / 4)
        jp = jm
    }

    val n = jy - jp

    leapJ += (n / 33) * 8 + ((n % 33 + 3) / 4)

    if (jump % 33 == 4 && jump - n == 4) {
        leapJ++
    }

    val leapG =
        gy / 4 -
        ((gy / 100 + 1) * 3) / 4 -
        150

    val march = 20 + leapJ - leapG

    var adjustedN = n

    if (jump - n < 6) {
        adjustedN = n - jump + ((jump + 4) / 33) * 33
    }

    var leap = Math.floorMod(
        Math.floorMod(adjustedN + 1, 33) - 1,
        4
    )

    if (leap == -1) leap = 4

    return JalaliInfo(leap, gy, march)
}

private fun gregorianToJdn(
    year: Int,
    month: Int,
    day: Int
): Int {
    val calendar = GregorianCalendar(TimeZone.getTimeZone("UTC"))
    calendar.isLenient = false
    calendar.clear()
    calendar.set(year, month - 1, day, 12, 0, 0)

    return (
        calendar.timeInMillis / 86400000L + 2440588L
    ).toInt()
}

private fun jdnToGregorian(jdn: Int): String {
    val calendar = GregorianCalendar(TimeZone.getTimeZone("UTC"))

    calendar.timeInMillis =
        (jdn.toLong() - 2440588L) * 86400000L

    return String.format(
        Locale.US,
        "%04d-%02d-%02d",
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH)
    )
}

private fun jdnToGregorianParts(jdn: Int): Pair<Int, Int> {
    val calendar = GregorianCalendar(TimeZone.getTimeZone("UTC"))

    calendar.timeInMillis =
        (jdn.toLong() - 2440588L) * 86400000L

    return Pair(
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1
    )
}

private fun jalaliToJdn(
    jy: Int,
    jm: Int,
    jd: Int
): Int {
    val info = jalCal(jy)

    val firstDay = gregorianToJdn(
        info.gy,
        3,
        info.march
    )

    val daysBeforeMonth =
        if (jm <= 7) {
            (jm - 1) * 31
        } else {
            186 + (jm - 7) * 30
        }

    return firstDay + daysBeforeMonth + jd - 1
}

private fun jdnToJalali(jdn: Int): JalaliDate {
    val gregorian = jdnToGregorianParts(jdn)
    var jy = gregorian.first - 621

    val info = jalCal(jy)

    val firstDay = gregorianToJdn(
        info.gy,
        3,
        info.march
    )

    var k = jdn - firstDay

    if (k >= 0) {
        if (k <= 185) {
            return JalaliDate(
                jy,
                1 + k / 31,
                k % 31 + 1
            )
        }

        k -= 186
    } else {
        jy--
        k += 179

        if (info.leap == 1) {
            k++
        }
    }

    return JalaliDate(
        jy,
        7 + k / 30,
        k % 30 + 1
    )
}

private fun jalaliMonthLength(
    year: Int,
    month: Int
): Int {
    return when {
        month in 1..6 -> 31
        month in 7..11 -> 30
        month == 12 && jalCal(year).leap == 0 -> 30
        month == 12 -> 29
        else -> 0
    }
}

private fun currentJalaliDate(): JalaliDate {
    val calendar = Calendar.getInstance()

    val jdn = gregorianToJdn(
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    return jdnToJalali(jdn)
}

fun persianDigits(value: String): String {
    val english = "0123456789"
    val persian = "۰۱۲۳۴۵۶۷۸۹"

    return value.map { char ->
        val index = english.indexOf(char)
        if (index >= 0) persian[index] else char
    }.joinToString("")
}

fun englishDigits(value: String): String {
    val persian = "۰۱۲۳۴۵۶۷۸۹"
    val arabic = "٠١٢٣٤٥٦٧٨٩"

    return value.map { char ->
        when {
            persian.indexOf(char) >= 0 ->
                persian[persian.indexOf(char)].digitToInt().toString()

            arabic.indexOf(char) >= 0 ->
                arabic[arabic.indexOf(char)].digitToInt().toString()

            else -> char.toString()
        }
    }.joinToString("")
}

fun persianDateToGregorian(value: String): String? {
    return try {
        val normalized = englishDigits(value.trim())
            .replace('-', '/')

        val parts = normalized.split('/')

        if (parts.size != 3) return null

        val year = parts[0].toInt()
        val month = parts[1].toInt()
        val day = parts[2].toInt()

        if (year !in 1300..1500) return null
        if (month !in 1..12) return null
        if (day !in 1..jalaliMonthLength(year, month)) return null

        val jdn = jalaliToJdn(year, month, day)
        val check = jdnToJalali(jdn)

        if (
            check.year != year ||
            check.month != month ||
            check.day != day
        ) return null

        jdnToGregorian(jdn)
    } catch (_: Exception) {
        null
    }
}


fun gregorianDateToPersian(value: String): String? {
    return try {
        val normalized = englishDigits(value.trim())
        val parts = normalized.split("-")

        if (parts.size != 3) return null

        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null

        if (year !in 1..9999) return null
        if (month !in 1..12) return null
        if (day !in 1..31) return null

        val jdn = gregorianToJdn(year, month, day)

        // بررسی معتبر بودن تاریخ میلادی
        if (jdnToGregorian(jdn) != normalized) {
            return null
        }

        val jalali = jdnToJalali(jdn)

        String.format(
            Locale.US,
            "%04d/%02d/%02d",
            jalali.year,
            jalali.month,
            jalali.day
        )
    } catch (_: Exception) {
        null
    }
}

@Composable
fun PersianDatePickerField(
    value: String,
    onValueChange: (String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            enabled = true,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("تاریخ برگزاری") },
            placeholder = { Text("برای باز کردن تقویم لمس کن") },
            trailingIcon = {
                Icon(
                    Icons.Filled.ChevronLeft,
                    contentDescription = "انتخاب تاریخ"
                )
            },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                disabledTextColor = Color.White,
                focusedBorderColor = Color(0xFF25C878),
                unfocusedBorderColor = Color(0xFFB8C2D1),
                focusedLabelColor = Color(0xFF25C878),
                unfocusedLabelColor = Color(0xFFB8C2D1),
                cursorColor = Color(0xFF25C878)
            )
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { showPicker = true }
        )
    }

    if (showPicker) {
        PersianCalendarDialog(
            initialValue = value,
            onDismiss = { showPicker = false },
            onDateSelected = {
                onValueChange(it)
                showPicker = false
            }
        )
    }
}

@Composable
private fun PersianCalendarDialog(
    initialValue: String,
    onDismiss: () -> Unit,
    onDateSelected: (String) -> Unit
) {
    val today = remember { currentJalaliDate() }

    val initialParts = remember(initialValue) {
        val parts = englishDigits(initialValue.trim())
            .replace('-', '/')
            .split('/')

        if (parts.size == 3) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].toIntOrNull()

            if (
                y != null && m != null && d != null &&
                m in 1..12 &&
                d in 1..jalaliMonthLength(y, m)
            ) {
                JalaliDate(y, m, d)
            } else {
                today
            }
        } else {
            today
        }
    }

    var displayedYear by remember {
        mutableIntStateOf(initialParts.year)
    }

    var displayedMonth by remember {
        mutableIntStateOf(initialParts.month)
    }

    val todayJdn = remember {
        jalaliToJdn(today.year, today.month, today.day)
    }

    val firstDayJdn = remember(displayedYear, displayedMonth) {
        jalaliToJdn(displayedYear, displayedMonth, 1)
    }

    val offset = remember(firstDayJdn) {
        val calendar = GregorianCalendar(TimeZone.getTimeZone("UTC"))

        calendar.timeInMillis =
            (firstDayJdn.toLong() - 2440588L) * 86400000L

        calendar.get(Calendar.DAY_OF_WEEK) % 7
    }

    val monthLength = jalaliMonthLength(
        displayedYear,
        displayedMonth
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B2B48),
        title = {
            Text(
                "انتخاب تاریخ شمسی",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            if (displayedYear > 1300 || displayedMonth > 1) {
                                if (displayedMonth == 1) {
                                    displayedMonth = 12
                                    displayedYear--
                                } else {
                                    displayedMonth--
                                }
                            }
                        }
                    ) {
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = "ماه قبل",
                            tint = Color.White
                        )
                    }

                    Text(
                        "${PersianMonthNames[displayedMonth - 1]} ${persianDigits(displayedYear.toString())}",
                        color = Color(0xFF25C878),
                        fontWeight = FontWeight.Bold
                    )

                    IconButton(
                        onClick = {
                            if (displayedYear < 1500) {
                                if (displayedMonth == 12) {
                                    displayedMonth = 1
                                    displayedYear++
                                } else {
                                    displayedMonth++
                                }
                            }
                        }
                    ) {
                        Icon(
                            Icons.Filled.ChevronLeft,
                            contentDescription = "ماه بعد",
                            tint = Color.White
                        )
                    }
                }

                Row(Modifier.fillMaxWidth()) {
                    PersianWeekDays.forEach { day ->
                        Text(
                            text = day,
                            modifier = Modifier.weight(1f),
                            color = Color(0xFFB8C2D1),
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                for (week in 0 until 6) {
                    Row(Modifier.fillMaxWidth()) {
                        for (dayIndex in 0 until 7) {
                            val dayNumber =
                                week * 7 + dayIndex - offset + 1

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                if (dayNumber in 1..monthLength) {
                                    val dayJdn = jalaliToJdn(
                                        displayedYear,
                                        displayedMonth,
                                        dayNumber
                                    )

                                    val isPast = dayJdn < todayJdn

                                    val isSelected =
                                        displayedYear == initialParts.year &&
                                        displayedMonth == initialParts.month &&
                                        dayNumber == initialParts.day

                                    Surface(
                                        modifier = Modifier
                                            .fillMaxSize(0.85f)
                                            .clickable(enabled = !isPast) {
                                                val date = String.format(
                                                    Locale.US,
                                                    "%04d/%02d/%02d",
                                                    displayedYear,
                                                    displayedMonth,
                                                    dayNumber
                                                )
                                                onDateSelected(persianDigits(date))
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) {
                                            Color(0xFF25C878)
                                        } else {
                                            Color.Transparent
                                        }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                persianDigits(dayNumber.toString()),
                                                color = when {
                                                    isPast -> Color(0xFF65738A)
                                                    isSelected -> Color(0xFF101D35)
                                                    else -> Color.White
                                                },
                                                fontWeight = if (isSelected) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("بستن", color = Color(0xFF25C878))
            }
        }
    )
}
