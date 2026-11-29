package com.mynasmah.mykamus.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Enforces the dependency rules of docs/architecture/MODULE_BOUNDARIES.md that can be checked from
 * the imports of the source files. Only layers that exist today are checked.
 */
class ArchitectureBoundariesTest {

    private val root = File("src/main/java/com/mynasmah/mykamus")

    private fun sources(layer: String): List<File> =
            File(root, layer).takeIf { it.isDirectory }?.walkTopDown()?.filter { it.isFile && it.extension in setOf("kt", "java") }?.toList().orEmpty()

    private fun importsOf(file: File): List<String> =
            file.readLines().map { it.trim() }.filter { it.startsWith("import ") }.map { it.removePrefix("import ").removeSuffix(";").trim() }

    private fun assertNoImports(layer: String, forbidden: List<String>) {
        val files = sources(layer)
        assertTrue("No sources found for '$layer' (working directory ${File(".").absolutePath})", files.isNotEmpty())

        val violations = files.flatMap { file ->
            importsOf(file).filter { import -> forbidden.any { import.startsWith(it) } }.map { "${file.name} imports $it" }
        }

        assertTrue("Layer '$layer' breaks the dependency rules:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    private val androidAndDi = listOf("android.", "androidx.", "dagger.", "javax.inject.")

    private val appLayers = listOf("data", "di", "ui", "utils", "domain").map { "com.mynasmah.mykamus.$it" }

    @Test
    fun coreIsPureKotlinAndDependsOnNoOtherLayer() {
        assertNoImports("core", androidAndDi + appLayers)
    }

    @Test
    fun domainHasNoAndroidNoDiAndDependsOnlyOnCore() {
        assertNoImports("domain", androidAndDi + listOf("com.mynasmah.mykamus.data", "com.mynasmah.mykamus.di", "com.mynasmah.mykamus.ui", "com.mynasmah.mykamus.utils"))
    }

    @Test
    fun theLinguisticDataLayerDoesNotDependOnTheUiOrDi() {
        assertNoImports("data/linguistic", listOf("com.mynasmah.mykamus.ui", "com.mynasmah.mykamus.di"))
    }

    @Test
    fun onlyTheDataLayerAndDiTouchTheLinguisticDatabaseImplementation() {
        val allowed = setOf("data", "di")
        val offenders = root.listFiles().orEmpty().filter { it.isDirectory && it.name !in allowed }.flatMap { dir ->
            dir.walkTopDown().filter { it.isFile }.flatMap { file ->
                importsOf(file).filter { it.startsWith("com.mynasmah.mykamus.data.linguistic") }.map { "${file.name} imports $it" }
            }.toList()
        }
        assertTrue("Only data and di may use data.linguistic:\n${offenders.joinToString("\n")}", offenders.isEmpty())
    }
}
