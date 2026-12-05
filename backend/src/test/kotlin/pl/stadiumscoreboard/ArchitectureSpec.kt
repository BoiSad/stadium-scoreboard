package pl.stadiumscoreboard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readLines

private const val ROOT_PACKAGE = "pl.stadiumscoreboard"

/**
 * Enforces the architecture described in docs/adr/001-modular-monolith-hexagonal.md:
 * - the domain depends only on Kotlin, the JDK and (common) domain code,
 * - dependencies point inwards: adapter → application → domain, never the other way,
 * - features are separated: matches and sponsors are independent; display may use matches,
 *   but nothing uses another feature's adapters.
 *
 * Runs from the `backend` project directory, which is the working directory of Gradle tests.
 */
class ArchitectureSpec : FunSpec({

    val sourceFiles: List<SourceFile> = Files.walk(Path.of("src/main/kotlin")).use { paths ->
        paths.filter { it.toString().endsWith(".kt") }
            .map { SourceFile.read(it) }
            .toList()
    }

    fun violations(files: List<SourceFile>, forbidden: (SourceFile, String) -> Boolean): List<String> =
        files.flatMap { file -> file.imports.filter { forbidden(file, it) }.map { "${file.path}: import $it" } }

    test("source files are found (guards against a wrong source path)") {
        sourceFiles.shouldNotBeEmpty()
    }

    test("the domain imports only Kotlin, the JDK and domain code") {
        val domainFiles = sourceFiles.filter { it.layer == "domain" }

        violations(domainFiles) { file, import ->
            val allowed = listOf("kotlin.", "java.", "$ROOT_PACKAGE.common.domain.", "$ROOT_PACKAGE.${file.feature}.domain.")
            allowed.none { import.startsWith(it) }
        }.shouldBeEmpty()
    }

    test("the application layer does not depend on adapters") {
        violations(sourceFiles.filter { it.layer == "application" }) { _, import -> ".adapter." in import }
            .shouldBeEmpty()
    }

    test("matches and sponsors do not depend on each other or on display") {
        val forbiddenFeatures = mapOf(
            "matches" to listOf("sponsors", "display"),
            "sponsors" to listOf("matches", "display"),
        )

        violations(sourceFiles) { file, import ->
            forbiddenFeatures[file.feature].orEmpty().any { import.startsWith("$ROOT_PACKAGE.$it.") }
        }.shouldBeEmpty()
    }

    test("no feature uses another feature's adapters") {
        violations(sourceFiles) { file, import ->
            val importedFeature = import.removePrefix("$ROOT_PACKAGE.").substringBefore('.')
            import.startsWith(ROOT_PACKAGE) && importedFeature != file.feature && ".adapter." in import
        }.shouldBeEmpty()
    }

    test("common does not depend on feature packages") {
        violations(sourceFiles.filter { it.feature == "common" }) { _, import ->
            import.startsWith(ROOT_PACKAGE) && !import.startsWith("$ROOT_PACKAGE.common.")
        }.shouldBeEmpty()
    }
})

/** A Kotlin source file: its feature (`matches`, `sponsors`, ...), layer (`domain`, `application`, ...) and imports. */
private data class SourceFile(val path: String, val feature: String, val layer: String, val imports: List<String>) {
    companion object {
        fun read(file: Path): SourceFile {
            val path = file.invariantSeparatorsPathString
            val segments = path.substringAfter("/stadiumscoreboard/").split('/')
            return SourceFile(
                path = path,
                feature = segments.first(),
                layer = segments.getOrElse(1) { "" },
                imports = file.readLines().filter { it.startsWith("import ") }.map { it.removePrefix("import ").trim() },
            )
        }
    }
}
