package com.morepp461.mlbbmanager

/**
 * JNI boundary for the Rust simulation core.
 * The library is packaged by the Android CI workflow for supported ABIs.
 */
object NativeBridge {
    val isAvailable: Boolean = runCatching {
        System.loadLibrary("mlbb_core")
        true
    }.getOrDefault(false)

    external fun simulateMatch(homeStrength: Int, awayStrength: Int, seed: Long): Int
    external fun generateRegenOrigins(count: Int, seed: Long): IntArray
    external fun rankTransferCandidates(
        transferAggressiveness: Int, youthPreference: Int, superstarPreference: Int,
        financialConservatism: Int, domesticPreference: Int, riskTolerance: Int,
        availableBudget: Long, ages: IntArray, abilities: IntArray, salaries: IntArray,
        fees: IntArray, localFlags: IntArray, availableFlags: IntArray, roleFit: IntArray,
        seed: Long
    ): IntArray
    external fun simulateSeries(
        homeName: String, awayName: String,
        homePlayers: IntArray, awayPlayers: IntArray,
        homeHeroSkills: IntArray, awayHeroSkills: IntArray,
        heroSpecs: IntArray, homeMeta: IntArray, awayMeta: IntArray,
        seed: Long, bestOf: Int, speedMode: Int
    ): String
    external fun validateAcademyAge(age: Int): Boolean
    external fun validatePromotionAge(age: Int): Boolean
    external fun validateContractSeasons(seasons: Int): Boolean
    external fun trainingGain(current: Int, potential: Int, fatigue: Int): Int
    external fun trainingFatigueDelta(intensity: Int): Int
    external fun recoveryFatigueDelta(): Int
    external fun scoutingUncertainty(confidence: Int): Int
    external fun scrimChemistryDelta(resultCode: Int): Int
}
