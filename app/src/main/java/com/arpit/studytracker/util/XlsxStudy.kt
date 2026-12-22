package com.arpit.studytracker.util

import com.arpit.studytracker.data.McqActivity
import com.arpit.studytracker.data.PlannerItem
import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.StudyTargets
import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Excel (.xlsx) export written by hand as OpenXML — same approach as
 * Expense Tracker's export, so no spreadsheet library is needed and
 * the file opens in Excel, LibreOffice and Google Sheets.
 *
 * Sheets: "Summary" (overall + subject-wise table + target
 * progress), one sheet per subject with all topic fields (incl.
 * confidence), "Study Sessions", "Revisions", "Planner".
 */
object XlsxStudy {

    const val MIME_TYPE =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun fileName(today: LocalDate): String = "StudyTracker-$today.xlsx"

    private const val S_TITLE = 1
    private const val S_HEADER = 2
    private const val S_DATE = 3
    private const val S_NUM = 4
    private const val S_TEXT = 5
    private const val S_TOTAL_LABEL = 6
    private const val S_TOTAL_NUM = 7
    private const val S_PERCENT = 8
    private const val S_SUBTITLE = 9
    private const val S_BOLD = 10
    private const val S_CENTER = 11

    /** Excel sheet names: max 31 chars, none of \ / ? * [ ] : and unique. */
    fun sanitizeSheetName(name: String, used: MutableSet<String>): String {
        var cleaned = name.replace(Regex("[\\\\/?*\\[\\]:]"), " ")
            .replace(Regex("\\s+"), " ").trim()
        if (cleaned.isEmpty()) cleaned = "Subject"
        if (cleaned.length > 31) cleaned = cleaned.substring(0, 31).trim()
        var candidate = cleaned
        var suffix = 2
        while (candidate.lowercase() in used.map { it.lowercase() }) {
            val tail = " ($suffix)"
            candidate = cleaned.take(31 - tail.length).trim() + tail
            suffix++
        }
        used.add(candidate)
        return candidate
    }

    fun buildWorkbook(
        subjects: List<Subject>,
        topics: List<Topic>,
        sessions: List<StudySession>,
        revisions: List<Revision>,
        today: LocalDate,
        plannerItems: List<PlannerItem> = emptyList(),
        mcqActivity: List<McqActivity> = emptyList(),
        targets: StudyTargets = StudyTargets()
    ): ByteArray {
        val sheets = mutableListOf<Pair<String, String>>()
        val usedNames = mutableSetOf("summary", "study sessions", "revisions", "planner")
        sheets.add(
            "Summary" to buildSummarySheet(
                subjects, topics, sessions, revisions, today, mcqActivity, targets
            )
        )
        val sortedSubjects = subjects.sortedBy { it.name.lowercase() }
        for (subject in sortedSubjects) {
            val name = sanitizeSheetName(subject.name, usedNames)
            sheets.add(name to buildSubjectSheet(subject, topics, sessions, revisions, today))
        }
        sheets.add("Study Sessions" to buildSessionsSheet(subjects, topics, sessions))
        sheets.add("Revisions" to buildRevisionsSheet(subjects, topics, revisions, today))
        sheets.add("Planner" to buildPlannerSheet(subjects, topics, plannerItems))

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put("[Content_Types].xml", contentTypesXml(sheets.size))
            put("_rels/.rels", rootRelsXml())
            put("docProps/core.xml", corePropsXml(today))
            put("docProps/app.xml", appPropsXml(sheets.map { it.first }))
            put("xl/workbook.xml", workbookXml(sheets.map { it.first }))
            put("xl/_rels/workbook.xml.rels", workbookRelsXml(sheets.size))
            put("xl/styles.xml", stylesXml())
            sheets.forEachIndexed { index, (_, xml) ->
                put("xl/worksheets/sheet${index + 1}.xml", xml)
            }
        }
        return out.toByteArray()
    }

    // ---------- Summary ----------

    private fun buildSummarySheet(
        subjects: List<Subject>,
        topics: List<Topic>,
        sessions: List<StudySession>,
        revisions: List<Revision>,
        today: LocalDate,
        mcqActivity: List<McqActivity> = emptyList(),
        targets: StudyTargets = StudyTargets()
    ): String {
        val sheet = SheetBuilder()
        val widths = listOf(26.0, 10.0, 11.0, 10.0, 13.0, 10.0, 10.0, 11.0, 9.0, 13.0, 13.0)
        widths.forEachIndexed { i, w -> sheet.colWidths[i] = w }
        sheet.freeze(xSplit = 0, ySplit = 2, topLeft = "A3")
        sheet.merge("A1:K1")
        sheet.row(1, height = 26.0) {
            strCell(0, S_TITLE, "STUDY TRACKER SUMMARY — as of $today")
        }
        val headers = listOf(
            "Subject", "Topics", "Completed", "% Done", "Study time",
            "MCQs", "Correct", "Accuracy %", "Tests", "Revisions done", "Revisions pending"
        )
        sheet.row(2) {
            headers.forEachIndexed { i, h -> strCell(i, S_HEADER, h) }
        }
        val sortedSubjects = subjects.sortedBy { it.name.lowercase() }
        var totalTopics = 0
        var totalCompleted = 0
        var totalMs = 0L
        var totalMcq = 0
        var totalCorrect = 0
        var totalTests = 0
        var totalRevDone = 0
        var totalRevPending = 0
        sortedSubjects.forEachIndexed { index, subject ->
            val r = 3 + index
            val subjectTopics = topics.filter { it.subjectId == subject.id }
            val ids = subjectTopics.map { it.id }.toSet()
            val completed = subjectTopics.count { it.status == TopicStatus.COMPLETED }
            val ms = StudyLogic.subjectDurationMs(ids, sessions)
            // Only topics with the "MCQs attempted" toggle ON count.
            val (mcq, correct) = StudyLogic.mcqTotals(subjectTopics)
            val tests = subjectTopics.count { it.testCompleted }
            val revDone = revisions.count { it.topicId in ids && it.completed }
            val revPending = revisions.count { it.topicId in ids && !it.completed }
            totalTopics += subjectTopics.size
            totalCompleted += completed
            totalMs += ms
            totalMcq += mcq
            totalCorrect += correct
            totalTests += tests
            totalRevDone += revDone
            totalRevPending += revPending
            sheet.row(r) {
                strCell(0, S_TEXT, subject.name)
                numCell(1, S_NUM, subjectTopics.size.toString())
                numCell(2, S_NUM, completed.toString())
                numCell(3, S_NUM, StudyLogic.completionPercent(subjectTopics).toString())
                strCell(4, S_CENTER, StudyLogic.formatDurationHm(ms))
                numCell(5, S_NUM, mcq.toString())
                numCell(6, S_NUM, correct.toString())
                val acc = StudyLogic.accuracyPercent(mcq, correct)
                if (acc != null) numCell(7, S_NUM, acc.toString()) else strCell(7, S_CENTER, "—")
                numCell(8, S_NUM, tests.toString())
                numCell(9, S_NUM, revDone.toString())
                numCell(10, S_NUM, revPending.toString())
            }
        }
        val totalRow = 3 + sortedSubjects.size
        sheet.row(totalRow) {
            strCell(0, S_TOTAL_LABEL, "TOTAL")
            numCell(1, S_TOTAL_NUM, totalTopics.toString())
            numCell(2, S_TOTAL_NUM, totalCompleted.toString())
            val pct = if (totalTopics == 0) 0 else (totalCompleted * 100) / totalTopics
            numCell(3, S_TOTAL_NUM, pct.toString())
            strCell(4, S_TOTAL_LABEL, StudyLogic.formatDurationHm(totalMs))
            numCell(5, S_TOTAL_NUM, totalMcq.toString())
            numCell(6, S_TOTAL_NUM, totalCorrect.toString())
            val acc = StudyLogic.accuracyPercent(totalMcq, totalCorrect)
            if (acc != null) numCell(7, S_TOTAL_NUM, acc.toString()) else strCell(7, S_TOTAL_LABEL, "—")
            numCell(8, S_TOTAL_NUM, totalTests.toString())
            numCell(9, S_TOTAL_NUM, totalRevDone.toString())
            numCell(10, S_TOTAL_NUM, totalRevPending.toString())
        }
        var r = totalRow + 2
        sheet.merge("A$r:K$r")
        sheet.row(r) { strCell(0, S_SUBTITLE, "Study time is shown as hours:minutes. Accuracy % = correct / attempted × 100.") }
        r++
        val stats = StudyLogic.dashboardStats(subjects.size, topics, sessions, revisions, today)
        sheet.row(r) {
            strCell(0, S_BOLD, "Today's study")
            strCell(1, S_CENTER, StudyLogic.formatDurationHm(stats.todayMs))
            strCell(2, S_BOLD, "Revisions due today")
            numCell(3, S_NUM, stats.revisionsDueToday.toString())
            strCell(4, S_BOLD, "Overdue")
            numCell(5, S_NUM, stats.revisionsOverdue.toString())
        }
        // Target progress (v1.2): today + this week (Mon-Sun).
        r += 2
        sheet.merge("A$r:K$r")
        sheet.row(r) { strCell(0, S_SUBTITLE, "Target progress — achieved / target (%)") }
        val todayProgress = TargetLogic.todayProgress(sessions, mcqActivity, topics, targets, today)
        val weekProgress = TargetLogic.weekProgress(sessions, mcqActivity, topics, targets, today)
        fun targetRow(label: String, achieved: String, target: String, percent: Int) {
            r++
            sheet.row(r) {
                strCell(0, S_BOLD, label)
                strCell(1, S_CENTER, "$achieved / $target")
                numCell(2, S_NUM, percent.toString())
            }
        }
        fun studyText(minutes: Int): String = StudyLogic.formatDurationHm(minutes * 60000L)
        targetRow(
            "Today · Study", studyText(todayProgress.study.achieved),
            studyText(todayProgress.study.target), todayProgress.study.percent
        )
        targetRow(
            "Today · MCQs", todayProgress.mcqs.achieved.toString(),
            todayProgress.mcqs.target.toString(), todayProgress.mcqs.percent
        )
        targetRow(
            "Today · Topics", todayProgress.topics.achieved.toString(),
            todayProgress.topics.target.toString(), todayProgress.topics.percent
        )
        targetRow("Today · Overall", "", "", todayProgress.overallPercent)
        targetRow(
            "This week · Study", studyText(weekProgress.study.achieved),
            studyText(weekProgress.study.target), weekProgress.study.percent
        )
        targetRow(
            "This week · MCQs", weekProgress.mcqs.achieved.toString(),
            weekProgress.mcqs.target.toString(), weekProgress.mcqs.percent
        )
        targetRow(
            "This week · Topics", weekProgress.topics.achieved.toString(),
            weekProgress.topics.target.toString(), weekProgress.topics.percent
        )
        targetRow("This week · Overall", "", "", weekProgress.overallPercent)
        return sheet.build()
    }

    // ---------- Per-subject ----------

    private fun buildSubjectSheet(
        subject: Subject,
        topics: List<Topic>,
        sessions: List<StudySession>,
        revisions: List<Revision>,
        today: LocalDate
    ): String {
        val sheet = SheetBuilder()
        val headers = listOf(
            "Topic", "Subtopic of", "Status", "Confidence", "Study time", "Video", "Theory read",
            "MCQs attempted", "Correct", "Accuracy %", "Test done", "Test score",
            "Last studied", "Revisions done", "Next revision", "Notes"
        )
        val widths = listOf(30.0, 20.0, 14.0, 12.0, 11.0, 16.0, 11.0, 13.0, 9.0, 11.0, 10.0, 12.0, 13.0, 13.0, 13.0, 40.0)
        widths.forEachIndexed { i, w -> sheet.colWidths[i] = w }
        sheet.freeze(xSplit = 1, ySplit = 2, topLeft = "B3")
        sheet.merge("A1:P1")
        sheet.row(1, height = 26.0) {
            strCell(0, S_TITLE, subject.name.uppercase() + " — TOPICS")
        }
        sheet.row(2) {
            headers.forEachIndexed { i, h -> strCell(i, S_HEADER, h) }
        }
        val subjectTopics = topics.filter { it.subjectId == subject.id }
        val byId = topics.associateBy { it.id }
        val ordered = subjectTopics.sortedWith(
            compareBy<Topic> { byId[it.parentTopicId]?.name?.lowercase() ?: it.name.lowercase() }
                .thenBy { if (it.parentTopicId == null) 0 else 1 }
                .thenBy { it.name.lowercase() }
        )
        var totalMs = 0L
        // Only topics with the "MCQs attempted" toggle ON count.
        val (totalMcq, totalCorrect) = StudyLogic.mcqTotals(ordered)
        ordered.forEachIndexed { index, topic ->
            val r = 3 + index
            val ms = StudyLogic.topicDurationMs(topic.id, sessions)
            totalMs += ms
            val scoreText = when {
                topic.testScore == null -> "—"
                topic.testMaxScore != null -> "${fmtNum(topic.testScore)}/${fmtNum(topic.testMaxScore)}"
                else -> fmtNum(topic.testScore)
            }
            sheet.row(r) {
                strCell(0, S_TEXT, topic.name)
                strCell(1, S_TEXT, byId[topic.parentTopicId]?.name ?: "")
                strCell(2, S_CENTER, topic.status)
                strCell(3, S_CENTER, topic.confidence ?: "Not rated")
                strCell(4, S_CENTER, StudyLogic.formatDurationHm(ms))
                strCell(5, S_CENTER, topic.videoStatus)
                strCell(6, S_CENTER, if (topic.theoryRead) "Yes" else "No")
                // Toggle OFF: counts are retained in the app but excluded
                // from the export totals, so the row shows 0.
                numCell(7, S_NUM, if (topic.mcqsAttempted) topic.mcqCount.toString() else "0")
                numCell(8, S_NUM, if (topic.mcqsAttempted) topic.mcqCorrect.toString() else "0")
                val acc = if (topic.mcqsAttempted) {
                    StudyLogic.accuracyPercent(topic.mcqCount, topic.mcqCorrect)
                } else {
                    null
                }
                if (acc != null) numCell(9, S_NUM, acc.toString()) else strCell(9, S_CENTER, "—")
                strCell(10, S_CENTER, if (topic.testCompleted) "Yes" else "No")
                strCell(11, S_CENTER, scoreText)
                val last = Dates.parse(topic.lastStudiedDate)
                if (last != null) numCell(12, S_DATE, excelSerial(last).toString()) else strCell(12, S_CENTER, "—")
                numCell(13, S_NUM, StudyLogic.completedRevisionCount(topic.id, revisions).toString())
                val next = Dates.parse(StudyLogic.nextRevisionDate(topic.id, revisions) ?: "")
                if (next != null) numCell(14, S_DATE, excelSerial(next).toString()) else strCell(14, S_CENTER, "—")
                strCell(15, S_TEXT, topic.notes)
            }
        }
        val totalRow = 3 + ordered.size
        sheet.row(totalRow) {
            strCell(0, S_TOTAL_LABEL, "TOTAL")
            emptyCell(1, S_TOTAL_LABEL)
            emptyCell(2, S_TOTAL_LABEL)
            emptyCell(3, S_TOTAL_LABEL)
            strCell(4, S_TOTAL_LABEL, StudyLogic.formatDurationHm(totalMs))
            emptyCell(5, S_TOTAL_LABEL)
            emptyCell(6, S_TOTAL_LABEL)
            numCell(7, S_TOTAL_NUM, totalMcq.toString())
            numCell(8, S_TOTAL_NUM, totalCorrect.toString())
            val acc = StudyLogic.accuracyPercent(totalMcq, totalCorrect)
            if (acc != null) numCell(9, S_TOTAL_NUM, acc.toString()) else strCell(9, S_TOTAL_LABEL, "—")
            for (c in 10..15) emptyCell(c, S_TOTAL_LABEL)
        }
        return sheet.build()
    }

    // ---------- Sessions ----------

    private fun buildSessionsSheet(
        subjects: List<Subject>,
        topics: List<Topic>,
        sessions: List<StudySession>
    ): String {
        val sheet = SheetBuilder()
        listOf(13.0, 24.0, 32.0, 13.0, 12.0).forEachIndexed { i, w -> sheet.colWidths[i] = w }
        sheet.freeze(xSplit = 0, ySplit = 2, topLeft = "A3")
        sheet.merge("A1:E1")
        sheet.row(1, height = 26.0) { strCell(0, S_TITLE, "STUDY SESSIONS") }
        sheet.row(2) {
            listOf("Date", "Subject", "Topic", "Duration", "Source").forEachIndexed { i, h ->
                strCell(i, S_HEADER, h)
            }
        }
        val topicById = topics.associateBy { it.id }
        val subjectById = subjects.associateBy { it.id }
        val ordered = sessions.sortedBy { it.startEpochMs }
        ordered.forEachIndexed { index, session ->
            val r = 3 + index
            val topic = topicById[session.topicId]
            sheet.row(r) {
                val date = Dates.parse(session.date)
                if (date != null) numCell(0, S_DATE, excelSerial(date).toString()) else strCell(0, S_CENTER, "—")
                strCell(1, S_TEXT, subjectById[topic?.subjectId]?.name ?: "")
                strCell(2, S_TEXT, topic?.name ?: "")
                strCell(3, S_CENTER, StudyLogic.formatDurationHm(session.durationMs))
                strCell(4, S_CENTER, session.source)
            }
        }
        val totalRow = 3 + ordered.size
        sheet.row(totalRow) {
            strCell(0, S_TOTAL_LABEL, "TOTAL")
            emptyCell(1, S_TOTAL_LABEL)
            emptyCell(2, S_TOTAL_LABEL)
            strCell(3, S_TOTAL_LABEL, StudyLogic.formatDurationHm(ordered.sumOf { it.durationMs }))
            emptyCell(4, S_TOTAL_LABEL)
        }
        return sheet.build()
    }

    // ---------- Revisions ----------

    private fun buildRevisionsSheet(
        subjects: List<Subject>,
        topics: List<Topic>,
        revisions: List<Revision>,
        today: LocalDate
    ): String {
        val sheet = SheetBuilder()
        listOf(24.0, 32.0, 11.0, 13.0, 12.0, 14.0).forEachIndexed { i, w -> sheet.colWidths[i] = w }
        sheet.freeze(xSplit = 0, ySplit = 2, topLeft = "A3")
        sheet.merge("A1:F1")
        sheet.row(1, height = 26.0) { strCell(0, S_TITLE, "REVISIONS") }
        sheet.row(2) {
            listOf("Subject", "Topic", "Revision #", "Due date", "Status", "Completed date")
                .forEachIndexed { i, h -> strCell(i, S_HEADER, h) }
        }
        val topicById = topics.associateBy { it.id }
        val subjectById = subjects.associateBy { it.id }
        val numbers = StudyLogic.revisionNumbers(revisions)
        val ordered = revisions.sortedWith(compareBy<Revision> { it.dueDate }.thenBy { it.id })
        ordered.forEachIndexed { index, revision ->
            val r = 3 + index
            val topic = topicById[revision.topicId]
            sheet.row(r) {
                strCell(0, S_TEXT, subjectById[topic?.subjectId]?.name ?: "")
                strCell(1, S_TEXT, topic?.name ?: "")
                numCell(2, S_NUM, (numbers[revision.id] ?: 0).toString())
                val due = Dates.parse(revision.dueDate)
                if (due != null) numCell(3, S_DATE, excelSerial(due).toString()) else strCell(3, S_CENTER, "—")
                strCell(4, S_CENTER, StudyLogic.revisionStatus(revision, today))
                val done = Dates.parse(revision.completedDate)
                if (done != null) numCell(5, S_DATE, excelSerial(done).toString()) else strCell(5, S_CENTER, "—")
            }
        }
        val totalRow = 3 + ordered.size
        sheet.row(totalRow) {
            strCell(0, S_TOTAL_LABEL, "TOTAL")
            emptyCell(1, S_TOTAL_LABEL)
            numCell(2, S_TOTAL_NUM, ordered.size.toString())
            emptyCell(3, S_TOTAL_LABEL)
            strCell(4, S_TOTAL_LABEL, "${ordered.count { it.completed }} done")
            emptyCell(5, S_TOTAL_LABEL)
        }
        return sheet.build()
    }


    // ---------- Planner (v1.2) ----------

    private fun buildPlannerSheet(
        subjects: List<Subject>,
        topics: List<Topic>,
        plannerItems: List<PlannerItem>
    ): String {
        val sheet = SheetBuilder()
        listOf(13.0, 36.0, 24.0, 32.0, 10.0).forEachIndexed { i, w -> sheet.colWidths[i] = w }
        sheet.freeze(xSplit = 0, ySplit = 2, topLeft = "A3")
        sheet.merge("A1:E1")
        sheet.row(1, height = 26.0) { strCell(0, S_TITLE, "STUDY PLANNER") }
        sheet.row(2) {
            listOf("Date", "Item", "Subject", "Topic", "Done").forEachIndexed { i, h ->
                strCell(i, S_HEADER, h)
            }
        }
        val topicById = topics.associateBy { it.id }
        val subjectById = subjects.associateBy { it.id }
        val ordered = plannerItems.sortedWith(
            compareBy<PlannerItem> { it.date }.then(PlannerLogic.ITEM_ORDER)
        )
        ordered.forEachIndexed { index, item ->
            val r = 3 + index
            val topic = item.topicId?.let { topicById[it] }
            sheet.row(r) {
                val date = Dates.parse(item.date)
                if (date != null) numCell(0, S_DATE, excelSerial(date).toString()) else strCell(0, S_CENTER, "—")
                strCell(1, S_TEXT, item.title)
                strCell(2, S_TEXT, subjectById[topic?.subjectId]?.name ?: "")
                strCell(3, S_TEXT, topic?.name ?: "")
                strCell(4, S_CENTER, if (item.done) "Yes" else "No")
            }
        }
        val totalRow = 3 + ordered.size
        sheet.row(totalRow) {
            strCell(0, S_TOTAL_LABEL, "TOTAL")
            strCell(1, S_TOTAL_LABEL, "${ordered.size} items")
            emptyCell(2, S_TOTAL_LABEL)
            emptyCell(3, S_TOTAL_LABEL)
            strCell(4, S_TOTAL_LABEL, "${ordered.count { it.done }} done")
        }
        return sheet.build()
    }

    // ---------- sheet builder (same pattern as Expense Tracker) ----------

    private class SheetBuilder {
        val colWidths = sortedMapOf<Int, Double>()
        private val rows = sortedMapOf<Int, String>()
        private val merges = mutableListOf<String>()
        private var freezeXml = ""

        fun merge(range: String) {
            merges.add(range)
        }

        fun freeze(xSplit: Int, ySplit: Int, topLeft: String) {
            val x = if (xSplit > 0) """ xSplit="$xSplit"""" else ""
            val pane = if (xSplit > 0) "bottomRight" else "bottomLeft"
            freezeXml =
                """<pane$x ySplit="$ySplit" topLeftCell="$topLeft" activePane="$pane" state="frozen"/><selection pane="$pane" activeCell="$topLeft" sqref="$topLeft"/>"""
        }

        inner class RowScope(private val rowNum: Int) {
            private val cells = StringBuilder()
            fun strCell(col: Int, style: Int, text: String) {
                cells.append(
                    """<c r="${colLetter(col)}$rowNum" s="$style" t="inlineStr"><is><t xml:space="preserve">${esc(text)}</t></is></c>"""
                )
            }

            fun numCell(col: Int, style: Int, value: String) {
                cells.append("""<c r="${colLetter(col)}$rowNum" s="$style"><v>$value</v></c>""")
            }

            fun emptyCell(col: Int, style: Int) {
                cells.append("""<c r="${colLetter(col)}$rowNum" s="$style"/>""")
            }

            fun build(): String = cells.toString()
        }

        fun row(rowNum: Int, height: Double? = null, block: RowScope.() -> Unit) {
            val scope = RowScope(rowNum)
            scope.block()
            val ht = if (height != null) """ ht="$height" customHeight="1"""" else ""
            rows[rowNum] = """<row r="$rowNum"$ht>${scope.build()}</row>"""
        }

        fun build(): String {
            val cols = if (colWidths.isEmpty()) {
                ""
            } else {
                val colsXml = colWidths.entries.joinToString("") { (col, width) ->
                    """<col min="${col + 1}" max="${col + 1}" width="$width" customWidth="1"/>"""
                }
                "<cols>$colsXml</cols>"
            }
            val mergeXml = if (merges.isEmpty()) {
                ""
            } else {
                val inner = merges.joinToString("") { """<mergeCell ref="$it"/>""" }
                """<mergeCells count="${merges.size}">$inner</mergeCells>"""
            }
            return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheetViews><sheetView workbookViewId="0">$freezeXml</sheetView></sheetViews><sheetFormatPr defaultRowHeight="15"/>$cols<sheetData>${rows.values.joinToString("")}</sheetData>$mergeXml</worksheet>"""
        }
    }

    // ---------- package parts ----------

    private fun contentTypesXml(sheetCount: Int): String {
        val sheetOverrides = (1..sheetCount).joinToString("") { i ->
            """<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>$sheetOverrides<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/><Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/><Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/></Types>"""
    }

    private fun rootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/></Relationships>"""

    private fun corePropsXml(today: LocalDate): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"><dc:title>Study Tracker Export</dc:title><dc:creator>Study Tracker (Arpit)</dc:creator><dcterms:created xsi:type="dcterms:W3CDTF">${today}T00:00:00Z</dcterms:created></cp:coreProperties>"""

    private fun appPropsXml(sheetNames: List<String>): String {
        val titles = sheetNames.joinToString("") { "<vt:lpstr>${esc(it)}</vt:lpstr>" }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties" xmlns:vt="http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes"><Application>Study Tracker</Application><TitlesOfParts><vt:vector size="${sheetNames.size}" baseType="lpstr">$titles</vt:vector></TitlesOfParts></Properties>"""
    }

    private fun workbookXml(sheetNames: List<String>): String {
        val sheets = sheetNames.mapIndexed { i, name ->
            """<sheet name="${esc(name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
        }.joinToString("")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><bookViews><workbookView xWindow="0" yWindow="0" windowWidth="18000" windowHeight="9000"/></bookViews><sheets>$sheets</sheets><calcPr calcId="124519" fullCalcOnLoad="1"/></workbook>"""
    }

    private fun workbookRelsXml(sheetCount: Int): String {
        val sheetRels = (1..sheetCount).joinToString("") { i ->
            """<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$sheetRels<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>"""
    }

    private fun stylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="2"><numFmt numFmtId="164" formatCode="yyyy-mm-dd"/><numFmt numFmtId="166" formatCode="0.0%"/></numFmts><fonts count="5"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font><font><b/><sz val="16"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font><font><i/><sz val="11"/><color rgb="FF595959"/><name val="Calibri"/></font></fonts><fills count="4"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF203764"/><bgColor rgb="FF203764"/></patternFill></fill><fill><patternFill patternType="solid"><fgColor rgb="FF17365D"/><bgColor rgb="FF17365D"/></patternFill></fill></fills><borders count="2"><border><left/><right/><top/><bottom/><diagonal/></border><border><left style="thin"><color rgb="FFD9D9D9"/></left><right style="thin"><color rgb="FFD9D9D9"/></right><top style="thin"><color rgb="FFD9D9D9"/></top><bottom style="thin"><color rgb="FFD9D9D9"/></bottom><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="12"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment vertical="center"/></xf><xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf><xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/><xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="center"/></xf><xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/><xf numFmtId="0" fontId="1" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/><xf numFmtId="0" fontId="1" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center"/></xf><xf numFmtId="166" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/><xf numFmtId="4" fontId="4" fillId="0" borderId="0" xfId="0" applyFont="1"/><xf numFmtId="0" fontId="3" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1"/><xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="center"/></xf></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""

    // ---------- helpers ----------

    internal fun excelSerial(date: LocalDate): Long =
        ChronoUnit.DAYS.between(LocalDate.of(1899, 12, 30), date)

    internal fun colLetter(col: Int): String {
        var n = col + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append('A' + rem)
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    internal fun esc(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun fmtNum(value: Double): String =
        if (value == value.toLong().toDouble()) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
}
