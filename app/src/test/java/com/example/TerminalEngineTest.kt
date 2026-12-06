package com.example

import com.example.data.curriculum.CyberCurriculum
import com.example.data.model.CyberRanks
import com.example.domain.TerminalEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalEngineTest {

    @Test
    fun `sim unit 01 solves scan analyze and exploit steps with real commands`() {
        val mission = CyberCurriculum.findMission("SIM_UNIT_01")

        val step1 = TerminalEngine.evaluateCommand("nmap -sV blog.lab", mission, mission.steps[0], false)
        assertTrue(step1.stepSolved)

        val step2 = TerminalEngine.evaluateCommand("curl blog.lab", mission, mission.steps[1], false)
        assertTrue(step2.stepSolved)

        val step3 = TerminalEngine.evaluateCommand("sqlmap -u http://blog.lab/auth.php --batch", mission, mission.steps[2], false)
        assertTrue(step3.stepSolved)
    }

    @Test
    fun `invalid target does not solve step and clear resets terminal`() {
        val mission = CyberCurriculum.findMission("SIM_UNIT_01")

        val wrong = TerminalEngine.evaluateCommand("nmap -sV wrong.host", mission, mission.steps[0], false)
        assertFalse(wrong.stepSolved)

        val cleared = TerminalEngine.evaluateCommand("clear", mission, mission.steps[0], false)
        assertTrue(cleared.clearTerminal)
    }

    @Test
    fun `rank progression scales with XP`() {
        assertEquals("SCRIPT KIDDIE", CyberRanks.forXp(25).title)
        assertEquals("PACKET SNIFFER", CyberRanks.forXp(180).title)
        assertEquals("SECURITY ANALYST", CyberRanks.forXp(400).title)
        assertEquals("RED TEAMER", CyberRanks.forXp(700).title)
        assertEquals("CYBER PHANTOM", CyberRanks.forXp(1200).title)
    }
}
