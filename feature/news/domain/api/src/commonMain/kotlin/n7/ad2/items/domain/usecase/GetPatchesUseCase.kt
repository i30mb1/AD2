package n7.ad2.items.domain.usecase

import kotlinx.coroutines.flow.Flow
import n7.ad2.items.domain.model.PatchVersion

/** The latest patches, the newest first: the ones that are kept on the phone at once, then what Valve says now. Fails when there is neither. */
interface GetPatchesUseCase {
    operator fun invoke(): Flow<List<PatchVersion>>
}
