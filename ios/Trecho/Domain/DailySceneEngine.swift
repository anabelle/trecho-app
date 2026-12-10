import Foundation

enum SceneBiome: String, CaseIterable, Codable, Hashable, Sendable {
    case hillsideBarrio
    case coastalPromenade
    case forestTrail
    case paramoHighland

    var crestImgVPort: Double {
        switch self {
        case .hillsideBarrio: return 0.5807
        case .coastalPromenade: return 0.5807
        case .forestTrail: return 0.5820
        case .paramoHighland: return 0.5794
        }
    }

    var crestImgVWide: Double {
        switch self {
        case .hillsideBarrio: return 0.6123
        case .coastalPromenade: return 0.5977
        case .forestTrail: return 0.5801
        case .paramoHighland: return 0.5801
        }
    }

    var isUrban: Bool {
        self == .hillsideBarrio || self == .coastalPromenade
    }

    var favorsMist: Bool {
        self == .forestTrail || self == .paramoHighland
    }

    func worldAssetName(isWide: Bool) -> String {
        switch self {
        case .hillsideBarrio: return isWide ? "z_world_hillside_wide" : "z_street_world"
        case .coastalPromenade: return isWide ? "z_world_coastal_wide" : "z_world_coastal_port"
        case .forestTrail: return isWide ? "z_world_forest_wide" : "z_world_forest_port"
        case .paramoHighland: return isWide ? "z_world_paramo_wide" : "z_world_paramo_port"
        }
    }

    var localizationKey: String {
        switch self {
        case .hillsideBarrio: return "biome_hillside"
        case .coastalPromenade: return "biome_coastal"
        case .forestTrail: return "biome_forest"
        case .paramoHighland: return "biome_paramo"
        }
    }
}

enum SceneTimeOfDay: String, CaseIterable, Codable, Hashable, Sendable {
    case dawn
    case morning
    case midday
    case goldenHour
    case twilightNight
}

enum SceneAtmosphere: String, CaseIterable, Codable, Hashable, Sendable {
    case clear
    case softMist
    case lightDrizzle
    case breezyPetals
    case fireflies
}

enum ScenePaletteTone: String, CaseIterable, Codable, Hashable, Sendable {
    case crispDaylight
    case warmOchre
    case sageMist
    case roseTwilight
    case moonlitSlate
}

enum WalkerOutfit: String, CaseIterable, Codable, Hashable, Sendable {
    case ochreVermilion
    case sageMustard
    case cobaltTerracotta
    case sandTeal
    case plumOchre

    var assetName: String {
        switch self {
        case .ochreVermilion: return "z_walker_back"
        case .sageMustard: return "z_walker_outfit_sage"
        case .cobaltTerracotta: return "z_walker_outfit_cobalt"
        case .sandTeal: return "z_walker_outfit_sand"
        case .plumOchre: return "z_walker_outfit_plum"
        }
    }
}

enum ScenicDetail: String, CaseIterable, Codable, Hashable, Sendable {
    case distantKite
    case wireBirds
    case flyingFlock
    case moonAndStars
    case horizonMistBand
    case floatingDandelions
    case warmSunbeams
    case driftingLeaves
    case fireflySwarm
    case highClouds
    case warmHorizonGlow
    case goldenPollen
}

struct DailySceneSpec: Equatable, Sendable {
    let logicalDay: LocalDay
    let seed: UInt64
    let biome: SceneBiome
    let timeOfDay: SceneTimeOfDay
    let atmosphere: SceneAtmosphere
    let palette: ScenePaletteTone
    let outfit: WalkerOutfit
    let details: [ScenicDetail]
    let moonPhaseFraction: Double
    let isMoonWaxing: Bool
    let isRareGiftScene: Bool
}

struct SceneDebugOverride: Equatable, Sendable {
    var dateOffsetDays: Int = 0
    var biome: SceneBiome? = nil
    var timeOfDay: SceneTimeOfDay? = nil
    var atmosphere: SceneAtmosphere? = nil

    var isActive: Bool {
        dateOffsetDays != 0 || biome != nil || timeOfDay != nil || atmosphere != nil
    }
}

/// Deterministic daily landscape composer with compatibility grammar.
/// Uses the exact same SplitMix64 constants as Android's DailySceneEngine.
enum DailySceneEngine {
    static func seedForDate(_ day: LocalDay) -> UInt64 {
        let epoch = UInt64(bitPattern: day.epochDay())
        var z = epoch &* 0x9E3779B97F4A7C15 &+ 0x54524543484F
        z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
        z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
        return z ^ (z >> 31)
    }

    private static func nextRand(_ state: inout UInt64) -> UInt64 {
        state = state &+ 0x9E3779B97F4A7C15
        var z = state
        z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
        z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
        return z ^ (z >> 31)
    }

    private static func pickIndex(_ state: inout UInt64, bound: Int) -> Int {
        guard bound > 1 else { return 0 }
        let v = nextRand(&state) >> 1
        return Int(v % UInt64(bound))
    }

    static func compose(
        for day: LocalDay,
        now: Date = Date(),
        override: SceneDebugOverride = SceneDebugOverride()
    ) -> DailySceneSpec {
        let effectiveDay = override.dateOffsetDays == 0 ? day : day.addingDays(override.dateOffsetDays)
        let baseSeed = seedForDate(effectiveDay)
        var rng = baseSeed

        let signedSeed = Int64(bitPattern: baseSeed)
        let isRare = ((signedSeed % 25) + 25) % 25 == 0

        let biomes = SceneBiome.allCases
        let biome = override.biome ?? biomes[pickIndex(&rng, bound: biomes.count)]
        let timeOfDay = override.timeOfDay ?? CelestialCalculator.timeOfDay(for: now)

        let allowedAtmospheres = compatibleAtmospheres(biome: biome, time: timeOfDay)
        let atmosphere: SceneAtmosphere
        if let forced = override.atmosphere {
            atmosphere = forced
        } else if isRare && timeOfDay == .twilightNight {
            atmosphere = .fireflies
        } else if biome.favorsMist && allowedAtmospheres.contains(.softMist) && pickIndex(&rng, bound: 3) == 0 {
            atmosphere = .softMist
        } else {
            atmosphere = allowedAtmospheres[pickIndex(&rng, bound: allowedAtmospheres.count)]
        }

        let palette = compatiblePalette(time: timeOfDay, atmosphere: atmosphere, rng: &rng)
        let outfits = WalkerOutfit.allCases
        let outfit = outfits[pickIndex(&rng, bound: outfits.count)]

        var pool = compatibleDetails(biome: biome, time: timeOfDay, atmosphere: atmosphere)
        let desiredCount = isRare ? 3 : (2 + pickIndex(&rng, bound: 2))
        var chosenDetails: [ScenicDetail] = []
        while chosenDetails.count < desiredCount && !pool.isEmpty {
            let idx = pickIndex(&rng, bound: pool.count)
            chosenDetails.append(pool.remove(at: idx))
        }
        if timeOfDay == .twilightNight && atmosphere != .lightDrizzle && !chosenDetails.contains(.moonAndStars) {
            chosenDetails.insert(.moonAndStars, at: 0)
        }

        return DailySceneSpec(
            logicalDay: effectiveDay,
            seed: baseSeed,
            biome: biome,
            timeOfDay: timeOfDay,
            atmosphere: atmosphere,
            palette: palette,
            outfit: outfit,
            details: chosenDetails,
            moonPhaseFraction: CelestialCalculator.moonPhaseFraction(for: effectiveDay),
            isMoonWaxing: CelestialCalculator.isMoonWaxing(for: effectiveDay),
            isRareGiftScene: isRare
        )
    }

    static func compatibleAtmospheres(biome: SceneBiome, time: SceneTimeOfDay) -> [SceneAtmosphere] {
        switch time {
        case .twilightNight:
            return [.clear, .softMist, .fireflies, .lightDrizzle]
        case .goldenHour:
            return [.clear, .breezyPetals, .fireflies, .softMist]
        case .dawn:
            return [.clear, .softMist, .breezyPetals]
        case .morning, .midday:
            var list: [SceneAtmosphere] = [.clear, .breezyPetals, .lightDrizzle]
            if biome.favorsMist { list.append(.softMist) }
            return list
        }
    }

    private static func compatiblePalette(
        time: SceneTimeOfDay,
        atmosphere: SceneAtmosphere,
        rng: inout UInt64
    ) -> ScenePaletteTone {
        if time == .twilightNight { return .moonlitSlate }
        if atmosphere == .lightDrizzle { return .sageMist }
        switch time {
        case .dawn:
            return pickIndex(&rng, bound: 2) == 0 ? .roseTwilight : .warmOchre
        case .morning:
            return atmosphere == .softMist ? .sageMist : .crispDaylight
        case .midday:
            return .crispDaylight
        case .goldenHour:
            return .warmOchre
        case .twilightNight:
            return .moonlitSlate
        }
    }

    static func compatibleDetails(
        biome: SceneBiome,
        time: SceneTimeOfDay,
        atmosphere: SceneAtmosphere
    ) -> [ScenicDetail] {
        let isNight = time == .twilightNight
        let isRainy = atmosphere == .lightDrizzle
        var list: [ScenicDetail] = [.highClouds]
        if !isNight && !isRainy {
            list.append(contentsOf: [.flyingFlock, .goldenPollen, .floatingDandelions])
            if biome != .paramoHighland {
                list.append(.distantKite)
            }
        }
        if (time == .dawn || time == .goldenHour) && !isRainy {
            list.append(contentsOf: [.warmSunbeams, .warmHorizonGlow])
        }
        if biome.isUrban && !isRainy {
            list.append(.wireBirds)
        }
        if !biome.isUrban || biome == .hillsideBarrio {
            list.append(.driftingLeaves)
        }
        if atmosphere == .softMist || biome.favorsMist {
            list.append(.horizonMistBand)
        }
        if isNight && !isRainy {
            list.append(contentsOf: [.moonAndStars, .fireflySwarm])
        }
        if time == .goldenHour && !isRainy {
            list.append(.fireflySwarm)
        }
        return list
    }
}
