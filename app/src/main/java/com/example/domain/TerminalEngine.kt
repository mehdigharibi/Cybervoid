package com.example.domain

import com.example.data.model.MissionPhase
import com.example.data.model.MissionStep
import com.example.data.model.MissionUnit
import com.example.data.model.TerminalLine
import com.example.data.model.TerminalLineType

data class TerminalEvalResult(
    val lines: List<TerminalLine>,
    val stepSolved: Boolean = false,
    val clearTerminal: Boolean = false
)

object TerminalEngine {

    val quickCommands = listOf(
        "nmap",
        "curl",
        "sqlmap",
        "hydra",
        "python",
        "nc",
        "ssh",
        "gobuster",
        "ls",
        "cat",
        "help",
        "clear"
    )

    fun evaluateCommand(
        rawInput: String,
        mission: MissionUnit,
        activeStep: MissionStep,
        alreadySolved: Boolean
    ): TerminalEvalResult {
        val cmd = rawInput.trim()
        if (cmd.isEmpty()) {
            return TerminalEvalResult(emptyList())
        }

        val promptLine = TerminalLine("agent@hacklab:~$ $cmd", TerminalLineType.PROMPT)
        val lower = cmd.lowercase()
        val tokens = lower.split(Regex("\\s+"))
        val binary = tokens.firstOrNull().orEmpty()

        when (binary) {
            "clear", "cls" -> {
                return TerminalEvalResult(emptyList(), clearTerminal = true)
            }

            "help", "?" -> {
                return TerminalEvalResult(
                    listOf(
                        promptLine,
                        TerminalLine("CyberLab Authorized Sandbox v2.4", TerminalLineType.HIGHLIGHT),
                        TerminalLine("Available tools: nmap, curl, sqlmap, gobuster, nc, ssh, hydra, python", TerminalLineType.OUTPUT),
                        TerminalLine("Shell utils:     ls, cat <file>, whoami, pwd, clear", TerminalLineType.OUTPUT),
                        TerminalLine("Active Target:   ${mission.targetDomain} [${activeStep.phase.label}]", TerminalLineType.SUCCESS),
                        TerminalLine("Objective:       ${activeStep.objective}", TerminalLineType.OUTPUT)
                    )
                )
            }

            "whoami" -> {
                return TerminalEvalResult(
                    listOf(promptLine, TerminalLine("agent (authorized-trainee)", TerminalLineType.OUTPUT))
                )
            }

            "pwd" -> {
                return TerminalEvalResult(
                    listOf(promptLine, TerminalLine("/home/agent/labs/${mission.id.lowercase()}", TerminalLineType.OUTPUT))
                )
            }

            "ls" -> {
                return TerminalEvalResult(
                    listOf(
                        promptLine,
                        TerminalLine("scope.txt   notes.md   audit_probe.py   demo_list", TerminalLineType.HIGHLIGHT)
                    )
                )
            }

            "cat" -> {
                val file = tokens.getOrNull(1).orEmpty()
                val body = when (file) {
                    "scope.txt" -> listOf(
                        "AUTHORIZED SCOPE: ${mission.targetDomain}",
                        "RULES: Fictional training sandbox only. Stay within target domain."
                    )
                    "notes.md" -> listOf(
                        "# ${mission.codeName}: ${mission.title}",
                        "Current Phase: ${activeStep.phase.label}",
                        "Hint: ${activeStep.hint}"
                    )
                    "audit_probe.py" -> listOf(
                        "# Simulated role-boundary check script",
                        "import requests # simulated lab stub"
                    )
                    else -> listOf("cat: ${file.ifBlank { "<missing>" }}: Try 'cat scope.txt' or 'cat notes.md'")
                }
                return TerminalEvalResult(
                    listOf(promptLine) + body.map { TerminalLine(it, TerminalLineType.OUTPUT) }
                )
            }
        }

        // Check if command matches active step keywords (or any earlier step in this mission for replay)
        val matchesActive = activeStep.expectedKeywords.all { kw -> lower.contains(kw.lowercase()) }
        if (matchesActive) {
            val outLines = activeStep.simulatedOutput.map { line ->
                val lineType = when {
                    line.startsWith("[SUCCESS]") || line.contains("open") || line.contains("Status: 200") ->
                        TerminalLineType.SUCCESS
                    line.startsWith("[FINDING]") || line.startsWith("[DEFENSE]") ->
                        TerminalLineType.HIGHLIGHT
                    line.startsWith("[NOTE]") ->
                        TerminalLineType.WARNING
                    else -> TerminalLineType.OUTPUT
                }
                TerminalLine(line, lineType)
            }
            return TerminalEvalResult(
                lines = listOf(promptLine) + outLines,
                stepSolved = !alreadySolved
            )
        }

        // Check if user re-ran an earlier solved step command
        val matchedPrior = mission.steps
            .filter { it.index < activeStep.index }
            .firstOrNull { prior -> prior.expectedKeywords.all { kw -> lower.contains(kw.lowercase()) } }
        if (matchedPrior != null) {
            return TerminalEvalResult(
                lines = listOf(promptLine) + matchedPrior.simulatedOutput.map {
                    TerminalLine(it, TerminalLineType.OUTPUT)
                }
            )
        }

        // Provide realistic tool-specific simulated feedback when syntax is partial or wrong target
        val knownTools = setOf("nmap", "curl", "sqlmap", "gobuster", "hydra", "nc", "ssh", "python")
        if (binary in knownTools) {
            val guidance = buildToolGuidance(binary, tokens, mission, activeStep)
            return TerminalEvalResult(
                lines = listOf(promptLine) + guidance
            )
        }

        return TerminalEvalResult(
            lines = listOf(
                promptLine,
                TerminalLine("bash: $binary: command not found in sandbox.", TerminalLineType.ERROR),
                TerminalLine("Tip: Type 'help' or tap a tool chip below (nmap, curl, sqlmap...).", TerminalLineType.WARNING)
            )
        )
    }

    private fun buildToolGuidance(
        binary: String,
        tokens: List<String>,
        mission: MissionUnit,
        activeStep: MissionStep
    ): List<TerminalLine> {
        val hasTarget = tokens.any { it.contains(mission.targetDomain) }
        val expectedTool = activeStep.expectedKeywords.firstOrNull().orEmpty()
        return when {
            !hasTarget -> listOf(
                TerminalLine("[$binary] No valid target specified for active mission.", TerminalLineType.WARNING),
                TerminalLine("Target domain: ${mission.targetDomain} (e.g. ${activeStep.solutionCommand})", TerminalLineType.OUTPUT)
            )
            binary != expectedTool -> listOf(
                TerminalLine("[$binary] Connection check to ${mission.targetDomain} returned minimal info.", TerminalLineType.OUTPUT),
                TerminalLine(
                    "Phase ${activeStep.phase.label} tip: ${activeStep.hint}",
                    TerminalLineType.WARNING
                )
            )
            else -> listOf(
                TerminalLine("[$binary] Missing required argument for ${activeStep.phase.label}.", TerminalLineType.WARNING),
                TerminalLine("Hint: ${activeStep.hint}", TerminalLineType.OUTPUT)
            )
        }
    }
}
