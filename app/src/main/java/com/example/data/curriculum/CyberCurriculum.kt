package com.example.data.curriculum

import com.example.data.model.CyberBadge
import com.example.data.model.LearnModule
import com.example.data.model.MissionPhase
import com.example.data.model.MissionStep
import com.example.data.model.MissionUnit
import com.example.data.model.NetworkNode

object CyberCurriculum {

    val badges: List<CyberBadge> = listOf(
        CyberBadge(
            id = "first_recon",
            title = "First Recon",
            description = "Completed your first simulated SCAN phase using recon tools.",
            category = "RECON"
        ),
        CyberBadge(
            id = "form_inspector",
            title = "Form Inspector",
            description = "Analyzed HTTP endpoints and page structures with curl.",
            category = "ANALYZE"
        ),
        CyberBadge(
            id = "unit_cleared",
            title = "Unit Cleared",
            description = "Solved all 3 phases of a simulated training unit.",
            category = "EXPLOIT"
        ),
        CyberBadge(
            id = "lab_scholar",
            title = "Lab Scholar",
            description = "Completed an interactive module in the Learn center.",
            category = "LEARN"
        ),
        CyberBadge(
            id = "terminal_ace",
            title = "Terminal Ace",
            description = "Executed 10 or more commands inside the CyberLab shell.",
            category = "SHELL"
        ),
        CyberBadge(
            id = "veteran_agent",
            title = "Veteran Agent",
            description = "Earned 300+ XP across missions and learning labs.",
            category = "RANK"
        )
    )

    val missions: List<MissionUnit> = listOf(
        MissionUnit(
            id = "SIM_UNIT_01",
            codeName = "SIM_UNIT_01",
            title = "Web Auth Form Audit",
            targetDomain = "blog.lab",
            difficulty = "LEVEL 1 • INTRO",
            category = "WEB & SQL",
            summary = "Discover active web services on blog.lab, inspect the login form structure, and verify input sanitization.",
            totalXp = 100,
            nodes = listOf(
                NetworkNode("gateway", "gateway.lab", "ENTRY", 0.18f, 0.54f),
                NetworkNode("blog", "blog.lab", "WEB :80", 0.50f, 0.50f, isPrimary = true),
                NetworkNode("db", "mysql :3306", "DATA", 0.44f, 0.24f, isVulnerable = true),
                NetworkNode("auth", "/auth.php", "FORM", 0.80f, 0.42f, isVulnerable = true)
            ),
            steps = listOf(
                MissionStep(
                    index = 0,
                    phase = MissionPhase.SCAN,
                    objective = "ENUMERATE OPEN SERVICES ON BLOG.LAB",
                    hint = "Use nmap with service version detection (-sV) targeting blog.lab.",
                    solutionCommand = "nmap -sV blog.lab",
                    xpReward = 25,
                    expectedKeywords = listOf("nmap", "blog.lab"),
                    targetHost = "blog.lab",
                    simulatedOutput = listOf(
                        "Starting Nmap 7.94SVN ( https://nmap.org ) — SIMULATED LAB",
                        "Nmap scan report for blog.lab (10.10.14.21)",
                        "PORT     STATE SERVICE VERSION",
                        "80/tcp   open  http    nginx 1.24.0",
                        "3306/tcp open  mysql   MySQL 8.0.36",
                        "Service detection performed. 2 services discovered."
                    )
                ),
                MissionStep(
                    index = 1,
                    phase = MissionPhase.ANALYZE,
                    objective = "FETCH THE LOGIN PAGE TO SEE THE FORM",
                    hint = "Run curl against blog.lab to inspect the HTML login form.",
                    solutionCommand = "curl blog.lab",
                    xpReward = 25,
                    expectedKeywords = listOf("curl", "blog.lab"),
                    targetHost = "blog.lab",
                    simulatedOutput = listOf(
                        "<form action=\"/auth.php\" method=\"POST\">",
                        "  username, password",
                        "</form>",
                        "<!-- Note: form submits to /auth.php -->"
                    )
                ),
                MissionStep(
                    index = 2,
                    phase = MissionPhase.EXPLOIT,
                    objective = "VERIFY INPUT VALIDATION ON /AUTH.PHP",
                    hint = "Test /auth.php validation using sqlmap on blog.lab/auth.php.",
                    solutionCommand = "sqlmap -u http://blog.lab/auth.php --batch",
                    xpReward = 50,
                    expectedKeywords = listOf("sqlmap", "blog.lab"),
                    targetHost = "blog.lab",
                    simulatedOutput = listOf(
                        "[INFO] testing connection to simulated target blog.lab/auth.php",
                        "[INFO] checking parameter 'username' for query sanitization",
                        "[FINDING] Unsanitized string concatenation detected in simulated lab!",
                        "[DEFENSE] Fix: Use parameterized PreparedStatements.",
                        "[SUCCESS] UNIT CLEARED · FLAG: CTF{PARAM_QUERIES_01}"
                    )
                )
            )
        ),
        MissionUnit(
            id = "SIM_UNIT_02",
            codeName = "SIM_UNIT_02",
            title = "API Gateway Recon",
            targetDomain = "api.vault.lab",
            difficulty = "LEVEL 2 • EASY",
            category = "API SECURITY",
            summary = "Map hidden API routes, inspect HTTP response headers, and test role-scope validation in a simulated vault API.",
            totalXp = 125,
            nodes = listOf(
                NetworkNode("gateway", "edge.lab", "PROXY", 0.16f, 0.56f),
                NetworkNode("api", "api.vault.lab", "API :443", 0.50f, 0.50f, isPrimary = true),
                NetworkNode("docs", "/v1/status", "ROUTE", 0.45f, 0.22f),
                NetworkNode("admin", "/v1/audit", "SCOPE", 0.82f, 0.44f, isVulnerable = true)
            ),
            steps = listOf(
                MissionStep(
                    index = 0,
                    phase = MissionPhase.SCAN,
                    objective = "DISCOVER API ROUTES ON API.VAULT.LAB",
                    hint = "Run gobuster or nmap targeting api.vault.lab to enumerate endpoints.",
                    solutionCommand = "gobuster dir -u https://api.vault.lab",
                    xpReward = 35,
                    expectedKeywords = listOf("gobuster", "api.vault.lab"),
                    targetHost = "api.vault.lab",
                    simulatedOutput = listOf(
                        "==========================================",
                        "Gobuster v3.6 (Simulated Training Range)",
                        "Target: https://api.vault.lab",
                        "==========================================",
                        "/v1/health            (Status: 200)",
                        "/v1/status            (Status: 200)",
                        "/v1/audit             (Status: 403)"
                    )
                ),
                MissionStep(
                    index = 1,
                    phase = MissionPhase.ANALYZE,
                    objective = "INSPECT HTTP HEADERS ON /V1/STATUS",
                    hint = "Use curl -I against api.vault.lab/v1/status to examine response headers.",
                    solutionCommand = "curl -I https://api.vault.lab/v1/status",
                    xpReward = 40,
                    expectedKeywords = listOf("curl", "api.vault.lab"),
                    targetHost = "api.vault.lab",
                    simulatedOutput = listOf(
                        "HTTP/2 200 OK",
                        "content-type: application/json",
                        "x-debug-role: guest",
                        "x-rate-limit: disabled",
                        "[NOTE] Debug header 'x-debug-role' exposes role trust boundary."
                    )
                ),
                MissionStep(
                    index = 2,
                    phase = MissionPhase.EXPLOIT,
                    objective = "VERIFY AUTHORIZATION CHECK ON /V1/AUDIT",
                    hint = "Probe api.vault.lab/v1/audit with python or curl to test role verification.",
                    solutionCommand = "python audit_probe.py api.vault.lab",
                    xpReward = 50,
                    expectedKeywords = listOf("python", "api.vault.lab"),
                    targetHost = "api.vault.lab",
                    simulatedOutput = listOf(
                        "[PROBE] Sending simulated test request to api.vault.lab/v1/audit...",
                        "[FINDING] Server trusted client-supplied header instead of JWT claim.",
                        "[DEFENSE] Fix: Enforce server-side RBAC from verified token claims.",
                        "[SUCCESS] UNIT CLEARED · FLAG: CTF{VERIFY_SERVER_CLAIMS_02}"
                    )
                )
            )
        ),
        MissionUnit(
            id = "SIM_UNIT_03",
            codeName = "SIM_UNIT_03",
            title = "Bastion SSH Hardening",
            targetDomain = "ssh.bastion.lab",
            difficulty = "LEVEL 3 • MEDIUM",
            category = "NETWORK & AUTH",
            summary = "Scan a simulated bastion host, inspect the SSH banner and auth policy, and verify key-based hardening.",
            totalXp = 150,
            nodes = listOf(
                NetworkNode("gateway", "vpn.lab", "TUNNEL", 0.16f, 0.54f),
                NetworkNode("bastion", "ssh.bastion.lab", "SSH :22", 0.50f, 0.50f, isPrimary = true),
                NetworkNode("proxy", "port :8080", "PROXY", 0.48f, 0.24f),
                NetworkNode("policy", "sshd_config", "AUTH", 0.80f, 0.40f, isVulnerable = true)
            ),
            steps = listOf(
                MissionStep(
                    index = 0,
                    phase = MissionPhase.SCAN,
                    objective = "SCAN REMOTE SERVICES ON SSH.BASTION.LAB",
                    hint = "Run nmap -sV ssh.bastion.lab to identify open ports and banners.",
                    solutionCommand = "nmap -sV ssh.bastion.lab",
                    xpReward = 40,
                    expectedKeywords = listOf("nmap", "ssh.bastion.lab"),
                    targetHost = "ssh.bastion.lab",
                    simulatedOutput = listOf(
                        "Nmap scan report for ssh.bastion.lab (10.10.22.9)",
                        "PORT     STATE SERVICE    VERSION",
                        "22/tcp   open  ssh        OpenSSH 8.9p1",
                        "8080/tcp open  http-proxy HAProxy 2.6",
                        "Service scan complete."
                    )
                ),
                MissionStep(
                    index = 1,
                    phase = MissionPhase.ANALYZE,
                    objective = "CHECK SSH AUTHENTICATION METHODS",
                    hint = "Use nc or ssh verbose check on ssh.bastion.lab to read auth options.",
                    solutionCommand = "nc -vz ssh.bastion.lab 22",
                    xpReward = 50,
                    expectedKeywords = listOf("nc", "ssh.bastion.lab"),
                    targetHost = "ssh.bastion.lab",
                    simulatedOutput = listOf(
                        "Connection to ssh.bastion.lab 22 port [tcp/ssh] succeeded!",
                        "Banner: SSH-2.0-OpenSSH_8.9p1 CyberLab-Bastion",
                        "AuthMethods supported: publickey, password",
                        "[NOTE] Password authentication is still enabled on this bastion."
                    )
                ),
                MissionStep(
                    index = 2,
                    phase = MissionPhase.EXPLOIT,
                    objective = "SIMULATE CREDENTIAL AUDIT ON SSH.BASTION.LAB",
                    hint = "Run hydra simulation check against ssh.bastion.lab to audit password policy.",
                    solutionCommand = "hydra -l lab_user -P demo_list ssh.bastion.lab ssh",
                    xpReward = 60,
                    expectedKeywords = listOf("hydra", "ssh.bastion.lab"),
                    targetHost = "ssh.bastion.lab",
                    simulatedOutput = listOf(
                        "[SIMULATION] Auditing ssh://ssh.bastion.lab against weak-policy test...",
                        "[FINDING] Demo test account accepted weak lab passphrase without rate-limit.",
                        "[DEFENSE] Fix: Set PasswordAuthentication no and enforce Ed25519 keys.",
                        "[SUCCESS] UNIT CLEARED · FLAG: CTF{DISABLE_SSH_PASSWORDS_03}"
                    )
                )
            )
        ),
        MissionUnit(
            id = "SIM_UNIT_04",
            codeName = "SIM_UNIT_04",
            title = "Staging Config Exposure",
            targetDomain = "shop.corp.lab",
            difficulty = "LEVEL 4 • PRO",
            category = "CONFIG AUDIT",
            summary = "Locate publicly indexed staging paths via robots.txt and audit exposed environment configuration files.",
            totalXp = 175,
            nodes = listOf(
                NetworkNode("gateway", "cdn.lab", "EDGE", 0.17f, 0.55f),
                NetworkNode("shop", "shop.corp.lab", "APP :80", 0.50f, 0.50f, isPrimary = true),
                NetworkNode("robots", "/robots.txt", "INDEX", 0.46f, 0.23f),
                NetworkNode("env", "/staging-env", "CONFIG", 0.81f, 0.43f, isVulnerable = true)
            ),
            steps = listOf(
                MissionStep(
                    index = 0,
                    phase = MissionPhase.SCAN,
                    objective = "ENUMERATE DIRECTORIES ON SHOP.CORP.LAB",
                    hint = "Use gobuster targeting shop.corp.lab to check common paths.",
                    solutionCommand = "gobuster dir -u http://shop.corp.lab",
                    xpReward = 50,
                    expectedKeywords = listOf("gobuster", "shop.corp.lab"),
                    targetHost = "shop.corp.lab",
                    simulatedOutput = listOf(
                        "Gobuster v3.6 — Simulated Scan: http://shop.corp.lab",
                        "/index.html           (Status: 200)",
                        "/robots.txt           (Status: 200)",
                        "/assets               (Status: 301)"
                    )
                ),
                MissionStep(
                    index = 1,
                    phase = MissionPhase.ANALYZE,
                    objective = "INSPECT ROBOTS.TXT FOR HIDDEN PATHS",
                    hint = "Fetch shop.corp.lab/robots.txt with curl.",
                    solutionCommand = "curl http://shop.corp.lab/robots.txt",
                    xpReward = 55,
                    expectedKeywords = listOf("curl", "shop.corp.lab"),
                    targetHost = "shop.corp.lab",
                    simulatedOutput = listOf(
                        "User-agent: *",
                        "Disallow: /admin",
                        "Disallow: /staging-env",
                        "[NOTE] '/staging-env' was listed in public robots.txt."
                    )
                ),
                MissionStep(
                    index = 2,
                    phase = MissionPhase.EXPLOIT,
                    objective = "VERIFY STAGING CONFIG EXPOSURE",
                    hint = "Check shop.corp.lab/staging-env with curl or ssh config check.",
                    solutionCommand = "curl http://shop.corp.lab/staging-env",
                    xpReward = 70,
                    expectedKeywords = listOf("curl", "staging-env"),
                    targetHost = "shop.corp.lab",
                    simulatedOutput = listOf(
                        "APP_ENV=staging",
                        "DEBUG_MODE=true",
                        "LAB_TOKEN=SIMULATED_TOKEN_ONLY",
                        "[DEFENSE] Never serve .env or staging configs from webroot.",
                        "[SUCCESS] UNIT CLEARED · FLAG: CTF{PROTECT_DOTENV_04}"
                    )
                )
            )
        )
    )

    val learnModules: List<LearnModule> = listOf(
        LearnModule(
            id = "mod_nmap",
            title = "Service Discovery with Nmap",
            tag = "SCAN PHASE",
            durationMinutes = 4,
            xpReward = 40,
            summary = "Learn how authorized security engineers map open TCP ports and detect service versions cleanly.",
            keyCommand = "nmap -sV blog.lab",
            explanation = "Nmap probes target ports to determine which services (like HTTP on 80 or MySQL on 3306) are listening. Adding -sV queries service banners so defenders know exact software versions that may need patching.",
            defensiveNote = "Defense tip: Close unused ports at the firewall and hide unnecessary version banners.",
            quizQuestion = "What does the -sV flag instruct nmap to do?",
            quizOptions = listOf(
                "Detect service and software versions on open ports",
                "Delete remote log files automatically",
                "Encrypt all outgoing HTTP requests"
            ),
            correctOptionIndex = 0
        ),
        LearnModule(
            id = "mod_curl",
            title = "HTTP & Header Analysis with cURL",
            tag = "ANALYZE PHASE",
            durationMinutes = 5,
            xpReward = 40,
            summary = "Inspect HTML forms, API JSON payloads, and security headers directly from the command line.",
            keyCommand = "curl -I https://api.vault.lab/v1/status",
            explanation = "cURL transfers data over HTTP/HTTPS without a browser UI. Using -I fetches only response headers, revealing Content-Security-Policy, HSTS, or accidental debug headers.",
            defensiveNote = "Defense tip: Strip internal debug headers like X-Debug-Role before production deployment.",
            quizQuestion = "Which curl option displays only HTTP response headers?",
            quizOptions = listOf(
                "-X DELETE",
                "-I",
                "-O"
            ),
            correctOptionIndex = 1
        ),
        LearnModule(
            id = "mod_sqli",
            title = "Input Validation & SQL Safety",
            tag = "EXPLOIT & DEFENSE",
            durationMinutes = 6,
            xpReward = 50,
            summary = "Understand how unsanitized query strings lead to SQL injection and how parameterized queries eliminate it.",
            keyCommand = "sqlmap -u http://blog.lab/auth.php --batch",
            explanation = "When user input is concatenated directly into SQL strings, crafted input can alter query logic. Automated lab tools like sqlmap help authorized testers locate unparameterized parameters.",
            defensiveNote = "Defense tip: Always use PreparedStatements / parameterized queries and strict allowlists.",
            quizQuestion = "What is the most effective defense against SQL injection?",
            quizOptions = listOf(
                "Hiding the HTML form with CSS",
                "Parameterized queries (PreparedStatements)",
                "Changing port 80 to port 81"
            ),
            correctOptionIndex = 1
        ),
        LearnModule(
            id = "mod_gobuster",
            title = "Directory & Endpoint Enumeration",
            tag = "SCAN PHASE",
            durationMinutes = 4,
            xpReward = 40,
            summary = "Find forgotten backup routes, staging files, and admin panels before attackers do.",
            keyCommand = "gobuster dir -u http://shop.corp.lab",
            explanation = "Web servers often contain unlinked paths like /robots.txt, /backup, or /staging-env. Directory enumeration checks status codes (200, 301, 403) to map the real attack surface.",
            defensiveNote = "Defense tip: Remove staging configs from public webroots and enforce auth on internal routes.",
            quizQuestion = "Why should sensitive paths NOT be listed in robots.txt as a security measure?",
            quizOptions = listOf(
                "robots.txt is publicly readable and acts like a map of hidden paths",
                "robots.txt disables HTTPS encryption",
                "robots.txt crashes web browsers"
            ),
            correctOptionIndex = 0
        ),
        LearnModule(
            id = "mod_ssh",
            title = "SSH Hardening & Credential Audits",
            tag = "NETWORK DEFENSE",
            durationMinutes = 5,
            xpReward = 50,
            summary = "Verify bastion banners with netcat and lock down SSH authentication using cryptographic keys.",
            keyCommand = "nc -vz ssh.bastion.lab 22",
            explanation = "Bastion hosts are critical entry points. Verifying open banners and testing password policy resilience demonstrates why password-based SSH logins should be disabled in favor of hardware or Ed25519 keys.",
            defensiveNote = "Defense tip: Disable PasswordAuthentication in sshd_config and enforce MFA or SSH keys.",
            quizQuestion = "Which authentication configuration is strongest for an internet-facing SSH bastion?",
            quizOptions = listOf(
                "Short 6-character shared passwords",
                "Ed25519 key-based authentication with password login disabled",
                "Leaving telnet open on port 23 as backup"
            ),
            correctOptionIndex = 1
        )
    )

    fun findMission(missionId: String): MissionUnit =
        missions.firstOrNull { it.id == missionId } ?: missions.first()
}
