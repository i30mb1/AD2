package n7.ad2.items.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.model.PatchTarget

/** The newest patch for the ones who only mention it: it never fails, without the internet and a kept copy nothing comes. No sections - only its date is known. */
interface GetLatestPatchUseCase {
    operator fun invoke(): Flow<Patch>
}

/** "7.42a" when the newest patch has touched [target], null when it has not: for the page of a hero or an item. */
fun GetLatestPatchUseCase.changing(target: PatchTarget): Flow<String?> = invoke().map { patch -> patch.version.takeIf { patch.touches(target) } }
