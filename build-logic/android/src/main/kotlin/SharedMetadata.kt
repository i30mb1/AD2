import org.gradle.api.Project
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.plugin.mpp.MetadataDependencyTransformationTask
import org.jetbrains.kotlin.gradle.tasks.KotlinCompileCommon
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeCompile

/**
 * Leaves out the description of the common code: only those who publish a library need it, and `assemble` makes it.
 * It cannot be made: the libraries of androidx name files "-metadata.jar" for the iPhone that Google has not put into its repository.
 * The code itself is compiled for each system as usual.
 */
internal fun Project.skipSharedMetadata() {
    val why = "looks for files that are not in the repository of Google"
    tasks.withType<MetadataDependencyTransformationTask>().configureEach {
        enabled = false
        notCompatibleWithConfigurationCache(why)
    }
    tasks.withType<KotlinCompileCommon>().configureEach { enabled = false }
    tasks.withType<KotlinNativeCompile>().configureEach { if (name.endsWith("KotlinMetadata")) enabled = false }
}
