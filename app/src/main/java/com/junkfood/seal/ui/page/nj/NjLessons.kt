package com.junkfood.seal.ui.page.nj

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.glass.GlassCard
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassPrimaryButton
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import java.io.File

/**
 * 4.0: Lernmodus – Downloads, die nach Unterricht aussehen, werden je Kanal/Ordner zu einem „Kurs“
 * zusammengefasst; „gesehen“ = über 90 % abgespielt. Regex nur mit Lookarounds (Android/ICU).
 */
object NjLessons {
    private val words =
        Regex(
            "(?i)(?<![\\p{L}\\p{N}])(درس|الدرس|دروس|محاضرة|شرح|تعلم|تعليم|كورس|دورة|الحلقة|lesson|lecture|tutorial|course|class|lektion|unterricht|kurs|vorlesung|deutsch lernen|a1|a2|b1|b2)(?![\\p{N}])"
        )
    private val number = Regex("(?<![\\p{L}\\p{N}])(\\d{1,3})(?![\\p{L}\\p{N}])")

    private fun key(path: String) = "nj_done_" + path.hashCode()

    fun done(path: String) = runCatching { key(path).getBoolean(false) }.getOrDefault(false)

    fun markDone(path: String) {
        if (!done(path)) runCatching { key(path).updateBoolean(true) }
    }

    fun isLesson(info: DownloadedVideoInfo) = words.containsMatchIn(info.videoTitle) || words.containsMatchIn(File(info.videoPath).parentFile?.name.orEmpty())

    /** Nummer im Titel (z. B. „الدرس 5“, „Lektion 12“) – sonst Reihenfolge des Downloads. */
    fun numberOf(info: DownloadedVideoInfo): Int? = number.find(info.videoTitle)?.groupValues?.get(1)?.toIntOrNull()

    data class Course(val name: String, val lessons: List<DownloadedVideoInfo>, val done: Int, val next: DownloadedVideoInfo?)

    fun courses(all: List<DownloadedVideoInfo>, isDone: (String) -> Boolean = ::done): List<Course> =
        all.filter { isLesson(it) }
            .groupBy { it.videoAuthor.ifBlank { File(it.videoPath).parentFile?.name.orEmpty() } }
            .filter { it.value.size >= 2 }
            .map { (name, items) ->
                val sorted = items.sortedWith(compareBy<DownloadedVideoInfo> { numberOf(it) ?: Int.MAX_VALUE }.thenBy { it.id })
                val d = sorted.count { isDone(it.videoPath) }
                val lastDone = sorted.indexOfLast { isDone(it.videoPath) }
                val next = sorted.drop(lastDone + 1).firstOrNull() ?: sorted.firstOrNull { !isDone(it.videoPath) }
                Course(name, sorted, d, next)
            }
            .sortedByDescending { c -> c.lessons.maxOf { it.id } }
}

@Composable
fun NjCourseCard(course: NjLessons.Course, onPlay: (DownloadedVideoInfo) -> Unit) {
    val c = LocalGlassColors.current
    val total = course.lessons.size
    GlassCard(Modifier.fillMaxWidth(), strong = true) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassIcon(Icons.Outlined.School, GlassTint.Teal, size = 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(course.name, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (course.done >= total) stringResource(R.string.nj_course_finished, total.toString())
                        else stringResource(R.string.nj_course_progress, (course.done + 1).coerceAtMost(total).toString(), total.toString()),
                        color = c.inkSoft,
                        fontSize = 12.5.sp,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(c.chip)) {
                Box(
                    Modifier.fillMaxWidth(course.done.toFloat() / total.coerceAtLeast(1))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(GlassPalette.Teal)
                )
            }
            course.next?.let { n ->
                Text(
                    stringResource(R.string.nj_course_next, n.videoTitle),
                    color = c.ink,
                    fontSize = 13.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                GlassPrimaryButton(stringResource(R.string.nj_course_continue), Modifier.fillMaxWidth(), tint = GlassTint.Teal) { onPlay(n) }
            }
        }
    }
}
