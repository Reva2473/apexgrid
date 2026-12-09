package com.reva2473.f1widget

import com.reva2473.f1widget.domain.model.ConstructorStanding
import com.reva2473.f1widget.domain.model.DriverStanding
import com.reva2473.f1widget.domain.model.F1TeamId
import com.reva2473.f1widget.domain.model.RaceDriverResult
import com.reva2473.f1widget.domain.model.RaceWeekend
import com.reva2473.f1widget.ui.screens.standings.buildPointsProgressionData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PointsProgressionChartTest {

    private val sampleSchedule = listOf(
        RaceWeekend(season = 2026, round = 1, grandPrixName = "Bahrain Grand Prix"),
        RaceWeekend(season = 2026, round = 2, grandPrixName = "Saudi Arabian Grand Prix"),
        RaceWeekend(season = 2026, round = 3, grandPrixName = "Japan Grand Prix")
    )

    private val sampleDriverStandings = listOf(
        DriverStanding(position = 1, driverId = "lec", code = "LEC", fullName = "Charles Leclerc", team = F1TeamId.FERRARI, points = 68.0),
        DriverStanding(position = 2, driverId = "ham", code = "HAM", fullName = "Lewis Hamilton", team = F1TeamId.FERRARI, points = 51.0),
        DriverStanding(position = 3, driverId = "nor", code = "NOR", fullName = "Lando Norris", team = F1TeamId.MCLAREN, points = 45.0),
        DriverStanding(position = 4, driverId = "ver", code = "VER", fullName = "Max Verstappen", team = F1TeamId.RED_BULL, points = 38.0),
        DriverStanding(position = 5, driverId = "pia", code = "PIA", fullName = "Oscar Piastri", team = F1TeamId.MCLAREN, points = 30.0)
    )

    private val sampleConstructorStandings = listOf(
        ConstructorStanding(position = 1, team = F1TeamId.FERRARI, points = 119.0, constructorId = "ferrari", constructorName = "Ferrari"),
        ConstructorStanding(position = 2, team = F1TeamId.MCLAREN, points = 75.0, constructorId = "mclaren", constructorName = "McLaren"),
        ConstructorStanding(position = 3, team = F1TeamId.RED_BULL, points = 50.0, constructorId = "red_bull", constructorName = "Red Bull")
    )

    private val sampleResultsByRound = mapOf(
        // Intentionally unsorted keys to verify ascending round ordering
        3 to listOf(
            RaceDriverResult(position = 1, driverCode = "LEC", driverFullName = "Charles Leclerc", team = F1TeamId.FERRARI, finishTimeOrGap = "1:30:00", points = 25),
            RaceDriverResult(position = 2, driverCode = "NOR", driverFullName = "Lando Norris", team = F1TeamId.MCLAREN, finishTimeOrGap = "+3.1s", points = 18),
            RaceDriverResult(position = 3, driverCode = "HAM", driverFullName = "Lewis Hamilton", team = F1TeamId.FERRARI, finishTimeOrGap = "+5.4s", points = 15),
            RaceDriverResult(position = 4, driverCode = "VER", driverFullName = "Max Verstappen", team = F1TeamId.RED_BULL, finishTimeOrGap = "+9.2s", points = 12),
            RaceDriverResult(position = 5, driverCode = "PIA", driverFullName = "Oscar Piastri", team = F1TeamId.MCLAREN, finishTimeOrGap = "+12.0s", points = 10)
        ),
        1 to listOf(
            RaceDriverResult(position = 1, driverCode = "LEC", driverFullName = "Charles Leclerc", team = F1TeamId.FERRARI, finishTimeOrGap = "1:31:00", points = 25),
            RaceDriverResult(position = 2, driverCode = "HAM", driverFullName = "Lewis Hamilton", team = F1TeamId.FERRARI, finishTimeOrGap = "+2.0s", points = 18),
            RaceDriverResult(position = 3, driverCode = "NOR", driverFullName = "Lando Norris", team = F1TeamId.MCLAREN, finishTimeOrGap = "+4.5s", points = 15),
            RaceDriverResult(position = 4, driverCode = "VER", driverFullName = "Max Verstappen", team = F1TeamId.RED_BULL, finishTimeOrGap = "+7.0s", points = 12),
            RaceDriverResult(position = 5, driverCode = "PIA", driverFullName = "Oscar Piastri", team = F1TeamId.MCLAREN, finishTimeOrGap = "+11.0s", points = 10)
        ),
        2 to listOf(
            RaceDriverResult(position = 1, driverCode = "LEC", driverFullName = "Charles Leclerc", team = F1TeamId.FERRARI, finishTimeOrGap = "1:28:00", points = 18),
            RaceDriverResult(position = 2, driverCode = "HAM", driverFullName = "Lewis Hamilton", team = F1TeamId.FERRARI, finishTimeOrGap = "+1.5s", points = 18),
            RaceDriverResult(position = 3, driverCode = "VER", driverFullName = "Max Verstappen", team = F1TeamId.RED_BULL, finishTimeOrGap = "+4.1s", points = 14),
            RaceDriverResult(position = 4, driverCode = "NOR", driverFullName = "Lando Norris", team = F1TeamId.MCLAREN, finishTimeOrGap = "+6.3s", points = 12),
            RaceDriverResult(position = 5, driverCode = "PIA", driverFullName = "Oscar Piastri", team = F1TeamId.MCLAREN, finishTimeOrGap = "+9.8s", points = 10)
        )
    )

    @Test
    fun cumulativeDriverPointsAcrossThreeRounds() {
        val data = buildPointsProgressionData(
            season = 2026,
            schedule = sampleSchedule,
            resultsByRound = sampleResultsByRound,
            driverStandings = sampleDriverStandings,
            constructorStandings = sampleConstructorStandings
        )

        assertEquals(2026, data.season)
        assertEquals(listOf(1, 2, 3), data.roundNumbers)
        assertEquals(listOf("Bahrain", "Saudi Arabian", "Japan"), data.roundNames)
        assertEquals(5, data.driverSeries.size)

        val lec = data.driverSeries.first { it.shortCode == "LEC" }
        assertEquals(listOf(25.0, 43.0, 68.0), lec.cumulativePoints)

        val ham = data.driverSeries.first { it.shortCode == "HAM" }
        assertEquals(listOf(18.0, 36.0, 51.0), ham.cumulativePoints)

        val nor = data.driverSeries.first { it.shortCode == "NOR" }
        assertEquals(listOf(15.0, 27.0, 45.0), nor.cumulativePoints)

        val ver = data.driverSeries.first { it.shortCode == "VER" }
        assertEquals(listOf(12.0, 26.0, 38.0), ver.cumulativePoints)

        val pia = data.driverSeries.first { it.shortCode == "PIA" }
        assertEquals(listOf(10.0, 20.0, 30.0), pia.cumulativePoints)
    }

    @Test
    fun teammateGetsSecondaryTeamStyleWhenSharingTeamInTopFive() {
        val data = buildPointsProgressionData(
            season = 2026,
            schedule = sampleSchedule,
            resultsByRound = sampleResultsByRound,
            driverStandings = sampleDriverStandings,
            constructorStandings = sampleConstructorStandings
        )

        val lec = data.driverSeries.first { it.shortCode == "LEC" }
        val ham = data.driverSeries.first { it.shortCode == "HAM" }
        val nor = data.driverSeries.first { it.shortCode == "NOR" }
        val ver = data.driverSeries.first { it.shortCode == "VER" }
        val pia = data.driverSeries.first { it.shortCode == "PIA" }

        assertFalse("Primary Ferrari driver should use solid line", lec.isSecondaryTeamStyle)
        assertTrue("Second Ferrari driver should use dashed secondary style", ham.isSecondaryTeamStyle)
        assertFalse("Primary McLaren driver should use solid line", nor.isSecondaryTeamStyle)
        assertFalse("Sole Red Bull driver should use solid line", ver.isSecondaryTeamStyle)
        assertTrue("Second McLaren driver should use dashed secondary style", pia.isSecondaryTeamStyle)
    }

    @Test
    fun constructorCumulativePointsSumBothCarsPerRound() {
        val data = buildPointsProgressionData(
            season = 2026,
            schedule = sampleSchedule,
            resultsByRound = sampleResultsByRound,
            driverStandings = sampleDriverStandings,
            constructorStandings = sampleConstructorStandings
        )

        assertEquals(3, data.constructorSeries.size)

        // Ferrari: R1=25+18=43, R2=18+18=36 (cum 79), R3=25+15=40 (cum 119)
        val ferrari = data.constructorSeries.first { it.team == F1TeamId.FERRARI }
        assertEquals(listOf(43.0, 79.0, 119.0), ferrari.cumulativePoints)
        assertFalse(ferrari.isSecondaryTeamStyle)

        // McLaren: R1=15+10=25, R2=12+10=22 (cum 47), R3=18+10=28 (cum 75)
        val mclaren = data.constructorSeries.first { it.team == F1TeamId.MCLAREN }
        assertEquals(listOf(25.0, 47.0, 75.0), mclaren.cumulativePoints)

        // Red Bull: R1=12, R2=14 (cum 26), R3=12 (cum 38)
        val redBull = data.constructorSeries.first { it.team == F1TeamId.RED_BULL }
        assertEquals(listOf(12.0, 26.0, 38.0), redBull.cumulativePoints)
    }

    @Test
    fun emptyResultsByRoundReturnsEmptyRoundNumbersWithoutCrashing() {
        val data = buildPointsProgressionData(
            season = 2026,
            schedule = sampleSchedule,
            resultsByRound = emptyMap(),
            driverStandings = sampleDriverStandings,
            constructorStandings = sampleConstructorStandings
        )

        assertEquals(2026, data.season)
        assertTrue(data.roundNumbers.isEmpty())
        assertTrue(data.roundNames.isEmpty())
        assertTrue(data.driverSeries.isEmpty())
        assertTrue(data.constructorSeries.isEmpty())
    }
}
