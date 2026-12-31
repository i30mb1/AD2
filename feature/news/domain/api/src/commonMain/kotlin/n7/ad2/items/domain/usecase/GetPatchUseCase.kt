package n7.ad2.items.domain.usecase

import kotlinx.coroutines.flow.Flow
import n7.ad2.items.domain.model.Patch

/** The changes of one patch. They come once more when Valve has corrected its words. Fails without the internet and a kept copy. */
interface GetPatchUseCase {
    operator fun invoke(version: String): Flow<Patch>
}
