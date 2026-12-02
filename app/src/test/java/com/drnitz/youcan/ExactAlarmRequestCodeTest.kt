package com.drnitz.youcan

import com.drnitz.youcan.receiver.ExactAlarmReceiver
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExactAlarmRequestCodeTest {

    @Test
    fun requestCodesDoNotCollideAcrossAlarmTypesOrServices() {
        val serviceIds = setOf(1001, 2002, 2003, 2004)
        val reminderCodes = (1L..50L).map { ExactAlarmReceiver.reminderRequestCode(it) }.toSet()
        val taskCodes = (1L..50L).map { ExactAlarmReceiver.taskRequestCode(it) }.toSet()
        val countdownOffsets = listOf(15, 60, 440, 1440, 2440, 2880, 10080)
        val countdownCodes = (1L..10L).flatMap { id ->
            countdownOffsets.map { offset -> ExactAlarmReceiver.countdownRequestCode(id, offset) }
        }.toSet()

        assertTrue(reminderCodes.none { it in serviceIds })
        assertTrue(taskCodes.none { it in serviceIds })
        assertTrue(countdownCodes.none { it in serviceIds })
        assertTrue(reminderCodes.intersect(taskCodes).isEmpty())
        assertTrue(reminderCodes.intersect(countdownCodes).isEmpty())
        assertTrue(taskCodes.intersect(countdownCodes).isEmpty())

        assertNotEquals(
            ExactAlarmReceiver.countdownRequestCode(1L, 440),
            ExactAlarmReceiver.countdownRequestCode(1L, 1440)
        )
        assertNotEquals(
            ExactAlarmReceiver.countdownRequestCode(1L, 1440),
            ExactAlarmReceiver.countdownRequestCode(1L, 2440)
        )
    }
}
