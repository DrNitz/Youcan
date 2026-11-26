package com.drnitz.youcan

import com.drnitz.youcan.core.ai.NaturalLanguageActionParser
import com.drnitz.youcan.core.ai.SpeechCandidate
import com.drnitz.youcan.core.ai.TimerControlAction
import com.drnitz.youcan.core.ai.VoiceContext
import com.drnitz.youcan.core.ai.VoiceIntentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class NaturalLanguageActionParserTest {

    private val fixedNow = LocalDateTime.of(2026, 11, 25, 10, 0)

    @Test
    fun testCountdownUserScenario() {
        val parsed = NaturalLanguageActionParser.parse(
            "place a countdown on Feb 12 2027 for final anatomy exam",
            fixedNow
        )
        assertEquals(VoiceIntentType.COUNTDOWN, parsed.intent)
        assertEquals("Final Anatomy Exam", parsed.title)
        val target = parsed.targetDateTime
        assertNotNull(target)
        assertEquals(2027, target!!.year)
        assertEquals(2, target.monthValue)
        assertEquals(12, target.dayOfMonth)
    }

    @Test
    fun testCountdownAlternativePhrasing() {
        val parsed1 = NaturalLanguageActionParser.parse(
            "make a count down on 12th February 2027 for Anatomy",
            fixedNow
        )
        assertEquals(VoiceIntentType.COUNTDOWN, parsed1.intent)
        assertEquals("Anatomy", parsed1.title)
        val target1 = parsed1.targetDateTime
        assertNotNull(target1)
        assertEquals(2027, target1!!.year)
        assertEquals(2, target1.monthValue)
        assertEquals(12, target1.dayOfMonth)

        val parsed2 = NaturalLanguageActionParser.parse(
            "set a countdown for Graduation on June 15 2027",
            fixedNow
        )
        assertEquals(VoiceIntentType.COUNTDOWN, parsed2.intent)
        assertEquals("Graduation", parsed2.title)
        val target2 = parsed2.targetDateTime
        assertNotNull(target2)
        assertEquals(2027, target2!!.year)
        assertEquals(6, target2.monthValue)
        assertEquals(15, target2.dayOfMonth)
    }

    @Test
    fun testTaskTomorrow() {
        val parsed = NaturalLanguageActionParser.parse(
            "create a task write physics lab report tomorrow",
            fixedNow
        )
        assertEquals(VoiceIntentType.TASK, parsed.intent)
        assertEquals("Write Physics Lab Report", parsed.title)
        val target = parsed.targetDateTime
        assertNotNull(target)
        assertEquals(2026, target!!.year)
        assertEquals(11, target.monthValue)
        assertEquals(26, target.dayOfMonth)
    }

    @Test
    fun testReminderWithTime() {
        val parsed = NaturalLanguageActionParser.parse(
            "remind me to call Mom tomorrow at 6 pm",
            fixedNow
        )
        assertEquals(VoiceIntentType.REMINDER, parsed.intent)
        assertEquals("Call Mom", parsed.title)
        val target = parsed.targetDateTime
        assertNotNull(target)
        assertEquals(26, target!!.dayOfMonth)
        assertEquals(18, target.hour)
        assertEquals(0, target.minute)
    }

    @Test
    fun testFocusTimer() {
        val parsed = NaturalLanguageActionParser.parse(
            "start focus 45 minutes on chemistry",
            fixedNow
        )
        assertEquals(VoiceIntentType.CONTROL_TIMER, parsed.intent)
        assertEquals(TimerControlAction.START, parsed.timerControlAction)
        assertEquals("Chemistry", parsed.title)
        assertEquals(45, parsed.durationMinutes)
    }

    @Test
    fun testTaskPriority() {
        val parsed = NaturalLanguageActionParser.parse(
            "add task submit research grant by Friday high priority",
            fixedNow
        )
        assertEquals(VoiceIntentType.TASK, parsed.intent)
        assertEquals("HIGH", parsed.priority)
        assertEquals("Submit Research Grant", parsed.title)
    }

    @Test
    fun testUserExactPhrases() {
        val parsed1 = NaturalLanguageActionParser.parse(
            "set me a countdown tomorrow at 9:00 a.m.",
            fixedNow
        )
        assertEquals(VoiceIntentType.COUNTDOWN, parsed1.intent)
        assertEquals("Untitled", parsed1.title)
        val target1 = parsed1.targetDateTime
        assertNotNull(target1)
        assertEquals(26, target1!!.dayOfMonth)
        assertEquals(9, target1.hour)

        val parsed2 = NaturalLanguageActionParser.parse(
            "set me a countdown on February 12",
            fixedNow
        )
        assertEquals(VoiceIntentType.COUNTDOWN, parsed2.intent)
        assertEquals("Untitled", parsed2.title)
        val target2 = parsed2.targetDateTime
        assertNotNull(target2)
        assertEquals(12, target2!!.dayOfMonth)
        assertEquals(2, target2.monthValue)
        assertEquals(2027, target2.year)

        val parsed3 = NaturalLanguageActionParser.parse(
            "set me account on February 12",
            fixedNow
        )
        assertEquals(VoiceIntentType.COUNTDOWN, parsed3.intent)
        assertEquals("Untitled", parsed3.title)

        val parsed4 = NaturalLanguageActionParser.parse(
            "set me a countdown on February 12 20 27 and title is anatomy",
            fixedNow
        )
        assertEquals(VoiceIntentType.COUNTDOWN, parsed4.intent)
        assertEquals("Anatomy", parsed4.title)
        val target4 = parsed4.targetDateTime
        assertNotNull(target4)
        assertEquals(2027, target4!!.year)
        assertEquals(2, target4.monthValue)
        assertEquals(12, target4.dayOfMonth)
    }

    @Test
    fun testAgendaQueries() {
        val q1 = NaturalLanguageActionParser.parse("What do I have today?", fixedNow)
        assertEquals(VoiceIntentType.READ_AGENDA, q1.intent)
        assertTrue(NaturalLanguageActionParser.isPhraseComplete("What do I have today?"))

        val q2 = NaturalLanguageActionParser.parse("what's my plan for today", fixedNow)
        assertEquals(VoiceIntentType.READ_AGENDA, q2.intent)
        assertTrue(NaturalLanguageActionParser.isPhraseComplete("what's my plan for today"))

        val q3 = NaturalLanguageActionParser.parse("what's on my schedule today", fixedNow)
        assertEquals(VoiceIntentType.READ_AGENDA, q3.intent)

        val q4 = NaturalLanguageActionParser.parse("show my tasks for today", fixedNow)
        assertEquals(VoiceIntentType.READ_AGENDA, q4.intent)

        val q5 = NaturalLanguageActionParser.parse("anything due today", fixedNow)
        assertEquals(VoiceIntentType.READ_AGENDA, q5.intent)
    }

    @Test
    fun testCountdownQueries() {
        val q1 = NaturalLanguageActionParser.parse("how many days left until finals", fixedNow)
        assertEquals(VoiceIntentType.QUERY_COUNTDOWN, q1.intent)
        assertEquals("Finals", q1.title)
        assertTrue(NaturalLanguageActionParser.isPhraseComplete("how many days left until finals"))

        val q2 = NaturalLanguageActionParser.parse("when is my anatomy exam", fixedNow)
        assertEquals(VoiceIntentType.QUERY_COUNTDOWN, q2.intent)
        assertEquals("Anatomy Exam", q2.title)

        val q3 = NaturalLanguageActionParser.parse("how far is my organic chemistry exam", fixedNow)
        assertEquals(VoiceIntentType.QUERY_COUNTDOWN, q3.intent)
        assertEquals("Organic Chemistry Exam", q3.title)

        val q4 = NaturalLanguageActionParser.parse("check my anatomy countdown", fixedNow)
        assertEquals(VoiceIntentType.QUERY_COUNTDOWN, q4.intent)
        assertEquals("Anatomy", q4.title)
    }

    @Test
    fun testTimerControls() {
        val startAction = NaturalLanguageActionParser.parse(
            "start a 45-minute focus session on physics",
            fixedNow
        )
        assertEquals(VoiceIntentType.CONTROL_TIMER, startAction.intent)
        assertEquals(TimerControlAction.START, startAction.timerControlAction)
        assertEquals(45, startAction.durationMinutes)
        assertEquals("Physics", startAction.title)

        val pauseAction = NaturalLanguageActionParser.parse("pause timer", fixedNow)
        assertEquals(VoiceIntentType.CONTROL_TIMER, pauseAction.intent)
        assertEquals(TimerControlAction.PAUSE, pauseAction.timerControlAction)
        assertTrue(NaturalLanguageActionParser.isPhraseComplete("pause timer"))

        val resumeAction = NaturalLanguageActionParser.parse("resume timer", fixedNow)
        assertEquals(VoiceIntentType.CONTROL_TIMER, resumeAction.intent)
        assertEquals(TimerControlAction.RESUME, resumeAction.timerControlAction)

        val stopAction = NaturalLanguageActionParser.parse("stop timer", fixedNow)
        assertEquals(VoiceIntentType.CONTROL_TIMER, stopAction.intent)
        assertEquals(TimerControlAction.STOP, stopAction.timerControlAction)
    }

    @Test
    fun testTitlePreservationWithTriggerWordsInsideSentence() {
        val r1 = NaturalLanguageActionParser.parse(
            "remind me to stop by the pharmacy tomorrow at 5",
            fixedNow
        )
        assertEquals(VoiceIntentType.REMINDER, r1.intent)
        assertEquals("Stop By The Pharmacy", r1.title)
        assertEquals(26, r1.targetDateTime?.dayOfMonth)
        assertEquals(17, r1.targetDateTime?.hour)

        val t1 = NaturalLanguageActionParser.parse(
            "create a task to plan the focus group",
            fixedNow
        )
        assertEquals(VoiceIntentType.TASK, t1.intent)
        assertEquals("Plan The Focus Group", t1.title)

        val r2 = NaturalLanguageActionParser.parse(
            "remind me to start reading chapter 3 at 8 pm",
            fixedNow
        )
        assertEquals(VoiceIntentType.REMINDER, r2.intent)
        assertEquals("Start Reading Chapter 3", r2.title)
        assertEquals(20, r2.targetDateTime?.hour)
    }

    @Test
    fun testSpokenNumbersAndClockIdioms() {
        val f1 = NaturalLanguageActionParser.parse(
            "start a twenty five minute focus session on biology",
            fixedNow
        )
        assertEquals(VoiceIntentType.CONTROL_TIMER, f1.intent)
        assertEquals(25, f1.durationMinutes)
        assertEquals("Biology", f1.title)

        val f2 = NaturalLanguageActionParser.parse(
            "start focus for half an hour on math",
            fixedNow
        )
        assertEquals(30, f2.durationMinutes)
        assertEquals("Math", f2.title)

        val f3 = NaturalLanguageActionParser.parse(
            "pomodoro for an hour and a half on chemistry",
            fixedNow
        )
        assertEquals(VoiceIntentType.FOCUS_TIMER, f3.intent)
        assertEquals(90, f3.durationMinutes)
        assertEquals("Chemistry", f3.title)

        val r1 = NaturalLanguageActionParser.parse(
            "remind me to review notes at half past five pm",
            fixedNow
        )
        assertEquals(VoiceIntentType.REMINDER, r1.intent)
        assertEquals("Review Notes", r1.title)
        assertEquals(17, r1.targetDateTime?.hour)
        assertEquals(30, r1.targetDateTime?.minute)

        val r2 = NaturalLanguageActionParser.parse(
            "remind me to stretch at quarter past nine am",
            fixedNow
        )
        assertEquals(9, r2.targetDateTime?.hour)
        assertEquals(15, r2.targetDateTime?.minute)

        val c1 = NaturalLanguageActionParser.parse(
            "set a countdown on February twelfth 2027 for finals",
            fixedNow
        )
        assertEquals(VoiceIntentType.COUNTDOWN, c1.intent)
        assertEquals("Finals", c1.title)
        assertEquals(2027, c1.targetDateTime?.year)
        assertEquals(2, c1.targetDateTime?.monthValue)
        assertEquals(12, c1.targetDateTime?.dayOfMonth)
    }

    @Test
    fun testRelativeOffsetsNumericAndInvalidDates() {
        val r1 = NaturalLanguageActionParser.parse(
            "remind me in 2 hours to submit assignment",
            fixedNow
        )
        assertEquals(VoiceIntentType.REMINDER, r1.intent)
        assertEquals("Submit Assignment", r1.title)
        assertEquals(25, r1.targetDateTime?.dayOfMonth)
        assertEquals(12, r1.targetDateTime?.hour)
        assertEquals(0, r1.targetDateTime?.minute)

        val t1 = NaturalLanguageActionParser.parse(
            "create a task clean desk in 3 days",
            fixedNow
        )
        assertEquals(VoiceIntentType.TASK, t1.intent)
        assertEquals("Clean Desk", t1.title)
        assertEquals(28, t1.targetDateTime?.dayOfMonth)

        val c1 = NaturalLanguageActionParser.parse(
            "set a countdown for exam on 03/15/2027",
            fixedNow
        )
        assertEquals(VoiceIntentType.COUNTDOWN, c1.intent)
        assertEquals("Exam", c1.title)
        assertEquals(2027, c1.targetDateTime?.year)
        assertEquals(3, c1.targetDateTime?.monthValue)
        assertEquals(15, c1.targetDateTime?.dayOfMonth)

        // Safely clamps invalid day instead of throwing DateTimeException
        val cInvalid = NaturalLanguageActionParser.parse(
            "set a countdown on February 30 2027 for leap check",
            fixedNow
        )
        assertEquals(2027, cInvalid.targetDateTime?.year)
        assertEquals(2, cInvalid.targetDateTime?.monthValue)
        assertEquals(28, cInvalid.targetDateTime?.dayOfMonth)

        val tonight = NaturalLanguageActionParser.parse("remind me to check oven tonight", fixedNow)
        assertEquals(25, tonight.targetDateTime?.dayOfMonth)
        assertEquals(20, tonight.targetDateTime?.hour)

        val weekend = NaturalLanguageActionParser.parse("create a task grocery shopping this weekend", fixedNow)
        assertEquals(28, weekend.targetDateTime?.dayOfMonth)
    }

    @Test
    fun testNBestRescoringWithVoiceContext() {
        val context = VoiceContext(
            countdownTitles = listOf("Anatomy", "Biochemistry"),
            subjects = listOf("Anatomy"),
            taskTitles = listOf("Read Chapter 4")
        )

        val result = NaturalLanguageActionParser.parseBest(
            candidates = listOf(
                SpeechCandidate("set a countdown for anna tomy on Feb 12 2027", 0.70f),
                SpeechCandidate("set a countdown for anatomy on Feb 12 2027", 0.68f)
            ),
            context = context,
            now = fixedNow
        )

        assertEquals(VoiceIntentType.COUNTDOWN, result.intent)
        assertEquals("Anatomy", result.title)
        assertEquals(1, result.matchedAlternatives.size)

        val query = NaturalLanguageActionParser.parse(
            "when is anna tomy",
            fixedNow,
            context
        )
        assertEquals(VoiceIntentType.QUERY_COUNTDOWN, query.intent)
        assertEquals("Anatomy", query.title)
    }

    @Test
    fun testConfidenceAndMissingSlotPrompts() {
        val vagueCountdown = NaturalLanguageActionParser.parse(
            "set me a countdown on February 12",
            fixedNow
        )
        assertEquals("Untitled", vagueCountdown.title)
        assertTrue(vagueCountdown.confidence < 0.75f)
        assertNotNull(vagueCountdown.missingSlotPrompt)

        val clearCountdown = NaturalLanguageActionParser.parse(
            "place a countdown on Feb 12 2027 for final anatomy exam",
            fixedNow
        )
        assertTrue(clearCountdown.confidence >= 0.85f)
        assertNull(clearCountdown.missingSlotPrompt)

        val pauseTimer = NaturalLanguageActionParser.parse("pause timer", fixedNow)
        assertTrue(pauseTimer.confidence >= 0.85f)
    }

    @Test
    fun testDeviatedNaturalPhrasings() {
        // Countdown without saying "countdown"
        val exam = NaturalLanguageActionParser.parse(
            "I have an anatomy exam on March 14",
            fixedNow
        )
        assertEquals(VoiceIntentType.COUNTDOWN, exam.intent)
        assertEquals("Anatomy Exam", exam.title)
        assertEquals(2027, exam.targetDateTime?.year)
        assertEquals(3, exam.targetDateTime?.monthValue)
        assertEquals(14, exam.targetDateTime?.dayOfMonth)

        // Reminder without saying "remind"
        val forget = NaturalLanguageActionParser.parse(
            "don't let me forget to call mom at 6",
            fixedNow
        )
        assertEquals(VoiceIntentType.REMINDER, forget.intent)
        assertEquals("Call Mom", forget.title)
        assertEquals(18, forget.targetDateTime?.hour)

        // Focus without saying "pomodoro" or "start"
        val blockFocus = NaturalLanguageActionParser.parse(
            "block 45 minutes for chemistry",
            fixedNow
        )
        assertEquals(VoiceIntentType.FOCUS_TIMER, blockFocus.intent)
        assertEquals(45, blockFocus.durationMinutes)
        assertEquals("Chemistry", blockFocus.title)

        val studyFocus = NaturalLanguageActionParser.parse(
            "let's study biology for 30 minutes",
            fixedNow
        )
        assertEquals(VoiceIntentType.FOCUS_TIMER, studyFocus.intent)
        assertEquals(30, studyFocus.durationMinutes)
        assertEquals("Biology", studyFocus.title)

        // Task with conversational opening & deadline
        val task = NaturalLanguageActionParser.parse(
            "need to finish physics lab by friday evening",
            fixedNow
        )
        assertEquals(VoiceIntentType.TASK, task.intent)
        assertEquals("Finish Physics Lab", task.title)
        assertEquals(18, task.targetDateTime?.hour)

        // Deviated agenda queries
        assertEquals(
            VoiceIntentType.READ_AGENDA,
            NaturalLanguageActionParser.parse("do I have anything due today?", fixedNow).intent
        )
        assertEquals(
            VoiceIntentType.READ_AGENDA,
            NaturalLanguageActionParser.parse("am I busy today?", fixedNow).intent
        )

        // Deviated countdown queries
        val howFar = NaturalLanguageActionParser.parse("how far away is my finals?", fixedNow)
        assertEquals(VoiceIntentType.QUERY_COUNTDOWN, howFar.intent)
        assertEquals("Finals", howFar.title)

        val doIHaveCountdown = NaturalLanguageActionParser.parse(
            "do I have a countdown for anatomy?",
            fixedNow
        )
        assertEquals(VoiceIntentType.QUERY_COUNTDOWN, doIHaveCountdown.intent)
        assertEquals("Anatomy", doIHaveCountdown.title)
    }

    @Test
    fun testPhraseCompleteness() {
        assertEquals(false, NaturalLanguageActionParser.isPhraseComplete("set me a countdown on"))
        assertEquals(false, NaturalLanguageActionParser.isPhraseComplete("remind me to"))
        assertEquals(false, NaturalLanguageActionParser.isPhraseComplete("set a task for"))
        assertEquals(false, NaturalLanguageActionParser.isPhraseComplete("set a countdown at"))
        assertEquals(false, NaturalLanguageActionParser.isPhraseComplete("set a countdown"))
        assertEquals(false, NaturalLanguageActionParser.isPhraseComplete("remind me"))

        assertEquals(true, NaturalLanguageActionParser.isPhraseComplete("set me a countdown on Feb 12 2027"))
        assertEquals(true, NaturalLanguageActionParser.isPhraseComplete("remind me to call Mom tomorrow at 6 pm"))
        assertEquals(true, NaturalLanguageActionParser.isPhraseComplete("create a task homework tomorrow"))
    }

    @Test
    fun testAutoSaveCompletenessGate() {
        // Missing title -> must NOT start auto-save
        val missingTitle = NaturalLanguageActionParser.parse("set a countdown tomorrow", fixedNow)
        assertEquals(false, missingTitle.isCompleteForAutoSave())

        // Countdown missing date -> must NOT start auto-save
        val countdownMissingDate = NaturalLanguageActionParser.parse("set a countdown for finals", fixedNow)
        assertEquals(false, countdownMissingDate.isCompleteForAutoSave())

        // Countdown with title + date -> complete!
        val completeCountdown = NaturalLanguageActionParser.parse("set a countdown for finals on May 20 2027", fixedNow)
        assertEquals(true, completeCountdown.isCompleteForAutoSave())

        // Task missing time -> must NOT start auto-save
        val taskMissingTime = NaturalLanguageActionParser.parse("create a task finish physics lab tomorrow", fixedNow)
        assertEquals(false, taskMissingTime.isCompleteForAutoSave())

        // Task missing date -> must NOT start auto-save
        val taskMissingDate = NaturalLanguageActionParser.parse("add task finish physics lab at 5 pm", fixedNow)
        assertEquals(false, taskMissingDate.isCompleteForAutoSave())

        // Reminder with title + date + time -> complete!
        val completeReminder = NaturalLanguageActionParser.parse("remind me to call Mom tomorrow at 6 pm", fixedNow)
        assertEquals(true, completeReminder.isCompleteForAutoSave())

        // Reminder missing both date and time -> must NOT start auto-save
        val incompleteReminder = NaturalLanguageActionParser.parse("remind me to buy milk", fixedNow)
        assertEquals(false, incompleteReminder.isCompleteForAutoSave())
    }

    @Test
    fun testExplicitTitleAndTopicAndFillerOmission() {
        // Explicit title + topic, omitting "set countdown", "title", "topic", "deadline"
        val explicitBoth = NaturalLanguageActionParser.parse(
            "Set a countdown. Title Finals, topic Organic Chemistry, deadline May 15 2027",
            fixedNow
        )
        assertEquals(VoiceIntentType.COUNTDOWN, explicitBoth.intent)
        assertEquals("Finals", explicitBoth.title)
        assertEquals("Organic Chemistry", explicitBoth.subject)
        assertEquals(true, explicitBoth.isCompleteForAutoSave())

        // Reversed order with "name of topic" and "topic name" variants
        val topicFirst = NaturalLanguageActionParser.parse(
            "Set countdown name of topic Nervous System and title Anatomy exam on Feb 12 2027",
            fixedNow
        )
        assertEquals("Anatomy Exam", topicFirst.title)
        assertEquals("Nervous System", topicFirst.subject)

        // When no topic/subtitle is spoken, subject stays empty (not duplicated from title)
        val titleOnly = NaturalLanguageActionParser.parse(
            "Set countdown title Midterm Exam deadline June 20 2027",
            fixedNow
        )
        assertEquals("Midterm Exam", titleOnly.title)
        assertEquals("", titleOnly.subject)

        // Punctuation after "Set countdown" does not leak "Set Countdown" into title
        val punctuatedFallback = NaturalLanguageActionParser.parse(
            "Set countdown. Physics Finals on May 20 2027",
            fixedNow
        )
        assertEquals("Physics Finals", punctuatedFallback.title)
        assertEquals("", punctuatedFallback.subject)
    }
}
