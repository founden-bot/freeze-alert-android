package now.waterdamagerepair.freeze

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class ModelTest {
    private val zone = ZoneId.of("America/Chicago")
    private val p = Place.fromLine("01001|42.062|-72.626|MA|Agawam")
    private val day = LocalDate.of(2026, 12, 27)
    private fun at(hour: Int, delta: Long = 0) = day.plusDays(delta).atTime(hour, 0).atZone(zone).toInstant()
    private val night = Night(at(18), at(6, 1), 20)
    private val week = Week(zone, at(10), false, listOf(night))
    private val h = Home(p, week = week, remind = true)

    @Test fun leadingZeroAndDuplicate() {
        assertEquals("01001", p.zip)
        assertFalse(canAdd(listOf(h), "01001"))
        assertTrue(canAdd(listOf(h), "55101"))
        assertFalse(canAdd(List(3) { h }, "55101"))
    }

    @Test fun onlyOurSiteOpensAndOnlySelectedZipIsShared() {
        assertEquals("https://waterdamagerepair.now/es/tuberia-rota?zip=01001&utm_source=android_freeze_app&utm_medium=app&utm_campaign=burst",
            helpUrl(p, true))
        assertEquals("https://waterdamagerepair.now/cost/burst-pipe?utm_source=android_freeze_app&utm_medium=app&utm_campaign=burst",
            helpUrl(null, false))
    }

    @Test fun inclusiveCutoffsAndOptIn() {
        assertNull(Home(p, week = week).next(at(14)))
        assertNull(h.copy(week = null).next(at(14)))
        assertEquals(at(16), h.next(at(14))!!.at)
        val mild = h.copy(week = week.copy(nights = listOf(night.copy(low = 32))))
        assertNull(mild.next(at(15)))
        assertEquals(at(16), mild.copy(threshold = 32).next(at(15))!!.at)
        assertNull(mild.copy(threshold = 32, week = week.copy(nights = listOf(night.copy(low = 33)))).next(at(15)))
        assertEquals(32, degreesF(0.0, "C"))
        assertEquals(-4, degreesF(-20.0, "C"))
        assertEquals(-5, degreesF(-5.0, "F"))
    }

    @Test fun eveningsFollowTheHomesClockEvenWhenThePhoneIsElsewhere() {
        assertEquals(Instant.parse("2026-12-27T22:00:00Z"), h.next(at(11))!!.at)
        val pacific = h.copy(week = week.copy(zone = ZoneId.of("America/Los_Angeles")))
        assertEquals(Instant.parse("2026-12-28T00:00:00Z"), pacific.next(at(11))!!.at)
        for (daylight in listOf("2026-03-08T08:30:00Z", "2026-11-01T07:30:00Z")) {
            val stamp = Instant.parse(daylight)
            assertEquals(stamp.atZone(zone).toLocalDate().minusDays(1), Night(stamp, stamp.plusSeconds(7200), 0).evening(zone))
        }
    }

    @Test fun noReplaysAtNightOrAfterMidnight() {
        assertEquals(at(19), h.next(at(19))!!.at)
        assertNull(h.copy(sent = day).next(at(20)))
        assertNull(h.next(at(22)))
        assertNull(h.next(at(1, 1)))
        val partial = night.copy(start = at(1, 1))
        assertEquals(day, partial.evening(zone))
        assertTrue(week.ahead(at(6, 1)).isEmpty())
    }

    @Test fun staleDataNeverTriggersANotification() {
        assertNull(h.copy(week = week.copy(issued = at(11, -1))).next(at(14)))
        assertNull(h.copy(week = week.copy(issued = at(15, -1))).next(at(14)))
        assertNull(h.copy(week = week.copy(issued = at(16, -1))).next(at(16)))
        assertNull(h.copy(week = week.copy(issued = at(18))).next(at(15)))
        assertNull(h.copy(week = week.copy(nights = emptyList())).next(at(18)))
    }

    @Test fun nextDayStartsANewWindow() {
        val tomorrow = Night(at(18, 1), at(6, 2), 14)
        val two = h.copy(sent = day, week = week.copy(issued = at(17), nights = listOf(night, tomorrow)))
        assertEquals(at(16, 1), two.next(at(18))!!.at)
    }
}
