package n7.ad2.items.domain.di

import n7.ad2.items.domain.usecase.GetArticleUseCase
import n7.ad2.items.domain.usecase.GetLatestPatchUseCase
import n7.ad2.items.domain.usecase.GetNewsUseCase
import n7.ad2.items.domain.usecase.GetPatchUseCase
import n7.ad2.items.domain.usecase.GetPatchesUseCase
import n7.ad2.news.domain.NewsData
import n7.ad2.news.domain.PatchesData
import n7.ad2.news.domain.httpGet

interface NewsDomainComponent {

    val getNewsUseCase: GetNewsUseCase
    val getArticleUseCase: GetArticleUseCase
    val getPatchesUseCase: GetPatchesUseCase
    val getPatchUseCase: GetPatchUseCase
    val getLatestPatchUseCase: GetLatestPatchUseCase
}

fun NewsDomainComponent(dependencies: NewsDomainDependencies): NewsDomainComponent = object : NewsDomainComponent {

    private val data = NewsData(httpGet = ::httpGet, io = dependencies.dispatcher.IO)

    private val patches = dependencies.application.let { application ->
        PatchesData(
            httpGet = ::httpGet,
            readAsset = { path -> application.assets.open(path).bufferedReader().use { it.readText() } },
            hasAsset = { path -> runCatching { application.assets.open(path).close() }.isSuccess },
            folder = "${application.cacheDir}/patches",
            language = { dependencies.appInformation.appLocale.value },
            io = dependencies.dispatcher.IO,
        )
    }

    override val getNewsUseCase = data.getNews

    override val getArticleUseCase = data.getArticle

    override val getPatchesUseCase = patches.getPatches

    override val getPatchUseCase = patches.getPatch

    override val getLatestPatchUseCase = patches.getLatestPatch
}
