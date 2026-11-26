package com.drnitz.youcan

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFormatTest {

    private val jsonEngine = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    @Test
    fun backupJson_serializesAndParsesCorrectly() {
        val root = buildJsonObject {
            put("version", 1)
            put("exportedAt", 1700000000000L)
            put("appName", "Youcan")

            put("sessions", buildJsonArray {
                addJsonObject {
                    put("startTime", 1700000000000L)
                    put("endTime", 1700001500000L)
                    put("durationSeconds", 1500)
                    put("subject", "Quantum Physics")
                    put("note", "Completed Chapter 4 problem set")
                    put("isCompleted", true)
                    put("isManual", false)
                }
            })

            put("plans", buildJsonArray {
                addJsonObject {
                    put("dateEpochDay", 19500L)
                    put("task", "Review Organic Chemistry")
                    put("targetMinutes", 45)
                    put("isCompleted", false)
                    put("priority", "HIGH")
                }
            })
        }

        val jsonString = jsonEngine.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), root)
        assertTrue(jsonString.contains("Quantum Physics"))
        assertTrue(jsonString.contains("Review Organic Chemistry"))

        val parsed = jsonEngine.parseToJsonElement(jsonString).jsonObject
        assertEquals(1, parsed["version"]?.jsonPrimitive?.long?.toInt())
        assertEquals("Youcan", parsed["appName"]?.jsonPrimitive?.content)

        val sessions = parsed["sessions"]?.jsonArray
        assertNotNull(sessions)
        assertEquals(1, sessions?.size)
        val firstSession = sessions?.get(0)?.jsonObject
        assertEquals("Quantum Physics", firstSession?.get("subject")?.jsonPrimitive?.content)
        assertEquals(1500, firstSession?.get("durationSeconds")?.jsonPrimitive?.content?.toInt())
    }
}
