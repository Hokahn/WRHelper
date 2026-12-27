package com.hokahn.warroom

import org.junit.Assert.*
import org.junit.Test
import java.util.Random
import com.hokahn.warroom.DieColor.*

class RaidTest {
    private fun bombing(limit: Res = Res(9, 9, 9), vararg targets: Pair<DieColor, Int>) = RaidSetup().apply { this.limit = limit; this.targets.putAll(targets) }

    @Test fun eachBomberRollsFourDice() {
        assertEquals(12, RaidSetup().apply { units = 3 }.dice)
        assertEquals("convoy: one die per unit, thirty at most", 30, RaidSetup().apply { convoy = true; units = 40 }.dice)
    }

    @Test fun bombingTakesResourcesByColourUpToTheLimit() {
        val d = bombing(Res(1, 2, 0)).damage(listOf(RED, RED, BLUE, YELLOW))
        assertEquals("one oil is the limit, no OSR there", Res(1, 1, 0), d.lost)
        assertEquals(0, d.bombs)
    }

    @Test fun unitsUnderConstructionGoFirst() {
        val d = bombing(Res(9, 9, 9), RED to 1, GREEN to 1).damage(listOf(RED, RED, GREEN, GREEN))
        assertEquals(mapOf(RED to 1, GREEN to 1), d.destroyed)
        assertEquals("the second red hits oil, the second green has no target", Res(oil = 1), d.lost)
    }

    @Test fun blackTakesTheMostValuableLeftAndWhiteLeavesABomb() {
        assertEquals(mapOf(YELLOW to 1), bombing(Res(9, 9, 9), YELLOW to 1).damage(listOf(BLACK, WHITE, WHITE, WHITE)).destroyed)
        assertEquals(Res(oil = 1), bombing().damage(listOf(BLACK)).lost)
        assertEquals(Res(iron = 1), bombing(Res(0, 3, 3)).damage(listOf(BLACK)).lost)
        assertEquals("nothing to take: a bomb token", 1, bombing(Res()).damage(listOf(BLACK)).bombs)
        assertEquals(2, bombing().damage(listOf(WHITE, WHITE)).bombs)
        // black is decided after the colours of the same bomber, so it does not waste the only unit
        val d = bombing(Res(9, 9, 9), RED to 1).damage(listOf(BLACK, RED, GREEN, GREEN))
        assertEquals(mapOf(RED to 1), d.destroyed)
        assertEquals(Res(oil = 1), d.lost)
    }

    private fun convoy(coastal: Boolean, limit: Res = Res()) = RaidSetup().apply {
        this.convoy = true; this.coastal = coastal; this.limit = limit
        targets.putAll(mapOf(YELLOW to 3, BLUE to 2, RED to 1))
    }

    @Test fun oneHitSinksAllShipsOfItsColour() {
        assertEquals(Res(osr = 3), convoy(false).damage(listOf(YELLOW, YELLOW, GREEN, WHITE)).lost)
        assertEquals(Res(1, 2, 3), convoy(false).damage(listOf(RED, BLUE, YELLOW)).lost)
        assertTrue(convoy(false).damage(listOf(GREEN, WHITE)).none)
    }

    @Test fun blackCoversOneMoreColour() {
        // worth of the ships: 1 oil = 15, 2 iron = 20, 3 OSR = 18
        assertEquals(Res(iron = 2), convoy(false).damage(listOf(BLACK)).lost)
        assertEquals(Res(iron = 2, osr = 3), convoy(false).damage(listOf(BLACK, BLACK)).lost)
        assertEquals(Res(1, 2, 3), convoy(false).damage(listOf(YELLOW, BLACK, BLACK)).lost)
    }

    @Test fun coastalConvoysHaveALossLimit() {
        assertEquals(Res(0, 1, 2), convoy(true, Res(0, 1, 2)).damage(listOf(RED, BLUE, YELLOW)).lost)
    }

    @Test fun tableRollsOneBomberAtATime() {
        val raid = Raid(RaidSetup().apply { units = 2; limit = Res(9, 9, 9) })
        assertEquals(4, raid.next)
        raid.roll(listOf(RED, BLUE, WHITE, GREEN))
        assertEquals(4, raid.next)
        raid.roll(listOf(RED, GREEN, GREEN, GREEN))
        assertEquals(0, raid.next)
        assertEquals(Res(2, 1, 0), raid.damage().lost)
        assertEquals(1, raid.damage().bombs)
        assertEquals(10, Raid(RaidSetup().apply { convoy = true; units = 24 }).next)
    }

    @Test fun chancesMatchHandCalculation() {
        // One bomber, only oil to lose, limit 1: oil is lost if any of four dice is red (1/12) or black (1/12).
        val o = raidOdds(RaidSetup().apply { limit = Res(oil = 1) }, 200_000, Random(1))
        assertEquals(1 - Math.pow(10 / 12.0, 4.0), o.oil, .005)
        // Bomb tokens: a white die, or a black die with nothing left to take.
        assertTrue(o.bombChance > 1 - Math.pow(11 / 12.0, 4.0))
        // One raiding unit against one OSR ship: yellow 4/12 or black 1/12.
        val c = raidOdds(RaidSetup().apply { convoy = true; coastal = false; targets[YELLOW] = 1 }, 200_000, Random(1))
        assertEquals(5 / 12.0, c.osr, .005)
    }
}
