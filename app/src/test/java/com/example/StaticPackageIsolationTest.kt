package com.example

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StaticPackageIsolationTest {

    private fun resolveMainJavaDir(): File {
        val candidates = listOf(
            File("app/src/main/java/com/example"),
            File("src/main/java/com/example")
        )
        return candidates.firstOrNull { it.exists() && it.isDirectory }
            ?: error("Could not locate app/src/main/java/com/example from ${File(".").absolutePath}")
    }

    @Test
    fun `shop shell package has zero references to gym or tuition shells or entities`() {
        val mainDir = resolveMainJavaDir()
        val shopDir = File(mainDir, "ui/shell/shop")
        assertTrue("Shop shell directory must exist", shopDir.exists() && shopDir.isDirectory)

        val forbiddenPatterns = listOf(
            Regex("""com\.example\.ui\.shell\.gym"""),
            Regex("""com\.example\.ui\.shell\.tuition"""),
            Regex("""\bMemberEntity\b"""),
            Regex("""\bPlanEntity\b"""),
            Regex("""\bPaymentEntity\b"""),
            Regex("""\bOptionalModule\b"""),
            Regex("""\bDashboardScreen\b"""),
            Regex("""\bMoreScreen\b"""),
            Regex("""\bReportsScreen\b"""),
            Regex("""\bCollectFeeScreen\b"""),
            Regex("""\bDueListScreen\b"""),
            Regex("""\bModulesBatch[123]Screens\b""")
        )

        val violations = mutableListOf<String>()
        shopDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            file.readLines().forEachIndexed { idx, line ->
                forbiddenPatterns.forEach { regex ->
                    if (regex.containsMatchIn(line)) {
                        violations.add("${file.name}:${idx + 1} matched ${regex.pattern}: ${line.trim()}")
                    }
                }
            }
        }

        assertTrue(
            "Shop shell package contains forbidden Gym/Tuition references:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun `production code contains zero BusinessType fromKey calls outside explicit legacyCloudDocFallback`() {
        val mainDir = resolveMainJavaDir()
        val forbidden = Regex("""BusinessType\.fromKey\(""")
        val hits = mutableListOf<String>()

        mainDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            file.readLines().forEachIndexed { idx, line ->
                if (forbidden.containsMatchIn(line)) {
                    hits.add("${file.relativeTo(mainDir)}:${idx + 1}: ${line.trim()}")
                }
            }
        }

        assertTrue(
            "Found forbidden BusinessType.fromKey( calls in main sources:\n${hits.joinToString("\n")}",
            hits.isEmpty()
        )
    }
}
