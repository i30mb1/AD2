package n7.ad2.hero.page.internal.guides.domain.adapter

import n7.ad2.hero.page.internal.guides.domain.vo.VOGuide
import n7.ad2.heroes.domain.model.Guide

internal fun Guide.toVOGuide() = VOGuide(
    winrate = heroWinrate,
    matches = heroPopularity,
    proPicks = proPicks,
    proWinrate = if (proPicks > 0) "${proWins * 100 / proPicks}%" else null,
    proBans = proBans,
    rankWinrates = rankWinrates.toVORankBars(),
    durationWinrates = durationWinrates.toVODurationBars(),
    skillBuild = skillBuild.toVOSkillBuild(),
    startingItems = heroStartingHeroItemsList.toVOGuideItems(),
    phases = heroItemsList.toVOGuidePhases(),
)
