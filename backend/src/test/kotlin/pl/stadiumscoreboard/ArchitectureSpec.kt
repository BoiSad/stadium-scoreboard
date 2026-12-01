package pl.stadiumscoreboard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readLines

/**
 * Enforces the package boundaries that separate Gradle modules used to give us for free:
 * the domain stays framework-free and feature packages don't depend on each other.
 *
 * Runs from the `backend` project directory, which is the working directory of Gradle tests.
 */
class ArchitectureSpec : FunSpec({

    val sourceFiles: List<SourceFile> = Files.walk(Path.of("src/main/kotlin")).use { paths ->
        paths.filter { it.toString().endsWith(".kt") }
            .map { SourceFile(it.invariantSeparatorsPathString, it.readLines()) }
            .toList()
    }

    fun SourceFile.importsStartingWith(prefix: String): List<String> =
        lines.filter { it.startsWith("import $prefix") }.map { "$path: $it" }

    test("source files are found (guards against a wrong source path)") {
        sourceFiles.shouldNotBeEmpty()
    }

    test("domain packages do not import frameworks") {
        val forbidden = listOf("org.springframework", "jakarta.")

        sourceFiles
            .filter { "/domain/" in it.path }
            .flatMap { file -> forbidden.flatMap { file.importsStartingWith(it) } }
            .shouldBeEmpty()
    }

    test("matches and sponsors do not depend on each other") {
        val matchesImportingSponsors = sourceFiles
            .filter { "/stadiumscoreboard/matches/" in it.path }
            .flatMap { it.importsStartingWith("pl.stadiumscoreboard.sponsors") }
        val sponsorsImportingMatches = sourceFiles
            .filter { "/stadiumscoreboard/sponsors/" in it.path }
            .flatMap { it.importsStartingWith("pl.stadiumscoreboard.matches") }

        (matchesImportingSponsors + sponsorsImportingMatches).shouldBeEmpty()
    }

    test("common does not depend on feature packages") {
        sourceFiles
            .filter { "/stadiumscoreboard/common/" in it.path }
            .flatMap { it.importsStartingWith("pl.stadiumscoreboard.matches") + it.importsStartingWith("pl.stadiumscoreboard.sponsors") }
            .shouldBeEmpty()
    }
})

private data class SourceFile(val path: String, val lines: List<String>)
