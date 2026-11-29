package com.easytodo.wang.data.holiday

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

class HolidayApiClientTest {
    @Test
    fun parsesEnvelopeAndDropsBadEntries() {
        val entries = parseApiResponse(
            """
            {
              "code": 0,
              "msg": "ok",
              "data": [
                {"date":"2027-01-01","name":"元旦","type":"holiday"},
                {"date":"2027-01-02","name":"假","type":"HOLIDAY"},
                {"date":"2027-01-03","name":"","type":"workday"},
                {"date":"not-a-date","name":"坏日期","type":"holiday"},
                {"date":null,"name":"空日期","type":"holiday"},
                {"date":"2027-01-04","name":"未知类型","type":"other"},
                {"date":"2027-01-05","name":"缺类型"},
                null,
                42,
                "bad"
              ]
            }
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                HolidayApiEntry(LocalDate.of(2027, 1, 1), "元旦", "holiday"),
                HolidayApiEntry(LocalDate.of(2027, 1, 2), "假", "holiday"),
                HolidayApiEntry(LocalDate.of(2027, 1, 3), "", "workday"),
            ),
            entries,
        )
    }

    @Test
    fun nonZeroCodeIsFailure() {
        val error = assertThrows(IOException::class.java) {
            parseApiResponse("""{"code":500,"msg":"unavailable","data":[]}""")
        }
        assertTrue(error.message.orEmpty().contains("code=500"))
        assertTrue(error.message.orEmpty().contains("unavailable"))
    }

    @Test
    fun malformedEnvelopeIsFailure() {
        for (body in listOf("", "not json", "[]", "{}", """{"code":0}""", """{"code":0,"data":{}}""")) {
            assertThrows(body, Exception::class.java) { parseApiResponse(body) }
        }
    }

    @Test
    fun defaultClientHasTenSecondTimeout() {
        assertEquals(10_000, HolidayApi.client.callTimeoutMillis)
        assertEquals(10_000, HolidayApi.client.connectTimeoutMillis)
        assertEquals(10_000, HolidayApi.client.readTimeoutMillis)
    }
}
