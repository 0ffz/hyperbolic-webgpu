import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction

/**
 * Workaround for upstream Kotlin Gradle Plugin issue KT-86683:
 * The test.html template in kotlin-web-helpers loads unpinned Mocha from unpkg (https://unpkg.com/mocha/mocha.js).
 * Unpkg recently started resolving to Mocha 11/12+, where Mocha.reporters.HTML was rewritten as an ES6 class.
 * Kotlin's mocha-kotlin-reporter tries to invoke Reporters.HTML.call(), throwing:
 * "TypeError: Class constructor HTML cannot be invoked without 'new'", crashing the runner before tests start.
 *
 * Rewrites the file in place, so it deliberately declares no inputs or outputs and always runs. Does nothing if the file is missing (a module without JS tests).
 */
abstract class FixMochaTestHtml : DefaultTask() {
    @get:Internal
    abstract val testHtml: RegularFileProperty

    @TaskAction
    fun fix() {
        val file = testHtml.get().asFile
        if (!file.exists()) return
        val content = file.readText()
        if ("unpkg.com/mocha/mocha" in content) {
            file.writeText(content.replace("unpkg.com/mocha/mocha", "unpkg.com/mocha@10/mocha"))
        }
    }
}
