package com.example.data.location

import com.example.data.catalog.UsStateInfo
import com.example.data.catalog.UsStatesCatalog
import com.example.data.model.OfficerProfile
import com.example.data.model.UserLocation
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class ProximityTier(val rank: Int) {
    EXACT_ZIP(0),
    SAME_ZIP_PREFIX(1),
    SAME_STATE(2),
    NEIGHBORING_STATE(3),
    REGIONAL_NEARBY(4),
}

data class NearbyOfficerMatch(
    val officer: OfficerProfile,
    val tier: ProximityTier,
    val proximityBadge: String,
    val zipDifference: Int?,
)

data class DirectoryResultsState(
    val officers: List<OfficerProfile> = emptyList(),
    val nearbyMatches: List<NearbyOfficerMatch> = emptyList(),
    val isNearbyZipFallback: Boolean = false,
    val fallbackOriginLabel: String? = null,
    val fallbackTargetZip: String? = null,
    val fallbackStateInfo: UsStateInfo? = null,
    val exactLocalCount: Int = 0,
)

object ZipProximity {

    private val FIVE_DIGIT_ZIP_REGEX = Regex("^\\d{5}$")

    // Accurate coordinates for major U.S. municipalities represented in records & suggestions
    private val cityCoordinates: Map<String, Pair<Double, Double>> = mapOf(
        "austin|TX" to (30.2672 to -97.7431),
        "houston|TX" to (29.7604 to -95.3698),
        "dallas|TX" to (32.7767 to -96.7970),
        "san antonio|TX" to (29.4241 to -98.4936),
        "el paso|TX" to (31.7619 to -106.4850),
        "los angeles|CA" to (34.0522 to -118.2437),
        "san francisco|CA" to (37.7749 to -122.4194),
        "san diego|CA" to (32.7157 to -117.1611),
        "oakland|CA" to (37.8044 to -122.2712),
        "sacramento|CA" to (38.5816 to -121.4944),
        "new york|NY" to (40.7128 to -74.0060),
        "buffalo|NY" to (42.8864 to -78.8784),
        "chicago|IL" to (41.8781 to -87.6298),
        "miami|FL" to (25.7617 to -80.1918),
        "orlando|FL" to (28.5383 to -81.3792),
        "tampa|FL" to (27.9506 to -82.4572),
        "seattle|WA" to (47.6062 to -122.3321),
        "spokane|WA" to (47.6588 to -117.4260),
        "atlanta|GA" to (33.7490 to -84.3880),
        "denver|CO" to (39.7392 to -104.9903),
        "phoenix|AZ" to (33.4484 to -112.0740),
        "tucson|AZ" to (32.2226 to -110.9747),
        "minneapolis|MN" to (44.9778 to -93.2650),
        "boston|MA" to (42.3601 to -71.0589),
        "philadelphia|PA" to (39.9526 to -75.1652),
        "pittsburgh|PA" to (40.4406 to -79.9959),
        "columbus|OH" to (39.9612 to -82.9988),
        "cleveland|OH" to (41.4993 to -81.6944),
        "portland|OR" to (45.5152 to -122.6784),
        "charlotte|NC" to (35.2271 to -80.8431),
        "detroit|MI" to (42.3314 to -83.0458),
        "new orleans|LA" to (29.9511 to -90.0715),
        "las vegas|NV" to (36.1699 to -115.1398),
        "richmond|VA" to (37.5407 to -77.4360),
        "nashville|TN" to (36.1627 to -86.7816),
        "memphis|TN" to (35.1495 to -90.0490),
        "baltimore|MD" to (39.2904 to -76.6122),
        "newark|NJ" to (40.7357 to -74.1724),
        "milwaukee|WI" to (43.0389 to -87.9065),
        "st. louis|MO" to (38.6270 to -90.1994),
        "kansas city|MO" to (39.0997 to -94.5786),
        "salt lake city|UT" to (40.7608 to -111.8910),
        "albuquerque|NM" to (35.0844 to -106.6504),
        "birmingham|AL" to (33.5186 to -86.8104),
        "charleston|SC" to (32.7765 to -79.9311),
        "louisville|KY" to (38.2527 to -85.7585),
        "oklahoma city|OK" to (35.4676 to -97.5164),
        "wichita|KS" to (37.6872 to -97.3301),
        "des moines|IA" to (41.5868 to -93.6250),
        "hartford|CT" to (41.7658 to -72.6734),
        "indianapolis|IN" to (39.7684 to -86.1581),
        "washington|DC" to (38.9072 to -77.0369),
        "portland|ME" to (43.6591 to -70.2568),
        "gray|ME" to (43.8856 to -70.3317),
        "bangor|ME" to (44.8012 to -68.7778),
        "biddeford|ME" to (43.4926 to -70.4534),
        "lewiston|ME" to (44.1004 to -70.2148),
        "auburn|ME" to (44.0979 to -70.2312),
        "belfast|ME" to (44.4259 to -69.0064),
        "augusta|ME" to (44.3106 to -69.7795),
        "anchorage|AK" to (61.2181 to -149.9003),
        "little rock|AR" to (34.7465 to -92.2896),
        "wilmington|DE" to (39.7391 to -75.5398),
        "boise|ID" to (43.6150 to -116.2023),
        "jackson|MS" to (32.2988 to -90.1848),
        "billings|MT" to (45.7833 to -108.5007),
        "fargo|ND" to (46.8772 to -96.7898),
        "omaha|NE" to (41.2565 to -95.9345),
        "manchester|NH" to (42.9956 to -71.4548),
        "providence|RI" to (41.8240 to -71.4128),
        "sioux falls|SD" to (43.5446 to -96.7311),
        "burlington|VT" to (44.4759 to -73.2121),
        "charleston|WV" to (38.3498 to -81.6326),
        "cheyenne|WY" to (41.1400 to -104.8202),
    )

    fun extractFiveDigitZip(input: String?): String? {
        if (input.isNullOrBlank()) return null
        val trimmed = input.trim()
        return if (FIVE_DIGIT_ZIP_REGEX.matches(trimmed)) trimmed else null
    }

    fun normalizeZip(zip: String?): String? {
        if (zip.isNullOrBlank()) return null
        val digits = zip.filter { it.isDigit() }
        return if (digits.length >= 5) digits.take(5) else null
    }

    /**
     * Ranks officers from closest to farthest relative to a target 5-digit ZIP code
     * and/or state & GPS coordinates.
     */
    fun findClosestOfficers(
        candidates: List<OfficerProfile>,
        targetZip: String?,
        targetStateCode: String?,
        targetLatitude: Double? = null,
        targetLongitude: Double? = null,
        limit: Int = 8,
    ): List<NearbyOfficerMatch> {
        if (candidates.isEmpty()) return emptyList()

        val normalizedTargetZip = normalizeZip(targetZip)
        val targetZipInt = normalizedTargetZip?.toIntOrNull()
        val resolvedState: UsStateInfo? = targetStateCode?.uppercase()?.let { UsStatesCatalog.byCode[it] }
            ?: normalizedTargetZip?.let { UsStatesCatalog.findByZipOrNearest(it) }
        val targetCode = resolvedState?.code
        val neighborSet = resolvedState?.neighborStates?.map { it.uppercase() }?.toSet().orEmpty()

        val originLat = targetLatitude ?: resolvedState?.latitude
        val originLon = targetLongitude ?: resolvedState?.longitude

        val scored = candidates.map { officer ->
            val officerZip = normalizeZip(officer.zipCode)
            val officerZipInt = officerZip?.toIntOrNull()
            val officerState = officer.stateCode.uppercase()

            val zipDiff = if (targetZipInt != null && officerZipInt != null) {
                abs(officerZipInt - targetZipInt)
            } else {
                null
            }

            val samePrefix3 = normalizedTargetZip != null && officerZip != null &&
                normalizedTargetZip.take(3) == officerZip.take(3)

            val tier = when {
                normalizedTargetZip != null && officerZip == normalizedTargetZip -> ProximityTier.EXACT_ZIP
                samePrefix3 -> ProximityTier.SAME_ZIP_PREFIX
                targetCode != null && officerState == targetCode -> ProximityTier.SAME_STATE
                neighborSet.contains(officerState) -> ProximityTier.NEIGHBORING_STATE
                else -> ProximityTier.REGIONAL_NEARBY
            }

            val officerCoords = coordinatesForOfficer(officer)
            val geoMiles = if (originLat != null && originLon != null && officerCoords != null) {
                haversineMiles(originLat, originLon, officerCoords.first, officerCoords.second)
            } else {
                Double.MAX_VALUE
            }

            val zipLabel = officerZip ?: officer.zipCode.ifBlank { officer.stateCode }
            val badge = when (tier) {
                ProximityTier.EXACT_ZIP -> "ZIP $zipLabel · Exact Area"
                ProximityTier.SAME_ZIP_PREFIX -> "Nearby ZIP $zipLabel · Same Postal Area"
                ProximityTier.SAME_STATE -> "Nearby ZIP $zipLabel · Closest in $officerState"
                ProximityTier.NEIGHBORING_STATE -> "Nearby ZIP $zipLabel · Bordering State ($officerState)"
                ProximityTier.REGIONAL_NEARBY -> "Nearby ZIP $zipLabel · Nearest Region ($officerState)"
            }

            ScoredOfficer(
                match = NearbyOfficerMatch(
                    officer = officer,
                    tier = tier,
                    proximityBadge = badge,
                    zipDifference = zipDiff,
                ),
                tierRank = tier.rank,
                primaryDistanceScore = when (tier) {
                    ProximityTier.EXACT_ZIP -> 0.0
                    ProximityTier.SAME_ZIP_PREFIX, ProximityTier.SAME_STATE -> (zipDiff ?: 99999).toDouble()
                    ProximityTier.NEIGHBORING_STATE, ProximityTier.REGIONAL_NEARBY -> geoMiles
                },
                secondaryZipDiff = zipDiff ?: Int.MAX_VALUE,
            )
        }

        return scored
            .sortedWith(
                compareBy<ScoredOfficer>(
                    { it.tierRank },
                    { it.primaryDistanceScore },
                    { it.secondaryZipDiff },
                    { it.match.officer.fullName },
                )
            )
            .take(limit)
            .map { it.match }
    }

    /**
     * Convenience wrapper for ranking closest officers given a UserLocation.
     */
    fun findClosestForLocation(
        candidates: List<OfficerProfile>,
        location: UserLocation,
        limit: Int = 8,
    ): List<NearbyOfficerMatch> {
        val anchorState = location.stateCode?.uppercase()?.let { UsStatesCatalog.byCode[it] }
            ?: location.zipCode?.let { UsStatesCatalog.findByZipOrNearest(it) }
        val anchorZip = normalizeZip(location.zipCode)
            ?: anchorState?.zipMin?.toString()?.padStart(5, '0')
        return findClosestOfficers(
            candidates = candidates,
            targetZip = anchorZip,
            targetStateCode = anchorState?.code ?: location.stateCode,
            targetLatitude = location.latitude ?: anchorState?.latitude,
            targetLongitude = location.longitude ?: anchorState?.longitude,
            limit = limit,
        )
    }

    private fun coordinatesForOfficer(officer: OfficerProfile): Pair<Double, Double>? {
        val key = "${officer.city.trim().lowercase()}|${officer.stateCode.trim().uppercase()}"
        cityCoordinates[key]?.let { return it }
        val state = UsStatesCatalog.byCode[officer.stateCode.trim().uppercase()]
        return state?.let { it.latitude to it.longitude }
    }

    internal fun haversineMiles(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val earthRadiusMiles = 3958.8
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusMiles * c
    }

    private data class ScoredOfficer(
        val match: NearbyOfficerMatch,
        val tierRank: Int,
        val primaryDistanceScore: Double,
        val secondaryZipDiff: Int,
    )
}
