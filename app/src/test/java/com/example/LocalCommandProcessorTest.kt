package com.example

import com.example.service.LocalCommandProcessor
import com.example.service.LocalCommandResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalCommandProcessorTest {

    @Test
    fun timeAndDateCommandsHandledLocally() {
        val timeRes = LocalCommandProcessor.process("time kya hai")
        assertTrue(timeRes is LocalCommandResult.ReplyOnly)

        val engTimeRes = LocalCommandProcessor.process("what time is it")
        assertTrue(engTimeRes is LocalCommandResult.ReplyOnly)

        val dateRes = LocalCommandProcessor.process("date kya hai")
        assertTrue(dateRes is LocalCommandResult.ReplyOnly)
    }

    @Test
    fun timerCommandParsesMinutes() {
        val res = LocalCommandProcessor.process("timer 1 minute")
        assertTrue(res is LocalCommandResult.StartTimer)
        assertEquals(1.0, (res as LocalCommandResult.StartTimer).minutes, 0.001)
    }

    @Test
    fun reminderCommandParsesTextAndDelay() {
        val res = LocalCommandProcessor.process("yaad dilao paani peena 5 minute baad")
        assertTrue(res is LocalCommandResult.ScheduleReminder)
        val reminder = res as LocalCommandResult.ScheduleReminder
        assertEquals("paani peena", reminder.reminderText)
        assertEquals(5.0, reminder.delayMinutes, 0.001)
    }

    @Test
    fun notesCommandsWork() {
        val saveRes = LocalCommandProcessor.process("note likho doodh aur bread lena hai")
        assertTrue(saveRes is LocalCommandResult.SaveNote)
        assertEquals("doodh aur bread lena hai", (saveRes as LocalCommandResult.SaveNote).noteText)

        val showRes = LocalCommandProcessor.process("notes dikhao")
        assertTrue(showRes is LocalCommandResult.OpenNotes)
    }

    @Test
    fun calculatorAndMathEvaluateCorrectly() {
        val plusRes = LocalCommandProcessor.process("5 plus 7")
        assertTrue(plusRes is LocalCommandResult.ReplyOnly)
        assertEquals("Jawab hai 12.", (plusRes as LocalCommandResult.ReplyOnly).reply)

        val calcRes = LocalCommandProcessor.process("calculator (10 + 5) * 2")
        assertTrue(calcRes is LocalCommandResult.ReplyOnly)
        assertEquals("Jawab hai 30.", (calcRes as LocalCommandResult.ReplyOnly).reply)
    }

    @Test
    fun openWebsiteCommandResolvesUrl() {
        val ytRes = LocalCommandProcessor.process("youtube kholo")
        assertTrue(ytRes is LocalCommandResult.OpenWebsite)
        assertEquals("https://www.youtube.com", (ytRes as LocalCommandResult.OpenWebsite).url)
    }

    @Test
    fun generalQuestionFallsThroughToGemini() {
        val res = LocalCommandProcessor.process("Aaj ka din kaisa hai?")
        assertEquals(LocalCommandResult.NotHandled, res)
    }
}
