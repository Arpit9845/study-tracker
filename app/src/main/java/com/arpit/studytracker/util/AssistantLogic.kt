package com.arpit.studytracker.util

import com.arpit.studytracker.data.Confidence
import com.arpit.studytracker.data.McqActivity
import com.arpit.studytracker.data.PlannerItem
import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.StudyTargets
import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import java.time.LocalDate
import java.time.YearMonth

/**
 * Lightweight offline smart assistant (v1.4).
 *
 * Pure rule/intent engine over the app's own data — no language
 * model, no network, no API key. Understands English and Hinglish
 * phrasing ("aaj kya padhun", "weak topics batao", "OG kitna
 * complete hai"). Every number in a reply is computed from the
 * lists passed in [Data]; unknown input falls back to a friendly
 * message with example questions, never a crash and never invented
 * data.
 */
object AssistantLogic {

    /** Everything the engine may read. [timerBusyTopicName] is the
     *  topic of a running timer/Pomodoro, or null when idle. */
    data class Data(
        val subjects: List<Subject>,
        val topics: List<Topic>,
        val sessions: List<StudySession>,
        val revisions: List<Revision>,
        val plannerItems: List<PlannerItem>,
        val mcqActivity: List<McqActivity>,
        val targets: StudyTargets,
        val today: LocalDate,
        val timerBusyTopicName: String? = null
    )

    /** A write the UI should perform after showing the reply. */
    sealed interface Action {
        data class AddTopic(val subjectId: Long, val subjectName: String, val topicName: String) : Action
        data class SetTopicStatus(val topicId: Long, val status: String) : Action
        data class AddToPlan(val topicId: Long, val topicName: String, val date: LocalDate) : Action
        data class StartTimer(val topicId: Long, val pomodoro: Boolean, val focusMinutes: Int) : Action
    }

    data class Reply(
        val text: String,
        val actions: List<Action> = emptyList(),
        /** Topics the UI can offer to add to today's plan in one tap. */
        val planSuggestionTopicIds: List<Long> = emptyList(),
        /** True when the UI should switch to the Timer tab. */
        val openTimer: Boolean = false
    )

    val SUGGESTION_CHIPS = listOf(
        "Aaj kya padhun?",
        "Weak topics",
        "Revisions due",
        "Is hafte ka progress",
        "Mera streak kya hai?",
        "Help"
    )

    const val WELCOME =
        "Hi Arpit! Main tumhara offline study assistant hoon — tumhare apne data par chalta hoon, " +
            "internet nahi chahiye.\n\nPooch sakte ho:\n" +
            "• Aaj kya padhun?\n• Weak topics batao\n• Revisions kab due hain?\n" +
            "• Is hafte kitna padha?\n• OG kitna complete hai?\n\n" +
            "Commands bhi chalte hain: \"OG mein Partogram add karo\", \"Fibroid complete kar do\", " +
            "\"25 min timer start karo\"."

    private const val FALLBACK =
        "Ye samajh nahi aaya, Arpit. Main tumhare study data par kaam karta hoon — " +
            "ye try karo:\n• Aaj kya padhun?\n• Weak topics\n• Revisions due\n" +
            "• Is hafte ka progress\n• OG kitna complete hai?\n\n" +
            "Ya \"Help\" likho, saare options dikha dunga."

    private const val HELP =
        "Main ye sab kar sakta hoon (sab offline, tumhare data se):\n\n" +
            "Sawal:\n" +
            "• Aaj kya padhun? — revisions, weak topics aur targets mila kar plan\n" +
            "• Weak topics / OG ke weak topics\n" +
            "• Revisions due / Kal kya revision hai?\n" +
            "• Aaj kitna padha? · Is hafte ka progress · Is mahine kitna padha?\n" +
            "• Mera streak kya hai? · Target kitna hua?\n" +
            "• OG kitna complete hai? (koi bhi subject)\n" +
            "• MCQs kitne hue?\n\n" +
            "Commands:\n" +
            "• OG mein Partogram add karo\n" +
            "• Fibroid complete kar do\n" +
            "• Partogram ko kal ke plan mein add karo\n" +
            "• 25 min timer start karo · Pomodoro start karo\n\n" +
            "Note: main medical sawalon ke jawab nahi de sakta — main sirf tumhari padhai ka data samajhta hoon."

    // ------------------------------------------------------------------
    // Entry point
    // ------------------------------------------------------------------

    fun answer(rawInput: String, data: Data): Reply {
        val input = normalize(rawInput)
        if (input.isBlank()) return Reply(FALLBACK)
        val tokens = input.split(" ").filter { it.isNotBlank() }

        // 1) Help
        if (tokens.any { it == "help" } || input.contains("kya kar sakte") ||
            input.contains("kya kar sakta") || input.contains("what can you do")
        ) {
            return Reply(HELP)
        }

        // 2) Timer commands (before generic queries: "timer" is explicit)
        if (input.contains("timer") || input.contains("pomodoro")) {
            return timerCommand(input, data)
        }

        // 3) Add-to-plan commands (before add-topic: both contain "add")
        if (isAddToPlan(input)) return addToPlanCommand(input, data)

        // 4) Add-topic commands
        if (isAddTopic(input)) return addTopicCommand(input, data)

        // 5) Mark-status commands
        statusCommandTarget(input)?.let { return setStatusCommand(input, data, it) }

        // 6) Today's plan suggestion
        if (isPlanQuery(input)) return planSuggestion(data)

        // 7) Weak topics
        if (input.contains("weak")) return weakTopics(input, data)

        // 8) Revisions
        if (input.contains("revision")) return revisionsQuery(input, data)

        // 9) Streak
        if (input.contains("streak")) return streakReply(data)

        // 10) Targets
        if (input.contains("target")) return targetReply(data)

        // 11) MCQ stats
        if (input.contains("mcq")) return mcqReply(input, data)

        // 12) Study-time / progress stats
        if (isStatsQuery(input)) return statsReply(input, data)

        // 13) Subject progress (a matched subject with no other intent)
        matchSubject(input, data.subjects)?.let { return subjectReply(it, data) }

        // 14) Fallback
        return Reply(FALLBACK)
    }

    // ------------------------------------------------------------------
    // Normalisation & matching helpers
    // ------------------------------------------------------------------

    fun normalize(text: String): String =
        text.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Hinglish/English short forms → fragment matched against subject names. */
    private val SUBJECT_ALIASES: Map<String, String> = mapOf(
        "og" to "obstetrics", "obg" to "obstetrics", "gynae" to "gynaecology",
        "gyne" to "gynaecology", "obstetrics" to "obstetrics",
        "pharma" to "pharmacology", "pharmacology" to "pharmacology",
        "patho" to "pathology", "pathology" to "pathology",
        "micro" to "microbiology", "microbiology" to "microbiology",
        "physio" to "physiology", "physiology" to "physiology",
        "anat" to "anatomy", "anatomy" to "anatomy",
        "biochem" to "biochemistry", "biochemistry" to "biochemistry",
        "psm" to "community", "community" to "community",
        "fmt" to "forensic", "forensic" to "forensic",
        "peds" to "paediatrics", "paeds" to "paediatrics", "pediatrics" to "paediatrics",
        "ortho" to "orthopaedics", "derma" to "dermatology", "skin" to "dermatology",
        "psych" to "psychiatry", "psychiatry" to "psychiatry",
        "radio" to "radiology", "radiology" to "radiology",
        "anaesthesia" to "anaesthesia", "anesthesia" to "anaesthesia",
        "ent" to "ent", "ophthal" to "ophthalmology", "eye" to "ophthalmology",
        "medicine" to "medicine", "surgery" to "surgery", "surg" to "surgery"
    )

    /**
     * Finds the subject the input refers to: exact name containment,
     * alias tokens, then token/prefix overlap. Null when nothing
     * matches confidently.
     */
    fun matchSubject(normalizedInput: String, subjects: List<Subject>): Subject? {
        if (subjects.isEmpty()) return null
        val tokens = normalizedInput.split(" ").filter { it.isNotBlank() }

        // Whole-name containment (e.g. "community medicine kitna hua")
        subjects.firstOrNull { normalize(it.name).let { n -> n.isNotBlank() && normalizedInput.contains(n) } }
            ?.let { return it }

        // Alias tokens
        for (token in tokens) {
            val fragment = SUBJECT_ALIASES[token] ?: continue
            subjects.firstOrNull { normalize(it.name).contains(fragment) }?.let { return it }
            // Alias fragment may equal the whole subject name (ENT)
            subjects.firstOrNull { normalize(it.name) == fragment }?.let { return it }
        }

        // Token overlap / prefix scoring
        var best: Subject? = null
        var bestScore = 0
        for (subject in subjects) {
            val nameTokens = normalize(subject.name).split(" ").filter { it.length >= 3 }
            var score = 0
            for (nt in nameTokens) {
                when {
                    tokens.contains(nt) -> score += 3
                    tokens.any { it.length >= 4 && (nt.startsWith(it) || it.startsWith(nt)) } -> score += 2
                }
            }
            if (score > bestScore) {
                bestScore = score
                best = subject
            }
        }
        return if (bestScore >= 2) best else null
    }

    /**
     * Finds topics the input refers to. Returns the clear winner(s):
     * one topic when confident, several when ambiguous, none when
     * nothing matches. [nameHint] is the extracted topic text when
     * the command grammar isolated it; otherwise the whole input.
     */
    fun matchTopics(nameHint: String, topics: List<Topic>): List<Topic> {
        val hint = normalize(nameHint)
        if (hint.isBlank() || topics.isEmpty()) return emptyList()
        val hintTokens = hint.split(" ").filter { it.length >= 2 }

        // Exact name contained in the hint (or hint contained in name)
        val exact = topics.filter { topic ->
            val name = normalize(topic.name)
            name.isNotBlank() && (hint.contains(name) || name.contains(hint))
        }
        if (exact.isNotEmpty()) {
            val bestLen = exact.maxOf { normalize(it.name).length }
            return exact.filter { normalize(it.name).length == bestLen }
        }

        // Token-overlap scoring
        val scored = topics.map { topic ->
            val nameTokens = normalize(topic.name).split(" ").filter { it.isNotBlank() }
            val overlap = hintTokens.count { ht ->
                nameTokens.any { nt -> nt == ht || (ht.length >= 4 && nt.startsWith(ht)) }
            }
            topic to overlap
        }.filter { it.second > 0 }
        if (scored.isEmpty()) return emptyList()
        val best = scored.maxOf { it.second }
        // Require at least half the hint tokens to match for confidence
        if (best * 2 < hintTokens.size) return emptyList()
        return scored.filter { it.second == best }.map { it.first }
    }

    private fun topicLabel(topic: Topic, data: Data): String {
        val subject = data.subjects.firstOrNull { it.id == topic.subjectId }?.name
        return if (subject != null) "${topic.name} ($subject)" else topic.name
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    private fun isPlanQuery(input: String): Boolean =
        input.contains("kya padh") || input.contains("kya padhu") ||
            input.contains("what should i study") || input.contains("aaj ka plan") ||
            input.contains("plan batao") || input.contains("plan suggest") ||
            input.contains("suggest") && input.contains("padh") ||
            input.contains("study plan")

    data class PlanPick(val topic: Topic, val reason: String)

    fun planPicks(data: Data): List<PlanPick> {
        val today = data.today
        val topicById = data.topics.associateBy { it.id }
        val picks = mutableListOf<PlanPick>()
        val seen = mutableSetOf<Long>()

        fun add(topic: Topic?, reason: String) {
            if (topic != null && seen.add(topic.id)) picks += PlanPick(topic, reason)
        }

        // 1) Revisions due today or overdue, oldest first
        data.revisions.filter { !it.completed }
            .mapNotNull { rev -> Dates.parse(rev.dueDate)?.let { it to rev } }
            .filter { (due, _) -> !due.isAfter(today) }
            .sortedBy { it.first }
            .forEach { (due, rev) ->
                val days = java.time.temporal.ChronoUnit.DAYS.between(due, today).toInt()
                add(
                    topicById[rev.topicId],
                    if (days > 0) "Revision overdue hai (${days}d)" else "Revision aaj due hai"
                )
            }

        // 2) Planner items: overdue first, then today's pending
        PlannerLogic.overdueItems(data.plannerItems, today).forEach { item ->
            add(item.topicId?.let { topicById[it] }, "Plan mein pending hai (purana)")
        }
        PlannerLogic.itemsForDate(data.plannerItems, today).filter { !it.done }.forEach { item ->
            add(item.topicId?.let { topicById[it] }, "Aaj ke plan mein hai")
        }

        // 3) Weak topics (not completed first)
        data.topics.filter { it.confidence == Confidence.WEAK }
            .sortedWith(compareBy<Topic> { it.status == TopicStatus.COMPLETED }.thenBy { it.name.lowercase() })
            .forEach { add(it, "Weak hai — confidence badhana hai") }

        // 4) In-progress topics
        data.topics.filter { it.status == TopicStatus.IN_PROGRESS }
            .sortedBy { it.name.lowercase() }
            .forEach { add(it, "Chal raha hai — finish karo") }

        // 5) Not-started topics, oldest first
        data.topics.filter { it.status == TopicStatus.NOT_STARTED }
            .sortedWith(compareBy<Topic> { it.createdAt }.thenBy { it.id })
            .forEach { add(it, "Abhi shuru nahi hua") }

        return picks.take(6)
    }

    private fun planSuggestion(data: Data): Reply {
        val picks = planPicks(data)
        val todayProgress = TargetLogic.todayProgress(
            data.sessions, data.mcqActivity, data.topics, data.targets, data.today
        )
        val remainingStudyMin =
            (data.targets.dailyStudyMinutes - todayProgress.study.achieved).coerceAtLeast(0)

        if (picks.isEmpty()) {
            val done = data.topics.count { it.status == TopicStatus.COMPLETED }
            return Reply(
                if (data.topics.isEmpty()) {
                    "Abhi koi topic hi nahi hai. Pehle Subjects mein topic add karo, " +
                        "ya bolo: \"OG mein Partogram add karo\"."
                } else {
                    "Sab topics complete hain ($done/${data.topics.size}) — badhai ho! " +
                        "Naya topic add karna ho to bolo: \"OG mein Partogram add karo\"."
                }
            )
        }

        val alreadyPlanned = PlannerLogic.itemsForDate(data.plannerItems, data.today)
            .mapNotNull { it.topicId }.toSet()
        val toSuggest = picks.map { it.topic.id }.filter { it !in alreadyPlanned }

        val lines = picks.mapIndexed { index, pick ->
            "${index + 1}. ${topicLabel(pick.topic, data)} — ${pick.reason}"
        }
        val targetLine = when {
            data.targets.dailyStudyMinutes <= 0 -> ""
            remainingStudyMin > 0 ->
                "\n\nAaj ka study target: ${StudyLogic.formatDuration(todayProgress.study.achieved * 60000L)} / " +
                    "${StudyLogic.formatDuration(data.targets.dailyStudyMinutes * 60000L)} — " +
                    "${StudyLogic.formatDuration(remainingStudyMin * 60000L)} bacha hai."
            else -> "\n\nAaj ka study target poora ho gaya hai. Shabash!"
        }
        val addLine = if (toSuggest.isNotEmpty()) {
            "\n\nNeeche wale button se inhe aaj ke plan mein add kar sakte ho."
        } else {
            "\n\nYe sab aaj ke plan mein pehle se hain."
        }
        return Reply(
            text = "Aaj ke liye mera plan (priority order mein):\n" + lines.joinToString("\n") + targetLine + addLine,
            planSuggestionTopicIds = toSuggest
        )
    }

    private fun weakTopics(input: String, data: Data): Reply {
        val subject = matchSubject(input, data.subjects)
        val weak = data.topics.filter { it.confidence == Confidence.WEAK }
            .filter { subject == null || it.subjectId == subject.id }
            .sortedWith(
                compareBy<Topic> { data.subjects.firstOrNull { s -> s.id == it.subjectId }?.name?.lowercase() ?: "" }
                    .thenBy { it.name.lowercase() }
            )
        if (weak.isEmpty()) {
            return Reply(
                if (subject != null) {
                    "${subject.name} mein koi Weak topic nahi hai. Badhiya!"
                } else {
                    "Koi Weak topic nahi hai — sab Average ya Strong hain. Badhiya!"
                }
            )
        }
        val shown = weak.take(10)
        val lines = shown.map { "• ${topicLabel(it, data)} — ${it.status}" }
        val more = if (weak.size > shown.size) "\n…aur ${weak.size - shown.size} topics Weak Topics screen par hain." else ""
        val header = if (subject != null) {
            "${subject.name} ke Weak topics (${weak.size}):"
        } else {
            "Tumhare Weak topics (${weak.size}):"
        }
        return Reply(
            text = header + "\n" + lines.joinToString("\n") + more +
                "\n\nInhe aaj ke plan mein daalna ho to \"Aaj kya padhun?\" poochho.",
            planSuggestionTopicIds = weak.filter { it.status != TopicStatus.COMPLETED }
                .map { it.id }
                .filter { id ->
                    id !in PlannerLogic.itemsForDate(data.plannerItems, data.today).mapNotNull { it.topicId }
                }
                .take(6)
        )
    }

    private fun revisionsQuery(input: String, data: Data): Reply {
        val today = data.today
        val topicById = data.topics.associateBy { it.id }
        val pending = data.revisions.filter { !it.completed }
            .mapNotNull { rev -> Dates.parse(rev.dueDate)?.let { it to rev } }
            .sortedBy { it.first }

        val tomorrow = input.contains("kal") || input.contains("tomorrow")
        val week = input.contains("hafte") || input.contains("week") || input.contains("hafta")

        fun line(pair: Pair<LocalDate, Revision>): String {
            val (due, rev) = pair
            val topic = topicById[rev.topicId]
            val name = topic?.let { topicLabel(it, data) } ?: "Topic"
            val whenText = when {
                due.isBefore(today) -> "Overdue (${java.time.temporal.ChronoUnit.DAYS.between(due, today)}d)"
                due == today -> "Aaj"
                due == today.plusDays(1) -> "Kal"
                else -> Dates.formatDisplay(due.toString())
            }
            return "• $name — $whenText"
        }

        return when {
            tomorrow -> {
                val list = pending.filter { it.first == today.plusDays(1) }
                if (list.isEmpty()) {
                    Reply("Kal koi revision due nahi hai. Aaj due: ${pending.count { !it.first.isAfter(today) }}.")
                } else {
                    Reply("Kal ki revisions (${list.size}):\n" + list.joinToString("\n") { line(it) })
                }
            }
            week -> {
                val list = pending.filter { !it.first.isAfter(today.plusDays(7)) }
                if (list.isEmpty()) {
                    Reply("Agale 7 din mein koi revision due nahi hai.")
                } else {
                    Reply(
                        "Agale 7 din ki revisions (${list.size}):\n" +
                            list.take(12).joinToString("\n") { line(it) } +
                            if (list.size > 12) "\n…aur ${list.size - 12} Revisions tab par hain." else ""
                    )
                }
            }
            else -> {
                val dueNow = pending.filter { !it.first.isAfter(today) }
                val upcoming = pending.filter { it.first.isAfter(today) }.take(3)
                if (dueNow.isEmpty()) {
                    val next = pending.firstOrNull()
                    Reply(
                        if (next == null) {
                            "Koi revision pending nahi hai. Topic complete karne par spaced revisions apne aap bante hain."
                        } else {
                            "Aaj koi revision due nahi hai. Agli revision: ${line(next)}."
                        }
                    )
                } else {
                    Reply(
                        "Due revisions (${dueNow.size}):\n" + dueNow.joinToString("\n") { line(it) } +
                            if (upcoming.isNotEmpty()) {
                                "\n\nAane wali:\n" + upcoming.joinToString("\n") { line(it) }
                            } else {
                                ""
                            }
                    )
                }
            }
        }
    }

    /** Consecutive study days ending today (or yesterday, streak still alive). */
    fun streakDays(sessions: List<StudySession>, today: LocalDate): Int {
        val days = sessions.filter { it.durationMs > 0 }
            .mapNotNull { Dates.parse(it.date) }.toSet()
        if (days.isEmpty()) return 0
        var cursor = when {
            today in days -> today
            today.minusDays(1) in days -> today.minusDays(1)
            else -> return 0
        }
        var streak = 0
        while (cursor in days) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    private fun streakReply(data: Data): Reply {
        val streak = streakDays(data.sessions, data.today)
        val todayMs = StudyLogic.durationOnDate(data.sessions, data.today)
        return Reply(
            when {
                streak == 0 ->
                    "Abhi streak 0 hai. Aaj thoda sa padh lo — streak kal se banna shuru hoga. " +
                        "\"Aaj kya padhun?\" poochho, plan deta hoon."
                todayMs > 0 ->
                    "Tumhara streak $streak din ka hai, aur aaj ka din bhi count ho gaya " +
                        "(${StudyLogic.formatDuration(todayMs)} padha). Lage raho!"
                else ->
                    "Tumhara streak $streak din ka hai — aaj abhi padhai record nahi hui. " +
                        "Streak bachane ke liye aaj ek chhota session kar lo."
            }
        )
    }

    private fun targetReply(data: Data): Reply {
        val todayP = TargetLogic.todayProgress(
            data.sessions, data.mcqActivity, data.topics, data.targets, data.today
        )
        val weekP = TargetLogic.weekProgress(
            data.sessions, data.mcqActivity, data.topics, data.targets, data.today
        )
        fun block(label: String, p: TargetLogic.TargetProgress): String =
            "$label (${p.overallPercent}% overall):\n" +
                "• Study: ${StudyLogic.formatDuration(p.study.achieved * 60000L)} / " +
                "${StudyLogic.formatDuration(p.study.target * 60000L)} (${p.study.percent}%)\n" +
                "• MCQs: ${p.mcqs.achieved} / ${p.mcqs.target} (${p.mcqs.percent}%)\n" +
                "• Topics: ${p.topics.achieved} / ${p.topics.target} (${p.topics.percent}%)"
        return Reply(block("Aaj ka target", todayP) + "\n\n" + block("Is hafte ka target (Mon–Sun)", weekP))
    }

    private fun mcqReply(input: String, data: Data): Reply {
        val (attempted, correct) = StudyLogic.mcqTotals(data.topics)
        val accuracy = StudyLogic.accuracyPercent(attempted, correct)
        val today = data.today
        val monday = TargetLogic.mondayOf(today)
        val (weekAtt, weekCorr) = TargetLogic.mcqNetInRange(data.mcqActivity, monday, monday.plusDays(6))
        val (todayAtt, todayCorr) = TargetLogic.mcqNetInRange(data.mcqActivity, today, today)
        return Reply(
            "MCQs ka hisaab:\n" +
                "• Total: $attempted attempted, $correct correct" +
                (if (accuracy != null) " ($accuracy% accuracy)" else "") + "\n" +
                "• Aaj: $todayAtt attempted, $todayCorr correct\n" +
                "• Is hafte: $weekAtt attempted, $weekCorr correct\n\n" +
                "Hafte ka MCQ target: $weekAtt / ${data.targets.weeklyMcqs}."
        )
    }

    private fun isStatsQuery(input: String): Boolean =
        input.contains("kitna padh") || input.contains("kitni padhai") ||
            input.contains("study time") || input.contains("progress") ||
            input.contains("kitna hua") || input.contains("kitne topics") ||
            input.contains("topics complete") || input.contains("padhai")

    private fun statsReply(input: String, data: Data): Reply {
        val today = data.today
        val month = input.contains("mahine") || input.contains("month") || input.contains("mahina")
        val week = input.contains("hafte") || input.contains("week") || input.contains("hafta")
        val total = input.contains("total") || input.contains("sab") && input.contains("padh")

        val (label, from, to) = when {
            month -> Triple(
                "Is mahine (${today.month.name.lowercase().replaceFirstChar { it.uppercase() }})",
                YearMonth.from(today).atDay(1), YearMonth.from(today).atEndOfMonth()
            )
            week -> Triple("Is hafte (Mon–Sun)", TargetLogic.mondayOf(today), TargetLogic.mondayOf(today).plusDays(6))
            total -> Triple("Total ab tak", LocalDate.of(2000, 1, 1), today)
            else -> Triple("Aaj", today, today)
        }
        val minutes = TargetLogic.studyMinutesInRange(data.sessions, from, to)
        val (mcqAtt, mcqCorr) = TargetLogic.mcqNetInRange(data.mcqActivity, from, to)
        val topicsDone = TargetLogic.topicsCompletedInRange(data.topics, from, to)
        val sessionCount = data.sessions.count {
            val d = Dates.parse(it.date)
            d != null && !d.isBefore(from) && !d.isAfter(to)
        }
        val streak = streakDays(data.sessions, today)
        return Reply(
            "$label ka progress:\n" +
                "• Padhai: ${StudyLogic.formatDuration(minutes * 60000L)} ($sessionCount sessions)\n" +
                "• MCQs: $mcqAtt attempted, $mcqCorr correct\n" +
                "• Topics complete hue: $topicsDone\n" +
                "• Streak: $streak din\n\n" +
                "Overall: ${data.topics.count { it.status == TopicStatus.COMPLETED }}/${data.topics.size} topics complete hain."
        )
    }

    private fun subjectReply(subject: Subject, data: Data): Reply {
        val topics = data.topics.filter { it.subjectId == subject.id }
        if (topics.isEmpty()) {
            return Reply(
                "${subject.name} mein abhi koi topic nahi hai. " +
                    "Bolo: \"${subject.name} mein <topic> add karo\" ya Subjects tab se add kar lo."
            )
        }
        val percent = StudyLogic.completionPercent(topics)
        val completed = topics.count { it.status == TopicStatus.COMPLETED }
        val inProgress = topics.count { it.status == TopicStatus.IN_PROGRESS }
        val notStarted = topics.count { it.status == TopicStatus.NOT_STARTED }
        val weak = topics.filter { it.confidence == Confidence.WEAK }
        val (mcqAtt, mcqCorr) = StudyLogic.mcqTotals(topics)
        val accuracy = StudyLogic.accuracyPercent(mcqAtt, mcqCorr)
        val studyMs = StudyLogic.subjectDurationMs(topics.map { it.id }.toSet(), data.sessions)
        val pending = topics.filter { it.status != TopicStatus.COMPLETED }
            .sortedWith(compareBy<Topic> { it.status != TopicStatus.IN_PROGRESS }.thenBy { it.name.lowercase() })
            .take(5)
        return Reply(
            "${subject.name}: $percent% complete\n" +
                "• Topics: $completed complete · $inProgress chal rahe · $notStarted bache hain (kul ${topics.size})\n" +
                "• Weak topics: ${weak.size}" +
                (if (weak.isNotEmpty()) " (${weak.take(3).joinToString(", ") { it.name }})" else "") + "\n" +
                "• Padhai: ${StudyLogic.formatDuration(studyMs)}\n" +
                "• MCQs: $mcqAtt attempted, $mcqCorr correct" +
                (if (accuracy != null) " ($accuracy%)" else "") +
                if (pending.isNotEmpty()) {
                    "\n\nAage ye kar sakte ho:\n" + pending.joinToString("\n") { "• ${it.name} — ${it.status}" }
                } else {
                    "\n\nIs subject ke saare topics complete hain!"
                },
            planSuggestionTopicIds = pending.map { it.id }.filter { id ->
                id !in PlannerLogic.itemsForDate(data.plannerItems, data.today).mapNotNull { it.topicId }
            }
        )
    }

    // ------------------------------------------------------------------
    // Commands
    // ------------------------------------------------------------------

    private fun isAddToPlan(input: String): Boolean =
        (input.contains("plan") && (input.contains("add") || input.contains("daal") || input.contains("dal "))) ||
            input.contains("plan mein") && (input.contains("add") || input.contains("daal"))

    private fun addToPlanCommand(input: String, data: Data): Reply {
        val date = if (input.contains("kal") || input.contains("tomorrow")) {
            data.today.plusDays(1)
        } else {
            data.today
        }
        val dateLabel = if (date == data.today) "aaj" else "kal"
        // Topic text: strip command words
        val hint = input
            .replace(Regex("\\b(add|daal|dal|karo|kar|do|plan|mein|me|ko|ke|aaj|kal|today|tomorrow|to)\\b"), " ")
            .replace(Regex("\\s+"), " ").trim()
        val matches = matchTopics(hint, data.topics)
        return when {
            matches.size == 1 -> {
                val topic = matches.first()
                val already = PlannerLogic.itemsForDate(data.plannerItems, date)
                    .any { it.topicId == topic.id }
                if (already) {
                    Reply("${topic.name} pehle se $dateLabel ke plan mein hai.")
                } else {
                    Reply(
                        text = "Ho gaya — ${topicLabel(topic, data)} ko $dateLabel ke plan mein add kar diya.",
                        actions = listOf(Action.AddToPlan(topic.id, topic.name, date))
                    )
                }
            }
            matches.size > 1 -> Reply(
                "Kaunsa wala? Ye topics mile:\n" +
                    matches.joinToString("\n") { "• ${topicLabel(it, data)}" } +
                    "\nPoora naam likh kar dobara bolo."
            )
            else -> Reply(
                "Ye topic nahi mila. Topic ka sahi naam likho, ya pehle topic add karo: " +
                    "\"OG mein <topic> add karo\"."
            )
        }
    }

    private fun isAddTopic(input: String): Boolean =
        input.contains("add topic") || input.contains("topic add") ||
            (input.contains("add karo") || input.contains("add kar do")) && !input.contains("plan")

    private fun addTopicCommand(input: String, data: Data): Reply {
        // Grammar A: "add topic <name> in/to <subject>"
        // Grammar B: "<subject> mein <name> add karo"
        var topicName: String? = null
        var subjectText: String? = null

        val regexA = Regex("add topic (.+?) (?:in|to) (.+)")
        val regexB = Regex("(.+?) (?:mein|me) (.+?) add")
        regexA.find(input)?.let {
            topicName = it.groupValues[1].trim()
            subjectText = it.groupValues[2].trim()
        } ?: regexB.find(input)?.let {
            subjectText = it.groupValues[1].trim()
            topicName = it.groupValues[2].trim()
        }

        if (topicName.isNullOrBlank()) {
            // "add topic <name>" without subject, or bare "topic add karo"
            val stripped = input
                .replace(Regex("\\b(add|topic|karo|kar|do)\\b"), " ")
                .replace(Regex("\\s+"), " ").trim()
            topicName = stripped.takeIf { it.isNotBlank() }
            if (topicName == null) {
                return Reply(
                    "Topic ka naam batao — jaise: \"OG mein Partogram add karo\"."
                )
            }
            return Reply(
                "\"$topicName\" kis subject mein add karun? Subject ka naam bhi likho — " +
                    "jaise: \"OG mein $topicName add karo\".\n\nTumhare subjects: " +
                    data.subjects.joinToString(", ") { it.name }
            )
        }

        val name = topicName!!.split(" ").joinToString(" ") { word ->
            word.replaceFirstChar { it.uppercase() }
        }
        val subject = subjectText?.let { matchSubject(it, data.subjects) }
            ?: matchSubject(input, data.subjects)
        if (subject == null) {
            return Reply(
                "\"$name\" kis subject mein add karun? Ye subject samajh nahi aaya.\n\n" +
                    "Tumhare subjects: " + data.subjects.joinToString(", ") { it.name } +
                    "\n\nJaise: \"OG mein $name add karo\"."
            )
        }
        val duplicate = data.topics.any {
            it.subjectId == subject.id && normalize(it.name) == normalize(name)
        }
        if (duplicate) {
            return Reply("${subject.name} mein \"$name\" pehle se hai — duplicate nahi banaya.")
        }
        return Reply(
            text = "Ho gaya — \"$name\" ${subject.name} mein add kar diya (Not Started). " +
                "Padhna shuru karna ho to bolo: \"timer start karo\".",
            actions = listOf(Action.AddTopic(subject.id, subject.name, name))
        )
    }

    /** Returns the status a mark-command targets, or null. */
    private fun statusCommandTarget(input: String): String? {
        val hasMarkVerb = input.contains("mark") || input.contains("kar do") ||
            input.contains("kardo") || input.contains("ho gaya") || input.contains("set ")
        if (!hasMarkVerb) return null
        return when {
            input.contains("completed") || input.contains("complete") ||
                input.contains("done") || input.contains("ho gaya") || input.contains("khatm") ->
                TopicStatus.COMPLETED
            input.contains("in progress") || input.contains("chal raha") ||
                input.contains("shuru") -> TopicStatus.IN_PROGRESS
            input.contains("not started") -> TopicStatus.NOT_STARTED
            else -> null
        }
    }

    private fun setStatusCommand(input: String, data: Data, status: String): Reply {
        val hint = input
            .replace(
                Regex("\\b(mark|set|as|ko|completed|complete|done|ho|gaya|khatm|in|progress|chal|raha|shuru|not|started|kar|do|karo)\\b"),
                " "
            )
            .replace(Regex("\\s+"), " ").trim()
        val matches = matchTopics(hint, data.topics)
        return when {
            matches.size == 1 -> {
                val topic = matches.first()
                if (topic.status == status) {
                    Reply("${topic.name} pehle se $status hai — kuch badla nahi.")
                } else {
                    Reply(
                        text = "Ho gaya — ${topicLabel(topic, data)} ko $status mark kar diya." +
                            if (status == TopicStatus.COMPLETED) {
                                " Spaced revisions ke liye topic page se schedule kar sakte ho."
                            } else {
                                ""
                            },
                        actions = listOf(Action.SetTopicStatus(topic.id, status))
                    )
                }
            }
            matches.size > 1 -> Reply(
                "Kaunsa wala? Ye topics mile:\n" +
                    matches.joinToString("\n") { "• ${topicLabel(it, data)}" } +
                    "\nPoora naam likh kar dobara bolo."
            )
            else -> Reply(
                "Ye topic nahi mila, isliye kuch mark nahi kiya. Topic ka sahi naam likho — " +
                    "jaise: \"Fibroid complete kar do\"."
            )
        }
    }

    private fun timerCommand(input: String, data: Data): Reply {
        data.timerBusyTopicName?.let { busy ->
            return Reply(
                text = "Timer pehle se chal raha hai — $busy ke liye. Timer tab par le chalta hoon.",
                openTimer = true
            )
        }
        val minutes = Regex("(\\d+)\\s*(min|minute|minutes|mint)").find(input)
            ?.groupValues?.get(1)?.toIntOrNull()
        val pomodoro = input.contains("pomodoro") || minutes != null
        val focus = (minutes ?: 25).coerceIn(1, 240)

        // Topic: named in input, else first plan pick, else any pending topic
        val hint = input
            .replace(Regex("\\b(timer|pomodoro|start|karo|kar|do|chalu|\\d+|min|minute|minutes|mint|ke|liye|for)\\b"), " ")
            .replace(Regex("\\s+"), " ").trim()
        val named = matchTopics(hint, data.topics).singleOrNull()
        val topic = named
            ?: planPicks(data).firstOrNull()?.topic
            ?: data.topics.firstOrNull { it.status != TopicStatus.COMPLETED }

        if (topic == null) {
            return Reply(
                text = "Timer ke liye pehle ek topic chahiye. Topic add karo — " +
                    "\"OG mein Partogram add karo\" — phir timer start kar dunga.",
                openTimer = true
            )
        }
        val kindText = if (pomodoro) "Pomodoro ($focus min focus)" else "timer"
        return Reply(
            text = "Ho gaya — ${topicLabel(topic, data)} ke liye $kindText start kar diya. " +
                "Timer tab par le chalta hoon. Padhai shuru karo!",
            actions = listOf(Action.StartTimer(topic.id, pomodoro, focus)),
            openTimer = true
        )
    }
}
