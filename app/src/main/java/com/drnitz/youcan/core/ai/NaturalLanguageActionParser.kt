package com.drnitz.youcan.core.ai

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.regex.Pattern
import kotlin.math.max

object NaturalLanguageActionParser {

    private val MONTH_MAP = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12
    )

    private val DAY_OF_WEEK_MAP = mapOf(
        "monday" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY,
        "mon" to DayOfWeek.MONDAY,
        "tue" to DayOfWeek.TUESDAY,
        "tues" to DayOfWeek.TUESDAY,
        "wed" to DayOfWeek.WEDNESDAY,
        "thu" to DayOfWeek.THURSDAY,
        "thur" to DayOfWeek.THURSDAY,
        "thurs" to DayOfWeek.THURSDAY,
        "fri" to DayOfWeek.FRIDAY,
        "sat" to DayOfWeek.SATURDAY,
        "sun" to DayOfWeek.SUNDAY
    )

    private val UNIT_WORDS = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4,
        "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9,
        "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13,
        "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17,
        "eighteen" to 18, "nineteen" to 19
    )

    private val TENS_WORDS = mapOf(
        "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
        "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90
    )

    private val ORDINAL_WORDS = mapOf(
        "first" to 1, "second" to 2, "third" to 3, "fourth" to 4, "fifth" to 5,
        "sixth" to 6, "seventh" to 7, "eighth" to 8, "ninth" to 9, "tenth" to 10,
        "eleventh" to 11, "twelfth" to 12, "thirteenth" to 13, "fourteenth" to 14,
        "fifteenth" to 15, "sixteenth" to 16, "seventeenth" to 17, "eighteenth" to 18,
        "nineteenth" to 19, "twentieth" to 20, "twenty-first" to 21, "twenty first" to 21,
        "twenty-second" to 22, "twenty second" to 22, "twenty-third" to 23, "twenty third" to 23,
        "twenty-fourth" to 24, "twenty fourth" to 24, "twenty-fifth" to 25, "twenty fifth" to 25,
        "twenty-sixth" to 26, "twenty sixth" to 26, "twenty-seventh" to 27, "twenty seventh" to 27,
        "twenty-eighth" to 28, "twenty eighth" to 28, "twenty-ninth" to 29, "twenty ninth" to 29,
        "thirtieth" to 30, "thirty-first" to 31, "thirty first" to 31
    )

    private val MONTH_ALTERNATION =
        "jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?"

    private data class SpanExtraction<T>(
        val value: T,
        val spans: List<IntRange>
    )

    private data class DateTimeExtraction(
        val dateTime: LocalDateTime?,
        val spans: List<IntRange>,
        val hasExplicitDate: Boolean,
        val hasExplicitTime: Boolean
    )

    fun parse(input: String, now: LocalDateTime = LocalDateTime.now()): ParsedVoiceAction {
        return parse(input, now, VoiceContext())
    }

    fun parse(
        input: String,
        now: LocalDateTime = LocalDateTime.now(),
        context: VoiceContext = VoiceContext()
    ): ParsedVoiceAction {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return ParsedVoiceAction(
                rawTranscript = "",
                intent = VoiceIntentType.UNKNOWN,
                title = "Untitled",
                targetDateTime = null,
                confidence = 0f,
                missingSlotPrompt = "Say a command or type what you want to schedule."
            )
        }

        val normalized = normalizeTranscript(trimmed)
        val lower = normalized.lowercase(Locale.ROOT)

        // Pass 1: Slot-first extraction (independent of command phrasing)
        val durationResult = extractDuration(lower)
        val priorityResult = extractPriority(lower)
        val dateTimeResult = extractDateTime(lower, now)

        // Pass 2: Weighted semantic cue & slot-context intent classification
        val (intent, isExplicitIntent) = detectIntentSemantic(
            lower = lower,
            durationMinutes = durationResult.value,
            dateTimeResult = dateTimeResult,
            now = now,
            context = context
        )
        val timerControlAction = if (intent == VoiceIntentType.CONTROL_TIMER) {
            detectTimerControlAction(lower)
        } else {
            TimerControlAction.NONE
        }

        val spansToRemove = buildList {
            addAll(dateTimeResult.spans)
            addAll(durationResult.spans)
            addAll(priorityResult.spans)
        }

        val extraction = extractTitleAndTopic(normalized, spansToRemove, intent)
        val resolvedTitle = resolveTitleWithContext(extraction.title, intent, context)
        val resolvedSubject = extraction.topic

        val finalTitle = when {
            intent == VoiceIntentType.READ_AGENDA -> "Today's Agenda"
            resolvedTitle.isNotBlank() -> resolvedTitle
            else -> defaultTitleForIntent(intent)
        }

        val confidence = computeConfidence(
            intent = intent,
            isExplicitIntent = isExplicitIntent,
            title = finalTitle,
            hasExplicitDate = dateTimeResult.hasExplicitDate,
            hasExplicitTime = dateTimeResult.hasExplicitTime,
            hasExplicitDuration = durationResult.value != null,
            asrConfidence = null,
            timerControlAction = timerControlAction
        )

        val missingSlotPrompt = buildMissingSlotPrompt(
            intent = intent,
            title = finalTitle,
            isExplicitIntent = isExplicitIntent,
            hasExplicitDate = dateTimeResult.hasExplicitDate,
            hasExplicitTime = dateTimeResult.hasExplicitTime
        )

        return ParsedVoiceAction(
            rawTranscript = trimmed,
            intent = intent,
            title = finalTitle,
            targetDateTime = dateTimeResult.dateTime ?: defaultDateTimeForIntent(intent, now),
            durationMinutes = durationResult.value
                ?: if (intent == VoiceIntentType.FOCUS_TIMER || intent == VoiceIntentType.CONTROL_TIMER) 25 else 0,
            priority = priorityResult.value,
            timerControlAction = timerControlAction,
            confidence = confidence,
            subject = resolvedSubject,
            missingSlotPrompt = missingSlotPrompt,
            hasExplicitDate = dateTimeResult.hasExplicitDate,
            hasExplicitTime = dateTimeResult.hasExplicitTime,
            hasExplicitDuration = durationResult.value != null
        )
    }

    /**
     * Evaluates N-best speech recognition candidates, rescoring them with NLU completeness,
     * ASR confidence, and fuzzy alignment to the user's stored countdowns, subjects, and tasks.
     */
    fun parseBest(
        candidates: List<SpeechCandidate>,
        context: VoiceContext = VoiceContext(),
        now: LocalDateTime = LocalDateTime.now()
    ): ParsedVoiceAction {
        val validCandidates = candidates.filter { it.text.isNotBlank() }
        if (validCandidates.isEmpty()) {
            return parse("", now, context)
        }

        val knownEntities = (context.countdownTitles + context.subjects + context.taskTitles)
            .filter { it.isNotBlank() }

        data class ScoredCandidate(
            val parsed: ParsedVoiceAction,
            val totalScore: Float
        )

        val scored = validCandidates.mapIndexed { index, candidate ->
            val parsed = parse(candidate.text, now, context)
            val rankPrior = (1f - index * 0.08f).coerceAtLeast(0.5f)
            val asrScore = candidate.confidence?.coerceIn(0f, 1f) ?: rankPrior
            val entityBonus = if (parsed.title != "Untitled" && knownEntities.isNotEmpty()) {
                (VoiceTextMatcher.bestEntityMatch(parsed.title, knownEntities, minScore = 0.65f)?.second ?: 0f) * 0.15f
            } else {
                0f
            }
            val nluQuality = parsed.confidence
            val combinedConfidence = ((nluQuality * 0.65f) + (asrScore * 0.25f) + entityBonus).coerceIn(0f, 1f)
            val totalScore = combinedConfidence + (rankPrior * 0.10f)
            ScoredCandidate(
                parsed = parsed.copy(confidence = combinedConfidence),
                totalScore = totalScore
            )
        }

        val winner = scored.maxBy { it.totalScore }.parsed
        val alternatives = validCandidates
            .map { it.text.trim() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .filter { !it.equals(winner.rawTranscript, ignoreCase = true) }
            .take(3)

        return winner.copy(matchedAlternatives = alternatives)
    }

    private fun normalizeTranscript(input: String): String {
        var text = input
            .replace("a.m.", "am", ignoreCase = true)
            .replace("p.m.", "pm", ignoreCase = true)
            .replace("o'clock", "", ignoreCase = true)
            .replace(Regex("""\b(20)\s+(\d{2})\b"""), "$1$2")

        // Spoken 202x / 203x years
        text = normalizeSpokenYears(text)

        // Idiomatic durations & clock phrases
        text = text
            .replace(Regex("""\ban?\s+hour\s+and\s+a\s+half\b""", RegexOption.IGNORE_CASE), "90 minutes")
            .replace(Regex("""\bone\s+and\s+a\s+half\s+hours?\b""", RegexOption.IGNORE_CASE), "90 minutes")
            .replace(Regex("""\bhalf\s+(?:an\s+)?hour\b""", RegexOption.IGNORE_CASE), "30 minutes")
            .replace(Regex("""\ba\s+quarter\s+(?:of\s+an\s+)?hour\b""", RegexOption.IGNORE_CASE), "15 minutes")
            .replace(Regex("""\ba\s+couple\s+(?:of\s+)?(minutes?|hours?|days?|weeks?)\b""", RegexOption.IGNORE_CASE), "2 $1")

        // Spoken time idioms: "quarter past five", "half past 6", "quarter to 7"
        text = normalizeSpokenClockIdioms(text)

        // Contextual spoken number normalization (only near time/date/duration anchors)
        text = normalizeContextualNumbers(text)

        // Common ASR mishearings around command keywords
        text = normalizeAsrCommandTypos(text)

        return text.replace(Regex("""\s+"""), " ").trim()
    }

    private fun normalizeSpokenYears(input: String): String {
        val pattern = Pattern.compile(
            """\btwenty\s+(twenty(?:\s*[-\s]?\s*(?:one|two|three|four|five|six|seven|eight|nine))?|thirty(?:\s*[-\s]?\s*(?:one|two|three|four|five|six|seven|eight|nine))?)\b""",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = pattern.matcher(input)
        val sb = StringBuffer()
        while (matcher.find()) {
            val tailNum = parseNumberWords(matcher.group(1) ?: "")
            val replacement = if (tailNum != null && tailNum in 20..39) "20$tailNum" else matcher.group(0)
            matcher.appendReplacement(sb, MatcherQuote.quote(replacement))
        }
        matcher.appendTail(sb)
        return sb.toString()
    }

    private fun normalizeSpokenClockIdioms(input: String): String {
        var text = input
        val numToken = """(?:\d{1,2}|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve)"""

        text = replaceWithMatcher(
            text,
            Pattern.compile("""\b(?:a\s+)?quarter\s+past\s+($numToken)\b""", Pattern.CASE_INSENSITIVE)
        ) { m ->
            val h = parseSmallNumber(m.group(1))
            if (h != null && h in 1..12) "$h:15" else m.group(0)
        }

        text = replaceWithMatcher(
            text,
            Pattern.compile("""\bhalf\s+past\s+($numToken)\b""", Pattern.CASE_INSENSITIVE)
        ) { m ->
            val h = parseSmallNumber(m.group(1))
            if (h != null && h in 1..12) "$h:30" else m.group(0)
        }

        text = replaceWithMatcher(
            text,
            Pattern.compile("""\b(?:a\s+)?quarter\s+to\s+($numToken)\b""", Pattern.CASE_INSENSITIVE)
        ) { m ->
            val h = parseSmallNumber(m.group(1))
            if (h != null && h in 1..12) {
                val prev = if (h == 1) 12 else h - 1
                "$prev:45"
            } else {
                m.group(0)
            }
        }
        return text
    }

    private fun normalizeContextualNumbers(input: String): String {
        var text = input
        val wordNumberPattern = """(?:(?:twenty|thirty|forty|fifty|sixty|seventy|eighty|ninety)(?:[-\s]+(?:one|two|three|four|five|six|seven|eight|nine))?|nineteen|eighteen|seventeen|sixteen|fifteen|fourteen|thirteen|twelve|eleven|ten|nine|eight|seven|six|five|four|three|two|one|an|a)"""

        // "<wordNum> minutes/hours/days/weeks"
        text = replaceWithMatcher(
            text,
            Pattern.compile("""\b($wordNumberPattern)\s+(minutes?|mins?|hours?|hrs?|days?|weeks?)\b""", Pattern.CASE_INSENSITIVE)
        ) { m ->
            val rawNum = m.group(1)?.lowercase(Locale.ROOT) ?: ""
            val n = if (rawNum == "a" || rawNum == "an") 1 else parseNumberWords(rawNum)
            if (n != null) "$n ${m.group(2)}" else m.group(0)
        }

        // "at <hourWord> <minuteWord> [am|pm]" -> "at 2:30 [am|pm]"
        val hourWord = """(?:twelve|eleven|ten|nine|eight|seven|six|five|four|three|two|one)"""
        val minWord = """(?:(?:twenty|thirty|forty|fifty)(?:[-\s]+(?:one|two|three|four|five|six|seven|eight|nine))?|fifteen|thirty|forty|fifty|ten|oh\s+(?:one|two|three|four|five|six|seven|eight|nine))"""
        text = replaceWithMatcher(
            text,
            Pattern.compile("""\b(at\s+)?($hourWord)\s+($minWord)(?:\s*(am|pm))?\b""", Pattern.CASE_INSENSITIVE)
        ) { m ->
            val prefix = m.group(1) ?: ""
            val amPm = m.group(4)
            if (prefix.isBlank() && amPm == null) {
                m.group(0)
            } else {
                val h = parseSmallNumber(m.group(2))
                val minStr = m.group(3)?.lowercase(Locale.ROOT)?.replace(Regex("""^oh\s+"""), "") ?: ""
                val min = parseNumberWords(minStr)
                if (h != null && min != null && h in 1..12 && min in 0..59) {
                    val suffix = if (amPm != null) " $amPm" else ""
                    "$prefix$h:${"%02d".format(min)}$suffix"
                } else {
                    m.group(0)
                }
            }
        }

        // "at <hourWord>" or "<hourWord> am/pm"
        text = replaceWithMatcher(
            text,
            Pattern.compile("""\b(at\s+)($hourWord)(?:\s*(am|pm))?\b""", Pattern.CASE_INSENSITIVE)
        ) { m ->
            val h = parseSmallNumber(m.group(2))
            val suffix = m.group(3)?.let { " $it" } ?: ""
            if (h != null && h in 1..12) "${m.group(1)}$h$suffix" else m.group(0)
        }

        text = replaceWithMatcher(
            text,
            Pattern.compile("""\b($hourWord)\s*(am|pm)\b""", Pattern.CASE_INSENSITIVE)
        ) { m ->
            val h = parseSmallNumber(m.group(1))
            if (h != null && h in 1..12) "$h ${m.group(2)}" else m.group(0)
        }

        // Ordinals near months: "february twelfth", "twelfth of february"
        val ordinalAlt = ORDINAL_WORDS.keys.sortedByDescending { it.length }.joinToString("|") { Pattern.quote(it) }
        text = replaceWithMatcher(
            text,
            Pattern.compile("""\b($MONTH_ALTERNATION)\s+($ordinalAlt)\b""", Pattern.CASE_INSENSITIVE)
        ) { m ->
            val d = ORDINAL_WORDS[m.group(2)?.lowercase(Locale.ROOT)]
            if (d != null) "${m.group(1)} $d" else m.group(0)
        }

        text = replaceWithMatcher(
            text,
            Pattern.compile("""\b($ordinalAlt)(?:\s+of)?\s+($MONTH_ALTERNATION)\b""", Pattern.CASE_INSENSITIVE)
        ) { m ->
            val d = ORDINAL_WORDS[m.group(1)?.lowercase(Locale.ROOT)]
            if (d != null) "$d ${m.group(2)}" else m.group(0)
        }

        return text
    }

    private fun normalizeAsrCommandTypos(input: String): String {
        return input
            .replace(Regex("""\b(account\s+down|account\s+on|count\s+town|count\s+on)\b""", RegexOption.IGNORE_CASE), "countdown")
            .replace(Regex("""\b(set|make|create|place|give)\s+(me\s+)?(a\s+)?account\b""", RegexOption.IGNORE_CASE), "$1 $2countdown")
            .replace(Regex("""\bpomo\s*doro\b|\bpomodora\b|\bpomo\s+door\b""", RegexOption.IGNORE_CASE), "pomodoro")
            .replace(Regex("""\b(set|add|create|make)\s+(me\s+)?(a\s+)?remainder\b""", RegexOption.IGNORE_CASE), "$1 $2$3reminder")
            .replace(Regex("""\bremainder\s+(to|for|at|on)\b""", RegexOption.IGNORE_CASE), "reminder $1")
    }

    private fun detectIntentSemantic(
        lower: String,
        durationMinutes: Int?,
        dateTimeResult: DateTimeExtraction,
        now: LocalDateTime,
        context: VoiceContext
    ): Pair<VoiceIntentType, Boolean> {
        val hasReminderCue = Regex("""\b(remind|reminder|alert|notify|don't forget|dont forget|remember to|wake me|ping me|alarm)\b""").containsMatchIn(lower)
        val hasCountdownCue = Regex("""\b(countdown|count\s+down|horizon|milestone|target\s+date)\b""").containsMatchIn(lower)
        val hasTaskCue = Regex("""\b(task|todo|to-do|to\s+do|assignment|homework|chore|errand|checklist|buy|submit|write|finish|complete|clean|send|prepare|practice|revise|read)\b""").containsMatchIn(lower)
        val hasMilestoneNoun = Regex("""\b(exam|exams|finals|midterm|midterms|quiz|test|board\s+exam|graduation|birthday|anniversary|trip|vacation|flight|wedding|interview|deadline|defense)\b""").containsMatchIn(lower)
        val hasQuestionLead = Regex("""^(?:what|what's|when|when's|how|do\s+i|have\s+i|am\s+i|is\s+there|anything|any|check|tell\s+me|show|list)\b""").containsMatchIn(lower) ||
            lower.endsWith("?")
        val hasCountdownContextMatch = context.countdownTitles.any { title ->
            title.length >= 3 && VoiceTextMatcher.tokenMatchScore(lower, title) >= 0.72f
        }

        // 1. Timer Control Commands (Pause, Resume, Stop, Start)
        val isPause = Regex("""\bpause(\s+(?:the|my)?\s*(?:timer|focus|session|study\s+block))?\b""").containsMatchIn(lower) &&
            !hasReminderCue && !hasTaskCue
        val isResume = Regex("""\b(resume|continue)(\s+(?:the|my)?\s*(?:timer|focus|session|study\s+block))?\b""").containsMatchIn(lower) &&
            !hasReminderCue && !hasTaskCue
        val isStop = Regex("""\b(stop|cancel|end)\s+(?:the|my)?\s*(?:timer|focus|session|study\s+block)\b""").containsMatchIn(lower)
        val isStartTimer = Regex("""\b(start|begin|kick\s+off|launch)\s+(?:a\s+|an\s+|the\s+|my\s+)?(?:\d+[-\s]*(?:minutes?|mins?|m|hours?|hrs?|h)\s+)?(focus|timer|pomodoro|session|study\s+block)\b""").containsMatchIn(lower) ||
            Regex("""\bstart\s+focus\b""").containsMatchIn(lower) ||
            (Regex("""\b(start|begin|kick\s+off)\b""").containsMatchIn(lower) && durationMinutes != null && !dateTimeResult.hasExplicitDate && !hasTaskCue && !hasReminderCue)

        if ((isPause || isResume || isStop || isStartTimer) && !hasReminderCue && !hasCountdownCue && !hasTaskCue) {
            return VoiceIntentType.CONTROL_TIMER to true
        }

        // 2. Countdown Queries (checked before Agenda when milestone/countdown/until/when-is cues appear)
        val hasCountdownQueryCue = Regex("""\b(?:how\s+(?:many\s+days|long|much\s+time|far)|days\s+left)\b""").containsMatchIn(lower) ||
            Regex("""\b(?:until|till)\b""").containsMatchIn(lower) && (hasQuestionLead || hasCountdownCue || hasMilestoneNoun) ||
            Regex("""^(?:when\s+is|when's)\b""").containsMatchIn(lower) ||
            (hasQuestionLead && (hasCountdownCue || (hasCountdownContextMatch && Regex("""\b(when|how|days|countdown|left|far)\b""").containsMatchIn(lower))))
        if (hasCountdownQueryCue && !hasReminderCue) {
            return VoiceIntentType.QUERY_COUNTDOWN to true
        }

        // 3. Agenda Queries
        val hasAgendaNoun = Regex("""\b(?:schedule|agenda|plan|plans|tasks|reminders|list|day)\b""").containsMatchIn(lower)
        val hasAgendaState = Regex("""\b(?:due\s+today|scheduled\s+(?:for\s+)?today|on\s+for\s+today|for\s+today|to\s+do\s+today|busy(?:\s+today)?|free\s+today|have\s+today|have\s+i\s+today)\b""").containsMatchIn(lower)
        if (Regex("""^(?:agenda|today\s+plan|schedule)$""").matches(lower) ||
            (hasQuestionLead && (hasAgendaNoun || hasAgendaState) && !hasCountdownCue)
        ) {
            return VoiceIntentType.READ_AGENDA to true
        }

        // 4. Weighted Creation Intent Scoring
        val daysUntilTarget = if (dateTimeResult.hasExplicitDate && dateTimeResult.dateTime != null) {
            ChronoUnit.DAYS.between(now.toLocalDate(), dateTimeResult.dateTime.toLocalDate())
        } else {
            0L
        }

        var countdownScore = 0f
        if (hasCountdownCue) countdownScore += 1.0f
        if (Regex("""\bdays\s+left\b""").containsMatchIn(lower)) countdownScore += 0.9f
        if (hasMilestoneNoun && dateTimeResult.hasExplicitDate) countdownScore += 0.75f
        if (hasMilestoneNoun && !hasTaskCue && !hasReminderCue) countdownScore += 0.50f
        if (daysUntilTarget >= 3 && !hasTaskCue && !hasReminderCue) countdownScore += 0.55f
        if (Regex("""\b20\d\d\b""").containsMatchIn(lower) && !hasTaskCue && !hasReminderCue) countdownScore += 0.45f
        if (hasReminderCue || hasTaskCue) countdownScore -= 0.45f

        var reminderScore = 0f
        if (hasReminderCue) reminderScore += 1.0f
        if (dateTimeResult.hasExplicitTime) reminderScore += 0.65f
        if (dateTimeResult.hasExplicitDate && daysUntilTarget in 0..2 && dateTimeResult.hasExplicitTime) reminderScore += 0.25f
        if (hasCountdownCue) reminderScore -= 0.60f
        if (hasTaskCue && !hasReminderCue) reminderScore -= 0.45f

        var focusScore = 0f
        if (Regex("""\b(pomodoro|timer\s+for|study\s+block|focus\s+session|focus\s+timer|deep\s+work|focus\s+for)\b""").containsMatchIn(lower)) {
            focusScore += 1.0f
        }
        if (durationMinutes != null && !dateTimeResult.hasExplicitDate && !hasTaskCue && !hasReminderCue && !hasCountdownCue) {
            focusScore += 0.85f
        }
        if (Regex("""\b(study|work\s+on|concentrate)\b""").containsMatchIn(lower) && durationMinutes != null && !dateTimeResult.hasExplicitDate && !hasTaskCue && !hasReminderCue) {
            focusScore += 0.30f
        }
        if (lower.contains("focus") && !lower.contains("group") && !hasTaskCue && !hasReminderCue && !hasCountdownCue) {
            focusScore += 0.70f
        }

        var taskScore = 0.25f // baseline default
        if (Regex("""\b(task|todo|to-do|to\s+do|assignment|homework|chore|errand|checklist)\b""").containsMatchIn(lower)) {
            taskScore += 0.95f
        } else if (hasTaskCue) {
            taskScore += 0.65f
        }
        if (dateTimeResult.hasExplicitDate && !dateTimeResult.hasExplicitTime && !hasMilestoneNoun && daysUntilTarget in 0..7 && !hasCountdownCue) {
            taskScore += 0.30f
        }
        if (hasReminderCue) taskScore -= 0.35f
        if (hasCountdownCue) taskScore -= 0.50f

        val scored = listOf(
            VoiceIntentType.COUNTDOWN to countdownScore,
            VoiceIntentType.REMINDER to reminderScore,
            VoiceIntentType.FOCUS_TIMER to focusScore,
            VoiceIntentType.TASK to taskScore
        )
        val best = scored.maxBy { it.second }
        val isExplicit = best.second >= 0.65f
        return best.first to isExplicit
    }

    private fun detectTimerControlAction(lower: String): TimerControlAction {
        return when {
            Regex("""\bpause\b""").containsMatchIn(lower) -> TimerControlAction.PAUSE
            Regex("""\b(resume|continue)\b""").containsMatchIn(lower) -> TimerControlAction.RESUME
            Regex("""\b(stop|cancel|end)\b""").containsMatchIn(lower) -> TimerControlAction.STOP
            Regex("""\b(start|begin)\b""").containsMatchIn(lower) -> TimerControlAction.START
            else -> TimerControlAction.NONE
        }
    }

    private fun extractPriority(lower: String): SpanExtraction<String> {
        val highMatcher = Pattern.compile("""\b(high\s+priority|top\s+priority|urgent|critical)\b""").matcher(lower)
        if (highMatcher.find()) {
            return SpanExtraction("HIGH", listOf(highMatcher.start() until highMatcher.end()))
        }
        val lowMatcher = Pattern.compile("""\b(low\s+priority)\b""").matcher(lower)
        if (lowMatcher.find()) {
            return SpanExtraction("LOW", listOf(lowMatcher.start() until lowMatcher.end()))
        }
        return SpanExtraction("MEDIUM", emptyList())
    }

    private fun extractDuration(lower: String): SpanExtraction<Int?> {
        // Compound: "1 hour 30 minutes"
        val compound = Pattern.compile("""\b(?:for\s+)?(\d+)\s*(?:hours?|hrs?|h)\s+(?:and\s+)?(\d+)\s*(?:minutes?|mins?|m)\b""").matcher(lower)
        if (compound.find()) {
            val h = compound.group(1)?.toIntOrNull()
            val m = compound.group(2)?.toIntOrNull()
            if (h != null && m != null) {
                return SpanExtraction(h * 60 + m, listOf(compound.start() until compound.end()))
            }
        }

        // Single duration (avoid matching "in 2 hours", which is a relative schedule offset)
        val single = Pattern.compile("""\b(for\s+)?(\d+)\s*[-]?\s*(minutes?|mins?|m|hours?|hrs?|h)\b""").matcher(lower)
        while (single.find()) {
            val prefixStart = single.start()
            val preceding = lower.substring(0, prefixStart).trimEnd()
            if (preceding.endsWith("in")) continue

            val amount = single.group(2)?.toIntOrNull() ?: continue
            val unit = single.group(3)?.lowercase(Locale.ROOT) ?: ""
            val totalMins = if (unit.startsWith("h")) amount * 60 else amount
            return SpanExtraction(totalMins, listOf(single.start() until single.end()))
        }
        return SpanExtraction(null, emptyList())
    }

    private fun extractDateTime(lower: String, now: LocalDateTime): DateTimeExtraction {
        val spans = mutableListOf<IntRange>()
        var foundDate: LocalDate? = null
        var foundTime: LocalTime? = null

        // 0. Relative offsets: "in 20 minutes", "in 2 hours", "in 3 days", "in 2 weeks", "in 1 month"
        val relativeOffsetPattern = Pattern.compile("""\bin\s+(\d+|a|an)\s+(minutes?|mins?|hours?|hrs?|days?|weeks?|months?)\b""")
        val relOffsetMatcher = relativeOffsetPattern.matcher(lower)
        if (relOffsetMatcher.find()) {
            val rawAmt = relOffsetMatcher.group(1)?.lowercase(Locale.ROOT)
            val amount = if (rawAmt == "a" || rawAmt == "an") 1L else rawAmt?.toLongOrNull()
            val unit = relOffsetMatcher.group(2)?.lowercase(Locale.ROOT) ?: ""
            if (amount != null && amount > 0) {
                val shifted = when {
                    unit.startsWith("min") || unit == "m" -> now.plusMinutes(amount)
                    unit.startsWith("h") -> now.plusHours(amount)
                    unit.startsWith("d") -> now.plusDays(amount)
                    unit.startsWith("w") -> now.plusWeeks(amount)
                    unit.startsWith("mo") -> now.plusMonths(amount)
                    else -> null
                }
                if (shifted != null) {
                    spans.add(relOffsetMatcher.start() until relOffsetMatcher.end())
                    foundDate = shifted.toLocalDate()
                    if (unit.startsWith("min") || unit == "m" || unit.startsWith("h")) {
                        foundTime = shifted.toLocalTime().withSecond(0).withNano(0)
                    }
                }
            }
        }

        // 1. ISO yyyy-MM-dd or yyyy/MM/dd
        if (foundDate == null) {
            val isoMatcher = Pattern.compile("""\b(?:on\s+)?(20\d\d)[-/](0?[1-9]|1[0-2])[-/](0?[1-9]|[12]\d|3[01])\b""").matcher(lower)
            if (isoMatcher.find()) {
                val y = isoMatcher.group(1)!!.toInt()
                val m = isoMatcher.group(2)!!.toInt()
                val d = isoMatcher.group(3)!!.toInt()
                foundDate = safeLocalDate(y, m, d)
                spans.add(isoMatcher.start() until isoMatcher.end())
            }
        }

        // 2. Numeric slash dates: MM/dd/yyyy or dd/MM/yyyy or MM/dd
        if (foundDate == null) {
            val slashMatcher = Pattern.compile("""\b(?:on\s+)?(\d{1,2})/(\d{1,2})(?:/(20\d\d))?\b""").matcher(lower)
            if (slashMatcher.find()) {
                val first = slashMatcher.group(1)!!.toInt()
                val second = slashMatcher.group(2)!!.toInt()
                val yearVal = slashMatcher.group(3)?.toIntOrNull()
                val (month, day) = when {
                    first in 1..12 && second in 1..31 -> first to second
                    second in 1..12 && first in 1..31 -> second to first
                    else -> null to null
                }
                if (month != null && day != null) {
                    val resolvedYear = yearVal ?: inferFutureYear(month, day, now.toLocalDate())
                    foundDate = safeLocalDate(resolvedYear, month, day)
                    spans.add(slashMatcher.start() until slashMatcher.end())
                }
            }
        }

        // 3. Month Day [Year] (e.g. Feb 12 2027, February 12th)
        if (foundDate == null) {
            val mdyMatcher = Pattern.compile(
                """\b(?:on\s+)?($MONTH_ALTERNATION)\s+(\d{1,2})(?:st|nd|rd|th)?(?:,?\s+(20\d\d))?\b"""
            ).matcher(lower)
            if (mdyMatcher.find()) {
                val monthName = mdyMatcher.group(1)!!
                val day = mdyMatcher.group(2)!!.toInt()
                val yearStr = mdyMatcher.group(3)
                val monthNum = MONTH_MAP[monthName] ?: 1
                val year = yearStr?.toIntOrNull() ?: inferFutureYear(monthNum, day, now.toLocalDate())
                foundDate = safeLocalDate(year, monthNum, day)
                spans.add(mdyMatcher.start() until mdyMatcher.end())
            }
        }

        // 4. Day [of] Month [Year] (e.g. 12th of Feb 2027, 25 Dec 2026)
        if (foundDate == null) {
            val dmyMatcher = Pattern.compile(
                """\b(?:on\s+)?(\d{1,2})(?:st|nd|rd|th)?(?:\s+of)?\s+($MONTH_ALTERNATION)(?:,?\s+(20\d\d))?\b"""
            ).matcher(lower)
            if (dmyMatcher.find()) {
                val day = dmyMatcher.group(1)!!.toInt()
                val monthName = dmyMatcher.group(2)!!
                val yearStr = dmyMatcher.group(3)
                val monthNum = MONTH_MAP[monthName] ?: 1
                val year = yearStr?.toIntOrNull() ?: inferFutureYear(monthNum, day, now.toLocalDate())
                foundDate = safeLocalDate(year, monthNum, day)
                spans.add(dmyMatcher.start() until dmyMatcher.end())
            }
        }

        // 5. Relative named dates
        if (foundDate == null) {
            val relativeDateRules: List<Pair<String, (LocalDate) -> Pair<LocalDate, LocalTime?>>> = listOf(
                """\b(?:the\s+)?day\s+after\s+tomorrow\b""" to { d -> d.plusDays(2) to null },
                """\btomorrow\b""" to { d -> d.plusDays(1) to null },
                """\btonight\b""" to { d -> d to LocalTime.of(20, 0) },
                """\btoday\b""" to { d -> d to null },
                """\bthis\s+weekend\b""" to { d -> d.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)) to null },
                """\bnext\s+month\b""" to { d -> d.plusMonths(1) to null },
                """\bnext\s+week\b""" to { d -> d.plusWeeks(1) to null },
                """\bend\s+of\s+(?:the\s+)?week\b""" to { d -> d.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)) to null },
                """\bend\s+of\s+(?:the\s+)?month\b""" to { d -> d.withDayOfMonth(d.lengthOfMonth()) to null }
            )
            for ((regex, resolver) in relativeDateRules) {
                val m = Pattern.compile(regex).matcher(lower)
                if (m.find()) {
                    val (resolvedDate, impliedTime) = resolver(now.toLocalDate())
                    foundDate = resolvedDate
                    if (impliedTime != null && foundTime == null) foundTime = impliedTime
                    spans.add(m.start() until m.end())
                    break
                }
            }
        }

        // 6. Day of week ("on Friday", "next Monday", "this Tuesday")
        if (foundDate == null) {
            val dowAlt = DAY_OF_WEEK_MAP.keys.sortedByDescending { it.length }.joinToString("|")
            val dowMatcher = Pattern.compile("""\b(?:(?:on|by)\s+)?(this\s+|next\s+)?($dowAlt)\b""").matcher(lower)
            if (dowMatcher.find()) {
                val qualifier = dowMatcher.group(1)?.trim()
                val dayName = dowMatcher.group(2)!!
                val dayOfWeek = DAY_OF_WEEK_MAP[dayName]
                if (dayOfWeek != null) {
                    var target = now.toLocalDate().with(TemporalAdjusters.nextOrSame(dayOfWeek))
                    if (target.isEqual(now.toLocalDate()) || qualifier == "next") {
                        if (target.isEqual(now.toLocalDate()) || target.isBefore(now.toLocalDate().plusDays(7))) {
                            target = target.plusWeeks(1)
                        }
                    }
                    foundDate = target
                    spans.add(dowMatcher.start() until dowMatcher.end())
                }
            }
        }

        // 7. Explicit Time of day ("5:30 pm", "8am", "7:00", "at 5")
        if (foundTime == null) {
            val timeMatcher = Pattern.compile("""\b(at\s+)?(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""").matcher(lower)
            while (timeMatcher.find()) {
                val matchRange = timeMatcher.start() until timeMatcher.end()
                if (spans.any { it.first <= matchRange.first && it.last >= matchRange.last }) continue

                val hasAt = !timeMatcher.group(1).isNullOrBlank()
                val h = timeMatcher.group(2)?.toIntOrNull() ?: continue
                val m = timeMatcher.group(3)?.toIntOrNull() ?: 0
                val amPm = timeMatcher.group(4)
                val hasColon = timeMatcher.group(0)!!.contains(":")

                if (amPm != null || hasColon || hasAt) {
                    var hour24 = h
                    when {
                        amPm?.equals("pm", ignoreCase = true) == true && hour24 < 12 -> hour24 += 12
                        amPm?.equals("am", ignoreCase = true) == true && hour24 == 12 -> hour24 = 0
                        amPm == null && !hasColon && hasAt && hour24 in 1..6 -> hour24 += 12
                        amPm == null && !hasColon && hasAt && hour24 in 7..11 -> {
                            val targetIsToday = foundDate == null || foundDate == now.toLocalDate()
                            if (targetIsToday && now.toLocalTime().isAfter(LocalTime.of(hour24, m))) {
                                hour24 += 12
                            }
                        }
                    }
                    if (hour24 in 0..23 && m in 0..59) {
                        foundTime = LocalTime.of(hour24, m)
                        spans.add(matchRange)
                        break
                    }
                }
            }
        }

        // 8. Named time-of-day ("in the morning", "noon", "evening", "midnight")
        if (foundTime == null) {
            val namedTimeRules = listOf(
                """\b(?:at\s+)?noon\b|\bmidday\b""" to LocalTime.of(12, 0),
                """\b(?:at\s+)?midnight\b""" to LocalTime.of(0, 0),
                """\b(?:in\s+the\s+|this\s+)?morning\b""" to LocalTime.of(9, 0),
                """\b(?:in\s+the\s+|this\s+)?afternoon\b""" to LocalTime.of(14, 0),
                """\b(?:in\s+the\s+|this\s+)?evening\b""" to LocalTime.of(18, 0),
                """\b(?:at\s+)?night\b""" to LocalTime.of(20, 0)
            )
            for ((regex, timeVal) in namedTimeRules) {
                val m = Pattern.compile(regex).matcher(lower)
                if (m.find()) {
                    foundTime = timeVal
                    if (timeVal == LocalTime.MIDNIGHT && foundDate == null) {
                        foundDate = now.toLocalDate().plusDays(1)
                    }
                    spans.add(m.start() until m.end())
                    break
                }
            }
        }

        val result = when {
            foundDate != null && foundTime != null -> LocalDateTime.of(foundDate, foundTime)
            foundDate != null -> LocalDateTime.of(foundDate, LocalTime.of(9, 0))
            foundTime != null -> {
                val d = if (now.toLocalTime().isAfter(foundTime)) now.toLocalDate().plusDays(1) else now.toLocalDate()
                LocalDateTime.of(d, foundTime)
            }
            else -> null
        }

        return DateTimeExtraction(
            dateTime = result,
            spans = spans,
            hasExplicitDate = foundDate != null,
            hasExplicitTime = foundTime != null
        )
    }

    private data class TitleTopicExtraction(
        val title: String,
        val topic: String
    )

    private fun extractTitleAndTopic(
        normalizedText: String,
        spansToRemove: List<IntRange>,
        intent: VoiceIntentType
    ): TitleTopicExtraction {
        var cleaned = removeSpans(normalizedText, spansToRemove)
            .replace(Regex("""[.,:;?!]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        cleaned = stripLeadingCommandBoilerplate(cleaned, intent)

        // Check explicit field markers in any order:
        // Topic/subtitle markers first so "subtitle" is never matched as "title".
        val markerPattern = Pattern.compile(
            """(?i)\b(?:(?<topic>(?:the\s+)?(?:name\s+of\s+(?:the\s+)?(?:topic|subtitle|subheading)|(?:topic|subtitle|sub[-\s]?heading)(?:\s+name)?)(?:\s+(?:is|are))?)|(?<title>(?:the\s+)?(?:name\s+of\s+(?:the\s+)?title|title(?:\s+name)?(?:\s+is)?|titled|named|called))|(?<stop>(?:the\s+)?(?:deadline|due\s+date|target\s+date)(?:\s+(?:is|for|on|at))?))\b"""
        )

        val matcher = markerPattern.matcher(cleaned)
        data class MarkerHit(val kind: String, val start: Int, val end: Int)
        val hits = mutableListOf<MarkerHit>()
        while (matcher.find()) {
            val kind = when {
                matcher.group("topic") != null -> "TOPIC"
                matcher.group("title") != null -> "TITLE"
                else -> "STOP"
            }
            hits.add(MarkerHit(kind, matcher.start(), matcher.end()))
        }

        var explicitTitle: String? = null
        var explicitTopic: String? = null
        if (hits.isNotEmpty()) {
            for (i in hits.indices) {
                val hit = hits[i]
                if (hit.kind == "STOP") continue
                val valueEnd = if (i + 1 < hits.size) hits[i + 1].start else cleaned.length
                if (hit.end >= valueEnd) continue
                val slice = cleaned.substring(hit.end, valueEnd).trim()
                val formatted = sanitizeAndFormatPhrase(slice, intent)
                if (formatted.isNotBlank()) {
                    if (hit.kind == "TITLE") {
                        explicitTitle = formatted
                    } else if (hit.kind == "TOPIC") {
                        explicitTopic = formatted
                    }
                }
            }
        }

        val fallbackText = if (hits.isNotEmpty()) cleaned.substring(0, hits.first().start) else cleaned
        val cleanedFallback = sanitizeAndFormatPhrase(fallbackText, intent)

        val finalTitle = when {
            !explicitTitle.isNullOrBlank() -> explicitTitle
            cleanedFallback.isNotBlank() -> cleanedFallback
            else -> defaultTitleForIntent(intent)
        }
        val finalTopic = explicitTopic.orEmpty()

        return TitleTopicExtraction(title = finalTitle, topic = finalTopic)
    }

    private fun stripLeadingCommandBoilerplate(input: String, intent: VoiceIntentType): String {
        var cleaned = input
        val leadingPreambles = buildList {
            add(Regex("""(?i)^(?:please|can\s+you|could\s+you|would\s+you|can\s+we|hey\s+youcan|i\s+want\s+to|i\s+need\s+to|i\s+have\s+to|i\s+gotta|i've\s+got\s+to|i've\s+got|i\s+have|i\s+got|there's|there\s+is|we\s+have|need\s+to|gotta|have\s+to|got\s+to|let's\s+do|let's)\b\s*"""))
            add(Regex("""(?i)^(?:set\s+me\s+a|set\s+a|set\s+up\s+a|set\s+up|set|make\s+me\s+a|make\s+a|create\s+me\s+a|create\s+a|create|add\s+a|add|place\s+me\s+a|place\s+a|give\s+me\s+a|put\s+a|schedule\s+a|schedule|log\s+a|log)\b\s*"""))
            add(Regex("""(?i)^(?:what(?:'s|\s+is|\s+are)?\s+(?:on\s+)?my\s+(?:schedule|plan|plans|agenda|tasks|reminders)|what\s+(?:do\s+i\s+have|have\s+i)|today'?s\s+plan|today'?s\s+agenda|read\s+(?:my\s+)?(?:agenda|reminders|tasks)|tell\s+me\s+(?:my\s+)?agenda|show\s+(?:my\s+)?(?:agenda|tasks|reminders)|my\s+schedule|my\s+agenda|agenda|schedule)\b\s*"""))
            add(Regex("""(?i)^(?:how\s+many\s+days\s+(?:left\s+)?(?:until|till|for|to)|how\s+long\s+until|how\s+much\s+time\s+until|how\s+far\s+(?:away\s+)?is|days\s+left\s+(?:until|till|for|to)|when\s+is|when's|do\s+i\s+have\s+(?:a\s+)?countdown\s+for|tell\s+me\s+(?:how\s+many\s+days\s+(?:until|till|for)|when\s+is)|check\s+(?:my\s+)?|show\s+(?:my\s+)?)\b\s*"""))
            add(Regex("""(?i)^(?:start\s+a\s+focus\s+session|start\s+focus\s+session|start\s+focus|start\s+a\s+timer|start\s+timer|start\s+a\s+pomodoro|start\s+pomodoro|begin\s+focus|begin\s+timer|kick\s+off\s+(?:a\s+)?(?:focus|timer|pomodoro)|pause\s+(?:the\s+|my\s+)?(?:timer|focus|session|study\s+block)|resume\s+(?:the\s+|my\s+)?(?:timer|focus|session|study\s+block)|continue\s+(?:the\s+|my\s+)?(?:timer|focus)|stop\s+(?:the\s+|my\s+)?(?:timer|focus|session|study\s+block)|cancel\s+(?:the\s+|my\s+)?timer|end\s+(?:the\s+|my\s+)?timer|pause|resume)\b\s*"""))
            add(Regex("""(?i)^(?:countdown|count\s+down|don't\s+let\s+me\s+forget\s+to|dont\s+let\s+me\s+forget\s+to|don't\s+forget\s+to|don't\s+forget|remember\s+to|wake\s+me\s+up\s+to|wake\s+me\s+to|ping\s+me\s+to|remind\s+me|reminder|alert\s+me|alert|notify\s+me|notify|alarm|task|todo|to-do|to\s+do|pomodoro|study\s+block|focus\s+session|focus\s+timer|deep\s+work|focus|deadline|due\s+date|target\s+date)\b\s*"""))
            if (intent == VoiceIntentType.FOCUS_TIMER || intent == VoiceIntentType.CONTROL_TIMER) {
                add(Regex("""(?i)^(?:block\s+out|block|reserve|study|work\s+on|concentrate\s+on|start|begin)\b\s*"""))
            }
        }

        var changed: Boolean
        do {
            changed = false
            for (pattern in leadingPreambles) {
                val updated = cleaned.replace(pattern, "").trim()
                if (updated != cleaned) {
                    cleaned = updated
                    changed = true
                }
            }
            val edgeConnectorTrim = cleaned.replace(Regex("""(?i)^(?:for|to|on|at|by|about|until|till|my|a|an|the|me|and|with|is|of)\b\s*"""), "").trim()
            if (edgeConnectorTrim != cleaned) {
                cleaned = edgeConnectorTrim
                changed = true
            }
        } while (changed)

        return cleaned
    }

    private fun sanitizeAndFormatPhrase(raw: String, intent: VoiceIntentType): String {
        var cleaned = stripLeadingCommandBoilerplate(raw, intent)

        // Omit leaked structural labels, command phrases, and deadline boilerplate anywhere inside
        cleaned = cleaned
            .replace(
                Regex("""(?i)\b(?:set\s+(?:me\s+)?(?:up\s+)?(?:a\s+)?(?:countdown|count\s+down)|name\s+of\s+(?:the\s+)?(?:topic|subtitle|subheading)|(?:topic|subtitle|title)\s+name|due\s+date|target\s+date|deadline|countdown|count\s+down|subtitle|subheading|topic|title)\b"""),
                " "
            )
            .replace(Regex("""[.,:;?!]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        // Trim boundary connectors & articles repeatedly so edges remain clean
        var trimmed: String
        do {
            trimmed = cleaned
            cleaned = cleaned
                .replace(Regex("""(?i)^(?:for|to|on|at|by|about|until|till|a|an|the|me|my|and|is|of|with)\b\s*"""), "")
                .replace(Regex("""(?i)\s*\b(?:for|to|on|at|by|about|until|till|a|an|the|me|my|and|is|of|with)$"""), "")
                .trim()
        } while (cleaned != trimmed && cleaned.isNotEmpty())

        val words = cleaned.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) return ""

        return words.joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
        }
    }

    private fun removeSpans(text: String, spans: List<IntRange>): String {
        if (spans.isEmpty()) return text
        val sorted = spans
            .filter { it.first >= 0 && it.last < text.length && it.first <= it.last }
            .sortedBy { it.first }
        if (sorted.isEmpty()) return text

        val merged = mutableListOf<IntRange>()
        for (span in sorted) {
            val last = merged.lastOrNull()
            if (last != null && span.first <= last.last + 1) {
                merged[merged.lastIndex] = last.first..max(last.last, span.last)
            } else {
                merged.add(span)
            }
        }

        val sb = StringBuilder()
        var cursor = 0
        for (span in merged) {
            if (cursor < span.first) {
                sb.append(text, cursor, span.first)
            }
            sb.append(' ')
            cursor = span.last + 1
        }
        if (cursor < text.length) {
            sb.append(text, cursor, text.length)
        }
        return sb.toString()
    }

    private fun resolveTitleWithContext(
        rawTitle: String,
        intent: VoiceIntentType,
        context: VoiceContext
    ): String {
        if (rawTitle.isBlank()) return rawTitle
        if (intent == VoiceIntentType.QUERY_COUNTDOWN) {
            val match = VoiceTextMatcher.bestEntityMatch(rawTitle, context.countdownTitles, minScore = 0.72f)
            if (match != null) return match.first
        }
        return rawTitle
    }

    private fun computeConfidence(
        intent: VoiceIntentType,
        isExplicitIntent: Boolean,
        title: String,
        hasExplicitDate: Boolean,
        hasExplicitTime: Boolean,
        hasExplicitDuration: Boolean,
        asrConfidence: Float?,
        timerControlAction: TimerControlAction
    ): Float {
        if (intent == VoiceIntentType.UNKNOWN) return 0f

        var score = if (isExplicitIntent) 0.55f else 0.30f

        when (intent) {
            VoiceIntentType.READ_AGENDA -> score += 0.40f
            VoiceIntentType.CONTROL_TIMER -> {
                score += if (timerControlAction != TimerControlAction.NONE) 0.40f else 0.15f
            }
            VoiceIntentType.QUERY_COUNTDOWN -> {
                score += if (title.isNotBlank() && title != "Milestone") 0.35f else 0.15f
            }
            VoiceIntentType.COUNTDOWN,
            VoiceIntentType.TASK,
            VoiceIntentType.REMINDER,
            VoiceIntentType.FOCUS_TIMER -> {
                if (title.isNotBlank() && title != "Untitled") {
                    score += 0.25f
                }
                if (hasExplicitDate || hasExplicitTime || hasExplicitDuration) {
                    score += 0.15f
                }
            }
            VoiceIntentType.UNKNOWN -> Unit
        }

        if (asrConfidence != null) {
            score = (score * 0.85f) + (asrConfidence.coerceIn(0f, 1f) * 0.15f)
        } else {
            score += 0.05f
        }

        val isCreationIntent = intent == VoiceIntentType.COUNTDOWN ||
            intent == VoiceIntentType.TASK ||
            intent == VoiceIntentType.REMINDER ||
            intent == VoiceIntentType.FOCUS_TIMER
        if (isCreationIntent && title == "Untitled") {
            score = minOf(score, 0.60f)
        }

        return score.coerceIn(0f, 1f)
    }

    private fun buildMissingSlotPrompt(
        intent: VoiceIntentType,
        title: String,
        isExplicitIntent: Boolean,
        hasExplicitDate: Boolean,
        hasExplicitTime: Boolean
    ): String? {
        return when (intent) {
            VoiceIntentType.COUNTDOWN -> when {
                title == "Untitled" -> "What is this countdown for? Add a title before saving."
                !hasExplicitDate -> "No date heard — add the target day or date before saving."
                else -> null
            }
            VoiceIntentType.REMINDER -> when {
                title == "Untitled" -> "What should I remind you about?"
                !hasExplicitDate && !hasExplicitTime -> "No day/date or time heard — confirm both before saving."
                !hasExplicitDate -> "No day or date heard — confirm the reminder date before saving."
                !hasExplicitTime -> "No time heard — confirm the reminder time before saving."
                else -> null
            }
            VoiceIntentType.TASK -> when {
                title == "Untitled" -> "What task should I add?"
                !hasExplicitDate && !hasExplicitTime -> "No day/date or time heard — confirm schedule before saving."
                !hasExplicitDate -> "No day or date heard — confirm the task date before saving."
                !hasExplicitTime -> "No time heard — confirm the task time before saving."
                !isExplicitIntent -> "Low confidence — confirm the type and title before saving."
                else -> null
            }
            VoiceIntentType.FOCUS_TIMER -> if (title == "Untitled") "Confirm subject or duration before starting." else null
            else -> null
        }
    }

    fun isPhraseComplete(input: String): Boolean {
        val trimmed = input.trim().lowercase(Locale.ROOT)
        if (trimmed.isBlank()) return false

        val trailingDanglingRegex = Regex("""\b(on|at|to|for|in|by|about|with|is|and|titled|named|me|a|an|the|until|till)$""")
        if (trailingDanglingRegex.containsMatchIn(trimmed)) {
            return false
        }

        val stubs = listOf(
            "set me a countdown", "set a countdown", "make a countdown", "create a countdown",
            "set me a count down", "set a count down",
            "set me a task", "set a task", "create a task", "add a task",
            "set me a reminder", "set a reminder", "remind me",
            "pomodoro"
        )
        if (stubs.any { it == trimmed || it.replace(" ", "") == trimmed.replace(" ", "") }) {
            return false
        }

        return true
    }

    private fun safeLocalDate(year: Int, month: Int, day: Int): LocalDate {
        val safeMonth = month.coerceIn(1, 12)
        val maxDay = YearMonth.of(year, safeMonth).lengthOfMonth()
        return LocalDate.of(year, safeMonth, day.coerceIn(1, maxDay))
    }

    private fun inferFutureYear(month: Int, day: Int, today: LocalDate): Int {
        val candidate = safeLocalDate(today.year, month, day)
        return if (candidate.isBefore(today)) today.year + 1 else today.year
    }

    private fun parseSmallNumber(token: String?): Int? {
        val clean = token?.trim()?.lowercase(Locale.ROOT) ?: return null
        return clean.toIntOrNull() ?: UNIT_WORDS[clean]
    }

    private fun parseNumberWords(phrase: String): Int? {
        val clean = phrase.trim().lowercase(Locale.ROOT).replace("-", " ").replace(Regex("""\s+"""), " ")
        clean.toIntOrNull()?.let { return it }
        UNIT_WORDS[clean]?.let { return it }
        TENS_WORDS[clean]?.let { return it }
        val parts = clean.split(" ")
        if (parts.size == 2) {
            val tens = TENS_WORDS[parts[0]]
            val units = UNIT_WORDS[parts[1]]
            if (tens != null && units != null && units in 1..9) {
                return tens + units
            }
        }
        return null
    }

    private fun replaceWithMatcher(
        input: String,
        pattern: Pattern,
        transform: (java.util.regex.Matcher) -> String
    ): String {
        val matcher = pattern.matcher(input)
        val sb = StringBuffer()
        while (matcher.find()) {
            matcher.appendReplacement(sb, MatcherQuote.quote(transform(matcher)))
        }
        matcher.appendTail(sb)
        return sb.toString()
    }

    private object MatcherQuote {
        fun quote(s: String): String = java.util.regex.Matcher.quoteReplacement(s)
    }

    private fun defaultTitleForIntent(intent: VoiceIntentType): String {
        return when (intent) {
            VoiceIntentType.READ_AGENDA -> "Today's Agenda"
            VoiceIntentType.CONTROL_TIMER -> "Timer"
            VoiceIntentType.QUERY_COUNTDOWN -> "Milestone"
            else -> "Untitled"
        }
    }

    private fun defaultDateTimeForIntent(intent: VoiceIntentType, now: LocalDateTime): LocalDateTime {
        return when (intent) {
            VoiceIntentType.COUNTDOWN -> now.plusDays(30).withHour(9).withMinute(0)
            VoiceIntentType.TASK -> now.plusDays(1).withHour(18).withMinute(0)
            VoiceIntentType.REMINDER -> now.plusHours(2).withMinute(0)
            VoiceIntentType.FOCUS_TIMER,
            VoiceIntentType.CONTROL_TIMER,
            VoiceIntentType.READ_AGENDA,
            VoiceIntentType.QUERY_COUNTDOWN,
            VoiceIntentType.UNKNOWN -> now
        }
    }
}
